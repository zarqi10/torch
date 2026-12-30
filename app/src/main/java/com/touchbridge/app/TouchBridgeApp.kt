package com.touchbridge.app

import android.app.Application
import com.touchbridge.app.data.local.PreferencesManager
import com.touchbridge.app.data.local.TouchBridgeDatabase
import com.touchbridge.app.data.repository.ProfileRepository
import com.touchbridge.app.engine.ControllerEngine
import com.touchbridge.app.engine.MappingEngine
import com.touchbridge.app.engine.StickSmoother
import com.touchbridge.app.engine.TouchCommand
import com.touchbridge.app.games.GameManager
import com.touchbridge.app.injection.BackendManager
import com.touchbridge.app.model.BackendType
import com.touchbridge.app.service.TouchBridgeAccessibilityService
import com.touchbridge.app.model.GameProfile
import com.touchbridge.app.model.PlayMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.abs

class TouchBridgeApp : Application() {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var database: TouchBridgeDatabase
        private set
    lateinit var preferencesManager: PreferencesManager
        private set
    lateinit var profileRepository: ProfileRepository
        private set
    lateinit var controllerEngine: ControllerEngine
        private set
    lateinit var mappingEngine: MappingEngine
        private set
    lateinit var backendManager: BackendManager
        private set
    lateinit var gameManager: GameManager
        private set

    private val _activePlayMode = MutableStateFlow(PlayMode.ATTACK)
    val activePlayMode: StateFlow<PlayMode> = _activePlayMode.asStateFlow()

    private val _isMappingPaused = MutableStateFlow(false)
    val isMappingPaused: StateFlow<Boolean> = _isMappingPaused.asStateFlow()

    private val _activeGamePackage = MutableStateFlow("")
    val activeGamePackage: StateFlow<String> = _activeGamePackage.asStateFlow()

    private val _activeProfile = MutableStateFlow<GameProfile?>(null)
    val activeProfile: StateFlow<GameProfile?> = _activeProfile.asStateFlow()

    @Volatile
    private var preferredBackend: BackendType = BackendType.SHIZUKU_PRIVILEGED

    override fun onCreate() {
        super.onCreate()
        database = TouchBridgeDatabase.getInstance(this)
        preferencesManager = PreferencesManager(this)
        profileRepository = ProfileRepository(database)
        controllerEngine = ControllerEngine(this)
        mappingEngine = MappingEngine()
        backendManager = BackendManager(this)
        gameManager = GameManager(this)

        controllerEngine.start()
        wireEngineCallbacks()
        startShizukuAxisPolling()

        appScope.launch {
            val apps = gameManager.loadInstalledApps()
            val fcPkg = apps.firstOrNull { it.isLikelyFcMobile }?.packageName.orEmpty()
            profileRepository.ensureSeeded(fcPkg)

            combine(
                preferencesManager.preferencesFlow,
                profileRepository.observeProfiles()
            ) { prefs, allProfiles ->
                prefs to allProfiles
            }.collect { (prefs, allProfiles) ->
                _activePlayMode.value = prefs.activePlayMode
                _isMappingPaused.value = prefs.mappingPaused
                preferredBackend = prefs.preferredBackend
                _activeGamePackage.value = prefs.selectedGamePackage.ifBlank { fcPkg }
                _activeProfile.value = allProfiles.firstOrNull { it.id == prefs.selectedProfileId }
                    ?: allProfiles.firstOrNull()
            }
        }
    }

    private fun wireEngineCallbacks() {
        controllerEngine.onKeyEventCallback = { keyCode, isDown, pressedKeys ->
            val profile = _activeProfile.value
            if (profile != null && !_isMappingPaused.value) {
                val commands = if (isDown) {
                    mappingEngine.onKeyDown(keyCode, pressedKeys, profile, _activePlayMode.value)
                } else {
                    mappingEngine.onKeyUp(keyCode)
                }
                val dm = resources.displayMetrics
                appScope.launch {
                    commands.forEach { cmd ->
                        if (cmd is TouchCommand.SwitchMode) {
                            setPlayMode(cmd.nextMode)
                        } else {
                            backendManager.dispatch(preferredBackend, cmd, dm.widthPixels, dm.heightPixels)
                        }
                    }
                }
            }
        }

        controllerEngine.onMotionEventCallback = { lx, ly, _, _ ->
            val profile = _activeProfile.value
            if (profile != null && !_isMappingPaused.value) {
                val commands = mappingEngine.onLeftStickMotion(lx, ly, profile)
                if (commands.isNotEmpty()) {
                    val dm = resources.displayMetrics
                    appScope.launch {
                        dispatchSequential(commands, dm.widthPixels, dm.heightPixels)
                    }
                }
            }
        }
    }

