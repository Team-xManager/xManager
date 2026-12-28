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
import com.xc3fff0e.xmanager.domain.model.buildTagFor

// One value per icon role: the same mark must not drift between states.
private val HeaderIconSize = 56.dp
private val InlineIconSize = 18.dp
private val ButtonIconSize = 20.dp

// Shared vertical rhythm: every labelled block keeps the same label->card gap
// and the same gap to the next block, so the sheet reads as one column.
private val LabelGap = 8.dp
private val BlockGap = 20.dp

// Width of the changelog bullet column, so the mark sits at one x and every
// wrapped line starts at the first line's text, not under the bullet.
private val BulletWidth = 10.dp

// Fixed label column of the Information card: every label starts at the same
// x and every value ends at the same right edge, row after row.
private val InfoLabelWidth = 104.dp

// Tallest state of the Information card: three labelMedium rows (3 x 16) plus
// two 8dp gaps. Non-row states keep this height so the bottom-anchored sheet
// never jumps when the link state changes.
private val InfoStateMinHeight = 64.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VersionSheet(
    appId: String,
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

    // Enqueue the build, then close the sheet and hand over to Downloads.
    fun startDownload() {
        if (viewModel.startDownload()) {
            scope.launch { sheetState.hide() }.invokeOnCompletion {
                onDownloadStarted()
            }
        }
    }

    LaunchedEffect(appId) { viewModel.open(appId) }

    // Tell the host the moment the panel starts going away, so the blur behind
    // it is dropped in the same frame instead of lingering after the sheet.
    LaunchedEffect(sheetState) {
        var shown = false
        snapshotFlow { sheetState.targetValue }.collect { target ->
            if (target != SheetValue.Hidden) shown = true
            if (target == SheetValue.Hidden && shown) onHiding()
        }
    }

    // The sheet lives in its own dialog window, and that window keeps eating
    // touches while it slides away. Tapping the same card again inside that
    // slide (measured: the dialog window lingers up to about 1 s after a back
    // press) did nothing, so it took a second tap to reopen. While the panel is
    // on its way down its window is made untouchable, so the tap lands on the
    // list right behind it.
    //
    // The window can only be read from inside the sheet's own content: outside
    // it, LocalView is the activity's view and knows nothing about the dialog.
    val sheetWindow = remember { mutableStateOf<Window?>(null) }

    // Every close takes this path (back, scrim tap, swipe down): the window gives
    // up touches the instant the close starts, then the slide-out runs and the
    // host is told once it is done.
    fun closeSheet() {
        sheetWindow.value?.addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
        // Always hand control back to the host once the hide job finishes.
        // Gating this on sheetState.isVisible could swallow the dismiss when the
        // hide animation is interrupted, which left the host holding the open app
        // id: the sheet stayed hidden and tapping the same card did nothing, so it
        // took a second tap or another card to bring it back.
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
            // Undo the pass-through that closeSheet() set while sliding out.
            // Compose usually builds a fresh dialog window per sheet, but if the
            // same one is reused the leftover flag would leave the sheet unable
            // to receive a single tap.
            window?.clearFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
        }
        // Back is handled here rather than by the sheet's own handler, so the
        // pass-through is in place the moment the key arrives instead of a few
        // frames later.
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
                    // With ads on, the rewarded video plays first; the download
                    // starts once the reward is earned. If no ad is ready, or
                    // the user switched ads off, go straight through.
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
            // A pill under 48dp is an awkward tap target; pad the hit area,
            // not the visible shape.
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
    ) {
        AppHeader(app)

        if (app.versions.size > 1 && selected != null) {
            Spacer(Modifier.height(BlockGap))
            Text(
                text = stringResource(R.string.sheet_version_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(LabelGap))
            VersionDropdown(
                versions = app.versions,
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
                    Column(modifier = Modifier.padding(16.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            changelog.forEach { line ->
                                Row(verticalAlignment = Alignment.Top) {
                                    // Fixed-width bullet column: the mark keeps one x
                                    // and wrapped lines align to the text, not to it.
                                    Text(
                                        text = "\u2022",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.width(BulletWidth),
                                    )
                                    Text(
                                        text = line,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f),
                                    )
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

/**
 * End-to-end pill that opens a list of builds. The pill and the list are one
 * surface, so the menu grows straight out of the pill instead of floating
 * over it. Four rows are visible at a time; anything longer scrolls inside.
 */
@Composable
private fun VersionDropdown(
    versions: List<PatchedVersion>,
    sort: SortOrder,
    selected: PatchedVersion,
    onSelect: (PatchedVersion) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    // `versions` is always the catalogue's newest-first list, so a build's tag
    // stays correct no matter how the list is currently ordered for display.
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

/** Small "Latest / Recent / Older" pill shown beside a build. */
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
                    // Fills the already-clipped container, so the image can
                    // never size itself past the rounded frame.
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        Spacer(Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = app.name,
                style = MaterialTheme.typography.titleLarge,
                // One line: a wrapped name pushes the package line out of
                // step with the icon's vertical centre.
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
                // Idle, checking and ready all draw the same three rows, so the
                // card keeps one height and the sheet never jumps when a build
                // is picked.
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
                        // Retry used to be ~36dp tall; the visible pill keeps
                        // its size while the hit area reaches 48dp.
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

/** `ARM64 · ARM32` when the APK ships native code, else a plain reason. */
@Composable
private fun architectureLabel(state: VersionSheetUiState): String {
    val info = state.apkInfo
    val pending = stringResource(R.string.sheet_value_pending)
    return when {
        // The link is not known yet, so there is nothing to read: keep the row
        // at the same height with a placeholder instead of guessing.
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
        // Fixed label column instead of SpaceBetween: the labels share one
        // left edge and the values one right edge across all three rows, even
        // when a value is long enough to want to push back.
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

/** Walks up the context wrappers until the Activity that owns the window. */
@Composable
private fun DownloadAction(
    state: VersionSheetUiState,
    onDownload: () -> Unit,
    onOpenBrowser: (String) -> Unit,
) {
    // One fixed height in every state. The sheet's content is bottom-anchored,
    // so a button that appears and disappears slides the whole sheet up and
    // down each time a build is picked — that is the jump you see.
    val buttonHeight = 56.dp
    when (val link = state.link) {
        is LinkState.Ready -> ActionButton(
            icon = Icons.Outlined.Download,
            label = stringResource(R.string.sheet_download_soon),
            height = buttonHeight,
            onClick = onDownload,
        )

        // Idle and Checking draw the same button, dimmed, so the height never
        // changes while the link is being resolved.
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

        // Nothing to press, but keep the space so the sheet does not shrink.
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
                // One line, so icon + label stay one centred group in every
                // state instead of wrapping and drifting off centre.
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
