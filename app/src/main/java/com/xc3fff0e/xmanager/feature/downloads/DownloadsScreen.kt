package com.xc3fff0e.xmanager.feature.downloads

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.xc3fff0e.xmanager.R
import com.xc3fff0e.xmanager.core.designsystem.RevealItem
import com.xc3fff0e.xmanager.core.designsystem.XDialog
import com.xc3fff0e.xmanager.core.designsystem.XManagerColors
import com.xc3fff0e.xmanager.core.util.formatBytes
import com.xc3fff0e.xmanager.core.util.formatEta
import com.xc3fff0e.xmanager.core.util.formatSpeed
import com.xc3fff0e.xmanager.data.install.InstallState
import com.xc3fff0e.xmanager.data.install.InstallerApp
import com.xc3fff0e.xmanager.data.install.Ownership
import com.xc3fff0e.xmanager.domain.model.DownloadStatus
import com.xc3fff0e.xmanager.domain.model.DownloadTask

/** One size for every icon inside a card or button, so they line up. */
private val InlineIconSize = 18.dp

/** One size for the hero icon of an empty state, shared with Home. */
private val EmptyStateIconSize = 56.dp

/** One size for the round action buttons on a running download. */
private val ActionIconSize = 24.dp

@Composable
fun DownloadsScreen(
    viewModel: DownloadsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var confirmClear by remember { mutableStateOf(false) }
    // The row waiting on the "ask every time" chooser, if any.
    var chooserTask by remember { mutableStateOf<DownloadTask?>(null) }

    // The user may have just granted "install unknown apps" in system
    // settings. That screen pauses the app without closing this one, so a
    // one-time effect would never see the new permission: re-check on every
    // resume instead, or the row keeps offering "Allow installs".
    LifecycleResumeEffect(Unit) {
        viewModel.refreshPermission()
        onPauseOrDispose { }
    }

    if (state.active.isEmpty() && state.history.isEmpty()) {
        EmptyDownloads()
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.downloads_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (state.history.isNotEmpty()) {
                    TextButton(onClick = { confirmClear = true }) {
                        Text(
                            text = stringResource(R.string.downloads_clear),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (state.active.isNotEmpty()) {
            item { SectionLabel(stringResource(R.string.downloads_active)) }
            itemsIndexed(state.active, key = { _, task -> "active-${task.id}" }) { index, task ->
                RevealItem(index = index) {
                    ActiveCard(
                        task = task,
                        speedBps = state.speedBps,
                        onPause = { viewModel.pause(task) },
                        onResume = { viewModel.resume(task) },
                        onStop = { viewModel.stop(task) },
                    )
                }
            }
        }

        if (state.history.isNotEmpty()) {
            item { SectionLabel(stringResource(R.string.downloads_history)) }
            itemsIndexed(state.history, key = { _, task -> "history-${task.id}" }) { index, task ->
                RevealItem(index = index) {
                    HistoryCard(
                        task = task,
                        installState = state.installStates[task.id] ?: InstallState.Idle,
                        canInstall = state.canInstall,
                        ownership = state.ownership[task.id] ?: Ownership.NOT_INSTALLED,
                        onInstall = { viewModel.install(task) },
                        onGrant = viewModel::openPermissionSettings,
                        onRemove = { viewModel.remove(task) },
                        onRetry = { viewModel.resume(task) },
                        onUninstall = { viewModel.uninstall(task) },
                        onOpen = { viewModel.openApp(task) },
                        onChooseInstaller = { chooserTask = task },
                    )
                }
            }
        }
    }

    val pendingChoice = chooserTask
    if (pendingChoice != null) {
        InstallerChooser(
            task = pendingChoice,
            apps = state.chooserApps,
            onLoad = viewModel::loadChooserApps,
            onDismiss = { chooserTask = null },
            onPick = { packageName ->
                chooserTask = null
                viewModel.installWith(pendingChoice, packageName)
            },
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = {
                Text(
                    text = stringResource(R.string.downloads_clear_title),
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.downloads_clear_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        viewModel.clearFinished()
                    },
                ) {
                    Text(
                        text = stringResource(R.string.downloads_clear_continue),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }
}

/**
 * "Ask which installer every time": a dialog listing the built-in installer
 * and every installer app on the phone. Picking one hands this build over and
 * nothing is remembered, so the next install asks again.
 */
@Composable
private fun InstallerChooser(
    task: DownloadTask,
    apps: List<InstallerApp>?,
    onLoad: () -> Unit,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    LaunchedEffect(Unit) { onLoad() }

    XDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.install_chooser_title),
        dismissText = stringResource(R.string.action_cancel),
        onDismiss = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.install_chooser_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 6.dp),
            )
            ChooserChoice(
                title = stringResource(R.string.install_built_in_title),
                subtitle = stringResource(R.string.install_built_in_summary),
                icon = null,
                onClick = { onPick("") },
            )
            if (apps == null) {
                Text(
                    text = stringResource(R.string.install_apps_loading),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp),
                )
            } else {
                apps.forEach { app ->
                    ChooserChoice(
                        title = app.label,
                        subtitle = app.packageName,
                        icon = app.icon,
                        onClick = { onPick(app.packageName) },
                    )
                }
            }
        }
    }
}

