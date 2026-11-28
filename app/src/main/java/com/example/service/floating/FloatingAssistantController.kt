package com.example.service.floating

import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.core.model.OrbState
import com.example.domain.repository.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Controller abstraction for CAPKIDI's real Android System Overlay Floating Assistant.
 *
 * UI and ViewModels interact with [FloatingAssistantController] rather than calling
 * `WindowManager` or `Service` APIs directly.
 */
class FloatingAssistantController(
    private val appContext: Context,
    private val settingsRepository: SettingsRepository,
    private val appScope: CoroutineScope
) {
    private val _pendingStartAfterPermission = MutableStateFlow(false)
    val pendingStartAfterPermission: StateFlow<Boolean> = _pendingStartAfterPermission.asStateFlow()

    val isRunningFlow: StateFlow<Boolean> = CapkidiFloatingService.isFloatingActive
    val orbStateFlow: StateFlow<OrbState> = CapkidiFloatingService.floatingOrbState

    fun isRunning(): Boolean {
        return CapkidiFloatingService.isFloatingActive.value
    }

    fun hasOverlayPermission(): Boolean {
        return FloatingOverlayPermissionHelper.canDrawOverlays(appContext)
    }

    /**
     * Starts [CapkidiFloatingService] if `SYSTEM_ALERT_WINDOW` permission is granted.
     * Persists `floatingAssistantEnabled = true` in DataStore.
     */
    fun start(): Boolean {
        if (!hasOverlayPermission()) {
            _pendingStartAfterPermission.value = true
            appScope.launch {
                settingsRepository.setFloatingAssistantEnabled(true)
            }
            return false
        }

        _pendingStartAfterPermission.value = false
        appScope.launch {
            settingsRepository.setFloatingAssistantEnabled(true)
        }
        startServiceInternal(action = CapkidiFloatingService.ACTION_START)
        return true
    }

    /**
     * Stops [CapkidiFloatingService], removes the floating orb from `WindowManager`,
     * and persists `floatingAssistantEnabled = false` in DataStore.
     */
    fun stop() {
        _pendingStartAfterPermission.value = false
        appScope.launch {
            settingsRepository.setFloatingAssistantEnabled(false)
        }
        CapkidiFloatingService.stopFloatingFoundation(appContext)
    }

    /**
     * Restarts the floating assistant overlay service.
     */
    fun restart() {
        if (!hasOverlayPermission()) return
        CapkidiFloatingService.stopFloatingFoundation(appContext)
        startServiceInternal(action = CapkidiFloatingService.ACTION_START)
    }

    /**
     * Updates the live [OrbState] shown on the floating orb.
     */
    fun updateOrbState(state: OrbState) {
        CapkidiFloatingService.updateFloatingOrbState(state)
    }

    /**
     * Moves the live floating orb overlay window to screen coordinates ([x], [y]).
     */
    fun moveOrb(x: Int, y: Int) {
        CapkidiFloatingService.moveFloatingOrbTo(x, y)
    }

    /**
     * Saves the orb's last dragged screen coordinates ([x], [y]) into DataStore.
     */
    fun savePosition(x: Int, y: Int) {
        CapkidiFloatingService.updateCurrentCoordinates(x, y)
        appScope.launch {
            settingsRepository.setFloatingOrbPosition(x, y)
        }
    }

    /**
     * Called when the application or Settings screen resumes, or on startup:
     * If `floatingAssistantEnabled` is true (or user just granted overlay permission)
     * and `SYSTEM_ALERT_WINDOW` is now granted, starts [CapkidiFloatingService] immediately.
     */
    fun syncWithSavedSettingsOnResume() {
        appScope.launch {
            val settings = settingsRepository.settingsFlow.first()
            val canDraw = hasOverlayPermission()

            if (canDraw && (settings.floatingAssistantEnabled || _pendingStartAfterPermission.value)) {
                _pendingStartAfterPermission.value = false
                if (!settings.floatingAssistantEnabled) {
                    settingsRepository.setFloatingAssistantEnabled(true)
                }
                if (!isRunning()) {
                    startServiceInternal(action = CapkidiFloatingService.ACTION_START)
                }
            } else if (!canDraw && isRunning()) {
                CapkidiFloatingService.stopFloatingFoundation(appContext)
            }
        }
    }

    private fun startServiceInternal(action: String) {
        val intent = Intent(appContext, CapkidiFloatingService::class.java).apply {
            this.action = action
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appContext.startForegroundService(intent)
            } else {
                appContext.startService(intent)
            }
        }.onFailure {
            runCatching {
                appContext.startService(intent)
            }
        }
    }
}
