package com.ninemoonsmusic.dbmeter

import com.ninemoonsmusic.dbmeter.data.export.CsvExportManager
import com.ninemoonsmusic.dbmeter.data.export.PdfReportGenerator
import com.ninemoonsmusic.dbmeter.domain.export.SessionExportPayload
import com.ninemoonsmusic.dbmeter.domain.model.MeasurementSample
import com.ninemoonsmusic.dbmeter.domain.model.SavedSession
import org.junit.Assert.*
import org.junit.Test

class CsvAndPdfExportTest {

    @Test
    fun csvEscape_quotesCommasQuotesNewlinesAndUtf8Cleanly() {
        assertEquals("plain", CsvExportManager.escapeCsv("plain"))
        assertEquals("\"Cafe, Hall\"", CsvExportManager.escapeCsv("Cafe, Hall"))
        assertEquals("\"Say \"\"Hi\"\"\"", CsvExportManager.escapeCsv("Say \"Hi\""))
        assertEquals("\"Line1\nLine2\"", CsvExportManager.escapeCsv("Line1\nLine2"))
        assertEquals("Studio – North", CsvExportManager.escapeCsv("Studio – North"))
    }

    @Test
    fun csvEscape_neutralizesSpreadsheetFormulaInjection() {
        assertEquals("'=SUM(A1:A2)", CsvExportManager.escapeCsv("=SUM(A1:A2)"))
        assertEquals("'+cmd|' /C calc'!A0", CsvExportManager.escapeCsv("+cmd|' /C calc'!A0"))
        assertEquals("'-2+3", CsvExportManager.escapeCsv("-2+3"))
        assertEquals("\"'@IMPORTXML(\"\"https://evil\"\")\"", CsvExportManager.escapeCsv("@IMPORTXML(\"https://evil\")"))
        assertEquals("'\tTAB", CsvExportManager.escapeCsv("\tTAB"))
    }

    @Test
    fun formatIsoTimestamp_outputsUtcIso8601() {
        val iso = CsvExportManager.formatIsoTimestamp(0L)
        assertEquals("1970-01-01T00:00:00.000Z", iso)
    }

    @Test
    fun writeDetailedSessionCsv_handlesLegacyEmptySessionWithoutFakeLaeq() {
        val legacyPayload = SessionExportPayload(
            sessionId = "legacy-1",
            sessionName = "Legacy Office",
            timestampMs = 1_700_000_000_000L,
            formattedDateTime = "2023-11-14 22:13:20",
            durationSeconds = 95L,
            laeqDb = null,
            lmaxDb = 67.1f,
            lminDb = 41.2f,
            l10Db = null,
            l50Db = null,
            l90Db = null,
            averageDb = 53.6f,
            peakDb = null,
            calibrationOffsetDb = 0.0f,
            responseSpeedLabel = "N/A",
            weightingModeLabel = "Z-Weighting (Unweighted RMS)",
            weightingModeCode = "Z",
            sampleCount = 0,
            deviceModel = "Test Device",
            androidVersion = "Android 15 (API 35)",
            notes = "",
            isLegacySummaryOnly = true,
            samples = emptyList()
        )
        val out = StringBuilder()
        val rows = CsvExportManager.writeDetailedSessionCsv(legacyPayload, out)
        val text = out.toString()

        assertEquals(0, rows)
        assertTrue(text.contains("# Estimated LAeq (dB): N/A"))
        assertTrue(text.contains(CsvExportManager.DETAILED_CSV_HEADER))
    }

