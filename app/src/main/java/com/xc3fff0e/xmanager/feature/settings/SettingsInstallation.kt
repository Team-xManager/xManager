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
import androidx.compose.material.icons.filled.Bolt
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
import androidx.compose.ui.draw.alpha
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
import com.xc3fff0e.xmanager.data.install.InstallerApp
import com.xc3fff0e.xmanager.data.settings.InstallMode

private val InstallerIconSize = 44.dp

private val RadioSize = 24.dp

@Composable
fun InstallationPage(
    mode: InstallMode,
    installerPackage: String,
    apps: List<InstallerApp>?,
    failed: Boolean,
    rootAvailable: Boolean,
    onBack: () -> Unit,
    onUseBuiltIn: () -> Unit,
    onPickApp: (InstallerApp) -> Unit,
    onAutoInstall: () -> Unit,
    onAskEveryTime: (Boolean) -> Unit,
    onManualInstall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var pending by remember { mutableStateOf<InstallerApp?>(null) }

    val pickLocked = mode == InstallMode.ASK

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
                        selected = installerPackage.isBlank(),
                        icon = null,
                        enabled = !pickLocked,
                        onClick = onUseBuiltIn,
                    )
                    apps.orEmpty().forEach { app ->
                        CardDivider()
                        InstallerChoice(
                            title = app.label,
                            subtitle = app.packageName,
                            selected = installerPackage == app.packageName,
                            icon = app.icon,
                            enabled = !pickLocked,
                            onClick = { pending = app },
                        )
                    }
                    if (pickLocked) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                                .padding(horizontal = CardPadH, vertical = 10.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.install_default_locked),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }

        item {
            SectionLabel(
                icon = Icons.Filled.Bolt,
                text = stringResource(R.string.install_section_after),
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
                    AfterDownloadChoice(
                        title = stringResource(R.string.install_ask_title),
                        subtitle = stringResource(R.string.install_ask_summary),
                        selected = mode == InstallMode.ASK,
                        enabled = true,
                        onClick = { onAskEveryTime(true) },
                    )
                    CardDivider()
                    AfterDownloadChoice(
                        title = stringResource(R.string.install_manual_title),
                        subtitle = stringResource(R.string.install_manual_summary),
                        selected = mode == InstallMode.BUILT_IN || mode == InstallMode.EXTERNAL,
                        enabled = true,
                        onClick = onManualInstall,
                    )
                    CardDivider()
                    AfterDownloadChoice(
                        title = stringResource(R.string.install_auto_title),
                        subtitle = stringResource(R.string.install_auto_summary),
                        selected = mode == InstallMode.AUTO,
                        enabled = rootAvailable,
                        footnote = if (rootAvailable) null else stringResource(R.string.install_auto_root),
                        onClick = onAutoInstall,
                    )
                }
            }
        }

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

@Composable
private fun AfterDownloadChoice(
    title: String,
    subtitle: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    footnote: String? = null,
) {
    val titleColor = if (enabled) MaterialTheme.colorScheme.onSurface
    else MaterialTheme.colorScheme.onSurfaceVariant
    val subColor = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant
    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(horizontal = CardPadH, vertical = CardPadV),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            RadioRing(selected = selected, enabled = enabled)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = titleColor,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = subColor,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        if (footnote != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                    .padding(horizontal = CardPadH, vertical = 10.dp),
            ) {
                Text(
                    text = footnote,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun InstallerChoice(
    title: String,
    subtitle: String,
    selected: Boolean,
    icon: ImageBitmap?,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    val titleColor = if (enabled) MaterialTheme.colorScheme.onSurface
    else MaterialTheme.colorScheme.onSurfaceVariant
    val subColor = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant
    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = CardPadH, vertical = CardPadV),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        RadioRing(selected = selected, enabled = enabled)
        if (icon != null) {
            Box(modifier = Modifier.alpha(if (enabled) 1f else 0.5f)) { AppIcon(icon) }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = subColor,
                modifier = Modifier.padding(top = 2.dp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RadioRing(selected: Boolean, enabled: Boolean = true) {
    val ring = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    Box(
        modifier = Modifier
            .size(RadioSize)
            .clip(CircleShape)
            .background(
                if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent,
            )
            .border(
                width = 1.5.dp,
                color = if (enabled) ring else ring.copy(alpha = 0.5f),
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
