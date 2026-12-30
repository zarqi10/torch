package com.touchbridge.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profiles ORDER BY isDefault DESC, updatedAtEpochMs DESC")
    fun observeAllProfiles(): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profiles WHERE packageName = :packageName ORDER BY updatedAtEpochMs DESC")
    fun observeProfilesForGame(packageName: String): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profiles WHERE id = :id LIMIT 1")
    suspend fun getProfileById(id: String): ProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(entity: ProfileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfiles(entities: List<ProfileEntity>)

    @Query("DELETE FROM profiles WHERE id = :id")
    suspend fun deleteProfileById(id: String)

    @Query("SELECT COUNT(*) FROM profiles")
    suspend fun countProfiles(): Int
}

@Dao
interface ControllerCalibrationDao {
    @Query("SELECT * FROM controller_calibrations ORDER BY updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<ControllerCalibrationEntity>>

    @Query("SELECT * FROM controller_calibrations WHERE deviceKey = :deviceKey LIMIT 1")
    suspend fun getByDeviceKey(deviceKey: String): ControllerCalibrationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ControllerCalibrationEntity)

    @Query("DELETE FROM controller_calibrations WHERE deviceKey = :deviceKey")
    suspend fun deleteByDeviceKey(deviceKey: String)
}

@Dao
interface SavedGameDao {
    @Query("SELECT * FROM saved_games ORDER BY isLikelyFcMobile DESC, lastLaunchedEpochMs DESC")
    fun observeAll(): Flow<List<SavedGameEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SavedGameEntity)

    @Query("DELETE FROM saved_games WHERE packageName = :packageName")
    suspend fun delete(packageName: String)
}
