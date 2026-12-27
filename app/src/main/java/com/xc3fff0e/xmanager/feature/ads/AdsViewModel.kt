package com.xc3fff0e.xmanager.feature.ads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xc3fff0e.xmanager.data.ads.AdsManager
import com.xc3fff0e.xmanager.data.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * Thin bridge between the ads manager and the app shell: the banner unit id,
 * the ad switches, and the two full-screen triggers (interstitial on tab
 * changes, app-open when the app comes back to the front).
 */
@HiltViewModel
class AdsViewModel @Inject constructor(
    private val ads: AdsManager,
    settings: SettingsRepository,
) : ViewModel() {

    /** Banner strip above the tab bar. */
    val bannerAds: StateFlow<Boolean> = settings.bannerAds

    /** Interstitial and app-open ads. */
    val interstitialAds: StateFlow<Boolean> = settings.interstitialAds

    /** Rewarded video before a download. */
    val rewardedAds: StateFlow<Boolean> = settings.rewardedAds

    val bannerUnitId: String get() = ads.bannerUnitId

    init {
        // Any switch change re-syncs the manager: a format switched off drops
        // its cached creative so nothing can slip out afterwards, and one
        // switched on fetches a fresh one.
        viewModelScope.launch {
            combine(
                settings.bannerAds,
                settings.interstitialAds,
                settings.rewardedAds,
            ) { _, _, _ -> Unit }.drop(1).collect { ads.sync() }
        }
    }

    /** Called when the app comes to the front (cold start and on return). */
    fun onAppForeground(activity: android.app.Activity) {
        if (interstitialAds.value) ads.showAppOpen(activity)
    }

    /** Called when the user moves to another tab; shows an ad only now and then. */
    fun onTabChanged(activity: android.app.Activity) {
        if (interstitialAds.value) ads.maybeShowInterstitial(activity)
    }
}