/** One row inside the chooser: icon (apps only), label and package name. */
@Composable
private fun ChooserChoice(
    title: String,
    subtitle: String,
    icon: ImageBitmap?,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center,
        ) {
            if (icon != null) {
                Image(
                    bitmap = icon,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp)),
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Download,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(InlineIconSize),
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 6.dp),
    )
}

@Composable
private fun EmptyDownloads() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Filled.CloudDownload,
            contentDescription = null,
            modifier = Modifier.size(EmptyStateIconSize),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.downloads_empty_title),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.downloads_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** A build that is queued, running or paused. */
@Composable
private fun ActiveCard(
    task: DownloadTask,
    speedBps: Long,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            TaskHeader(task)

            Spacer(Modifier.height(10.dp))

            val animated by animateFloatAsState(
                targetValue = task.progress,
                animationSpec = tween(durationMillis = 220),
                label = "downloadProgress",
            )

            LinearProgressIndicator(
                progress = { animated },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surface,
            )

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${(task.progress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = progressLine(task, speedBps),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )

                when (task.status) {
                    DownloadStatus.RUNNING, DownloadStatus.QUEUED -> {
                        IconButton(onClick = onPause) {
                            Icon(
                                imageVector = Icons.Filled.Pause,
                                contentDescription = stringResource(R.string.action_pause),
                                modifier = Modifier.size(ActionIconSize),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    DownloadStatus.PAUSED -> {
                        IconButton(onClick = onResume) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = stringResource(R.string.action_resume),
                                modifier = Modifier.size(ActionIconSize),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    else -> Unit
                }
                IconButton(onClick = onStop) {
                    Icon(
                        imageVector = Icons.Filled.Stop,
                        contentDescription = stringResource(R.string.action_stop),
                        modifier = Modifier.size(ActionIconSize),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** `42.1 MB of 96.2 MB · 3.4 MB/s · 0:18 left` */
@Composable
private fun progressLine(task: DownloadTask, speedBps: Long): String {
    val parts = buildList {
        val done = formatBytes(task.downloadedBytes)
        val total = formatBytes(task.totalBytes)
        when {
            task.status == DownloadStatus.PAUSED -> add(stringResource(R.string.download_paused))
            task.status == DownloadStatus.QUEUED -> add(stringResource(R.string.download_queued))
            done != null && total != null -> add(
                stringResource(R.string.download_of, done, total),
            )
            done != null -> add(done)
        }
        if (task.status == DownloadStatus.RUNNING) {
            formatSpeed(speedBps)?.let { add(it) }
            val eta = if (speedBps > 0L && task.totalBytes > task.downloadedBytes) {
                (task.totalBytes - task.downloadedBytes) / speedBps
            } else {
                0L
            }
            formatEta(eta)?.let { add(stringResource(R.string.download_eta, it)) }
        }
    }
    return parts.joinToString(" · ")
}

/** A finished, failed or cancelled build. */
@Composable
private fun HistoryCard(
    task: DownloadTask,
    installState: InstallState,
    canInstall: Boolean,
    ownership: Ownership,
    onInstall: () -> Unit,
    onGrant: () -> Unit,
    onRemove: () -> Unit,
    onRetry: () -> Unit,
    onUninstall: () -> Unit,
    onOpen: () -> Unit,
    onChooseInstaller: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        val detail = if (task.status == DownloadStatus.COMPLETED && installState == InstallState.Idle) {
            stringResource(
                R.string.download_ready,
                formatBytes(task.totalBytes) ?: stringResource(R.string.sheet_file_unknown),
            )
        } else {
            null
        }

        Column(modifier = Modifier.padding(16.dp)) {
            TaskHeader(task, detail = detail, trailing = {
                IconButton(onClick = onRemove) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.action_remove),
                        modifier = Modifier.size(ActionIconSize),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            })

            Spacer(Modifier.height(10.dp))

            when (task.status) {
                DownloadStatus.COMPLETED -> CompletedFooter(
                    installState = installState,
                    canInstall = canInstall,
                    ownership = ownership,
                    onInstall = onInstall,
                    onGrant = onGrant,
                    onUninstall = onUninstall,
                    onOpen = onOpen,
                    onChooseInstaller = onChooseInstaller,
                )

                DownloadStatus.FAILED -> {
                    MessageCard(
                        tone = XManagerColors.Error,
                        text = task.error ?: stringResource(R.string.download_failed),
                    )
                    Spacer(Modifier.height(12.dp))
                    PillButton(
                        icon = Icons.Filled.Download,
                        label = stringResource(R.string.action_retry),
                        onClick = onRetry,
                        filled = false,
                    )
                }

                else -> MessageCard(
                    tone = MaterialTheme.colorScheme.onSurfaceVariant,
                    icon = Icons.Filled.Stop,
                    text = stringResource(R.string.download_cancelled),
                )
            }
        }
    }
}

@Composable
private fun CompletedFooter(
    installState: InstallState,
    canInstall: Boolean,
    ownership: Ownership,
    onInstall: () -> Unit,
    onGrant: () -> Unit,
    onUninstall: () -> Unit,
    onOpen: () -> Unit,
    onChooseInstaller: () -> Unit,
) {
    when (installState) {
        is InstallState.Installed -> {
            MessageCard(
                tone = MaterialTheme.colorScheme.primary,
                icon = Icons.Filled.CheckCircle,
                text = stringResource(R.string.install_done),
            )
            // Uninstall and Open are only offered for a build xManager signed
            // itself; a stock Spotify or another patcher's app is left alone.
            if (installState.owned && ownership == Ownership.OURS) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PillButton(
                        icon = Icons.Filled.OpenInNew,
                        label = stringResource(R.string.action_open),
                        onClick = onOpen,
                        filled = true,
                        modifier = Modifier.weight(1f),
                    )
                    PillButton(
                        icon = Icons.Filled.Delete,
                        label = stringResource(R.string.action_uninstall),
                        onClick = onUninstall,
                        filled = false,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        InstallState.Checking -> BusyLine(stringResource(R.string.install_checking))
        // The Install button stays in place, disabled, so the row keeps its
        // height while the session is being committed.
        InstallState.Installing -> PillButton(
            icon = Icons.Filled.Download,
            label = stringResource(R.string.install_installing),
            onClick = {},
            filled = true,
            enabled = false,
            busy = true,
        )

        is InstallState.HandedOff -> {
            // The chosen installer app has the file now, so the rest of the
            // install happens in its screens rather than in this row.
            MessageCard(
                tone = MaterialTheme.colorScheme.primary,
                icon = Icons.Filled.CheckCircle,
                text = stringResource(R.string.install_handed_off, installState.installerLabel),
            )
            Spacer(Modifier.height(12.dp))
            PillButton(
                icon = Icons.Filled.Download,
                label = stringResource(R.string.action_retry),
                onClick = onInstall,
                filled = false,
            )
        }

        // "Ask every time" is on: the row waits for the user to say which
        // installer takes this build.
        InstallState.AskingInstall -> PillButton(
            icon = Icons.Filled.Download,
            label = stringResource(R.string.install_choose_action),
            onClick = onChooseInstaller,
            filled = true,
        )

        InstallState.NeedsPermission -> {
            MessageCard(
                tone = XManagerColors.Amber,
                text = stringResource(R.string.install_permission_body),
            )
            Spacer(Modifier.height(12.dp))
            PillButton(
                icon = Icons.Filled.CheckCircle,
                label = stringResource(R.string.install_permission_action),
                onClick = onGrant,
                filled = true,
            )
        }

        is InstallState.Blocked -> {
            MessageCard(
                tone = XManagerColors.Amber,
                text = installState.reason,
            )
            Spacer(Modifier.height(12.dp))
            // When the copy on the phone is ours, the refusal can be cleared
            // right here: uninstall it, then install this build.
            if (ownership == Ownership.OURS) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PillButton(
                        icon = Icons.Filled.Delete,
                        label = stringResource(R.string.action_uninstall),
                        onClick = onUninstall,
                        filled = true,
                        modifier = Modifier.weight(1f),
                    )
                    PillButton(
                        icon = Icons.Filled.Download,
                        label = stringResource(R.string.action_retry),
                        onClick = onInstall,
                        filled = false,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                PillButton(
                    icon = Icons.Filled.Download,
                    label = stringResource(R.string.action_retry),
                    onClick = onInstall,
                    filled = false,
                )
            }
        }

        is InstallState.Failed -> {
            MessageCard(
                tone = XManagerColors.Error,
                text = installState.reason,
            )
            Spacer(Modifier.height(12.dp))
            PillButton(
                icon = Icons.Filled.Download,
                label = stringResource(R.string.action_retry),
                onClick = onInstall,
                filled = false,
            )
        }

        InstallState.Idle -> {
            PillButton(
                icon = Icons.Filled.Download,
                label = if (canInstall) {
                    stringResource(R.string.action_install)
                } else {
                    stringResource(R.string.install_permission_action)
                },
                onClick = if (canInstall) onInstall else onGrant,
                filled = true,
            )
        }
    }
}

@Composable
private fun TaskHeader(
    task: DownloadTask,
    detail: String? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center,
        ) {
            if (task.selfUpdate) {
                // xManager updating itself: paint the real launcher icon. The
                // adaptive icon cannot be drawn by painterResource, so its
                // bitmap layer goes over its own background colour.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colorResource(R.color.ic_launcher_background)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.mipmap.ic_launcher_foreground),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            } else if (task.iconUrl != null) {
                AsyncImage(
                    model = task.iconUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = task.appName.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = task.appName,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = task.versionName,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // Third line of the same column, so name, version and status all
            // share one left edge and the icon centres against the block.
            if (detail != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = detail,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        trailing?.invoke()
    }
}

/**
 * Style for the message inside a card. Material's default splits the extra
 * leading unevenly, which pushes the letters up and leaves the card looking
 * bottom-heavy next to a centred icon. Centring the leading keeps the ink in
 * the middle of the line box, so the text lines up with the icon beside it.
 */
@Composable
private fun messageTextStyle(): TextStyle = MaterialTheme.typography.labelMedium.copy(
    lineHeightStyle = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.None,
    ),
)

/** A tinted card that holds one message — an error, a refusal, a success. */
@Composable
private fun MessageCard(
    tone: androidx.compose.ui.graphics.Color,
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector = Icons.Filled.Error,
) {
    val style = messageTextStyle()
    val firstLine = with(LocalDensity.current) { style.lineHeight.toDp() }
    Surface(
        color = tone.copy(alpha = 0.12f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            // The icon sits in a slot exactly as tall as one text line, so it
            // centres on that line whether the message is one line or four.
            Box(
                modifier = Modifier.height(firstLine),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(InlineIconSize),
                    tint = tone,
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = text,
                style = style,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun BusyLine(text: String) {
    // Same card as every other message, with a spinner in the icon slot so
    // "checking" and "installing" line up with the error and success cards.
    val style = messageTextStyle()
    val firstLine = with(LocalDensity.current) { style.lineHeight.toDp() }
    Surface(
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier.height(firstLine),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(InlineIconSize),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = text,
                style = style,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun PillButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    filled: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    busy: Boolean = false,
) {
    val container = if (filled && enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val content = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
        filled -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurface
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = container,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (busy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(InlineIconSize),
                    strokeWidth = 2.dp,
                    color = content,
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(InlineIconSize),
                    tint = content,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = content,
                // A long action label ("Allow installs" and similar) shrinks to
                // an ellipsis instead of pushing the icon off the centre line.
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}
