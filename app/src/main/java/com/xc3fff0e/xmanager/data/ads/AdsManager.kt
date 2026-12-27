package com.xc3fff0e.xmanager.data.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.xc3fff0e.xmanager.R
import com.xc3fff0e.xmanager.data.settings.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

/** What happened when we tried to show the rewarded ad before a download. */
sealed interface AdOutcome {
    /** The user watched far enough to earn the reward: go ahead and download. */
    data object Rewarded : AdOutcome

    /** The ad was closed early, so the download does not start. */
    data object Dismissed : AdOutcome

    /** Nothing could be shown (offline, no fill, ads off). Let the user through. */
    data class Unavailable(val reason: String) : AdOutcome
}

/**
 * Every ad format in the app, all behind the same "Support ads" switch in
 * Settings:
 *
 *  - rewarded video before a download (the one xManager 5.9 had),
 *  - a sticky banner above the bottom bar,
 *  - an occasional interstitial when moving around the app,
 *  - an app-open ad when the app comes to the front.
 *
 * Everything here runs on the main thread. The Google Mobile Ads SDK requires
 * it for `initialize` and for every `load` call: calling them from a worker
 * thread does not throw, it simply never delivers a callback, so nothing ever
 * got cached and every format looked "broken" even though the code was there.
 * The manager is therefore a thin wrapper that posts to the main looper and
 * retries a failed load a couple of times before giving up.
 *
 * With the switch off, nothing loads and nothing shows. When an ad fails to
 * load the app simply carries on, so a missing ad never blocks a download.
 */
