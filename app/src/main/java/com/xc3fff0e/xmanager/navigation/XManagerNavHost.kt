package com.xc3fff0e.xmanager.navigation

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.xc3fff0e.xmanager.R
import com.xc3fff0e.xmanager.core.designsystem.XMotion
import com.xc3fff0e.xmanager.core.util.findActivity
import com.xc3fff0e.xmanager.data.github.GitHubRepository
import com.xc3fff0e.xmanager.core.designsystem.tabEnter
import com.xc3fff0e.xmanager.core.designsystem.tabExit
import com.xc3fff0e.xmanager.feature.ads.AdsViewModel
import com.xc3fff0e.xmanager.feature.ads.BannerAd
import com.xc3fff0e.xmanager.feature.downloads.DownloadsScreen
import com.xc3fff0e.xmanager.feature.home.HomeScreen
import com.xc3fff0e.xmanager.feature.settings.SettingsScreen
import com.xc3fff0e.xmanager.core.util.Links
import com.xc3fff0e.xmanager.core.util.LocalLinkOpener
import com.xc3fff0e.xmanager.feature.browser.WebScreen
import com.xc3fff0e.xmanager.feature.update.UpdateDialog
import com.xc3fff0e.xmanager.feature.update.UpdateViewModel
import com.xc3fff0e.xmanager.feature.versiondetail.VersionSheet

