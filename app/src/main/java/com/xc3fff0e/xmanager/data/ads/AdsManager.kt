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

sealed interface AdOutcome {
    data object Rewarded : AdOutcome

    data object Dismissed : AdOutcome

    data class Unavailable(val reason: String) : AdOutcome
}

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

    private var pendingRewarded: Pending? = null

    private var pendingAppOpen: Pending? = null

    private class Pending(activity: Activity, val onResult: (AdOutcome) -> Unit) {
        private val ref = java.lang.ref.WeakReference(activity)

        fun activity(): Activity? = ref.get()
    }

    @Volatile
    private var unitId: String = context.getString(R.string.admob_rewarded_unit_id)

    private val interstitialUnitId: String = context.getString(R.string.admob_interstitial_unit_id)
    private val appOpenUnitId: String = context.getString(R.string.admob_app_open_unit_id)

    val bannerUnitId: String = context.getString(R.string.admob_banner_unit_id)

    private var lastInterstitialAt = 0L
    private var lastFullScreenAt = 0L

    private fun rewardedAllowed(): Boolean = settings.rewardedAds.value

    private fun interstitialAllowed(): Boolean = settings.interstitialAds.value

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

    fun prepare() {
        if (!rewardedAllowed() && !interstitialAllowed()) return
        main.post {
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

    fun setUnitId(id: String?) {
        val clean = id?.trim().orEmpty()
        if (!AD_UNIT.matches(clean)) return
        if (clean == unitId) return
        main.post {
            unitId = clean
            rewardedAd = null
            if (initialised) loadRewarded()
        }
    }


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
                        pendingRewarded?.let { pending ->
                            pendingRewarded = null
                            val target = pending.activity() ?: return@let
                            presentRewarded(target, ad, pending.onResult)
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
            pendingRewarded?.let { it.onResult(AdOutcome.Unavailable("No ad is ready right now")) }
            pendingRewarded = null
            return
        }
        rewardedRetries++
        main.postDelayed({ loadRewarded() }, RETRY_DELAY_MS * rewardedRetries)
    }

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
            pendingRewarded?.let { it.onResult(AdOutcome.Unavailable("Superseded")) }
            val pending = Pending(activity, onResult)
            pendingRewarded = pending
            loadRewarded()
            main.postDelayed({
                if (pendingRewarded === pending) {
                    pendingRewarded = null
                    pending.onResult(AdOutcome.Unavailable("No ad is ready right now"))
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
        val shown = runCatching { ad.show(activity) { rewarded = true } }.isSuccess
        if (!shown) {
            loadRewarded()
            finish(AdOutcome.Unavailable("The ad could not be shown"))
        }
    }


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
                            val target = pending.activity() ?: return@let
                            presentAppOpen(target, ad, pending.onResult)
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
            val pending = Pending(activity) {}
            pendingAppOpen = pending
            loadAppOpen()
            main.postDelayed({
                if (pendingAppOpen === pending) pendingAppOpen = null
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
        private val AD_UNIT = Regex("^ca-app-pub-[0-9]{16}/[0-9]{10}$", RegexOption.IGNORE_CASE)

        fun isValidUnitId(id: String?): Boolean = AD_UNIT.matches(id?.trim().orEmpty())

        const val MIN_INTERSTITIAL_GAP_MS = 300_000L

        const val MIN_FULLSCREEN_GAP_MS = 45_000L

        const val MIN_APP_OPEN_GAP_MS = 60_000L

        const val REWARDED_WAIT_MS = 4_000L

        const val APP_OPEN_WAIT_MS = 3_000L

        const val MAX_RETRIES = 3

        const val RETRY_DELAY_MS = 2_500L
    }
}
