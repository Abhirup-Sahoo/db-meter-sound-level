package com.ninemoonsmusic.dbmeter.data.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.ninemoonsmusic.dbmeter.BuildConfig
import com.ninemoonsmusic.dbmeter.domain.export.SessionExportPayload
import com.ninemoonsmusic.dbmeter.domain.model.MeasurementSample
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

data class PdfReportPlan(
    val totalPages: Int,
    val chartSamples: List<MeasurementSample>,
    val tableChunks: List<List<MeasurementSample>>
)

/**
 * Generates clean multi-page A4 acoustic session PDF reports via native [PdfDocument]
 * and writes them solely to user-selected Storage Access Framework URIs.
 */
object PdfReportGenerator {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_H = 38f
    private const val MARGIN_BOTTOM = 42f
    private const val ROWS_PER_TABLE_PAGE = 32
    private const val MAX_CHART_POINTS = 180
    private const val MAX_PDF_TABLE_ROWS = 640

    fun buildPaginationPlan(samples: List<MeasurementSample>): PdfReportPlan {
        val valid = samples.filter { it.db.isFinite() && it.sampleIntervalMs > 0L }
        val chartPoints = downsampleForChart(valid, MAX_CHART_POINTS)
        val tableSamples = downsampleForTable(valid, MAX_PDF_TABLE_ROWS)
        val chunks = if (tableSamples.isEmpty()) {
            emptyList()
        } else {
            tableSamples.chunked(ROWS_PER_TABLE_PAGE)
        }
        val totalPages = 1 + chunks.size
        return PdfReportPlan(
            totalPages = totalPages,
            chartSamples = chartPoints,
            tableChunks = chunks
        )
    }

    fun downsampleForChart(
        samples: List<MeasurementSample>,
        maxPoints: Int = MAX_CHART_POINTS
    ): List<MeasurementSample> {
        if (samples.size <= maxPoints || maxPoints <= 1) return samples
        val result = ArrayList<MeasurementSample>(maxPoints)
        val step = (samples.size - 1).toDouble() / (maxPoints - 1).toDouble()
        for (i in 0 until maxPoints) {
            val idx = (i * step).toInt().coerceIn(0, samples.lastIndex)
            result.add(samples[idx])
        }
        return result
    }

    private fun downsampleForTable(
        samples: List<MeasurementSample>,
        maxRows: Int
    ): List<MeasurementSample> {
        if (samples.size <= maxRows) return samples
        val stride = ceil(samples.size.toDouble() / maxRows.toDouble()).toInt().coerceAtLeast(1)
        val result = ArrayList<MeasurementSample>(maxRows)
        var i = 0
        while (i < samples.size) {
            result.add(samples[i])
            i += stride
        }
        return result
    }

    fun sanitizeSuggestedFileName(rawName: String, extension: String): String {
        val base = rawName.trim()
            .replace(Regex("[^a-zA-Z0-9._-]+"), "_")
            .trim('_')
            .ifBlank { "dB_Meter_Session" }
        return "$base.$extension"
    }

    suspend fun exportPdfToUri(
        context: Context,
        uri: Uri,
        payload: SessionExportPayload
    ): Result<Int> = withContext(Dispatchers.IO) {
        val document = PdfDocument()
        try {
            val plan = buildPaginationPlan(payload.samples)
            val paints = PdfPaints()

            // Page 1: Executive Summary + Metadata + Acoustic Graph + Disclaimer
            val page1Info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
            val page1 = document.startPage(page1Info)
            drawSummaryPage(page1.canvas, payload, plan, paints)
            drawPageFooter(page1.canvas, 1, plan.totalPages, paints)
            document.finishPage(page1)

            // Pages 2..N: Paginated Measurement Timeline Records
            plan.tableChunks.forEachIndexed { idx, chunk ->
                val pageNumber = idx + 2
                val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                val page = document.startPage(info)
                drawTablePage(page.canvas, payload, chunk, idx * ROWS_PER_TABLE_PAGE, paints)
                drawPageFooter(page.canvas, pageNumber, plan.totalPages, paints)
                document.finishPage(page)
            }

            val stream = context.contentResolver.openOutputStream(uri, "wt")
                ?: return@withContext Result.failure(IllegalStateException("Unable to open PDF destination URI."))
            stream.use { out ->
                document.writeTo(out)
                out.flush()
            }
            Result.success(plan.totalPages)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            document.close()
        }
    }

