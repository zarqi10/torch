package com.touchbridge.app

import com.touchbridge.app.data.repository.DefaultProfiles
import com.touchbridge.app.data.repository.ProfileSerializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileSerializerTest {

    @Test
    fun roundTripProfileSerializationPreservesData() {
        val original = DefaultProfiles.createFcMobileClassicProfile("com.ea.gp.fifamobile")
        val json = ProfileSerializer.encodeProfile(original)
        val decoded = ProfileSerializer.decodeProfile(json)

        assertTrue(decoded.isSuccess)
        val p = decoded.getOrThrow()
        assertEquals(original.id, p.id)
        assertEquals(original.name, p.name)
        assertEquals(original.mappings.size, p.mappings.size)
        assertEquals(original.gestures.size, p.gestures.size)
    }

    @Test
    fun roundTripProfileListWorks() {
        val list = listOf(DefaultProfiles.createFcMobileClassicProfile("com.ea.gp.fifamobile"))
        val json = ProfileSerializer.encodeProfileList(list)
        val decoded = ProfileSerializer.decodeProfileList(json)
        assertTrue(decoded.isSuccess)
        assertEquals(1, decoded.getOrThrow().size)
    }
}
