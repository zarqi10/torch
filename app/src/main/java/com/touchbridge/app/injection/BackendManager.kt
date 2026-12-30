package com.touchbridge.app.injection

import android.content.Context
import com.touchbridge.app.engine.TouchCommand
import com.touchbridge.app.model.BackendType
import java.util.concurrent.atomic.AtomicLong

class BackendManager(context: Context) {

    val shizukuBackend = ShizukuInputBackend(context.applicationContext)
    val accessibilityBackend = AccessibilityInputBackend()
    val shellBackend = ShellInputBackend(shizukuBackend)

    private val successCount = AtomicLong(0)
    private val failCount = AtomicLong(0)

    @Volatile
    var lastError: String = "None"
        private set

    @Volatile
    var avgProcessingMicros: Long = 0L
        private set

    fun resolveBackend(preferred: BackendType): InputBackend {
        return when (preferred) {
            BackendType.SHIZUKU_PRIVILEGED -> when {
                shizukuBackend.isReady -> shizukuBackend
                accessibilityBackend.isReady -> accessibilityBackend
                else -> shizukuBackend
            }
            BackendType.ACCESSIBILITY_GESTURE -> accessibilityBackend
            BackendType.SHELL_COMMAND -> if (shellBackend.isReady) shellBackend else accessibilityBackend
            BackendType.NONE -> accessibilityBackend
        }
    }

    suspend fun dispatch(
        preferred: BackendType,
        command: TouchCommand,
        screenWidth: Int,
        screenHeight: Int
    ): InjectionResult {
        val backend = resolveBackend(preferred)
        val startNs = System.nanoTime()
        val result = backend.dispatch(command, screenWidth, screenHeight)
        val elapsedUs = (System.nanoTime() - startNs) / 1000L
        avgProcessingMicros = if (avgProcessingMicros == 0L) elapsedUs else ((avgProcessingMicros * 3 + elapsedUs) / 4)

        if (result.success) {
            successCount.incrementAndGet()
        } else {
            failCount.incrementAndGet()
            if (result.message.isNotBlank()) {
                lastError = "${backend.displayName}: ${result.message}"
            }
        }
        return result
    }

    suspend fun releaseAll(screenWidth: Int, screenHeight: Int) {
        shizukuBackend.releaseAll(screenWidth, screenHeight)
        accessibilityBackend.releaseAll(screenWidth, screenHeight)
    }

    fun successfulInjections(): Long = successCount.get()
    fun failedInjections(): Long = failCount.get()

    fun shutdown() {
        shizukuBackend.shutdown()
        accessibilityBackend.shutdown()
        shellBackend.shutdown()
    }
}
