package com.touchbridge.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val packageName: String,
    val gameName: String,
    val orientation: String,
    val description: String,
    val payloadJson: String,
    val isDefault: Boolean,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "controller_calibrations")
data class ControllerCalibrationEntity(
    @PrimaryKey val deviceKey: String,
    val deviceName: String,
    val payloadJson: String,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "saved_games")
data class SavedGameEntity(
    @PrimaryKey val packageName: String,
    val label: String,
    val isLikelyFcMobile: Boolean,
    val lastProfileId: String?,
    val lastLaunchedEpochMs: Long
)
