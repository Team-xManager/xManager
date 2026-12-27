package com.xc3fff0e.xmanager.feature.update

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.xc3fff0e.xmanager.R
import com.xc3fff0e.xmanager.core.designsystem.XDialog
import com.xc3fff0e.xmanager.core.util.formatReleaseNotes
import com.xc3fff0e.xmanager.data.github.GitHubRelease

/**
 * The "new version" dialog, shown once per release when a check finds a build
 * newer than the installed one. It uses the same shape as the Changelog dialog
 * in Settings: the release tag in the accent colour on top, the notes as
 * bullets underneath, then Later / Update.
 */
@Composable
fun UpdateDialog(
    release: GitHubRelease,
    installedVersion: String,
    onDownload: () -> Unit,
    onDismiss: () -> Unit,
) {
    val tag = release.tag.ifBlank { release.name }
    val notes = formatReleaseNotes(release.body)
    XDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.update_dialog_title),
        confirmText = stringResource(R.string.update_dialog_update),
        onConfirm = onDownload,
        dismissText = stringResource(R.string.update_dialog_later),
        onDismiss = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (tag.isNotBlank()) {
                Text(
                    text = stringResource(R.string.updates_latest_release, tag),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(R.string.update_dialog_installed, installedVersion),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            if (notes.isNotBlank()) {
                Text(
                    text = notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
        }
    }
}