    private fun drawSummaryPage(
        canvas: Canvas,
        payload: SessionExportPayload,
        plan: PdfReportPlan,
        p: PdfPaints
    ) {
        canvas.drawColor(Color.WHITE)

        // Header brand bar (restrained dark navy-cyan palette — no GPU blur shaders)
        canvas.drawRoundRect(
            RectF(MARGIN_H, 28f, PAGE_WIDTH - MARGIN_H, 92f),
            12f,
            12f,
            p.headerFill
        )
        canvas.drawText("dB Meter – Sound Level", MARGIN_H + 16f, 54f, p.headerTitle)
        canvas.drawText("Acoustic Measurement & Exposure Report", MARGIN_H + 16f, 75f, p.headerSub)
        canvas.drawText("v${BuildConfig.VERSION_NAME}", PAGE_WIDTH - MARGIN_H - 16f, 54f, p.headerVersionRight)

        // Session Title & Date
        var y = 118f
        canvas.drawText(payload.sessionName, MARGIN_H, y, p.sectionTitle)
        y += 16f
        canvas.drawText(
            "Recorded: ${payload.formattedDateTime}   •   Duration: ${formatDuration(payload.durationSeconds)}",
            MARGIN_H,
            y,
            p.mutedText
        )
        y += 18f

        // 8 Summary Metric Cards (2 rows x 4 columns)
        val colGap = 8f
        val contentWidth = PAGE_WIDTH - MARGIN_H * 2
        val cardW = (contentWidth - colGap * 3) / 4f
        val cardH = 54f

        val metrics = listOf(
            MetricTile("Est. LAeq / Leq", fmtDb(payload.laeqDb), p.accentCyan),
            MetricTile("Lmax", fmtDb(payload.lmaxDb), Color.rgb(217, 119, 6)),
            MetricTile("Lmin", fmtDb(payload.lminDb), Color.rgb(16, 185, 129)),
            MetricTile("Average", fmtDb(payload.averageDb), p.accentBlue),
            MetricTile("L10 (10%)", fmtDb(payload.l10Db), Color.rgb(239, 68, 68)),
            MetricTile("L50 (Median)", fmtDb(payload.l50Db), p.accentCyan),
            MetricTile("L90 (Floor)", fmtDb(payload.l90Db), Color.rgb(16, 185, 129)),
            MetricTile("Peak (Inst.)", fmtDb(payload.peakDb), Color.rgb(217, 119, 6))
        )

        for (row in 0..1) {
            for (col in 0..3) {
                val item = metrics[row * 4 + col]
                val left = MARGIN_H + col * (cardW + colGap)
                val top = y + row * (cardH + colGap)
                val rect = RectF(left, top, left + cardW, top + cardH)
                canvas.drawRoundRect(rect, 8f, 8f, p.cardFill)
                canvas.drawRoundRect(rect, 8f, 8f, p.cardBorder)
                canvas.drawText(item.label, left + 10f, top + 18f, p.cardLabel)
                p.cardValue.color = item.color
                canvas.drawText(item.value, left + 10f, top + 40f, p.cardValue)
            }
        }
        y += cardH * 2 + colGap + 20f

        // Environment & Calibration Metadata Table
        canvas.drawText("Measurement Configuration & Device Context", MARGIN_H, y, p.subHeading)
        y += 10f
        val metaRect = RectF(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + 108f)
        canvas.drawRoundRect(metaRect, 8f, 8f, p.cardFill)
        canvas.drawRoundRect(metaRect, 8f, 8f, p.cardBorder)

        val col1X = MARGIN_H + 12f
        val col2X = MARGIN_H + contentWidth * 0.52f
        val rows = listOf(
            "Calibration Offset: ${String.format(Locale.US, "%+.1f dB", payload.calibrationOffsetDb)}" to
                "Device Model: ${payload.deviceModel}",
            "Response Mode: ${payload.responseSpeedLabel}" to
                "Android Version: ${payload.androidVersion}",
            "Weighting Mode: ${payload.weightingModeLabel}" to
                "Sample Count: ${payload.sampleCount}",
            "Data Type: ${if (payload.isLegacySummaryOnly) "Summary Only" else "Time-Series + Summary"}" to
                "Notes: ${payload.notes.ifBlank { "None" }.take(38)}"
        )
        var my = y + 22f
        for ((leftText, rightText) in rows) {
            canvas.drawText(leftText, col1X, my, p.metaText)
            canvas.drawText(rightText, col2X, my, p.metaText)
            my += 22f
        }
        y += 126f

        // Waveform Graph Section
        canvas.drawText("Sound Exposure Timeline", MARGIN_H, y, p.subHeading)
        y += 10f
        val chartHeight = 205f
        val chartRect = RectF(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + chartHeight)
        canvas.drawRoundRect(chartRect, 8f, 8f, p.cardFill)
        canvas.drawRoundRect(chartRect, 8f, 8f, p.cardBorder)
        drawMeasurementChart(canvas, chartRect, plan.chartSamples, payload.laeqDb, p)
        y += chartHeight + 22f

        // Disclaimer Section
        canvas.drawText("Measurement Limitations & Privacy Notice", MARGIN_H, y, p.subHeading)
        y += 14f
        val disclaimerLines = listOf(
            "• Smartphone microphones vary across hardware models and incorporate Automatic Gain Control (AGC) tuned for speech.",
            "• Reported decibel values are uncertified acoustic estimates unless calibrated directly against a reference Class 1/2 instrument.",
            "• Raw microphone PCM buffers are processed strictly in volatile RAM and are never recorded or included in exports."
        )
        for (line in disclaimerLines) {
            canvas.drawText(line, MARGIN_H, y, p.disclaimerText)
            y += 13f
        }
    }

