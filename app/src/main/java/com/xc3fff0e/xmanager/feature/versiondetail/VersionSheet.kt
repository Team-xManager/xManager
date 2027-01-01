package com.xc3fff0e.xmanager.feature.versiondetail

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xc3fff0e.xmanager.core.util.findActivity
import kotlinx.coroutines.launch
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.xc3fff0e.xmanager.R
import com.xc3fff0e.xmanager.core.designsystem.ChannelSwitchBar
import com.xc3fff0e.xmanager.core.designsystem.DropdownOption
import com.xc3fff0e.xmanager.core.designsystem.XDropdown
import com.xc3fff0e.xmanager.core.designsystem.XManagerColors
import com.xc3fff0e.xmanager.core.util.formatBytes
import com.xc3fff0e.xmanager.core.util.sortedForVersions
import com.xc3fff0e.xmanager.data.ads.AdOutcome
import com.xc3fff0e.xmanager.data.settings.SortOrder
import com.xc3fff0e.xmanager.domain.model.BuildTag
import com.xc3fff0e.xmanager.domain.model.CatalogueApp
import com.xc3fff0e.xmanager.domain.model.PatchedVersion
import com.xc3fff0e.xmanager.domain.model.ReleaseChannel
import com.xc3fff0e.xmanager.domain.model.buildTagFor

private val HeaderIconSize = 56.dp
private val InlineIconSize = 18.dp
private val ButtonIconSize = 20.dp

private val LabelGap = 8.dp
private val BlockGap = 20.dp

private val BulletWidth = 10.dp

private val InfoLabelWidth = 104.dp

private val InfoStateMinHeight = 64.dp