    @Test
    fun writeDetailedSessionCsv_streams10000RowsCleanly() {
        val samples = List(10_000) { i ->
            MeasurementSample(
                timestampMs = 1_700_000_000_000L + i * 200L,
                elapsedTimeMs = i * 200L,
                db = 50.0f + (i % 30),
                sampleIntervalMs = 200L,
                calibrationOffset = 2.5f,
                responseSpeedName = "Fast",
                weightingModeCode = "A"
            )
        }
        val payload = SessionExportPayload(
            sessionId = "live-10k",
            sessionName = "Large Run",
            timestampMs = 1_700_000_000_000L,
            formattedDateTime = "2023-11-14 22:13:20",
            durationSeconds = 2000L,
            laeqDb = 71.2f,
            lmaxDb = 79.0f,
            lminDb = 50.0f,
            l10Db = 76.0f,
            l50Db = 64.0f,
            l90Db = 53.0f,
            averageDb = 64.5f,
            peakDb = 79.0f,
            calibrationOffsetDb = 2.5f,
            responseSpeedLabel = "Fast",
            weightingModeLabel = "A-Weighting (dBA)",
            weightingModeCode = "A",
            sampleCount = 10_000,
            deviceModel = "Test Device",
            androidVersion = "Android 15 (API 35)",
            notes = "Stress check",
            isLegacySummaryOnly = false,
            samples = samples
        )
        val out = StringBuilder()
        val rows = CsvExportManager.writeDetailedSessionCsv(payload, out)
        assertEquals(10_000, rows)
        assertEquals(10_000 + 8 + 1, out.toString().trimEnd().lines().size)
    }

    @Test
    fun writeSessionSummaryCsv_writesCorrectColumns() {
        val session = SavedSession(
            id = "s1",
            name = "Cafeteria, Lunch",
            timestampMs = 1_700_000_000_000L,
            durationSeconds = 60L,
            minDb = 50f,
            avgDb = 62f,
            maxDb = 78f,
            notes = "Peak \"crowd\"",
            laeqDb = 65.4f,
            l10Db = 72.0f,
            l50Db = 61.5f,
            l90Db = 54.0f,
            peakDb = 78.0f,
            sampleCount = 300,
            calibrationOffsetDb = 0f,
            responseSpeedName = "Slow",
            weightingModeCode = "A",
            hasTimeSeries = true
        )
        val out = StringBuilder()
        val count = CsvExportManager.writeSessionSummaryCsv(listOf(session), out)
        assertEquals(1, count)
        val lines = out.toString().trimEnd().lines()
        assertEquals(CsvExportManager.SUMMARY_CSV_HEADER, lines[0])
        assertTrue(lines[1].contains("\"Cafeteria, Lunch\""))
        assertTrue(lines[1].contains("\"Peak \"\"crowd\"\"\""))
    }

    @Test
    fun pdfPaginationPlan_andFilenameSanitization() {
        val emptyPlan = PdfReportGenerator.buildPaginationPlan(emptyList())
        assertEquals(1, emptyPlan.totalPages)
        assertTrue(emptyPlan.tableChunks.isEmpty())

        val samples80 = List(80) { i ->
            MeasurementSample(i * 200L, i * 200L, 55.0f, 200L, 0f, "Fast", "Z")
        }
        val plan80 = PdfReportGenerator.buildPaginationPlan(samples80)
        // 1 summary page + ceil(80 / 32) = 3 table pages -> 4 total
        assertEquals(4, plan80.totalPages)
        assertEquals(80, plan80.chartSamples.size)

        val samples1000 = List(1000) { i ->
            MeasurementSample(i * 200L, i * 200L, 60.0f, 200L, 0f, "Fast", "Z")
        }
        val plan1000 = PdfReportGenerator.buildPaginationPlan(samples1000)
        assertTrue(plan1000.chartSamples.size <= 180)
        // ceil(1000 / 640) = stride 2 -> 500 downsampled rows -> ceil(500 / 32) = 16 table pages + 1 summary = 17 pages
        assertEquals(500, plan1000.tableChunks.sumOf { it.size })
        assertEquals(17, plan1000.totalPages)

        assertEquals("Cafe_Hall_1.pdf", PdfReportGenerator.sanitizeSuggestedFileName("Cafe / Hall #1", "pdf"))
        assertEquals("dB_Meter_Session.csv", PdfReportGenerator.sanitizeSuggestedFileName("   ", "csv"))
    }
}