    private fun drawMeasurementChart(
        canvas: Canvas,
        box: RectF,
        samples: List<MeasurementSample>,
        laeqDb: Float?,
        p: PdfPaints
    ) {
        val padL = box.left + 40f
        val padR = box.right - 14f
        val padT = box.top + 16f
        val padB = box.bottom - 22f
        val w = (padR - padL).coerceAtLeast(1f)
        val h = (padB - padT).coerceAtLeast(1f)
        val yMin = 20f
        val yMax = 120f

        fun dbToY(db: Float): Float {
            val clamped = db.coerceIn(yMin, yMax)
            return padT + h * (1f - (clamped - yMin) / (yMax - yMin))
        }

        var step = 20f
        while (step <= 120f) {
            val yy = dbToY(step)
            canvas.drawLine(padL, yy, padR, yy, p.gridLine)
            canvas.drawText("${step.toInt()} dB", padL - 6f, yy + 3f, p.chartAxisLabel)
            step += 20f
        }

        if (samples.size < 2) {
            canvas.drawText(
                "No time-series waveform samples available for this session.",
                box.centerX(),
                box.centerY(),
                p.chartEmptyLabel
            )
            return
        }

        laeqDb?.takeIf { it.isFinite() }?.let { leq ->
            val ly = dbToY(leq)
            canvas.drawLine(padL, ly, padR, ly, p.leqDashedLine)
            canvas.drawText(
                String.format(Locale.US, "LAeq %.1f", leq),
                padR - 4f,
                (ly - 4f).coerceAtLeast(padT + 8f),
                p.leqLabel
            )
        }

        val linePath = Path()
        val fillPath = Path()
        val stepX = w / (samples.size - 1).toFloat()
        val firstY = dbToY(samples[0].db)
        linePath.moveTo(padL, firstY)
        fillPath.moveTo(padL, padB)
        fillPath.lineTo(padL, firstY)

        var lastX = padL
        for (i in 1 until samples.size) {
            lastX = padL + i * stepX
            val yy = dbToY(samples[i].db)
            linePath.lineTo(lastX, yy)
            fillPath.lineTo(lastX, yy)
        }
        fillPath.lineTo(lastX, padB)
        fillPath.close()

        canvas.drawPath(fillPath, p.chartFill)
        canvas.drawPath(linePath, p.chartStroke)
    }

