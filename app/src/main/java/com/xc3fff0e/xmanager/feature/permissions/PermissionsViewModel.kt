package com.xc3fff0e.xmanager.feature.permissions

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xc3fff0e.xmanager.data.notify.BuildWatchScheduler
import com.xc3fff0e.xmanager.data.permissions.AppPermission
import com.xc3fff0e.xmanager.data.permissions.AppPermissions
import com.xc3fff0e.xmanager.data.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class PermissionsUiState(
    val visible: Boolean = false,
    val granted: Map<AppPermission, Boolean> = emptyMap(),
    val waitingFor: AppPermission? = null,
)

@HiltViewModel
class PermissionsViewModel @Inject constructor(
    private val permissions: AppPermissions,
    private val settings: SettingsRepository,
    @ApplicationContext private val appContext: Context,
) : ViewModel() {

    private val _state = MutableStateFlow(PermissionsUiState())
    val state: StateFlow<PermissionsUiState> = _state.asStateFlow()

    private var dismissed = false

    fun refresh() {
        val granted = AppPermission.entries.associateWith(permissions::isGranted)
        _state.update { current ->
            current.copy(
                granted = granted,
                waitingFor = current.waitingFor?.takeIf { !granted.getValue(it) },
                visible = current.visible && granted.values.any { !it },
            )
        }
    }

    fun checkOnReachHome() {
        val granted = AppPermission.entries.associateWith(permissions::isGranted)
        val missing = granted.values.any { !it }
        _state.value = PermissionsUiState(
            visible = missing && !dismissed,
            granted = granted,
            waitingFor = null,
        )
    }

    fun toggle(permission: AppPermission) {
        if (permissions.openSettings(permission)) {
            _state.update { it.copy(waitingFor = permission) }
        }
    }

    fun needsRuntimeRequest(permission: AppPermission): Boolean =
        permissions.needsRuntimeRequest(permission)

    fun markWaiting(permission: AppPermission) {
        _state.update { it.copy(waitingFor = permission) }
    }

    fun onNotificationsGranted() {
        if (settings.notificationsWanted()) BuildWatchScheduler.enable(appContext)
    }

    fun dismiss() {
        dismissed = true
        _state.update { it.copy(visible = false, waitingFor = null) }
    }
}
