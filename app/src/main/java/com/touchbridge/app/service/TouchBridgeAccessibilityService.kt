package com.touchbridge.app.service

import android.accessibilityservice.AccessibilityService
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.touchbridge.app.TouchBridgeApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Monitors foreground package transitions and receives physical KeyEvents
 * when another application (such as EA SPORTS FC Mobile) is foregrounded.
 */
class TouchBridgeAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = event.packageName?.toString()
            if (!pkg.isNullOrBlank()) {
                _foregroundPackage.value = pkg
            }
        }
    }

    override fun onKeyEvent(event: KeyEvent?): Boolean {
        if (event == null) return false
        val app = application as? TouchBridgeApp ?: return false
        val consumed = app.controllerEngine.handleKeyEvent(event)
        // Return true only when mapping is actively running and not paused for a target game
        val isPaused = app.isMappingPaused.value
        val activeGame = app.activeGamePackage.value
        val inTargetGame = activeGame.isNotBlank() && _foregroundPackage.value == activeGame
        return consumed && !isPaused && inTargetGame
    }

    override fun onInterrupt() {
        // System interrupted feedback; keep service reference safe until destroy.
    }

    override fun onDestroy() {
        super.onDestroy()
        instance = null
        _isConnected.value = false
    }

    companion object {
        @Volatile
        var instance: TouchBridgeAccessibilityService? = null
            private set

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _foregroundPackage = MutableStateFlow("")
        val foregroundPackage: StateFlow<String> = _foregroundPackage.asStateFlow()
    }
}
