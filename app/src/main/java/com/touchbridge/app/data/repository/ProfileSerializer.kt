package com.touchbridge.app.data.repository

import com.touchbridge.app.model.ControllerCalibration
import com.touchbridge.app.model.GameProfile
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object ProfileSerializer {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodeProfile(profile: GameProfile): String = json.encodeToString(profile)

    fun decodeProfile(raw: String): Result<GameProfile> = runCatching {
        json.decodeFromString<GameProfile>(raw)
    }

    fun encodeProfileList(profiles: List<GameProfile>): String = json.encodeToString(profiles)

    fun decodeProfileList(raw: String): Result<List<GameProfile>> = runCatching {
        json.decodeFromString<List<GameProfile>>(raw)
    }

    fun encodeCalibration(calibration: ControllerCalibration): String =
        json.encodeToString(calibration)

    fun decodeCalibration(raw: String): Result<ControllerCalibration> = runCatching {
        json.decodeFromString<ControllerCalibration>(raw)
    }
}
