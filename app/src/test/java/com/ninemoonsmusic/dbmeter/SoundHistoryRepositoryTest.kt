package com.ninemoonsmusic.dbmeter

import com.ninemoonsmusic.dbmeter.data.repository.HistoryPeriod
import com.ninemoonsmusic.dbmeter.data.repository.SoundHistoryRepository
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class SoundHistoryRepositoryTest {

    private lateinit var repository: SoundHistoryRepository

    @Before
    fun setUp() {
        repository = SoundHistoryRepository.getInstance()
        repository.clear()
    }

    @Test
    fun testEmptyRepository_returnsZeroStats() {
        val stats = repository.getStatsForWindow(HistoryPeriod.ONE_MINUTE.seconds, 1000L)
        assertEquals(0.0f, stats.minDb, 0.001f)
        assertEquals(0.0f, stats.avgDb, 0.001f)
        assertEquals(0.0f, stats.maxDb, 0.001f)
        assertEquals(0, stats.count)
    }

    @Test
    fun testAddSample_computesCorrectStats() {
        val now = 100_000L
        repository.addSample(50.0f, now - 30_000L)
        repository.addSample(60.0f, now - 20_000L)
        repository.addSample(70.0f, now - 10_000L)

        val stats = repository.getStatsForWindow(HistoryPeriod.ONE_MINUTE.seconds, now)
        assertEquals(3, stats.count)
        assertEquals(50.0f, stats.minDb, 0.01f)
        assertEquals(60.0f, stats.avgDb, 0.01f)
        assertEquals(70.0f, stats.maxDb, 0.01f)
        assertEquals(70.0f, stats.currentDb, 0.01f)
    }

    @Test
    fun testTimeWindowFiltering_excludesOldSamples() {
        val now = 100_000L
        // Sample 90 seconds ago (outside 1-minute window)
        repository.addSample(40.0f, now - 90_000L)
        // Sample 30 seconds ago (inside 1-minute window)
        repository.addSample(65.0f, now - 30_000L)

        val samples = repository.getSamplesForWindow(HistoryPeriod.ONE_MINUTE.seconds, now)
        assertEquals(1, samples.size)
        assertEquals(65.0f, samples.first().db, 0.01f)
    }

    @Test
    fun testClear_removesAllSamples() {
        repository.addSample(55.0f, 1000L)
        repository.clear()
        val stats = repository.getStatsForWindow(HistoryPeriod.ONE_MINUTE.seconds, 2000L)
        assertEquals(0, stats.count)
    }
}
