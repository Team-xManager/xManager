package com.xc3fff0e.xmanager.feature.permissions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xc3fff0e.xmanager.R
import com.xc3fff0e.xmanager.core.designsystem.XDialog
import com.xc3fff0e.xmanager.core.designsystem.XSwitch
import com.xc3fff0e.xmanager.data.permissions.AppPermission

@Composable
fun PermissionsDialog(
    state: PermissionsUiState,
    onToggle: (AppPermission) -> Unit,
    onDismiss: () -> Unit,
) {
    if (!state.visible) return

    XDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.perm_dialog_title),
        confirmText = stringResource(R.string.perm_dialog_close),
        onConfirm = onDismiss,
    ) {
        Text(
            text = stringResource(R.string.perm_dialog_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(modifier = Modifier.padding(top = 8.dp)) {
            AppPermission.entries.forEachIndexed { index, permission ->
                if (index > 0) {
                    androidx.compose.material3.HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
                PermissionRow(
                    permission = permission,
                    granted = state.granted[permission] == true,
                    waiting = state.waitingFor == permission,
                    onToggle = { onToggle(permission) },
                )
            }
        }
    }
}

@Composable
private fun PermissionRow(
    permission: AppPermission,
    granted: Boolean,
    waiting: Boolean,
    onToggle: () -> Unit,
) {
    val title = when (permission) {
        AppPermission.INSTALL_APPS -> stringResource(R.string.perm_install_title)
        AppPermission.BATTERY_UNRESTRICTED -> stringResource(R.string.perm_battery_title)
        AppPermission.NOTIFICATIONS -> stringResource(R.string.perm_notify_title)
    }
    val summary = when (permission) {
        AppPermission.INSTALL_APPS -> stringResource(R.string.perm_install_summary)
        AppPermission.BATTERY_UNRESTRICTED -> stringResource(R.string.perm_battery_summary)
        AppPermission.NOTIFICATIONS -> stringResource(R.string.perm_notify_summary)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (waiting && !granted) stringResource(R.string.perm_waiting) else summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        XSwitch(
            checked = granted,
            onCheckedChange = { if (!granted) onToggle() },
        )
    }
}
