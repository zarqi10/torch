package com.touchbridge.app.data.repository

import com.touchbridge.app.data.local.ControllerCalibrationEntity
import com.touchbridge.app.data.local.ProfileEntity
import com.touchbridge.app.data.local.SavedGameEntity
import com.touchbridge.app.data.local.TouchBridgeDatabase
import com.touchbridge.app.model.ControllerCalibration
import com.touchbridge.app.model.GameProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class ProfileRepository(private val db: TouchBridgeDatabase) {

    fun observeProfiles(): Flow<List<GameProfile>> =
        db.profileDao().observeAllProfiles().map { list ->
            list.mapNotNull { entity ->
                ProfileSerializer.decodeProfile(entity.payloadJson).getOrNull()
            }
        }

    fun observeCalibrations(): Flow<List<ControllerCalibration>> =
        db.calibrationDao().observeAll().map { list ->
            list.mapNotNull { entity ->
                ProfileSerializer.decodeCalibration(entity.payloadJson).getOrNull()
            }
        }

    suspend fun ensureSeeded(detectedFcPackage: String = "") {
        if (db.profileDao().countProfiles() == 0) {
            saveProfile(DefaultProfiles.createFcMobileClassicProfile(detectedFcPackage))
        }
    }

    suspend fun getProfileById(id: String): GameProfile? {
        val entity = db.profileDao().getProfileById(id) ?: return null
        return ProfileSerializer.decodeProfile(entity.payloadJson).getOrNull()
    }

    suspend fun saveProfile(profile: GameProfile) {
        val updated = profile.copy(updatedAtEpochMs = System.currentTimeMillis())
        db.profileDao().upsertProfile(
            ProfileEntity(
                id = updated.id,
                name = updated.name,
                packageName = updated.packageName,
                gameName = updated.gameName,
                orientation = updated.orientation.name,
                description = updated.description,
                payloadJson = ProfileSerializer.encodeProfile(updated),
                isDefault = updated.isDefault,
                updatedAtEpochMs = updated.updatedAtEpochMs
            )
        )
    }

    suspend fun duplicateProfile(source: GameProfile, newName: String = "${source.name} (Copy)"): GameProfile {
        val copy = source.copy(
            id = UUID.randomUUID().toString(),
            name = newName,
            isDefault = false,
            updatedAtEpochMs = System.currentTimeMillis()
        )
        saveProfile(copy)
        return copy
    }

    suspend fun deleteProfile(profileId: String) {
        db.profileDao().deleteProfileById(profileId)
    }

    suspend fun exportAllProfilesJson(profiles: List<GameProfile>): String =
        ProfileSerializer.encodeProfileList(profiles)

    suspend fun importProfilesJson(rawJson: String): Result<Int> {
        val singleAttempt = ProfileSerializer.decodeProfile(rawJson)
        if (singleAttempt.isSuccess) {
            val imported = singleAttempt.getOrThrow().copy(
                id = UUID.randomUUID().toString(),
                isDefault = false,
                updatedAtEpochMs = System.currentTimeMillis()
            )
            saveProfile(imported)
            return Result.success(1)
        }
        return ProfileSerializer.decodeProfileList(rawJson).map { list ->
            list.forEach { profile ->
                saveProfile(
                    profile.copy(
                        id = UUID.randomUUID().toString(),
                        isDefault = false,
                        updatedAtEpochMs = System.currentTimeMillis()
                    )
                )
            }
            list.size
        }
    }

    suspend fun saveCalibration(calibration: ControllerCalibration) {
        db.calibrationDao().upsert(
            ControllerCalibrationEntity(
                deviceKey = calibration.deviceKey,
                deviceName = calibration.deviceName,
                payloadJson = ProfileSerializer.encodeCalibration(calibration),
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun getCalibration(deviceKey: String): ControllerCalibration? {
        val entity = db.calibrationDao().getByDeviceKey(deviceKey) ?: return null
        return ProfileSerializer.decodeCalibration(entity.payloadJson).getOrNull()
    }

    suspend fun recordGameLaunched(packageName: String, label: String, isLikelyFcMobile: Boolean, profileId: String?) {
        db.savedGameDao().upsert(
            SavedGameEntity(
                packageName = packageName,
                label = label,
                isLikelyFcMobile = isLikelyFcMobile,
                lastProfileId = profileId,
                lastLaunchedEpochMs = System.currentTimeMillis()
            )
        )
    }
}
