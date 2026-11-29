package com.ninemoonsmusic.dbmeter

import com.ninemoonsmusic.dbmeter.data.repository.SavedSessionRepository
import com.ninemoonsmusic.dbmeter.domain.model.SavedSession
import org.junit.Assert.*
import org.junit.Test

class SavedSessionSerializationTest {

    @Test
    fun testSerializeAndDeserialize_roundTrip() {
        val session1 = SavedSession(
            id = "sess-001",
            name = "Office Noise",
            timestampMs = 1700000000000L,
            durationSeconds = 120L,
            minDb = 42.5f,
            avgDb = 55.3f,
            maxDb = 68.9f,
            notes = "Quiet morning hours"
        )
        val session2 = SavedSession(
            id = "sess-002",
            name = "Street Traffic",
            timestampMs = 1700003600000L,
            durationSeconds = 300L,
            minDb = 65.0f,
            avgDb = 78.4f,
            maxDb = 89.2f,
            notes = "Bus passing by"
        )

        val originalList = listOf(session1, session2)
        val json = SavedSessionRepository.serializeSessions(originalList)
        assertNotNull(json)
        assertTrue(json.contains("Office Noise"))
        assertTrue(json.contains("Street Traffic"))

        val restoredList = SavedSessionRepository.deserializeSessions(json)
        assertEquals(2, restoredList.size)

        assertEquals("sess-001", restoredList[0].id)
        assertEquals("Office Noise", restoredList[0].name)
        assertEquals(1700000000000L, restoredList[0].timestampMs)
        assertEquals(120L, restoredList[0].durationSeconds)
        assertEquals(42.5f, restoredList[0].minDb, 0.01f)
        assertEquals(55.3f, restoredList[0].avgDb, 0.01f)
        assertEquals(68.9f, restoredList[0].maxDb, 0.01f)
        assertEquals("Quiet morning hours", restoredList[0].notes)

        assertEquals("sess-002", restoredList[1].id)
        assertEquals("Street Traffic", restoredList[1].name)
    }

    @Test
    fun testDeserialize_emptyOrInvalidString_returnsEmptyList() {
        val emptyList = SavedSessionRepository.deserializeSessions("")
        assertTrue(emptyList.isEmpty())

        val whitespaceList = SavedSessionRepository.deserializeSessions("   ")
        assertTrue(whitespaceList.isEmpty())

        val invalidList = SavedSessionRepository.deserializeSessions("{invalid-json}")
        assertTrue(invalidList.isEmpty())
    }
}
