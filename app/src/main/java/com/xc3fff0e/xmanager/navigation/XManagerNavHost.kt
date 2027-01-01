package com.xc3fff0e.xmanager.navigation

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import com.xc3fff0e.xmanager.data.permissions.AppPermission
import com.xc3fff0e.xmanager.feature.permissions.PermissionsDialog
import com.xc3fff0e.xmanager.feature.permissions.PermissionsViewModel
import com.xc3fff0e.xmanager.feature.update.UpdateDialog
import com.xc3fff0e.xmanager.feature.update.UpdateViewModel
import com.xc3fff0e.xmanager.feature.versiondetail.VersionSheet
import com.xc3fff0e.xmanager.domain.model.ReleaseChannel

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
    val permissionsViewModel: PermissionsViewModel = hiltViewModel()
    val permissionsState by permissionsViewModel.state.collectAsStateWithLifecycle()
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissionsViewModel.markWaiting(AppPermission.NOTIFICATIONS)
        permissionsViewModel.refresh()
        if (granted) permissionsViewModel.onNotificationsGranted()
    }
    val onPermissionToggle: (AppPermission) -> Unit = { permission ->
        if (permission == AppPermission.NOTIFICATIONS && permissionsViewModel.needsRuntimeRequest(permission)) {
            notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        } else {
            permissionsViewModel.toggle(permission)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && activity != null) {
                adsViewModel.onAppForeground(activity)
                permissionsViewModel.refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) { updateViewModel.checkOnLaunch() }

    LaunchedEffect(currentRoute) {
        if (currentRoute == XManagerTab.Home.route) permissionsViewModel.checkOnReachHome()
    }

    var sheetAppId by rememberSaveable { mutableStateOf<String?>(null) }
    var sheetChannel by rememberSaveable { mutableStateOf(ReleaseChannel.STABLE) }
    var sheetHiding by rememberSaveable { mutableStateOf(false) }
    var sheetRequest by rememberSaveable { mutableStateOf(0) }

    fun goToTab(route: String, showAd: Boolean = true) {
        if (navController.currentBackStackEntry?.destination?.route == route) return
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
        if (showAd && activity != null) adsViewModel.onTabChanged(activity)
    }

    val started = stringResource(R.string.download_started)

    var webUrl by rememberSaveable { mutableStateOf<String?>(null) }
    val openInApp: (String) -> Unit = { url -> webUrl = url }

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
                if (bannerAds) {
                    BannerAd(unitId = adsViewModel.bannerUnitId)
                }
                NavigationBar {
                XManagerTab.entries.forEach { tab ->
                    val selected = currentRoute == tab.route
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
                HomeScreen(onAppClick = { appId, channel ->
                    sheetAppId = appId
                    sheetChannel = channel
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
                    val url = release.htmlUrl ?: GitHubRepository.RELEASES_URL
                    Links.open(context, url, openInApp)
                    updateViewModel.dismiss()
                }
            },
            onDismiss = { updateViewModel.dismiss() },
        )
    }

    PermissionsDialog(
        state = permissionsState,
        onToggle = onPermissionToggle,
        onDismiss = permissionsViewModel::dismiss,
    )

    sheetAppId?.let { appId ->
        val request = sheetRequest
        key(appId, request) {
            VersionSheet(
                appId = appId,
                initialChannel = sheetChannel,
                onDismiss = {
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
                    Toast.makeText(context.applicationContext, started, Toast.LENGTH_SHORT).show()
                    goToTab(XManagerTab.Downloads.route, showAd = false)
                },
            )
        }
    }
}