    private fun drawTablePage(
        canvas: Canvas,
        payload: SessionExportPayload,
        rows: List<MeasurementSample>,
        startIndex: Int,
        p: PdfPaints
    ) {
        canvas.drawColor(Color.WHITE)
        canvas.drawText("${payload.sessionName} — Recorded Samples", MARGIN_H, 42f, p.sectionTitle)
        canvas.drawText(
            "Showing sample rows ${startIndex + 1} – ${startIndex + rows.size} (Weighting: ${payload.weightingModeCode})",
            MARGIN_H,
            58f,
            p.mutedText
        )

        var y = 84f
        val colsX = floatArrayOf(MARGIN_H, MARGIN_H + 148f, MARGIN_H + 235f, MARGIN_H + 318f, MARGIN_H + 412f)
        canvas.drawRoundRect(RectF(MARGIN_H, y - 14f, PAGE_WIDTH - MARGIN_H, y + 8f), 4f, 4f, p.headerFill)
        canvas.drawText("Timestamp", colsX[0] + 4f, y, p.tableHeader)
        canvas.drawText("Elapsed (s)", colsX[1], y, p.tableHeader)
        canvas.drawText("Est. dB", colsX[2], y, p.tableHeader)
        canvas.drawText("Cal Offset", colsX[3], y, p.tableHeader)
        canvas.drawText("Interval (ms)", colsX[4], y, p.tableHeader)
        y += 22f

        val tsFmt = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
        for ((idx, sample) in rows.withIndex()) {
            if (idx % 2 == 1) {
                canvas.drawRect(RectF(MARGIN_H, y - 12f, PAGE_WIDTH - MARGIN_H, y + 6f), p.cardFill)
            }
            canvas.drawText(tsFmt.format(Date(sample.timestampMs)), colsX[0] + 4f, y, p.tableCell)
            canvas.drawText(String.format(Locale.US, "%.1f", sample.elapsedTimeMs / 1000f), colsX[1], y, p.tableCell)
            canvas.drawText(String.format(Locale.US, "%.2f dB", sample.db), colsX[2], y, p.tableCell)
            canvas.drawText(String.format(Locale.US, "%+.1f dB", sample.calibrationOffset), colsX[3], y, p.tableCell)
            canvas.drawText("${sample.sampleIntervalMs}", colsX[4], y, p.tableCell)
            y += 21f
        }
    }

    private fun drawPageFooter(canvas: Canvas, pageNum: Int, totalPages: Int, p: PdfPaints) {
        val y = PAGE_HEIGHT - 22f
        canvas.drawLine(MARGIN_H, y - 12f, PAGE_WIDTH - MARGIN_H, y - 12f, p.gridLine)
        canvas.drawText("dB Meter – Sound Level (com.ninemoonsmusic.dbmeter)", MARGIN_H, y, p.disclaimerText)
        canvas.drawText("Page $pageNum of $totalPages", PAGE_WIDTH - MARGIN_H, y, p.footerRight)
    }

    private fun fmtDb(value: Float?): String =
        if (value == null || !value.isFinite()) "-- dB" else String.format(Locale.US, "%.1f dB", value)

    private fun formatDuration(seconds: Long): String {
        val s = seconds.coerceAtLeast(0L)
        return String.format(Locale.US, "%02d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60)
    }

    private data class MetricTile(val label: String, val value: String, val color: Int)

    private class PdfPaints {
        val accentCyan = Color.rgb(0, 155, 180)
        val accentBlue = Color.rgb(30, 100, 195)
        val headerFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(15, 25, 42) }
        val headerTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 17f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(175, 225, 238); textSize = 10.5f
        }
        val headerVersionRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(0, 212, 235); textSize = 11f; textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val sectionTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42); textSize = 14.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subHeading = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59); textSize = 11.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedText = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(100, 116, 139); textSize = 10f }
        val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(245, 248, 252) }
        val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(218, 226, 236); style = Paint.Style.STROKE; strokeWidth = 1f
        }
        val cardLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(100, 116, 139); textSize = 9f }
        val cardValue = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42); textSize = 14f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val metaText = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(51, 65, 85); textSize = 9.5f }
        val disclaimerText = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(100, 116, 139); textSize = 8.2f }
        val footerRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139); textSize = 8.5f; textAlign = Paint.Align.RIGHT
        }
        val gridLine = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(220, 228, 236); strokeWidth = 0.8f }
        val chartAxisLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139); textSize = 8f; textAlign = Paint.Align.RIGHT
        }
        val chartEmptyLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139); textSize = 10f; textAlign = Paint.Align.CENTER
        }
        val chartFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(46, 0, 180, 216); style = Paint.Style.FILL
        }
        val chartStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentCyan; style = Paint.Style.STROKE; strokeWidth = 2f
        }
        val leqDashedLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(217, 119, 6); strokeWidth = 1.2f
            pathEffect = DashPathEffect(floatArrayOf(5f, 4f), 0f)
        }
        val leqLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(180, 83, 9); textSize = 8.5f; textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val tableHeader = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 9.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val tableCell = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(30, 41, 59); textSize = 9.2f }
    }
}
