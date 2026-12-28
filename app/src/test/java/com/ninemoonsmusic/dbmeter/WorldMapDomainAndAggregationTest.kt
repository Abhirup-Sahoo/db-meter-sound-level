package com.ninemoonsmusic.dbmeter

import com.ninemoonsmusic.dbmeter.domain.map.CoarseLocationGrid
import com.ninemoonsmusic.dbmeter.domain.map.ContributorIdentityPolicy
import com.ninemoonsmusic.dbmeter.domain.map.GeoBounds
import com.ninemoonsmusic.dbmeter.domain.map.MapTimeWindow
import com.ninemoonsmusic.dbmeter.domain.map.NoiseAggregationEngine
import com.ninemoonsmusic.dbmeter.domain.map.NoiseReportSubmission
import com.ninemoonsmusic.dbmeter.domain.map.RawNoiseReport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorldMapDomainAndAggregationTest {

    private val hash1 = "a".repeat(64)
    private val hash2 = "b".repeat(64)
    private val hash3 = "c".repeat(64)
    private val hash4 = "d".repeat(64)
    private val hex64Regex = Regex("^[a-f0-9]{64}$")

    @Test
    fun coarseGrid_snapsCoordinatesAndNormalizesZero() {
        val origin = CoarseLocationGrid.snapToCell(0.0, 0.0)
        assertNotNull(origin)
        assertEquals("g_0_0", origin!!.cellId)
        assertEquals(0.0, origin.cellLat, 1e-9)
        assertEquals(0.0, origin.cellLon, 1e-9)

        val slightNeg = CoarseLocationGrid.snapToCell(-0.001, -0.001)
        assertNotNull(slightNeg)
        assertEquals("g_0_0", slightNeg!!.cellId)
        assertEquals(0.0, slightNeg.cellLat, 1e-9)
        assertEquals(0.0, slightNeg.cellLon, 1e-9)
        // Ensure no -0.0 signed zero representation
        assertFalse(java.lang.Double.doubleToRawLongBits(slightNeg.cellLat) < 0)
        assertFalse(java.lang.Double.doubleToRawLongBits(slightNeg.cellLon) < 0)

        val sf = CoarseLocationGrid.snapToCell(37.7749, -122.4194)
        assertNotNull(sf)
        assertEquals("g_755_-2448", sf!!.cellId)
        assertEquals(37.75, sf.cellLat, 1e-9)
        assertEquals(-122.40, sf.cellLon, 1e-9)
    }

    @Test
    fun coarseGrid_clampsOutOfRangeBeforeIndexingAndRejectsNonFinite() {
        assertNull(CoarseLocationGrid.snapToCell(Double.NaN, 0.0))
        assertNull(CoarseLocationGrid.snapToCell(0.0, Double.POSITIVE_INFINITY))
        assertNull(CoarseLocationGrid.snapToCell(Double.NEGATIVE_INFINITY, 10.0))

        val northPole = CoarseLocationGrid.snapToCell(90.0, 0.0)
        assertNotNull(northPole)
        assertEquals("g_1700_0", northPole!!.cellId)
        assertEquals(85.0, northPole.cellLat, 1e-9)

        val southPole = CoarseLocationGrid.snapToCell(-90.0, 0.0)
        assertNotNull(southPole)
        assertEquals("g_-1700_0", southPole!!.cellId)
        assertEquals(-85.0, southPole.cellLat, 1e-9)

        val westOverflow = CoarseLocationGrid.snapToCell(0.0, -185.0)
        assertNotNull(westOverflow)
        assertEquals("g_0_-3600", westOverflow!!.cellId)
        assertEquals(-180.0, westOverflow.cellLon, 1e-9)
    }

    @Test
    fun coarseGrid_usesSymmetricHalfUpFloorAt025Boundaries() {
        val posHalf = CoarseLocationGrid.snapToCell(0.025, 0.025)
        assertNotNull(posHalf)
        assertEquals("g_1_1", posHalf!!.cellId)
        assertEquals(0.05, posHalf.cellLat, 1e-9)
        assertEquals(0.05, posHalf.cellLon, 1e-9)

        // floor(-0.025 / 0.05 + 0.5) = floor(0.0) = 0 (symmetric upward half-tie)
        val negHalf = CoarseLocationGrid.snapToCell(-0.025, -0.025)
        assertNotNull(negHalf)
        assertEquals("g_0_0", negHalf!!.cellId)
        assertEquals(0.0, negHalf.cellLat, 1e-9)
        assertEquals(0.0, negHalf.cellLon, 1e-9)

        val posOffsetHalf = CoarseLocationGrid.snapToCell(1.025, 1.025)
        assertNotNull(posOffsetHalf)
        assertEquals("g_21_21", posOffsetHalf!!.cellId)
        assertEquals(1.05, posOffsetHalf.cellLat, 1e-9)

        val negOffsetHalf = CoarseLocationGrid.snapToCell(-1.025, -1.025)
        assertNotNull(negOffsetHalf)
        assertEquals("g_-20_-20", negOffsetHalf!!.cellId)
        assertEquals(-1.0, negOffsetHalf.cellLat, 1e-9)
    }

    @Test
    fun coarseGrid_normalizesAntimeridian180ToMinus180() {
        val pos180 = CoarseLocationGrid.snapToCell(10.0, 180.0)
        val neg180 = CoarseLocationGrid.snapToCell(10.0, -180.0)
        val nearPos180 = CoarseLocationGrid.snapToCell(10.0, 179.98)
        val eastOverflow = CoarseLocationGrid.snapToCell(10.0, 185.0)

        assertNotNull(pos180)
        assertNotNull(neg180)
        assertNotNull(nearPos180)
        assertNotNull(eastOverflow)

        assertEquals("g_200_-3600", pos180!!.cellId)
        assertEquals(-180.0, pos180.cellLon, 1e-9)
        assertEquals(neg180, pos180)
        assertEquals(nearPos180, pos180)
        assertEquals(eastOverflow, pos180)
    }

    @Test
    fun geoBoundsContains_handlesStandardAndAntimeridianWrap() {
        val normalBounds = GeoBounds(minLat = 30.0, minLon = -125.0, maxLat = 45.0, maxLon = -110.0)
        assertTrue(normalBounds.contains(37.75, -122.4))
        assertTrue(normalBounds.contains(30.0, -125.0))
        assertFalse(normalBounds.contains(46.0, -122.4))
        assertFalse(normalBounds.contains(37.75, -100.0))
        assertFalse(normalBounds.contains(Double.NaN, -122.4))

        val antimeridianBounds = GeoBounds(minLat = -25.0, minLon = 170.0, maxLat = 25.0, maxLon = -170.0)
        assertTrue(antimeridianBounds.contains(0.0, 175.0))
        assertTrue(antimeridianBounds.contains(0.0, -175.0))
        assertTrue(antimeridianBounds.contains(0.0, -180.0))
        assertTrue(antimeridianBounds.contains(0.0, 180.0))
        assertFalse(antimeridianBounds.contains(0.0, 0.0))
        assertFalse(antimeridianBounds.contains(0.0, 169.9))
        assertFalse(antimeridianBounds.contains(0.0, -169.9))
    }

    @Test
    fun logarithmicAverageDb_computesEnergyAverageNotArithmeticMean() {
        // 60 dB and 80 dB -> 10*log10((10^6 + 10^8)/2) = 77.03291378 dB (NOT 70.0)
        val avg = NoiseAggregationEngine.logarithmicAverageDb(listOf(60.0, 80.0))
        assertNotNull(avg)
        assertEquals(77.03291378, avg!!, 1e-5)
        assertNotEquals(70.0, avg, 1.0)

        val single = NoiseAggregationEngine.logarithmicAverageDb(listOf(64.2))
        assertNotNull(single)
        assertEquals(64.2, single!!, 1e-9)

        assertNull(NoiseAggregationEngine.logarithmicAverageDb(emptyList()))
        assertNull(NoiseAggregationEngine.logarithmicAverageDb(listOf(60.0, Double.NaN)))
        assertNull(NoiseAggregationEngine.logarithmicAverageDb(listOf(Double.POSITIVE_INFINITY, 70.0)))
    }

    @Test
    fun aggregateCells_suppressesFewerThanThreeDistinctContributors() {
        val now = 1_800_000_000_000L
        val bounds = GeoBounds(-85.0, -180.0, 85.0, 180.0)

        // 1 contributor submitting 10 reports -> still suppressed
        val singleContributorReports = (1..10).map { i ->
            RawNoiseReport(
                reportId = "r-$i",
                contributorHash = hash1,
                cellLat = 37.76,
                cellLon = -122.41,
                estimatedDb = 65.0 + i * 0.1,
                weightingMode = "A",
                createdAtMs = now - i * 1_000L
            )
        }
        assertTrue(
            NoiseAggregationEngine.aggregateCells(
                singleContributorReports,
                MapTimeWindow.LIVE,
                bounds,
                now
            ).isEmpty()
        )

        // 2 distinct contributors with 5 reports each -> still suppressed
        val twoContributors = (1..5).flatMap { i ->
            listOf(
                RawNoiseReport("r-a-$i", hash1, 37.76, -122.41, 60.0, "A", now - i * 1_000L),
                RawNoiseReport("r-b-$i", hash2, 37.76, -122.41, 80.0, "A", now - i * 1_000L)
            )
        }
        assertTrue(
            NoiseAggregationEngine.aggregateCells(
                twoContributors,
                MapTimeWindow.LIVE,
                bounds,
                now
            ).isEmpty()
        )

        // 3 distinct contributors -> revealed with logarithmic energy average
        val threeContributors = listOf(
            RawNoiseReport("r1", hash1, 37.76, -122.41, 60.0, "A", now - 3_000L, "San Francisco"),
            RawNoiseReport("r2", hash2, 37.75, -122.40, 80.0, "Z", now - 2_000L, null),
            RawNoiseReport("r3", hash3, 37.74, -122.39, 70.0, "A", now - 1_000L, null)
        )
        val cells = NoiseAggregationEngine.aggregateCells(
            threeContributors,
            MapTimeWindow.LIVE,
            bounds,
            now
        )
        assertEquals(1, cells.size)
        val cell = cells.first()
        assertEquals("g_755_-2448", cell.cellId)
        assertEquals(3, cell.contributorCount)
        assertEquals(3, cell.reportCount)
        assertEquals("San Francisco", cell.areaLabel)
        assertEquals(now - 1_000L, cell.updatedAtMs)
        val expectedEnergyAvg = NoiseAggregationEngine.logarithmicAverageDb(listOf(60.0, 80.0, 70.0))!!
        assertEquals(expectedEnergyAvg, cell.avgDb, 1e-6)
    }

    @Test
    fun aggregateCells_filtersByTimeWindowBoundaries() {
        val now = 1_800_000_000_000L
        val bounds = GeoBounds(-85.0, -180.0, 85.0, 180.0)

        // Cell 1: Live (within 15m)
        val liveReports = listOf(
            RawNoiseReport("l1", hash1, 40.70, -74.00, 70.0, "A", now - 15 * 60_000L), // exact boundary
            RawNoiseReport("l2", hash2, 40.70, -74.00, 70.0, "A", now - 5 * 60_000L),
            RawNoiseReport("l3", hash3, 40.70, -74.00, 70.0, "A", now - 1_000L)
        )
        // Cell 2: 30m ago (outside Live 15m, inside 1h)
        val oneHourReports = listOf(
            RawNoiseReport("h1", hash1, 51.50, -0.10, 65.0, "A", now - 30 * 60_000L),
            RawNoiseReport("h2", hash2, 51.50, -0.10, 65.0, "A", now - 25 * 60_000L),
            RawNoiseReport("h3", hash3, 51.50, -0.10, 65.0, "A", now - 15 * 60_000L - 1L)
        )
        // Cell 3: 5h ago (outside 1h, inside 24h)
        val dayReports = listOf(
            RawNoiseReport("d1", hash1, 48.85, 2.35, 62.0, "A", now - 5 * 3_600_000L),
            RawNoiseReport("d2", hash2, 48.85, 2.35, 62.0, "A", now - 4 * 3_600_000L),
            RawNoiseReport("d3", hash3, 48.85, 2.35, 62.0, "A", now - 3_600_000L - 1L)
        )
        // Cell 4: 3d ago (outside 24h, inside 7d)
        val weekReports = listOf(
            RawNoiseReport("w1", hash1, 35.65, 139.75, 72.0, "A", now - 3 * 86_400_000L),
            RawNoiseReport("w2", hash2, 35.65, 139.75, 72.0, "A", now - 2 * 86_400_000L),
            RawNoiseReport("w3", hash3, 35.65, 139.75, 72.0, "A", now - 86_400_000L - 1L)
        )
        // Cell 5: 8d ago (expired beyond 7d) + future >2m report
        val expiredReports = listOf(
            RawNoiseReport("e1", hash1, 1.35, 103.80, 60.0, "A", now - 7 * 86_400_000L - 1L),
            RawNoiseReport("e2", hash2, 1.35, 103.80, 60.0, "A", now - 8 * 86_400_000L),
            RawNoiseReport("e3", hash3, 1.35, 103.80, 60.0, "A", now - 8 * 86_400_000L),
            RawNoiseReport("e4", hash4, 1.35, 103.80, 60.0, "A", now + 2 * 60_000L + 1L)
        )

        val all = liveReports + oneHourReports + dayReports + weekReports + expiredReports

        assertEquals(1, NoiseAggregationEngine.aggregateCells(all, MapTimeWindow.LIVE, bounds, now).size)
        assertEquals(2, NoiseAggregationEngine.aggregateCells(all, MapTimeWindow.ONE_HOUR, bounds, now).size)
        assertEquals(3, NoiseAggregationEngine.aggregateCells(all, MapTimeWindow.TWENTY_FOUR_HOURS, bounds, now).size)
        assertEquals(4, NoiseAggregationEngine.aggregateCells(all, MapTimeWindow.SEVEN_DAYS, bounds, now).size)
    }

    @Test
    fun validateSubmission_enforcesDbBoundsHashWeightingTimestampsAndJson() {
        val now = NoiseAggregationEngine.parseIso8601Millis("2026-12-26T14:00:00.000Z")!!
        val valid = NoiseReportSubmission(
            contributorHash = hash1,
            coarseLat = 37.75,
            coarseLon = -122.40,
            estimatedDb = 64.5,
            weightingMode = "A",
            clientMeasuredAtIso = "2026-12-26T13:59:30Z",
            appVersion = "1.4.50",
            qualityMetaJson = """{"calibrated":false,"response_speed":"FAST","sample_count":12,"duration_s":5,"android_sdk":37}"""
        )

        assertNull(NoiseAggregationEngine.validateSubmission(valid, now))
        assertNull(NoiseAggregationEngine.validateSubmission(valid.copy(estimatedDb = 15.0, weightingMode = "Z"), now))
        assertNull(NoiseAggregationEngine.validateSubmission(valid.copy(estimatedDb = 140.0), now))
        assertNull(NoiseAggregationEngine.validateSubmission(valid.copy(clientMeasuredAtIso = "2026-12-26T14:00:00+00:00"), now))

        // Invalid dB values
        assertNotNull(NoiseAggregationEngine.validateSubmission(valid.copy(estimatedDb = Double.NaN), now))
        assertNotNull(NoiseAggregationEngine.validateSubmission(valid.copy(estimatedDb = Double.POSITIVE_INFINITY), now))
        assertNotNull(NoiseAggregationEngine.validateSubmission(valid.copy(estimatedDb = 14.9), now))
        assertNotNull(NoiseAggregationEngine.validateSubmission(valid.copy(estimatedDb = 140.1), now))

        // Invalid coords
        assertNotNull(NoiseAggregationEngine.validateSubmission(valid.copy(coarseLat = Double.NaN), now))
        assertNotNull(NoiseAggregationEngine.validateSubmission(valid.copy(coarseLon = Double.NEGATIVE_INFINITY), now))

        // Invalid contributor hash
        assertNotNull(NoiseAggregationEngine.validateSubmission(valid.copy(contributorHash = "short"), now))
        assertNotNull(NoiseAggregationEngine.validateSubmission(valid.copy(contributorHash = "A".repeat(64)), now))
        assertNotNull(NoiseAggregationEngine.validateSubmission(valid.copy(contributorHash = "g".repeat(64)), now))

        // Invalid weighting
        assertNotNull(NoiseAggregationEngine.validateSubmission(valid.copy(weightingMode = "C"), now))
        assertNotNull(NoiseAggregationEngine.validateSubmission(valid.copy(weightingMode = ""), now))

        // Stale (>10m) and future (>2m) timestamps
        assertNotNull(NoiseAggregationEngine.validateSubmission(valid.copy(clientMeasuredAtIso = "2026-12-26T13:49:59Z"), now))
        assertNotNull(NoiseAggregationEngine.validateSubmission(valid.copy(clientMeasuredAtIso = "2026-12-26T14:02:01Z"), now))
        assertNotNull(NoiseAggregationEngine.validateSubmission(valid.copy(clientMeasuredAtIso = "not-a-timestamp"), now))

        // Invalid quality metadata JSON
        assertNotNull(NoiseAggregationEngine.validateSubmission(valid.copy(qualityMetaJson = "not-json"), now))
    }

    @Test
    fun contributorIdentityPolicy_isDeterministicWithinWeekAndRotatesWeekly() {
        val salt1 = ContributorIdentityPolicy.generateSalt()
        val salt2 = ContributorIdentityPolicy.generateSalt()

        assertTrue(hex64Regex.matches(salt1))
        assertTrue(hex64Regex.matches(salt2))
        assertNotEquals(salt1, salt2)

        val dayMs = 86_400_000L
        val weekStartMs = 2_900L * 7L * dayMs
        val sameWeekLaterMs = weekStartMs + 6L * dayMs + 3_600_000L
        val nextWeekMs = weekStartMs + 7L * dayMs

        val bucket1 = ContributorIdentityPolicy.currentWeekBucket(weekStartMs)
        val bucket1Later = ContributorIdentityPolicy.currentWeekBucket(sameWeekLaterMs)
        val bucket2 = ContributorIdentityPolicy.currentWeekBucket(nextWeekMs)

        assertEquals(bucket1, bucket1Later)
        assertEquals(bucket1 + 1L, bucket2)

        val hashWeek1A = ContributorIdentityPolicy.computeContributorHash(salt1, bucket1)
        val hashWeek1B = ContributorIdentityPolicy.computeContributorHash(salt1, bucket1Later)
        val hashWeek2 = ContributorIdentityPolicy.computeContributorHash(salt1, bucket2)
        val hashDifferentSalt = ContributorIdentityPolicy.computeContributorHash(salt2, bucket1)

        assertTrue(hex64Regex.matches(hashWeek1A))
        assertEquals(hashWeek1A, hashWeek1B)
        assertNotEquals(hashWeek1A, hashWeek2)
        assertNotEquals(hashWeek1A, hashDifferentSalt)
    }
}
