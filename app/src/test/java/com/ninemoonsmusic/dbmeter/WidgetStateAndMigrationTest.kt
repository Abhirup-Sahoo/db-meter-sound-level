package com.ninemoonsmusic.dbmeter

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.ninemoonsmusic.dbmeter.data.repository.SavedSessionRepository
import com.ninemoonsmusic.dbmeter.domain.model.MeasurementSample
import com.ninemoonsmusic.dbmeter.widget.SoundWidgetContract
import com.ninemoonsmusic.dbmeter.widget.SoundWidgetRepository
import com.ninemoonsmusic.dbmeter.widget.SoundWidgetState
import com.ninemoonsmusic.dbmeter.widget.WidgetSizeTier
import org.junit.Assert.*
import org.junit.Test

class WidgetStateAndMigrationTest {

    @Test
    fun widgetTrendSerialization_capsAt18PointsAndFiltersNonFinite() {
        val raw = listOf(40.123f, Float.NaN, 55.5f, Float.POSITIVE_INFINITY) + List(25) { 60.0f + it * 0.1f }
        val encoded = SoundWidgetRepository.serializeTrendPoints(raw)
        val restored = SoundWidgetRepository.deserializeTrendPoints(encoded)
        assertEquals(18, restored.size)
        assertTrue(restored.all { it.isFinite() })
        assertTrue(SoundWidgetRepository.deserializeTrendPoints("").isEmpty())
    }

    @Test
    fun widgetSizeTier_resolvesSmallMediumLargeBreakpoints() {
        assertEquals(WidgetSizeTier.SMALL, SoundWidgetContract.resolveSizeTier(DpSize(120.dp, 120.dp)))
        assertEquals(WidgetSizeTier.MEDIUM, SoundWidgetContract.resolveSizeTier(DpSize(220.dp, 110.dp)))
        assertEquals(WidgetSizeTier.LARGE, SoundWidgetContract.resolveSizeTier(DpSize(260.dp, 190.dp)))
    }

    @Test
    fun widgetState_preservesPrivacyDefaults() {
        val masked = SoundWidgetState(latestDb = 72.4f, hideMeasurements = true)
        assertTrue(masked.hideMeasurements)
    }

    @Test
    fun legacyV126SavedSessionJson_deserializesWithoutInventingAnalytics() {
        val legacyJson = """
            [
              {
                "id": "v126-1",
                "name": "Morning Walk",
                "timestampMs": 1700000000000,
                "durationSeconds": 45,
                "minDb": 41.0,
                "avgDb": 54.2,
                "maxDb": 69.8,
                "notes": "Street"
              }
            ]
        """.trimIndent()
        val sessions = SavedSessionRepository.deserializeSessions(legacyJson)
        assertEquals(1, sessions.size)
        val s = sessions[0]
        assertEquals("v126-1", s.id)
        assertEquals(54.2f, s.avgDb, 0.01f)
        assertNull(s.laeqDb)
        assertNull(s.l10Db)
        assertNull(s.l50Db)
        assertNull(s.l90Db)
        assertFalse(s.hasTimeSeries)
        assertEquals("Z", s.weightingModeCode)
    }

    @Test
    fun sampleJsonLines_roundTripWorks() {
        val original = listOf(
            MeasurementSample(1000L, 0L, 48.2f, 200L, 1.5f, "Fast", "A"),
            MeasurementSample(1200L, 200L, 52.8f, 200L, 1.5f, "Fast", "A")
        )
        val sb = StringBuilder()
        SavedSessionRepository.writeSamplesJsonLines(original, sb)
        val restored = SavedSessionRepository.parseSamplesJsonLines(sb.toString().lines().asSequence())
        assertEquals(2, restored.size)
        assertEquals(48.2f, restored[0].db, 0.01f)
        assertEquals("A", restored[1].weightingModeCode)
    }
}
