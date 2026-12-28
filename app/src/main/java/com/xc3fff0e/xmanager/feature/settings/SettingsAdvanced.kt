package com.xc3fff0e.xmanager.feature.settings

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xc3fff0e.xmanager.R
import com.xc3fff0e.xmanager.core.designsystem.XDialog
import com.xc3fff0e.xmanager.core.util.appVersionCode
import com.xc3fff0e.xmanager.core.util.appVersionName
import com.xc3fff0e.xmanager.data.settings.InstallMode

// ---------------------------------------------------------------- Advanced

internal fun LazyListScope.advancedSection(
    bannerAds: Boolean,
    onBannerAds: (Boolean) -> Unit,
    interstitialAds: Boolean,
    onInterstitialAds: (Boolean) -> Unit,
    rewardedAds: Boolean,
    onRewardedAds: (Boolean) -> Unit,
    updateNotifications: Boolean,
    onUpdateNotifications: (Boolean) -> Unit,
    customUrls: String,
    onSaveUrls: (String) -> Unit,
    onExportBackup: () -> String,
    onImportBackup: (String) -> Boolean,
    onClear: () -> Unit,
    onStatus: (String) -> Unit,
    status: String?,
    onConsumeStatus: () -> Unit,
    unrestricted: Boolean,
    onRefreshBattery: () -> Unit,
    report: () -> String,
    installMode: InstallMode,
    installerLabel: String?,
    onOpenInstaller: () -> Unit,
) {
    item { BackendCard(customUrls = customUrls, onSaveUrls = onSaveUrls) }
    item {
        InstallerCard(
            installMode = installMode,
            installerLabel = installerLabel,
            onClick = onOpenInstaller,
        )
    }
    item {
        ToggleCard(
            title = stringResource(R.string.update_notifications_title),
            body = stringResource(R.string.update_notifications_summary),
            checked = updateNotifications,
            onCheckedChange = onUpdateNotifications,
        )
    }
    item {
        AdsCard(
            bannerAds = bannerAds,
            onBannerAds = onBannerAds,
            interstitialAds = interstitialAds,
            onInterstitialAds = onInterstitialAds,
            rewardedAds = rewardedAds,
            onRewardedAds = onRewardedAds,
        )
    }
    item {
        BatteryCard(unrestricted = unrestricted, onRefresh = onRefreshBattery)
    }

    item { SectionLabel(Icons.Filled.Tune, stringResource(R.string.debug_section_title)) }
    item { StatusCard(status = status, onConsume = onConsumeStatus, report = report) }
    item { ToolsCard(onClear = onClear, onStatus = onStatus, report = report, exportBackup = onExportBackup, importBackup = onImportBackup) }
    item { DeviceInfoCard() }
}

/**
 * Advanced card for the installer choice: shows what installs a build today
 * and opens the Installation page.
 */
@Composable
internal fun InstallerCard(
    installMode: InstallMode,
    installerLabel: String?,
    onClick: () -> Unit,
) {
    val value = when {
        installMode == InstallMode.ASK -> stringResource(R.string.install_ask_title)
        installMode == InstallMode.EXTERNAL && !installerLabel.isNullOrBlank() -> installerLabel
        else -> stringResource(R.string.install_built_in_title)
    }
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CardPadH, vertical = CardPadV),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.install_page_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.install_section_default),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(start = 12.dp)
                    .widthIn(max = 140.dp),
            )
        }
    }
}

/** Backend row plus xManager's "What this is for" explainer card. */
@Composable
internal fun BackendCard(customUrls: String, onSaveUrls: (String) -> Unit) {
    var draft by remember(customUrls) { mutableStateOf(customUrls) }
    val custom = customUrls.isNotBlank()
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CardPadH, vertical = CardPadV),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.backend_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.backend_summary),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Text(
                    text = stringResource(
                        if (custom) R.string.settings_value_custom else R.string.settings_value_default,
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    // End-aligned like every other value label beside a title.
                    textAlign = TextAlign.End,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = CardPadH, end = CardPadH, top = 16.dp, bottom = 4.dp),
            ) {
                Text(
                    text = stringResource(R.string.backend_what_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.backend_what_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = draft,
                    onValueChange = { value ->
                        // One line only: a pasted newline would break the box.
                        draft = value.replace("\n", " ")
                    },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text(
                            text = stringResource(R.string.settings_backend_hint),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                    singleLine = true,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = { onSaveUrls(draft) }) {
                        Text(stringResource(R.string.settings_save))
                    }
                }
            }
        }
    }
}

@Composable
internal fun BatteryCard(unrestricted: Boolean, onRefresh: () -> Unit) {
    val context = LocalContext.current
    Card(
        onClick = {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                )
            }
            onRefresh()
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CardPadH, vertical = CardPadV),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.battery_optimization_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.battery_optimization_summary),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Text(
                text = stringResource(
                    if (unrestricted) R.string.battery_optimization_value_unrestricted
                    else R.string.battery_optimization_value_optimized,
                ),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                // End-aligned like its siblings, so values form one right edge.
                textAlign = TextAlign.End,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
    }
}

