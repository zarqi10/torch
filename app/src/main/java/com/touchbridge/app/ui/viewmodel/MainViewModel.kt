package com.touchbridge.app.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.touchbridge.app.TouchBridgeApp
import com.touchbridge.app.data.local.UserPreferences
import com.touchbridge.app.model.ActionType
import com.touchbridge.app.model.BackendType
import com.touchbridge.app.model.ButtonMapping
import com.touchbridge.app.model.ControllerCalibration
import com.touchbridge.app.model.DiagnosticsSnapshot
import com.touchbridge.app.model.GameAppInfo
import com.touchbridge.app.model.GameProfile
import com.touchbridge.app.model.LiveControllerState
import com.touchbridge.app.model.NormalizedPoint
import com.touchbridge.app.model.PlayMode
import com.touchbridge.app.service.FloatingOverlayService
import com.touchbridge.app.service.MappingForegroundService
import com.touchbridge.app.service.TouchBridgeAccessibilityService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku
import java.util.UUID

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as TouchBridgeApp

    val controllerState: StateFlow<LiveControllerState> = app.controllerEngine.state
    val activePlayMode: StateFlow<PlayMode> = app.activePlayMode
    val isMappingPaused: StateFlow<Boolean> = app.isMappingPaused

    val preferences: StateFlow<UserPreferences> = app.preferencesManager.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val profiles: StateFlow<List<GameProfile>> = app.profileRepository.observeProfiles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _installedGames = MutableStateFlow<List<GameAppInfo>>(emptyList())
    val installedGames: StateFlow<List<GameAppInfo>> = _installedGames.asStateFlow()

    private val _isLoadingGames = MutableStateFlow(false)
    val isLoadingGames: StateFlow<Boolean> = _isLoadingGames.asStateFlow()

    private val _diagnostics = MutableStateFlow(DiagnosticsSnapshot())
    val diagnostics: StateFlow<DiagnosticsSnapshot> = _diagnostics.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _exportedJson = MutableStateFlow<String?>(null)
    val exportedJson: StateFlow<String?> = _exportedJson.asStateFlow()

    init {
        refreshGames()
        startDiagnosticsLoop()
    }

    private fun startDiagnosticsLoop() {
        viewModelScope.launch {
            while (true) {
                val ctrl = app.controllerEngine.state.value
                val preferred = preferences.value.preferredBackend
                val activeBackend = app.backendManager.resolveBackend(preferred)
                _diagnostics.value = DiagnosticsSnapshot(
                    controllerConnected = ctrl.activeDevice != null,
                    controllerName = ctrl.activeDevice?.name ?: "None",
                    activeBackend = activeBackend.type,
                    backendReady = activeBackend.isReady,
                    shizukuAvailable = app.backendManager.shizukuBackend.isShizukuAvailable,
                    shizukuPermissionGranted = app.backendManager.shizukuBackend.hasShizukuPermission,
                    accessibilityEnabled = TouchBridgeAccessibilityService.instance != null,
                    overlayPermissionGranted = Settings.canDrawOverlays(app),
                    eventsPerSecond = ctrl.eventsPerSecond,
                    avgProcessingMicros = app.backendManager.avgProcessingMicros,
                    successfulInjections = app.backendManager.successfulInjections(),
                    failedInjections = app.backendManager.failedInjections(),
                    lastError = app.backendManager.lastError,
                    foregroundPackage = TouchBridgeAccessibilityService.foregroundPackage.value
                )
                delay(750L)
            }
        }
    }

    fun refreshGames() {
        viewModelScope.launch {
            _isLoadingGames.value = true
            _installedGames.value = app.gameManager.loadInstalledApps()
            _isLoadingGames.value = false
        }
    }

    fun recenterSticks() {
        app.controllerEngine.recenterSticks()
        showBanner("Sticks zeroed! Green dot centered to current resting position.")
    }

    fun refreshControllers() {
        app.controllerEngine.refreshDevices()
        showBanner("Scanned for connected Bluetooth/USB controllers.")
    }

    fun selectGame(game: GameAppInfo) {
        viewModelScope.launch {
            app.preferencesManager.setSelectedGame(game.packageName)
            showBanner("Selected ${game.label}")
        }
    }

    fun launchSelectedGame() {
        val pkg = preferences.value.selectedGamePackage.ifBlank {
            _installedGames.value.firstOrNull { it.isLikelyFcMobile }?.packageName.orEmpty()
        }
        if (pkg.isBlank()) {
            showBanner("Select a game in the Games tab first.")
            return
        }
        // Start foreground mapping service & overlay if allowed
        val fgsIntent = Intent(app, MappingForegroundService::class.java).apply {
            action = MappingForegroundService.ACTION_START
        }
        runCatching { app.startForegroundService(fgsIntent) }

        if (Settings.canDrawOverlays(app) && preferences.value.overlayEnabled) {
            val ovIntent = Intent(app, FloatingOverlayService::class.java).apply {
                action = FloatingOverlayService.ACTION_SHOW
            }
            runCatching { app.startService(ovIntent) }
        }

        val result = app.gameManager.launchGame(pkg)
        if (result.isSuccess) {
            val game = _installedGames.value.firstOrNull { it.packageName == pkg }
            viewModelScope.launch {
                app.profileRepository.recordGameLaunched(
                    packageName = pkg,
                    label = game?.label ?: pkg,
                    isLikelyFcMobile = game?.isLikelyFcMobile ?: false,
                    profileId = preferences.value.selectedProfileId
                )
            }
        } else {
            showBanner("Could not launch $pkg: ${result.exceptionOrNull()?.message}")
        }
    }

    fun togglePlayMode() = app.togglePlayMode()
    fun setPlayMode(mode: PlayMode) = app.setPlayMode(mode)
    fun toggleMappingPaused() = app.toggleMappingPaused()

    fun selectProfile(profile: GameProfile) {
        viewModelScope.launch {
            app.preferencesManager.setSelectedProfile(profile.id)
            showBanner("Active profile: ${profile.name}")
        }
    }

    fun currentProfile(): GameProfile? {
        val id = preferences.value.selectedProfileId
        return profiles.value.firstOrNull { it.id == id } ?: profiles.value.firstOrNull()
    }

    fun updateProfileMappingPosition(mappingId: String, newPos: NormalizedPoint) {
        val profile = currentProfile() ?: return
        val updatedMappings = profile.mappings.map { m ->
            if (m.id == mappingId) m.copy(position = newPos.clamped()) else m
        }
        saveProfile(profile.copy(mappings = updatedMappings))
    }

    fun updateLeftStickCenter(newCenter: NormalizedPoint) {
        val profile = currentProfile() ?: return
        saveProfile(profile.copy(leftStick = profile.leftStick.copy(center = newCenter.clamped())))
    }

    fun addMapping(label: String, keyCode: Int, mode: PlayMode, actionType: ActionType) {
        val profile = currentProfile() ?: return
        val newMapping = ButtonMapping(
            id = UUID.randomUUID().toString(),
            label = label.ifBlank { "Custom" },
            mode = mode,
            keyCode = keyCode,
            actionType = actionType,
            position = NormalizedPoint(0.55f, 0.55f)
        )
        saveProfile(profile.copy(mappings = profile.mappings + newMapping))
        showBanner("Added mapping: ${newMapping.label}")
    }

    fun duplicateMapping(mapping: ButtonMapping) {
        val profile = currentProfile() ?: return
        val copy = mapping.copy(
            id = UUID.randomUUID().toString(),
            label = "${mapping.label}*",
            position = NormalizedPoint(
                (mapping.position.x + 0.05f).coerceIn(0.05f, 0.95f),
                (mapping.position.y + 0.05f).coerceIn(0.05f, 0.95f)
            )
        )
        saveProfile(profile.copy(mappings = profile.mappings + copy))
    }

    fun updateMapping(updated: ButtonMapping) {
        val profile = currentProfile() ?: return
        val updatedMappings = profile.mappings.map { m ->
            if (m.id == updated.id) updated else m
        }
        saveProfile(profile.copy(mappings = updatedMappings))
        showBanner("Saved: ${updated.label}")
    }

    fun resetActiveProfileToDefaults() {
        val pkg = preferences.value.selectedGamePackage
        val defaults = com.touchbridge.app.data.repository.DefaultProfiles.createFcMobileClassicProfile(pkg)
        saveProfile(defaults)
        viewModelScope.launch {
            app.preferencesManager.setSelectedProfile(defaults.id)
        }
        showBanner("Reset to FC Mobile screenshot defaults.")
    }

    fun deleteMapping(mappingId: String) {
        val profile = currentProfile() ?: return
        saveProfile(profile.copy(mappings = profile.mappings.filterNot { it.id == mappingId }))
    }

    fun saveProfile(profile: GameProfile) {
        viewModelScope.launch {
            app.profileRepository.saveProfile(profile)
        }
    }

    fun createBlankProfile(name: String, gameName: String) {
        val pkg = preferences.value.selectedGamePackage
        val profile = GameProfile(
            id = UUID.randomUUID().toString(),
            name = name.ifBlank { "New Profile" },
            packageName = pkg,
            gameName = gameName.ifBlank { "Custom Game" }
        )
        viewModelScope.launch {
            app.profileRepository.saveProfile(profile)
            app.preferencesManager.setSelectedProfile(profile.id)
            showBanner("Created profile: ${profile.name}")
        }
    }

    fun duplicateProfile(profile: GameProfile) {
        viewModelScope.launch {
            val copy = app.profileRepository.duplicateProfile(profile)
            app.preferencesManager.setSelectedProfile(copy.id)
            showBanner("Duplicated: ${copy.name}")
        }
    }

    fun deleteProfile(profile: GameProfile) {
        if (profile.isDefault) {
            showBanner("Default starter profile cannot be deleted.")
            return
        }
        viewModelScope.launch {
            app.profileRepository.deleteProfile(profile.id)
            showBanner("Deleted profile: ${profile.name}")
        }
    }

    fun exportAllProfiles() {
        viewModelScope.launch {
            _exportedJson.value = app.profileRepository.exportAllProfilesJson(profiles.value)
        }
    }

    fun clearExportedJson() {
        _exportedJson.value = null
    }

    fun importProfilesJson(rawJson: String) {
        viewModelScope.launch {
            val res = app.profileRepository.importProfilesJson(rawJson)
            if (res.isSuccess) {
                showBanner("Imported ${res.getOrNull()} profile(s).")
            } else {
                showBanner("Import failed: invalid JSON format.")
            }
        }
    }

    fun saveCalibration(deadZone: Float, sensitivity: Float) {
        val device = controllerState.value.activeDevice
        if (device == null) {
            showBanner("Connect a controller first to save calibration.")
            return
        }
        val calibration = ControllerCalibration(
            deviceKey = "${device.vendorId}:${device.productId}:${device.descriptor}",
            deviceName = device.name,
            leftStickDeadZone = deadZone,
            rightStickDeadZone = deadZone,
            leftStickSensitivity = sensitivity,
            rightStickSensitivity = sensitivity
        )
        viewModelScope.launch {
            app.profileRepository.saveCalibration(calibration)
            val current = currentProfile()
            if (current != null) {
                saveProfile(
                    current.copy(
                        leftStick = current.leftStick.copy(
                            deadZone = deadZone,
                            sensitivity = sensitivity
                        )
                    )
                )
            }
            showBanner("Saved calibration for ${device.name}")
        }
    }

    fun setPreferredBackend(type: BackendType) {
        viewModelScope.launch {
            app.preferencesManager.setPreferredBackend(type)
            showBanner("Preferred backend set to ${type.name}")
        }
    }

    fun setOverlayAlpha(alpha: Float) {
        viewModelScope.launch { app.preferencesManager.setOverlayAlpha(alpha) }
    }

    fun toggleFloatingOverlay() {
        if (!Settings.canDrawOverlays(app)) {
            openOverlaySettings()
            return
        }
        val intent = Intent(app, FloatingOverlayService::class.java).apply {
            action = FloatingOverlayService.ACTION_SHOW
        }
        runCatching { app.startService(intent) }
        showBanner("Floating overlay launched.")
    }

    fun hideFloatingOverlay() {
        val intent = Intent(app, FloatingOverlayService::class.java).apply {
            action = FloatingOverlayService.ACTION_HIDE
        }
        runCatching { app.startService(intent) }
    }

    fun requestShizukuActivation() {
        val shizuku = app.backendManager.shizukuBackend
        if (!shizuku.isShizukuAvailable) {
            showBanner("Start Shizuku via Wireless Debugging first (see docs/ADB_ACTIVATION.md).")
            return
        }
        if (!shizuku.hasShizukuPermission) {
            runCatching { Shizuku.requestPermission(1001) }
            showBanner("Requested Shizuku permission.")
        } else {
            val bound = shizuku.bindHelper()
            val err = shizuku.lastBindError
            showBanner(
                when {
                    bound && shizuku.isReady -> "Shizuku helper connected!"
                    bound -> err ?: "Binding Shizuku privileged helper..."
                    else -> "Could not bind helper: ${err ?: "unknown error"}"
                }
            )
        }
    }

    fun openAccessibilitySettings() {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { app.startActivity(intent) }
    }

    fun openOverlaySettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${app.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { app.startActivity(intent) }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    private fun showBanner(message: String) {
        _statusBanner.value = message
    }
}