private val ChangelogMaxHeight = 216.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VersionSheet(
    appId: String,
    initialChannel: ReleaseChannel = ReleaseChannel.STABLE,
    onDismiss: () -> Unit,
    onHiding: () -> Unit = {},
    onDownloadStarted: () -> Unit = {},
    viewModel: VersionSheetViewModel = hiltViewModel(key = appId),
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val rewardedAds by viewModel.rewardedAds.collectAsStateWithLifecycle()
    val versionSort by viewModel.versionSort.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    fun startDownload() {
        if (viewModel.startDownload()) {
            scope.launch { sheetState.hide() }.invokeOnCompletion {
                onDownloadStarted()
            }
        }
    }

    LaunchedEffect(appId, initialChannel) { viewModel.open(appId, initialChannel) }

    LaunchedEffect(sheetState) {
        var shown = false
        snapshotFlow { sheetState.targetValue }.collect { target ->
            if (target != SheetValue.Hidden) shown = true
            if (target == SheetValue.Hidden && shown) onHiding()
        }
    }

    val sheetWindow = remember { mutableStateOf<Window?>(null) }

    fun closeSheet() {
        sheetWindow.value?.addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = { closeSheet() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        val sheetView = LocalView.current
        SideEffect {
            val provider = sheetView as? DialogWindowProvider
                ?: sheetView.parent as? DialogWindowProvider
            val window = provider?.window
            sheetWindow.value = window
            window?.clearFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
        }
        BackHandler(enabled = true) { closeSheet() }
        val app = state.app
        if (app == null) {
            MissingSheet(onDismiss)
        } else {
            SheetBody(
                app = app,
                state = state,
                sort = versionSort,
                onSelect = viewModel::select,
                onRetryLink = viewModel::retryLink,
                onDownload = {
                    if (rewardedAds && activity != null) {
                        viewModel.ads.show(activity) { outcome ->
                            when (outcome) {
                                AdOutcome.Rewarded, is AdOutcome.Unavailable -> startDownload()
                                AdOutcome.Dismissed -> Unit
                            }
                        }
                    } else {
                        startDownload()
                    }
                },
            )
        }
    }
}

@Composable
private fun MissingSheet(onDismiss: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.sheet_missing_title),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.sheet_missing_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        Surface(
            onClick = onDismiss,
            color = MaterialTheme.colorScheme.primary,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(
                text = stringResource(R.string.action_close),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun SheetBody(
    app: CatalogueApp,
    state: VersionSheetUiState,
    sort: SortOrder,
    onSelect: (PatchedVersion) -> Unit,
    onRetryLink: () -> Unit,
    onDownload: () -> Unit,
) {
    val selected = state.selected
    val uriHandler = LocalUriHandler.current

    val channels = ReleaseChannel.entries
    val locked = remember(app.versions) {
        ReleaseChannel.entries
            .filter { channel -> app.versionsFor(channel).isEmpty() }
            .toSet()
    }
    var channel by remember(app.id, selected?.channel) {
        mutableStateOf(
            selected?.channel
                ?.takeIf { app.versionsFor(it).isNotEmpty() }
                ?: app.primaryChannel,
        )
    }
    LaunchedEffect(app.versions, channel) {
        if (app.versionsFor(channel).isEmpty()) {
            val fallback = app.primaryChannel
            if (app.versionsFor(fallback).isNotEmpty()) {
                channel = fallback
                app.versionsFor(fallback).firstOrNull()?.let(onSelect)
            }
        }
    }
    val channelVersions = remember(app.versions, channel) { app.versionsFor(channel) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
    ) {
        AppHeader(app)

        if (selected != null) {
            Spacer(Modifier.height(BlockGap))
            Text(
                text = stringResource(R.string.sheet_version_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(LabelGap))
            ChannelSwitchBar(
                channels = channels,
                selected = channel,
                locked = locked,
                onSelect = { next ->
                    if (next != channel && next !in locked) {
                        channel = next
                        app.versionsFor(next).firstOrNull()?.let(onSelect)
                    }
                },
                height = 40.dp,
            )
            Spacer(Modifier.height(LabelGap))
            VersionDropdown(
                versions = channelVersions,
                sort = sort,
                selected = selected,
                onSelect = onSelect,
            )
        }

        if (selected != null) {
            Spacer(Modifier.height(BlockGap))
            Text(
                text = stringResource(R.string.sheet_information),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(LabelGap))
            InformationCard(state = state, onRetry = onRetryLink)

            val changelog = state.changelog
            if (changelog.isNotEmpty()) {
                Spacer(Modifier.height(BlockGap))
                Text(
                    text = stringResource(R.string.sheet_changelog),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(LabelGap))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                ) {
                    Column(
                        modifier = Modifier
                            .heightIn(max = ChangelogMaxHeight)
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            changelog.forEach { line ->
                                if (line.isEmpty()) {
                                    Spacer(Modifier.height(LabelGap))
                                } else {
                                    val heading = line.endsWith(":")
                                    val bulleted = line.startsWith("\u2022")
                                    val body = if (bulleted) line.trimStart('\u2022').trimStart() else line
                                    Row(verticalAlignment = Alignment.Top) {
                                        if (bulleted) {
                                            Text(
                                                text = "\u2022",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.width(BulletWidth),
                                            )
                                        }
                                        Text(
                                            text = body,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = if (heading) FontWeight.SemiBold else null,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(BlockGap))
            DownloadAction(
                state = state,
                onDownload = onDownload,
                onOpenBrowser = { url ->
                    runCatching { uriHandler.openUri(url) }
                },
            )
        }
    }
}

@Composable
private fun VersionDropdown(
    versions: List<PatchedVersion>,
    sort: SortOrder,
    selected: PatchedVersion,
    onSelect: (PatchedVersion) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    val ordered = remember(versions, sort) { versions.sortedForVersions(sort) }

    XDropdown(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        options = ordered.map { version ->
            DropdownOption(
                label = version.versionName,
                selected = version.id == selected.id,
                badge = {
                    TagPill(tag = buildTagFor(versions.indexOfFirst { it.id == version.id }))
                },
                onClick = {
                    expanded = false
                    onSelect(version)
                },
            )
        },
        maxVisibleRows = 4,
        header = {
            Text(
                text = selected.versionName,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            TagPill(
                tag = buildTagFor(
                    versions.indexOfFirst { it.id == selected.id }.coerceAtLeast(0),
                ),
            )
        },
    )
}

@Composable
private fun TagPill(tag: BuildTag) {
    val label = when (tag) {
        BuildTag.LATEST -> stringResource(R.string.sheet_tag_latest)
        BuildTag.RECENT -> stringResource(R.string.sheet_tag_recent)
        BuildTag.OLDER -> stringResource(R.string.sheet_tag_older)
    }
    val background = when (tag) {
        BuildTag.LATEST -> MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
        BuildTag.RECENT -> XManagerColors.AmberContainerDark
        BuildTag.OLDER -> XManagerColors.OlderContainerDark
    }
    val foreground = when (tag) {
        BuildTag.LATEST -> MaterialTheme.colorScheme.primary
        BuildTag.RECENT -> XManagerColors.Amber
        BuildTag.OLDER -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(background)
            .padding(horizontal = 7.dp, vertical = 3.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = foreground,
            maxLines = 1,
        )
    }
}

@Composable
private fun AppHeader(app: CatalogueApp) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(HeaderIconSize)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (app.iconUrl.isNullOrBlank()) {
                Text(
                    text = app.name.take(1).uppercase(),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                AsyncImage(
                    model = app.iconUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        Spacer(Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = app.name,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = app.packageName,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun InformationCard(state: VersionSheetUiState, onRetry: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            when (val link = state.link) {
                is LinkState.Idle, is LinkState.Checking, is LinkState.Ready -> Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    InfoRow(
                        label = stringResource(R.string.sheet_file_size),
                        value = formatBytes(state.sizeBytes)
                            ?: stringResource(R.string.sheet_value_pending),
                    )
                    InfoRow(
                        label = stringResource(R.string.sheet_arch),
                        value = architectureLabel(state),
                    )
                    InfoRow(
                        label = stringResource(R.string.sheet_hash),
                        value = state.apkInfo?.md5
                            ?: stringResource(R.string.sheet_value_pending),
                    )
                }

                is LinkState.NeedsBrowser -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = InfoStateMinHeight),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.sheet_browser_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                is LinkState.Failed -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = InfoStateMinHeight),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            modifier = Modifier.size(InlineIconSize),
                            tint = MaterialTheme.colorScheme.error,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.sheet_link_failed),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = link.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        onClick = onRetry,
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(InlineIconSize),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.home_retry),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

            }
        }
    }
}

@Composable
private fun architectureLabel(state: VersionSheetUiState): String {
    val info = state.apkInfo
    val pending = stringResource(R.string.sheet_value_pending)
    return when {
        state.link is LinkState.Idle || state.link is LinkState.Checking -> pending
        info == null && state.inspecting -> stringResource(R.string.sheet_arch_reading)
        info == null -> stringResource(R.string.sheet_arch_unknown)
        info.architectures.isEmpty() && !info.hasNativeLibs ->
            stringResource(R.string.sheet_arch_universal)
        info.architectures.isEmpty() -> stringResource(R.string.sheet_arch_unknown)
        else -> info.architectures.joinToString(" · ")
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(InfoLabelWidth),
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DownloadAction(
    state: VersionSheetUiState,
    onDownload: () -> Unit,
    onOpenBrowser: (String) -> Unit,
) {
    val buttonHeight = 56.dp
    when (val link = state.link) {
        is LinkState.Ready -> ActionButton(
            icon = Icons.Outlined.Download,
            label = stringResource(R.string.sheet_download_soon),
            height = buttonHeight,
            onClick = onDownload,
        )

        is LinkState.Idle, is LinkState.Checking -> ActionButton(
            icon = Icons.Outlined.Download,
            label = stringResource(R.string.sheet_download_soon),
            height = buttonHeight,
            onClick = null,
            loading = state.link is LinkState.Checking,
        )

        is LinkState.NeedsBrowser -> ActionButton(
            icon = Icons.Outlined.OpenInBrowser,
            label = stringResource(R.string.sheet_open_browser),
            height = buttonHeight,
            onClick = { onOpenBrowser(link.url) },
        )

        is LinkState.Failed -> Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(buttonHeight),
        )
    }
}

@Composable
private fun ActionButton(
    icon: ImageVector,
    label: String,
    height: Dp,
    onClick: (() -> Unit)?,
    loading: Boolean = false,
) {
    Surface(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        color = if (onClick == null) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.primary
        },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(height),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(InlineIconSize),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(ButtonIconSize),
                    tint = MaterialTheme.colorScheme.onPrimary,
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
