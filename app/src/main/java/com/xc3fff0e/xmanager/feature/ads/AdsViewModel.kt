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

@HiltViewModel
class AdsViewModel @Inject constructor(
    private val ads: AdsManager,
    settings: SettingsRepository,
) : ViewModel() {

    val bannerAds: StateFlow<Boolean> = settings.bannerAds

    val interstitialAds: StateFlow<Boolean> = settings.interstitialAds

    val rewardedAds: StateFlow<Boolean> = settings.rewardedAds

    val bannerUnitId: String get() = ads.bannerUnitId

    init {
        viewModelScope.launch {
            combine(
                settings.bannerAds,
                settings.interstitialAds,
                settings.rewardedAds,
            ) { _, _, _ -> Unit }.drop(1).collect { ads.sync() }
        }
    }

    fun onAppForeground(activity: android.app.Activity) {
        if (interstitialAds.value) ads.showAppOpen(activity)
    }

    fun onTabChanged(activity: android.app.Activity) {
        if (interstitialAds.value) ads.maybeShowInterstitial(activity)
    }
}
