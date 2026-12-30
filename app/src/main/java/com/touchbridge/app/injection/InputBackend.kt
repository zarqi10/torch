package com.touchbridge.app.injection

import com.touchbridge.app.engine.TouchCommand
import com.touchbridge.app.model.BackendType

data class InjectionResult(
    val success: Boolean,
    val backend: BackendType,
    val message: String = "",
    val supportsMultiTouch: Boolean = false
)

interface InputBackend {
    val type: BackendType
    val displayName: String
    val supportsContinuousMultiTouch: Boolean
    val isReady: Boolean
    val statusDescription: String

    suspend fun dispatch(command: TouchCommand, screenWidth: Int, screenHeight: Int): InjectionResult
    suspend fun releaseAll(screenWidth: Int, screenHeight: Int)
    fun shutdown()
}
