package com.xc3fff0e.xmanager.feature.ads

import android.view.ViewGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView

/**
 * The sticky banner that sits above the bottom navigation bar. The AdView is
 * created once per composition and destroyed when the bar leaves the screen,
 * so it does not keep a webview alive behind the tabs.
 */
@Composable
fun BannerAd(unitId: String, modifier: Modifier = Modifier) {
    if (unitId.isBlank()) return
    val context = LocalContext.current

    val adView = remember(unitId) {
        AdView(context).apply {
            adUnitId = unitId
            setAdSize(AdSize.BANNER)
        }
    }

    DisposableEffect(adView) {
        runCatching { adView.loadAd(AdRequest.Builder().build()) }
        onDispose { runCatching { adView.destroy() } }
    }

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            factory = {
                (adView.parent as? ViewGroup)?.removeView(adView)
                adView
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