/**
 * True when the tab being opened sits to the right of the one being left, so
 * the pages slide in from the right and the animation matches the direction
 * the user moved along the bar.
 */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.movingRight(): Boolean {
    val from = XManagerTab.entries
        .firstOrNull { it.route == initialState.destination.route }?.ordinal ?: 0
    val to = XManagerTab.entries
        .firstOrNull { it.route == targetState.destination.route }?.ordinal ?: 0
    return to >= from
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun XManagerNavHost() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val context = LocalContext.current
    val updateViewModel: UpdateViewModel = hiltViewModel()
    val pendingRelease by updateViewModel.pending.collectAsStateWithLifecycle()
    val updateStarted by updateViewModel.started.collectAsStateWithLifecycle()
    val adsViewModel: AdsViewModel = hiltViewModel()
    val bannerAds by adsViewModel.bannerAds.collectAsStateWithLifecycle()
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current

    // App-open ad: shown once the intro has handed over (first resume) and
    // again when the user switches back to xManager from another app. The
    // manager itself skips it when a full-screen ad was shown very recently.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && activity != null) {
                adsViewModel.onAppForeground(activity)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // The launch check runs once per process, after the first frame, so it
    // never delays startup. A release the user has already seen stays quiet.
    LaunchedEffect(Unit) { updateViewModel.checkOnLaunch() }

    // The version sheet is a dialog over the current tab, not a screen of its
    // own: keeping it here means Home stays behind it, dimmed and blurred.
    // Saveable, so the sheet the user had open is still open after the process
    // is killed and the activity is recreated.
    var sheetAppId by rememberSaveable { mutableStateOf<String?>(null) }
    // True once the sheet has been asked to go away but is still sliding out.
    var sheetHiding by rememberSaveable { mutableStateOf(false) }
    // Bumped on every card tap. While a sheet is sliding out the app id alone
    // cannot tell a fresh tap on the same card apart from the sheet that is
    // already closing: the value would not change, so no sheet would open and
    // the hide job would clear the id a moment later. The tap counter makes
    // each open request distinct, and lets a stale hide job see that a newer
    // request arrived so it must not close it.
    var sheetRequest by rememberSaveable { mutableStateOf(0) }

    // Switches tab from the bar or from code. The route is read at call time
    // and compared there: a second call that arrives before the recomposition
    // that marks the tab selected would otherwise push the same tab twice.
    // `showAd` is false for the jumps the app makes on the user's behalf
    // (a download starting, an update queued): those land the user on
    // Downloads to watch progress, so an ad there would cover the very screen
    // they were sent to. Only a tab tap the user made rolls for one.
    fun goToTab(route: String, showAd: Boolean = true) {
        if (navController.currentBackStackEntry?.destination?.route == route) return
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
        // Interstitial only now and then: the manager rolls and enforces its
        // own gap, so most tab taps show nothing.
        if (showAd && activity != null) adsViewModel.onTabChanged(activity)
    }

    val started = stringResource(R.string.download_started)

    // The in-app browser: a full-screen overlay above the tabs, so the user
    // never leaves xManager for a changelog, a contributor profile or a link
    // in a release note. Only links that need another app (Discord, Play Store,
    // mail) are handed to the system.
    var webUrl by rememberSaveable { mutableStateOf<String?>(null) }
    val openInApp: (String) -> Unit = { url -> webUrl = url }

    // "Download now" queues the release APK like any other build and lands the
    // user on Downloads, where its progress and Install button live.
    LaunchedEffect(updateStarted) {
        if (updateStarted) {
            updateViewModel.consumeStarted()
            Toast.makeText(context.applicationContext, started, Toast.LENGTH_SHORT).show()
            goToTab(XManagerTab.Downloads.route, showAd = false)
        }
    }

    CompositionLocalProvider(LocalLinkOpener provides openInApp) {
        Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        bottomBar = {
            Column {
                // Sticky banner directly above the tab bar, gone the moment
                // ads are switched off in Settings.
                if (bannerAds) {
                    BannerAd(unitId = adsViewModel.bannerUnitId)
                }
                NavigationBar {
                XManagerTab.entries.forEach { tab ->
                    val selected = currentRoute == tab.route
                    // The selected icon lifts a touch, so tapping a tab reads
                    // as a press rather than a colour swap.
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.08f else 1f,
                        animationSpec = tween(XMotion.DURATION_FAST),
                        label = "tabIconScale",
                    )
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            if (!selected) goToTab(tab.route)
                        },
                        icon = {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = stringResource(tab.labelRes),
                                modifier = Modifier.graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                },
                            )
                        },
                        label = { Text(stringResource(tab.labelRes)) },
                    )
                }
                }
            }
        },
    ) { innerPadding ->
        // While the sheet is open the page behind it stays put but softens,
        // so the list is still readable instead of vanishing. The blur is cut
        // as soon as the sheet starts hiding, not when it has finished.
        val blurTarget = if (sheetAppId != null && !sheetHiding) 10.dp else 0.dp
        val behindBlur by animateDpAsState(
            targetValue = blurTarget,
            animationSpec = tween(durationMillis = 160),
            label = "sheetBlur",
        )
        NavHost(
            navController = navController,
            startDestination = XManagerTab.Home.route,
            modifier = Modifier
                .padding(innerPadding)
                .blur(behindBlur),
            enterTransition = { tabEnter(movingRight()) },
            exitTransition = { tabExit(movingRight()) },
            popEnterTransition = { tabEnter(movingRight()) },
            popExitTransition = { tabExit(movingRight()) },
        ) {
            composable(XManagerTab.Home.route) {
                HomeScreen(onAppClick = { appId ->
                    sheetAppId = appId
                    sheetRequest += 1
                    sheetHiding = false
                })
            }
            composable(XManagerTab.Downloads.route) { DownloadsScreen() }
            composable(XManagerTab.Settings.route) {
                SettingsScreen(
                    onUpdateDownloadStarted = {
                        Toast.makeText(context.applicationContext, started, Toast.LENGTH_SHORT).show()
                        goToTab(XManagerTab.Downloads.route, showAd = false)
                    },
                )
            }
        }
    }

        // The in-app browser covers the tabs while it is open: no bottom bar,
        // no banner, back walks the page history first.
        webUrl?.let { url ->
            WebScreen(url = url, onBack = { webUrl = null })
        }
        }
    }

    pendingRelease?.let { release ->
        UpdateDialog(
            release = release,
            installedVersion = updateViewModel.installedVersion,
            onDownload = {
                if (!updateViewModel.download(release)) {
                    // No APK asset on the release: show the release page inside
                    // the app instead of leaving the user with a dead button.
                    val url = release.htmlUrl ?: GitHubRepository.RELEASES_URL
                    Links.open(context, url, openInApp)
                    updateViewModel.dismiss()
                }
            },
            onDismiss = { updateViewModel.dismiss() },
        )
    }

    sheetAppId?.let { appId ->
        // Keyed by the request: a tap while the previous sheet is still sliding
        // out builds a fresh sheet (and fresh sheet state) instead of reusing
        // the one that is on its way down.
        val request = sheetRequest
        key(appId, request) {
            VersionSheet(
                appId = appId,
                onDismiss = {
                    // A newer tap already asked for a sheet: leave it alone.
                    if (sheetRequest == request) {
                        sheetAppId = null
                        sheetHiding = false
                    }
                },
                onHiding = { if (sheetRequest == request) sheetHiding = true },
                onDownloadStarted = {
                    if (sheetRequest == request) {
                        sheetAppId = null
                        sheetHiding = false
                    }
                    // The application context: this callback runs from the sheet's
                    // hide job and can outlive the composition that built it.
                    Toast.makeText(context.applicationContext, started, Toast.LENGTH_SHORT).show()
                    goToTab(XManagerTab.Downloads.route, showAd = false)
                },
            )
        }
    }
}