/** "App status": the live state of every store, shown in a dialog. */
@Composable
internal fun StatusCard(status: String?, onConsume: () -> Unit, report: () -> String) {
    var showReport by remember { mutableStateOf(false) }
    Card(
        onClick = { showReport = true },
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CardPadH, vertical = CardPadV),
        ) {
            Text(
                text = stringResource(R.string.app_status_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(R.string.app_status_summary),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            status?.let {
                val text = when (it) {
                    SettingsViewModel.STATUS_CLEARED -> stringResource(R.string.status_cleared)
                    SettingsViewModel.STATUS_BACKUP_SAVED -> stringResource(R.string.status_backup_saved)
                    SettingsViewModel.STATUS_BACKUP_RESTORED -> stringResource(R.string.status_backup_restored)
                    SettingsViewModel.STATUS_REPORT_SAVED -> stringResource(R.string.status_report_saved)
                    SettingsViewModel.STATUS_URLS_REJECTED -> stringResource(R.string.status_urls_rejected)
                    else -> stringResource(R.string.status_backup_failed)
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 10.dp),
                )
                // Consuming from composition wrote state mid-frame; run it as an
                // effect so the status is cleared after it has been drawn once.
                LaunchedEffect(it) { onConsume() }
            }
        }
    }

    if (showReport) {
        XDialog(
            onDismissRequest = { showReport = false },
            title = stringResource(R.string.app_status_title),
            confirmText = stringResource(R.string.settings_close),
            onConfirm = { showReport = false },
        ) {
            Text(
                text = report(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Export report, export/import backup, clear downloads. */
@Composable
internal fun ToolsCard(
    onClear: () -> Unit,
    onStatus: (String) -> Unit,
    report: () -> String,
    exportBackup: () -> String,
    importBackup: (String) -> Boolean,
) {
    val context = LocalContext.current
    var confirmClear by remember { mutableStateOf(false) }

    val reportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openOutputStream(uri)
                ?.use { it.write(report().toByteArray()) }
        }.onSuccess { onStatus(SettingsViewModel.STATUS_REPORT_SAVED) }
            .onFailure { onStatus(SettingsViewModel.STATUS_BACKUP_FAILED) }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val payload = exportBackup()
            context.contentResolver.openOutputStream(uri)?.use { it.write(payload.toByteArray()) }
        }.onSuccess { onStatus(SettingsViewModel.STATUS_BACKUP_SAVED) }
            .onFailure { onStatus(SettingsViewModel.STATUS_BACKUP_FAILED) }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull()
        if (text.isNullOrBlank()) {
            onStatus(SettingsViewModel.STATUS_BACKUP_FAILED)
            return@rememberLauncherForActivityResult
        }
        // The view model applies the values to the live stores, so the theme,
        // accent and sorts change straight away instead of only on next launch.
        val restored = importBackup(text)
        onStatus(
            if (restored) SettingsViewModel.STATUS_BACKUP_RESTORED
            else SettingsViewModel.STATUS_BACKUP_FAILED,
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            ActionCard(
                title = stringResource(R.string.export_report_title),
                body = stringResource(R.string.export_report_summary),
                onClick = { reportLauncher.launch("xmanager-report.txt") },
            )
            CardDivider()
            ActionCard(
                title = stringResource(R.string.settings_backup_export_title),
                body = stringResource(R.string.settings_backup_export_summary),
                onClick = { exportLauncher.launch("xmanager-backup.json") },
            )
            CardDivider()
            ActionCard(
                title = stringResource(R.string.settings_backup_import_title),
                body = stringResource(R.string.settings_backup_import_summary),
                onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
            )
            CardDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { confirmClear = true }
                    .padding(horizontal = CardPadH, vertical = CardPadV),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(InlineIconSize),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_clear_downloads),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.settings_clear_downloads_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    }

    if (confirmClear) {
        XDialog(
            onDismissRequest = { confirmClear = false },
            title = stringResource(R.string.settings_clear_downloads),
            confirmText = stringResource(R.string.action_continue),
            onConfirm = {
                confirmClear = false
                onClear()
            },
            dismissText = stringResource(R.string.action_cancel),
            onDismiss = { confirmClear = false },
        ) {
            Text(
                text = stringResource(R.string.settings_clear_downloads_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** xManager's "About device" block: version, build type, model, Android, archs. */
@Composable
internal fun DeviceInfoCard() {
    val context = LocalContext.current
    val versionName = remember { appVersionName(context) }
    val versionCode = remember { appVersionCode(context) }
    val buildType = remember {
        if ((context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            "debug"
        } else {
            "release"
        }
    }
    val archs = remember { Build.SUPPORTED_ABIS.joinToString(", ") }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CardPadH, vertical = CardPadV),
        ) {
            Text(
                text = stringResource(R.string.device_info_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(8.dp))
            val muted = MaterialTheme.colorScheme.onSurfaceVariant
            val style = MaterialTheme.typography.bodyMedium
            Text(
                text = stringResource(R.string.device_line_version, versionName, versionCode),
                style = style,
                color = muted,
            )
            Text(
                text = stringResource(R.string.device_line_build, buildType),
                style = style,
                color = muted,
            )
            Text(
                text = stringResource(R.string.device_line_model, "${Build.MANUFACTURER} ${Build.MODEL}"),
                style = style,
                color = muted,
            )
            Text(
                text = stringResource(
                    R.string.device_line_android,
                    Build.VERSION.RELEASE,
                    Build.VERSION.SDK_INT,
                ),
                style = style,
                color = muted,
            )
            Text(
                text = stringResource(R.string.device_line_arch, archs),
                style = style,
                color = muted,
            )
        }
    }
}
