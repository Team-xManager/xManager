package com.xc3fff0e.xmanager.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xc3fff0e.xmanager.R
import com.xc3fff0e.xmanager.core.designsystem.RevealItem
import com.xc3fff0e.xmanager.core.designsystem.drillEnter
import com.xc3fff0e.xmanager.core.designsystem.drillExit
import com.xc3fff0e.xmanager.core.util.findActivity
import com.xc3fff0e.xmanager.data.settings.InstallMode

@Composable
fun SettingsScreen(
    onUpdateDownloadStarted: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val dynamicColor by viewModel.dynamicColor.collectAsStateWithLifecycle()
    val accent by viewModel.accent.collectAsStateWithLifecycle()
    val wifiOnly by viewModel.wifiOnly.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val homeSort by viewModel.homeSort.collectAsStateWithLifecycle()
    val versionSort by viewModel.versionSort.collectAsStateWithLifecycle()
    val downloadSort by viewModel.downloadSort.collectAsStateWithLifecycle()
    val updateNotifications by viewModel.updateNotifications.collectAsStateWithLifecycle()
    val launchCheck by viewModel.launchCheck.collectAsStateWithLifecycle()
    val lastCheckedAt by viewModel.lastCheckedAt.collectAsStateWithLifecycle()
    val lastSeenRelease by viewModel.lastSeenRelease.collectAsStateWithLifecycle()
    val lastNotifiedRelease by viewModel.lastNotifiedRelease.collectAsStateWithLifecycle()
    val bannerAds by viewModel.bannerAds.collectAsStateWithLifecycle()
    val interstitialAds by viewModel.interstitialAds.collectAsStateWithLifecycle()
    val rewardedAds by viewModel.rewardedAds.collectAsStateWithLifecycle()
    val customUrls by viewModel.customUrls.collectAsStateWithLifecycle()
    val status by viewModel.status.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val unrestricted by viewModel.unrestricted.collectAsStateWithLifecycle()
    val releaseNotes by viewModel.releaseNotes.collectAsStateWithLifecycle()
    val installMode by viewModel.installMode.collectAsStateWithLifecycle()
    val installerPackage by viewModel.installerPackage.collectAsStateWithLifecycle()
    val installerApps by viewModel.installerApps.collectAsStateWithLifecycle()

    var openSectionName by rememberSaveable { mutableStateOf<String?>(null) }
    val openSection = openSectionName?.let { name ->
        SettingsSection.entries.firstOrNull { it.name == name }
    }

    // The Installation page is a drill-down inside Advanced, so it sits beside
    // the open section rather than becoming a fifth card on the landing.
    var openInstallation by rememberSaveable { mutableStateOf(false) }

    // Switching language rebuilds the activity so the new locale is applied.
    val appContext = LocalContext.current
    val activity = appContext.findActivity()
    val openLink = rememberOpenLink()
    val initialLanguage = remember { language }

    // The Advanced card shows the chosen installer's name, so the app list is
    // read once as soon as Settings opens rather than only on the inner page.
    LaunchedEffect(Unit) {
        if (installMode == InstallMode.EXTERNAL && installerPackage.isNotBlank()) {
            viewModel.loadInstallerApps()
        }
    }
    LaunchedEffect(language) {
        if (language != initialLanguage) activity?.recreate()
    }

    BackHandler(enabled = openSection != null) { openSectionName = null }

    // Read the phone's installer apps on the way in, so the page never shows a
    // stale list even after an app was installed or removed.
    LaunchedEffect(openInstallation) {
        if (openInstallation) viewModel.loadInstallerApps(force = true)
    }
    // Back leaves the Installation page first, never the whole Settings tab.
    // Registered after the section handler, so it wins while the page is open.
    BackHandler(enabled = openInstallation) { openInstallation = false }

    // The page itself is animated inside the section below, so it slides in and
    // out the same way the sections do instead of cutting hard.

    AnimatedContent(
        targetState = openSection,
        transitionSpec = {
            if (targetState != null) {
                drillEnter() togetherWith fadeOut(tween(140))
            } else {
                fadeIn(tween(180)) togetherWith drillExit()
            }
        },
        label = "settingsSection",
    ) { section ->
        if (section == null) {
            SettingsLanding(onOpen = { openSectionName = it.name })
        } else {
            // Installation is a drill-down inside Advanced, so it gets the same
            // slide a section gets when it opens and closes.
            AnimatedContent(
                targetState = openInstallation,
                transitionSpec = {
                    if (targetState) {
                        drillEnter() togetherWith fadeOut(tween(140))
                    } else {
                        fadeIn(tween(180)) togetherWith drillExit()
                    }
                },
                label = "settingsInstallPage",
            ) { showingInstall ->
                if (showingInstall) {
                    InstallationPage(
                        mode = installMode,
                        installerPackage = installerPackage,
                        apps = if (installerApps.loading) null else installerApps.apps,
                        failed = installerApps.failed,
                        onBack = { openInstallation = false },
                        onUseBuiltIn = viewModel::useBuiltInInstaller,
                        onPickApp = viewModel::pickInstaller,
                        onAskEveryTime = viewModel::setAskInstaller,
                    )
                } else {
                    SectionScaffold(section = section, onBack = { openSectionName = null }) {
                        when (section) {
                            SettingsSection.General -> generalSection(
                                themeMode = themeMode,
                                onThemeMode = viewModel::setThemeMode,
                                accent = accent,
                                onAccent = viewModel::setAccent,
                                dynamicColor = dynamicColor,
                                onDynamicColor = viewModel::setDynamicColor,
                                wifiOnly = wifiOnly,
                                onWifiOnly = viewModel::setWifiOnly,
                                language = language,
                                onLanguage = viewModel::setLanguage,
                                homeSort = homeSort,
                                onHomeSort = viewModel::setHomeSort,
                                downloadSort = downloadSort,
                                onDownloadSort = viewModel::setDownloadSort,
                                versionSort = versionSort,
                                onVersionSort = viewModel::setVersionSort,
                            )
                            SettingsSection.Updates -> updatesSection(
                                updateNotifications = updateNotifications,
                                onUpdateNotifications = viewModel::setUpdateNotifications,
                                launchCheck = launchCheck,
                                onLaunchCheck = viewModel::setLaunchCheck,
                                lastCheckedAt = lastCheckedAt,
                                lastSeenRelease = lastSeenRelease,
                                lastNotifiedRelease = lastNotifiedRelease,
                                updateState = updateState,
                                onCheck = viewModel::checkForUpdates,
                                onDownloadUpdate = {
                                    if (viewModel.downloadUpdate()) {
                                        onUpdateDownloadStarted()
                                    } else {
                                        // No APK asset on the release: send the user to
                                        // the release page instead of a dead button.
                                        updateState.latestUrl?.let { openLink(it) }
                                    }
                                },
                                releaseNotes = releaseNotes,
                                onLoadReleaseNotes = viewModel::loadReleaseNotes,
                            )
                            SettingsSection.Advanced -> advancedSection(
                                bannerAds = bannerAds,
                                onBannerAds = viewModel::setBannerAds,
                                interstitialAds = interstitialAds,
                                onInterstitialAds = viewModel::setInterstitialAds,
                                rewardedAds = rewardedAds,
                                onRewardedAds = viewModel::setRewardedAds,
                                updateNotifications = updateNotifications,
                                onUpdateNotifications = viewModel::setUpdateNotifications,
                                customUrls = customUrls,
                                onSaveUrls = viewModel::saveCustomUrls,
                                onExportBackup = viewModel::exportBackupJson,
                                onImportBackup = viewModel::importBackupJson,
                                onClear = viewModel::clearDownloads,
                                onStatus = viewModel::reportStatus,
                                status = status,
                                onConsumeStatus = viewModel::consumeStatus,
                                unrestricted = unrestricted,
                                onRefreshBattery = viewModel::refreshBatteryState,
                                report = viewModel::buildReport,
                                installMode = installMode,
                                installerLabel = installerApps.apps
                                    .firstOrNull { it.packageName == installerPackage }
                                    ?.label,
                                onOpenInstaller = {
                                    openInstallation = true
                                    viewModel.loadInstallerApps()
                                },
                            )
                            SettingsSection.About -> aboutSection(viewModel = viewModel)
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun SettingsLanding(onOpen: (SettingsSection) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        // Same 16 dp gutters and 48 dp tail as every drill-down list, so the
        // left edge never shifts when a section opens.
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
            )
        }
        itemsIndexed(SettingsSection.entries) { index, section ->
            RevealItem(index = index) {
                SectionCard(section = section, onClick = { onOpen(section) })
            }
        }
    }
}

/** 92 dp tall card, 52 dp icon tile — xManager's settings_section_card. */
@Composable
private fun SectionCard(section: SettingsSection, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 92.dp),
        shape = TileShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 92.dp)
                .padding(horizontal = CardPadH, vertical = CardPadV),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = section.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(SectionIconSize),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(section.titleRes),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(section.subtitleRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(InlineIconSize),
            )
        }
    }
}

@Composable
private fun SectionScaffold(
    section: SettingsSection,
    onBack: () -> Unit,
    content: LazyListScope.() -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 48.dp),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // 48 dp: Material's minimum touch target, was a cramped 40 dp.
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.settings_back),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(SectionIconSize),
                    )
                }
                Text(
                    text = stringResource(section.titleRes),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        content()
    }
}