@Singleton
class AdsManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
) {
    private val main = Handler(Looper.getMainLooper())

    private var rewardedAd: RewardedAd? = null
    private var interstitialAd: InterstitialAd? = null
    private var appOpenAd: AppOpenAd? = null

    private var initialised = false
    private var rewardedLoading = false
    private var interstitialLoading = false
    private var appOpenLoading = false

    private var rewardedRetries = 0
    private var interstitialRetries = 0
    private var appOpenRetries = 0

    /** A tap that arrived before the rewarded video finished loading. */
    private var pendingRewarded: Pending? = null

    /** A foreground event that arrived before the app-open ad finished loading. */
    private var pendingAppOpen: Pending? = null

    private class Pending(val activity: Activity, val onResult: (AdOutcome) -> Unit)

    /** Ad unit id: the catalogue may override the rewarded one, as 5.9 did. */
    @Volatile
    private var unitId: String = context.getString(R.string.admob_rewarded_unit_id)

    private val interstitialUnitId: String = context.getString(R.string.admob_interstitial_unit_id)
    private val appOpenUnitId: String = context.getString(R.string.admob_app_open_unit_id)

    /** Unit id for the Compose banner. */
    val bannerUnitId: String = context.getString(R.string.admob_banner_unit_id)

    // Elapsed-realtime stamps for the two "don't nag" gates.
    private var lastInterstitialAt = 0L
    private var lastFullScreenAt = 0L

    /** Rewarded video before a download. */
    private fun rewardedAllowed(): Boolean = settings.rewardedAds.value

    /** Interstitial on tab changes and the app-open ad when coming back. */
    private fun interstitialAllowed(): Boolean = settings.interstitialAds.value

    /**
     * Called when any of the four ad switches is flipped. Turning a format off
     * wipes the creatives cached for it so nothing can be shown afterwards;
     * turning it back on fetches a fresh one.
     */
    fun sync() {
        main.post {
            if (!rewardedAllowed()) {
                rewardedAd = null
                rewardedLoading = false
                pendingRewarded?.let { it.onResult(AdOutcome.Unavailable("Ads are turned off")) }
                pendingRewarded = null
            }
            if (!interstitialAllowed()) {
                interstitialAd = null
                appOpenAd = null
                interstitialLoading = false
                appOpenLoading = false
                pendingAppOpen = null
            }
            if (rewardedAllowed() || interstitialAllowed()) {
                if (!initialised) {
                    initialised = true
                    runCatching { MobileAds.initialize(context) {} }
                        .onFailure { initialised = false }
                }
                if (rewardedAllowed()) loadRewarded()
                if (interstitialAllowed()) {
                    loadInterstitial()
                    loadAppOpen()
                }
            }
        }
    }

    /**
     * Warms up the ads SDK and fetches one of each format. Called when the app
     * opens, so every format is already cached long before the user needs it.
     */
    fun prepare() {
        if (!rewardedAllowed() && !interstitialAllowed()) return
        main.post {
            if (!initialised) {
                initialised = true
                // initialize() is asynchronous; the load calls below queue
                // behind it inside the SDK, so there is no need to wait.
                runCatching { MobileAds.initialize(context) {} }
                    .onFailure { initialised = false }
            }
            if (rewardedAllowed()) loadRewarded()
            if (interstitialAllowed()) {
                loadInterstitial()
                loadAppOpen()
            }
        }
    }

    /**
     * Lets the catalogue supply its own rewarded ad unit, exactly as xManager
     * 5.9 did with the `Rewarded_Ads` field. An empty or malformed id is
     * ignored so a bad catalogue cannot break ads.
     */
    fun setUnitId(id: String?) {
        val clean = id?.trim().orEmpty()
        // Only a well-formed AdMob rewarded unit is accepted: the catalogue is
        // remote content, and a loose prefix check would let any source point
        // rewarded video at its own ad unit.
        if (!AD_UNIT.matches(clean)) return
        if (clean == unitId) return
        main.post {
            unitId = clean
            rewardedAd = null
            if (initialised) loadRewarded()
        }
    }

    // ---- Rewarded video ----------------------------------------------------

    private fun loadRewarded() {
        if (!rewardedAllowed() || rewardedAd != null || rewardedLoading) return
        rewardedLoading = true
        runCatching {
            RewardedAd.load(
                context,
                unitId,
                AdRequest.Builder().build(),
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        rewardedLoading = false
                        rewardedRetries = 0
                        rewardedAd = ad
                        // A Download tap was waiting on this exact load.
                        pendingRewarded?.let { pending ->
                            pendingRewarded = null
                            presentRewarded(pending.activity, ad, pending.onResult)
                        }
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        rewardedLoading = false
                        rewardedAd = null
                        retryRewarded()
                    }
                },
            )
        }.onFailure {
            rewardedLoading = false
            rewardedAd = null
            retryRewarded()
        }
    }

    private fun retryRewarded() {
        if (rewardedRetries >= MAX_RETRIES || !rewardedAllowed()) {
            // Out of retries: let anyone still waiting through rather than
            // leaving the Download button spinning forever.
            pendingRewarded?.let { it.onResult(AdOutcome.Unavailable("No ad is ready right now")) }
            pendingRewarded = null
            return
        }
        rewardedRetries++
        main.postDelayed({ loadRewarded() }, RETRY_DELAY_MS * rewardedRetries)
    }

    /**
     * Shows the rewarded ad on [activity]. [onResult] is called exactly once,
     * on the main thread, with what the user earned.
     *
     * If the ad is still being fetched (the app was just opened, or the last
     * one was consumed a moment ago) this waits a short while for it instead
     * of giving up immediately, so the video actually plays instead of the
     * download silently skipping the ad.
     */
    fun show(activity: Activity, onResult: (AdOutcome) -> Unit) {
        if (!rewardedAllowed()) {
            onResult(AdOutcome.Unavailable("Rewarded ads are turned off"))
            return
        }
        main.post {
            val ad = rewardedAd
            if (ad != null) {
                presentRewarded(activity, ad, onResult)
                return@post
            }
            // Replace any earlier waiter: a second tap wins.
            pendingRewarded?.let { it.onResult(AdOutcome.Unavailable("Superseded")) }
            pendingRewarded = Pending(activity, onResult)
            loadRewarded()
            main.postDelayed({
                val waiting = pendingRewarded
                if (waiting != null && waiting.activity === activity) {
                    pendingRewarded = null
                    waiting.onResult(AdOutcome.Unavailable("No ad is ready right now"))
                }
            }, REWARDED_WAIT_MS)
        }
    }

    private fun presentRewarded(activity: Activity, ad: RewardedAd, onResult: (AdOutcome) -> Unit) {
        var rewarded = false
        var finished = false
        fun finish(outcome: AdOutcome) {
            if (finished) return
            finished = true
            onResult(outcome)
        }

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                rewardedAd = null
                lastFullScreenAt = SystemClock.elapsedRealtime()
                loadRewarded()
                finish(if (rewarded) AdOutcome.Rewarded else AdOutcome.Dismissed)
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                rewardedAd = null
                loadRewarded()
                finish(AdOutcome.Unavailable(error.message.ifBlank { "The ad could not be shown" }))
            }
        }

        rewardedAd = null
        // show() throws when the activity is already finishing; never leave the
        // caller without a result, or the download button would hang forever.
        val shown = runCatching { ad.show(activity) { rewarded = true } }.isSuccess
        if (!shown) {
            loadRewarded()
            finish(AdOutcome.Unavailable("The ad could not be shown"))
        }
    }

    // ---- Interstitial ------------------------------------------------------

    private fun loadInterstitial() {
        if (!interstitialAllowed() || interstitialAd != null || interstitialLoading) return
        interstitialLoading = true
        runCatching {
            InterstitialAd.load(
                context,
                interstitialUnitId,
                AdRequest.Builder().build(),
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        interstitialLoading = false
                        interstitialRetries = 0
                        interstitialAd = ad
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        interstitialLoading = false
                        interstitialAd = null
                        retryInterstitial()
                    }
                },
            )
        }.onFailure {
            interstitialLoading = false
            interstitialAd = null
            retryInterstitial()
        }
    }

    private fun retryInterstitial() {
        if (interstitialRetries >= MAX_RETRIES || !interstitialAllowed()) return
        interstitialRetries++
        main.postDelayed({ loadInterstitial() }, RETRY_DELAY_MS * interstitialRetries)
    }

    /**
     * Shows an interstitial now and then, never on every tap: only when one is
     * already loaded, the last interstitial is older than [MIN_INTERSTITIAL_GAP_MS],
     * and the roll under [chance] comes up. Silent otherwise.
     */
    fun maybeShowInterstitial(activity: Activity, chance: Float = 0.12f) {
        if (!interstitialAllowed()) return
        main.post {
            if (activity.isFinishing || activity.isDestroyed) return@post
            val ad = interstitialAd ?: run {
                loadInterstitial()
                return@post
            }
            val now = SystemClock.elapsedRealtime()
            if (now - lastInterstitialAt < MIN_INTERSTITIAL_GAP_MS) return@post
            if (now - lastFullScreenAt < MIN_FULLSCREEN_GAP_MS) return@post
            if (Random.nextFloat() >= chance) return@post

            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() {
                    interstitialAd = null
                    lastInterstitialAt = SystemClock.elapsedRealtime()
                    lastFullScreenAt = lastInterstitialAt
                    loadInterstitial()
                }

                override fun onAdFailedToShowFullScreenContent(error: AdError) {
                    interstitialAd = null
                    loadInterstitial()
                }
            }
            interstitialAd = null
            runCatching { ad.show(activity) }.onFailure { loadInterstitial() }
        }
    }

    // ---- App open ----------------------------------------------------------

    private fun loadAppOpen() {
        if (!interstitialAllowed() || appOpenAd != null || appOpenLoading) return
        appOpenLoading = true
        runCatching {
            AppOpenAd.load(
                context,
                appOpenUnitId,
                AdRequest.Builder().build(),
                object : AppOpenAd.AppOpenAdLoadCallback() {
                    override fun onAdLoaded(ad: AppOpenAd) {
                        appOpenLoading = false
                        appOpenRetries = 0
                        appOpenAd = ad
                        pendingAppOpen?.let { pending ->
                            pendingAppOpen = null
                            presentAppOpen(pending.activity, ad, pending.onResult)
                        }
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        appOpenLoading = false
                        appOpenAd = null
                        retryAppOpen()
                    }
                },
            )
        }.onFailure {
            appOpenLoading = false
            appOpenAd = null
            retryAppOpen()
        }
    }

    private fun retryAppOpen() {
        if (appOpenRetries >= MAX_RETRIES || !interstitialAllowed()) return
        appOpenRetries++
        main.postDelayed({ loadAppOpen() }, RETRY_DELAY_MS * appOpenRetries)
    }

    /**
     * Shows the app-open ad when the app comes to the front — on cold start
     * once the intro has finished, and when the user switches back to it.
     * Skipped when an ad was shown very recently, so a quick app switch does
     * not stack a second full-screen ad on top of the first.
     */
    fun showAppOpen(activity: Activity) {
        if (!interstitialAllowed()) return
        main.post {
            if (activity.isFinishing || activity.isDestroyed) return@post
            val now = SystemClock.elapsedRealtime()
            if (now - lastFullScreenAt < MIN_APP_OPEN_GAP_MS) return@post
            val ad = appOpenAd
            if (ad != null) {
                presentAppOpen(activity, ad) {}
                return@post
            }
            // Still fetching: wait briefly so a cold start actually shows it.
            pendingAppOpen = Pending(activity) {}
            loadAppOpen()
            main.postDelayed({
                if (pendingAppOpen?.activity === activity) pendingAppOpen = null
            }, APP_OPEN_WAIT_MS)
        }
    }

    private fun presentAppOpen(activity: Activity, ad: AppOpenAd, onResult: (AdOutcome) -> Unit) {
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                appOpenAd = null
                lastFullScreenAt = SystemClock.elapsedRealtime()
                loadAppOpen()
                onResult(AdOutcome.Rewarded)
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                appOpenAd = null
                loadAppOpen()
                onResult(AdOutcome.Unavailable(error.message))
            }
        }
        appOpenAd = null
        runCatching { ad.show(activity) }.onFailure {
            loadAppOpen()
            onResult(AdOutcome.Unavailable("The ad could not be shown"))
        }
    }

    companion object {
        /** `ca-app-pub-` + 16 digits, `/` + 10 digits — the only shape AdMob issues. */
        private val AD_UNIT = Regex("^ca-app-pub-[0-9]{16}/[0-9]{10}$", RegexOption.IGNORE_CASE)

        /** True when [id] has the shape of a real AdMob ad unit id. */
        fun isValidUnitId(id: String?): Boolean = AD_UNIT.matches(id?.trim().orEmpty())

        /** At least five minutes between two interstitials. */
        const val MIN_INTERSTITIAL_GAP_MS = 300_000L

        /** No second full-screen ad within this window of any other. */
        const val MIN_FULLSCREEN_GAP_MS = 45_000L

        /** Returning to the app right after an ad should not show another. */
        const val MIN_APP_OPEN_GAP_MS = 60_000L

        /** How long a Download tap waits for a rewarded video still loading. */
        const val REWARDED_WAIT_MS = 4_000L

        /** How long a foreground event waits for an app-open ad still loading. */
        const val APP_OPEN_WAIT_MS = 3_000L

        /** Loads retried after a failure (no fill, offline) before giving up. */
        const val MAX_RETRIES = 3

        /** Backoff between load retries; grows with each attempt. */
        const val RETRY_DELAY_MS = 2_500L
    }
}
