package com.touchbridge.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.touchbridge.app.data.local.TouchBridgeDatabase
import com.touchbridge.app.data.repository.DefaultProfiles
import com.touchbridge.app.data.repository.ProfileRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseInstrumentationTest {

    private lateinit var db: TouchBridgeDatabase
    private lateinit var repo: ProfileRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, TouchBridgeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = ProfileRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun ensureSeededInsertsFcMobileProfile() = runBlocking {
        repo.ensureSeeded("com.ea.gp.fifamobile")
        val loaded = repo.getProfileById(DefaultProfiles.FC_MOBILE_DEFAULT_ID)
        assertNotNull(loaded)
        assertEquals("FC Mobile – Classic Controls", loaded?.name)
    }
}
