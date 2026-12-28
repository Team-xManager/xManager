package com.xc3fff0e.xmanager.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import com.xc3fff0e.xmanager.R
import com.xc3fff0e.xmanager.core.designsystem.XDialog
import com.xc3fff0e.xmanager.core.util.appVersionCode
import com.xc3fff0e.xmanager.core.util.appVersionName
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------------------------------------------------------------- Updates

internal fun LazyListScope.updatesSection(
    updateNotifications: Boolean,
    onUpdateNotifications: (Boolean) -> Unit,
    launchCheck: Boolean,
    onLaunchCheck: (Boolean) -> Unit,
    lastCheckedAt: Long,
    lastSeenRelease: String,
    lastNotifiedRelease: String,
    updateState: SettingsViewModel.UpdateState,
    onCheck: () -> Unit,
    onDownloadUpdate: () -> Unit,
    releaseNotes: SettingsViewModel.ReleaseNotesState,
    onLoadReleaseNotes: () -> Unit,
) {
    item {
        UpdatesHeroCard(
            updateState = updateState,
            updateNotifications = updateNotifications,
            lastCheckedAt = lastCheckedAt,
            lastSeenRelease = lastSeenRelease,
            lastNotifiedRelease = lastNotifiedRelease,
            releaseNotes = releaseNotes,
            onLoadReleaseNotes = onLoadReleaseNotes,
        )
    }
    item {
        ToggleCard(
            title = stringResource(R.string.updates_launch_check_title),
            body = stringResource(R.string.updates_launch_check_summary),
            checked = launchCheck,
            onCheckedChange = onLaunchCheck,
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
        PrimaryButton(
            text = stringResource(
                when {
                    updateState.checking -> R.string.updates_checking
                    updateState.message == SettingsViewModel.STATUS_UPDATE_FOUND ->
                        R.string.updates_download_update
                    else -> R.string.updates_check_now
                },
            ),
            enabled = !updateState.checking,
            onClick = {
                // A found release turns the button into "Download update", which
                // queues the same APK the launch dialog would and drops the user
                // on Downloads to watch it and install it.
                if (updateState.message == SettingsViewModel.STATUS_UPDATE_FOUND) {
                    onDownloadUpdate()
                } else {
                    onCheck()
                }
            },
        )
    }
    updateState.message?.let { message ->
        item {
            val text = when (message) {
                SettingsViewModel.STATUS_UPDATE_FOUND -> stringResource(R.string.updates_new_release)
                SettingsViewModel.STATUS_UP_TO_DATE -> stringResource(R.string.updates_up_to_date)
                else -> stringResource(R.string.updates_check_failed)
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
            )
        }
    }
}

/** xManager's updates hero card: version, timestamps, changelog button. */
@Composable
internal fun UpdatesHeroCard(
    updateState: SettingsViewModel.UpdateState,
    updateNotifications: Boolean,
    lastCheckedAt: Long,
    lastSeenRelease: String,
    lastNotifiedRelease: String,
    releaseNotes: SettingsViewModel.ReleaseNotesState,
    onLoadReleaseNotes: () -> Unit,
) {
    val context = LocalContext.current
    val openLink = rememberOpenLink()
    val versionName = remember { appVersionName(context) }
    val versionCode = remember { appVersionCode(context) }
    var showChangelog by remember { mutableStateOf(false) }
    val formatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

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
            // Centred hero: app name and version on one line, no icon tile.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Text(
                    text = stringResource(
                        R.string.updates_version_line,
                        versionName,
                        versionCode,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    // 8 dp gap keeps the name and version reading as two parts.
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            // The stored values are the source of truth: a check made in an
            // earlier session still shows here after a restart.
            val checkedMillis = updateState.checkedAtMillis
                ?.takeIf { it > 0L }
                ?: lastCheckedAt.takeIf { it > 0L }
            val checked = checkedMillis
                ?.let { formatter.format(Date(it)) }
                ?: stringResource(R.string.updates_never)
            val seen = updateState.lastSeenRelease?.takeIf { it.isNotBlank() }
                ?: lastSeenRelease.takeIf { it.isNotBlank() }
            // The four status lines live in their own inset card, centred, so
            // they read as one block instead of loose text on the outer card.
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.updates_last_checked, checked),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = stringResource(
                            R.string.updates_last_seen,
                            seen ?: stringResource(R.string.updates_never),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = stringResource(
                            R.string.updates_last_notified,
                            lastNotifiedRelease.ifBlank { stringResource(R.string.updates_never) },
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = stringResource(
                            if (updateNotifications) R.string.updates_notifications_on
                            else R.string.updates_notifications_off,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            SecondaryButton(
                text = stringResource(R.string.updates_view_changelog),
                onClick = {
                    showChangelog = true
                    // Reads the latest release's notes from GitHub, cached once loaded.
                    onLoadReleaseNotes()
                },
            )
        }
    }

    if (showChangelog) {
        val releaseUrl = releaseNotes.htmlUrl
        XDialog(
            onDismissRequest = { showChangelog = false },
            title = stringResource(R.string.sheet_changelog),
            confirmText = stringResource(R.string.action_close),
            onConfirm = { showChangelog = false },
            dismissText = releaseUrl?.let { stringResource(R.string.updates_open_on_github) },
            onDismiss = {
                showChangelog = false
                releaseUrl?.let { openLink(it) }
            },
        ) {
            when {
                releaseNotes.loading -> Text(
                    text = stringResource(R.string.updates_changelog_loading),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                releaseNotes.failed -> Text(
                    text = stringResource(R.string.updates_check_failed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> Column {
                    releaseNotes.tag?.takeIf { it.isNotBlank() }?.let { tag ->
                        Text(
                            text = stringResource(R.string.updates_latest_release, tag),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    Text(
                        text = releaseNotes.body.ifBlank {
                            stringResource(R.string.updates_no_notes)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