    /**
     * Polls raw analog stick axes from Shizuku's shell-UID `getevent -l` monitor at ~60 Hz,
     * applying drift zero-offsets and low-latency jitter smoothing so left joystick movement
     * works smoothly even while FC Mobile holds Android window focus.
     *
     * While a game is foregrounded the app itself no longer receives joystick
     * MotionEvents, so this getevent monitor is the ONLY in-game stick input source.
     * It must run whenever the privileged helper is bound - regardless of which
     * injection backend (Shizuku / Accessibility / Shell) is preferred. It is skipped
     * while TouchBridge itself or a non-game app is in the foreground (the in-app
     * MotionEvent path already covers the stick when TouchBridge is open).
     */
    private fun startShizukuAxisPolling() {
        appScope.launch {
            val smoother = StickSmoother(alpha = 0.65f)
            var lastLx = 0f
            var lastLy = 0f
            var wasMoving = false

            while (true) {
                val profile = _activeProfile.value
                val shizuku = backendManager.shizukuBackend
                val foreground = TouchBridgeAccessibilityService.foregroundPackage.value
                val selfInForeground = foreground == packageName
                // Unknown foreground (accessibility service not connected) polls anyway;
                // with no game selected polling matches the original always-on behavior;
                // a different app in front of a selected game means no injection.
                val isGameForeground = foreground.isBlank() ||
                    _activeGamePackage.value.isBlank() ||
                    foreground == _activeGamePackage.value
                if (profile != null &&
                    !_isMappingPaused.value &&
                    shizuku.isReady &&
                    !selfInForeground &&
                    isGameForeground
                ) {
                    val raw = shizuku.latestAxes()
                    if (raw != null && raw.size >= 4) {
                        val adjusted = controllerEngine.applyZeroOffsets(raw[0], raw[1], raw[2], raw[3])
                        val (lx, ly) = smoother.filter(adjusted[0], adjusted[1])
                        val moved = abs(lx - lastLx) > 0.006f || abs(ly - lastLy) > 0.006f
                        val isActive = abs(lx) > 0.04f || abs(ly) > 0.04f

                        if (moved || (wasMoving && !isActive)) {
                            lastLx = lx
                            lastLy = ly
                            wasMoving = isActive
                            val commands = mappingEngine.onLeftStickMotion(lx, ly, profile)
                            if (commands.isNotEmpty()) {
                                val dm = resources.displayMetrics
                                dispatchSequential(commands, dm.widthPixels, dm.heightPixels)
                            }
                        }
                    }
                    delay(16L)
                } else {
                    smoother.reset()
                    wasMoving = false
                    delay(200L)
                }
            }
        }
    }

    private suspend fun dispatchSequential(
        commands: List<TouchCommand>,
        screenWidth: Int,
        screenHeight: Int
    ) {
        commands.forEachIndexed { idx, cmd ->
            if (cmd is TouchCommand.SwitchMode) {
                setPlayMode(cmd.nextMode)
            } else {
                backendManager.dispatch(preferredBackend, cmd, screenWidth, screenHeight)
                // Give floating virtual joysticks one full frame (~16ms) to anchor on the
                // center DOWN before the first MOVE arrives, so games register the drag.
                if (idx == 0 && commands.size > 1 && cmd is TouchCommand.PointerDown) {
                    delay(16L)
                }
            }
        }
    }

    fun togglePlayMode() {
        val next = if (_activePlayMode.value == PlayMode.ATTACK) PlayMode.DEFENCE else PlayMode.ATTACK
        setPlayMode(next)
    }

    fun setPlayMode(mode: PlayMode) {
        _activePlayMode.value = mode
        appScope.launch { preferencesManager.setPlayMode(mode) }
    }

    fun toggleMappingPaused() {
        val next = !_isMappingPaused.value
        _isMappingPaused.value = next
        if (next) {
            val dm = resources.displayMetrics
            appScope.launch {
                mappingEngine.releaseAll()
                backendManager.releaseAll(dm.widthPixels, dm.heightPixels)
            }
        }
        appScope.launch { preferencesManager.setMappingPaused(next) }
    }

    override fun onTerminate() {
        super.onTerminate()
        controllerEngine.stop()
        backendManager.shutdown()
    }
}
