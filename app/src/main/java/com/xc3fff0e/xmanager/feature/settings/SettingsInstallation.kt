package com.xc3fff0e.xmanager.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xc3fff0e.xmanager.R
import com.xc3fff0e.xmanager.core.designsystem.XDialog
import com.xc3fff0e.xmanager.core.designsystem.XSwitch
import com.xc3fff0e.xmanager.data.install.InstallerApp
import com.xc3fff0e.xmanager.data.settings.InstallMode

/** Icon tile on an installer row: 44 dp, like a download row's app icon. */
private val InstallerIconSize = 44.dp

/** The ring beside each choice: 24 dp, filled with the primary colour when picked. */
private val RadioSize = 24.dp

/**
 * The Installation page: which app installs a downloaded build.
 *
 * It mirrors the layout of a dedicated installer screen — a back arrow in a
 * round button beside the title, then one card of choices with a radio ring on
 * each, the picked one ringed in the primary colour. Only what xManager can
 * really do is listed: the built-in installer and the installer apps already on
 * the phone. Silent-install options (root, Shizuku) are deliberately absent
 * because xManager has no way to use them.
 */
@Composable
fun InstallationPage(
    mode: InstallMode,
    installerPackage: String,
    apps: List<InstallerApp>?,
    failed: Boolean,
    onBack: () -> Unit,
    onUseBuiltIn: () -> Unit,
    onPickApp: (InstallerApp) -> Unit,
    onAskEveryTime: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    // A tapped app waits here until the confirm dialog is answered, so the
    // switch never happens on a stray tap.
    var pending by remember { mutableStateOf<InstallerApp?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 48.dp),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.settings_back),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(SectionIconSize),
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.install_page_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        item {
            SectionLabel(
                icon = Icons.Filled.PhoneAndroid,
                text = stringResource(R.string.install_section_default),
            )
        }

        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                shape = CardShape,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    InstallerChoice(
                        title = stringResource(R.string.install_built_in_title),
                        subtitle = stringResource(R.string.install_built_in_summary),
                        selected = mode == InstallMode.BUILT_IN,
                        icon = null,
                        onClick = onUseBuiltIn,
                    )
                    // Installed installer apps, one row each. The chosen one is
                    // ringed in the primary colour, like the screenshot's pick.
                    apps.orEmpty().forEach { app ->
                        CardDivider()
                        InstallerChoice(
                            title = app.label,
                            subtitle = app.packageName,
                            selected = mode == InstallMode.EXTERNAL &&
                                installerPackage == app.packageName,
                            icon = app.icon,
                            onClick = { pending = app },
                        )
                    }
                }
            }
        }

        // Ask every time sits under the fixed choice: it wins over both, so
        // whichever installer is ringed above is ignored while it is on.
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp),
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
                            text = stringResource(R.string.install_ask_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.install_ask_summary),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    XSwitch(
                        checked = mode == InstallMode.ASK,
                        onCheckedChange = onAskEveryTime,
                    )
                }
            }
        }

        // Loading, failure and "nothing installed" all sit centred in the body
        // under the choices, the same way Home and Downloads show an empty state.
        if (apps == null && !failed) {
            item { CenteredNote(stringResource(R.string.install_apps_loading), busy = true) }
        } else if (failed) {
            item { CenteredNote(stringResource(R.string.install_apps_failed), okay = false) }
        } else if (apps != null && apps.isEmpty()) {
            item { CenteredNote(stringResource(R.string.install_apps_empty)) }
        }
    }

    val choosing = pending
    if (choosing != null) {
        XDialog(
            onDismissRequest = { pending = null },
            title = stringResource(R.string.install_confirm_title, choosing.label),
            confirmText = stringResource(R.string.install_confirm_action),
            onConfirm = {
                pending = null
                onPickApp(choosing)
            },
            dismissText = stringResource(R.string.action_cancel),
            onDismiss = { pending = null },
        ) {
            Text(
                text = stringResource(R.string.install_confirm_body, choosing.label),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** One row of the choices card: radio ring, icon (apps only), label and detail. */
@Composable
private fun InstallerChoice(
    title: String,
    subtitle: String,
    selected: Boolean,
    icon: ImageBitmap?,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = CardPadH, vertical = CardPadV),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        RadioRing(selected = selected)
        if (icon != null) {
            AppIcon(icon)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The pick indicator: an empty ring, or a filled disc with a tick. */
@Composable
private fun RadioRing(selected: Boolean) {
    Box(
        modifier = Modifier
            .size(RadioSize)
            .clip(CircleShape)
            .background(
                if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent,
            )
            .border(
                width = 1.5.dp,
                color = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outline,
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = stringResource(R.string.install_mode_current),
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/** An installer app's own launcher icon, so the list reads at a glance. */
@Composable
private fun AppIcon(icon: ImageBitmap) {
    androidx.compose.foundation.Image(
        bitmap = icon,
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .size(InstallerIconSize)
            .clip(RoundedCornerShape(12.dp)),
    )
}

/** Centred empty / loading / error note, the same shape across the app. */
@Composable
private fun CenteredNote(text: String, busy: Boolean = false, okay: Boolean = true) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 48.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (busy) {
            CircularProgressIndicator(
                strokeWidth = 2.dp,
                modifier = Modifier
                    .padding(bottom = 14.dp)
                    .size(22.dp),
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (okay) MaterialTheme.colorScheme.onSurfaceVariant
            else MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
    }
}
