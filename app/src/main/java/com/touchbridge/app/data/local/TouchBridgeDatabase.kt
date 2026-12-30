package com.touchbridge.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProfileEntity::class,
        ControllerCalibrationEntity::class,
        SavedGameEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class TouchBridgeDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun calibrationDao(): ControllerCalibrationDao
    abstract fun savedGameDao(): SavedGameDao

    companion object {
        @Volatile
        private var INSTANCE: TouchBridgeDatabase? = null

        fun getInstance(context: Context): TouchBridgeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TouchBridgeDatabase::class.java,
                    "touchbridge.db"
                ).fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
