package com.ninemoonsmusic.dbmeter.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.ninemoonsmusic.dbmeter.MainActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Jetpack Glance home screen widget for dB Meter – Sound Level.
 *
 * Displays latest stored measurement snapshot in Small, Medium, and Large responsive layouts,
 * enforces user privacy hiding when configured, and launches visible MainActivity flows safely.
 */
class SoundMeterWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(
            SoundWidgetContract.SMALL_SIZE,
            SoundWidgetContract.MEDIUM_SIZE,
            SoundWidgetContract.LARGE_SIZE
        )
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repository = SoundWidgetRepository(context)
        val state = repository.getState()

        provideContent {
            val size = LocalSize.current
            val tier = SoundWidgetContract.resolveSizeTier(size)
            SoundMeterWidgetContent(
                context = context,
                state = state,
                tier = tier
            )
        }
    }
}

@Composable
private fun SoundMeterWidgetContent(
    context: Context,
    state: SoundWidgetState,
    tier: WidgetSizeTier
) {
    val locale = LocalLocale.current.platformLocale
    val openMeterIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(SoundWidgetContract.EXTRA_WIDGET_ACTION, SoundWidgetContract.ACTION_OPEN_METER)
    }
    val startMeasureIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(SoundWidgetContract.EXTRA_WIDGET_ACTION, SoundWidgetContract.ACTION_START_MEASURE)
    }
    val openAnalyticsIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(SoundWidgetContract.EXTRA_WIDGET_ACTION, SoundWidgetContract.ACTION_OPEN_ANALYTICS)
    }

    val surfaceColor = ColorProvider(Color(0xFF0E1726))
    val panelColor = ColorProvider(Color(0xFF16243A))
    val primaryText = ColorProvider(Color(0xFFF1F5F9))
    val secondaryText = ColorProvider(Color(0xFF94A3B8))
    val cyanAccent = ColorProvider(Color(0xFF00D4EB))
    val statusAccent = ColorProvider(resolveStatusColor(state))

    val dbHeadline = when {
        state.hideMeasurements -> "Hidden"
        state.meterStatus == "PERMISSION_REQUIRED" -> "Mic Needed"
        state.lastUpdatedMs == 0L && state.latestDb <= 0f -> "--"
        else -> String.format(Locale.US, "%.1f", state.latestDb)
    }
    val statusLabel = when {
        state.hideMeasurements -> "Privacy Mode"
        state.meterStatus == "PERMISSION_REQUIRED" -> "Grant Mic Access"
        state.meterStatus == "RUNNING" -> "Measuring • ${state.categoryTitle}"
        state.meterStatus == "PAUSED" -> "Paused • ${state.categoryTitle}"
        else -> state.categoryTitle
    }
    val timestampLabel = if (state.lastUpdatedMs > 0L && !state.hideMeasurements) {
        SimpleDateFormat("HH:mm", locale).format(Date(state.lastUpdatedMs))
    } else if (state.hideMeasurements) {
        "Readings masked"
    } else {
        "Tap to start"
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(surfaceColor)
            .cornerRadius(22.dp)
            .padding(14.dp)
            .clickable(actionStartActivity(openMeterIntent)),
        verticalAlignment = Alignment.Top
    ) {
        // Header Row
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            horizontalAlignment = Alignment.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "dB Meter",
                style = TextStyle(
                    color = cyanAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Text(
                text = timestampLabel,
                style = TextStyle(
                    color = secondaryText,
                    fontSize = 10.sp
                )
            )
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        // Main dB Readout
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = dbHeadline,
                style = TextStyle(
                    color = primaryText,
                    fontSize = if (tier == WidgetSizeTier.SMALL) 24.sp else 28.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            if (!state.hideMeasurements && state.meterStatus != "PERMISSION_REQUIRED") {
                Spacer(modifier = GlanceModifier.width(4.dp))
                Text(
                    text = if (state.weightingModeCode == "A") "dBA" else "dB",
                    style = TextStyle(
                        color = secondaryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(2.dp))
        Text(
            text = statusLabel,
            style = TextStyle(
                color = statusAccent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            ),
            maxLines = 1
        )

        if (tier != WidgetSizeTier.SMALL) {
            Spacer(modifier = GlanceModifier.height(8.dp))
            if (!state.hideMeasurements && state.trendPoints.isNotEmpty()) {
                WidgetMiniTrendBars(
                    points = state.trendPoints.takeLast(if (tier == WidgetSizeTier.LARGE) 16 else 10),
                    barColor = cyanAccent,
                    trackColor = panelColor
                )
            }
        }

        if (tier == WidgetSizeTier.LARGE) {
            Spacer(modifier = GlanceModifier.height(8.dp))
            Row(modifier = GlanceModifier.fillMaxWidth()) {
                WidgetStatPill("MIN", formatMiniDb(state.minDb, state.hideMeasurements), panelColor, secondaryText, primaryText, GlanceModifier.defaultWeight())
                Spacer(modifier = GlanceModifier.width(6.dp))
                WidgetStatPill("AVG", formatMiniDb(state.avgDb, state.hideMeasurements), panelColor, secondaryText, primaryText, GlanceModifier.defaultWeight())
                Spacer(modifier = GlanceModifier.width(6.dp))
                WidgetStatPill("MAX", formatMiniDb(state.maxDb, state.hideMeasurements), panelColor, secondaryText, primaryText, GlanceModifier.defaultWeight())
            }
        }

        if (tier != WidgetSizeTier.SMALL) {
            Spacer(modifier = GlanceModifier.defaultWeight())
            Row(modifier = GlanceModifier.fillMaxWidth()) {
                WidgetActionChip(
                    label = if (state.meterStatus == "RUNNING") "Open Meter" else "Measure",
                    bgColor = ColorProvider(Color(0xFF008B9E)),
                    textColor = ColorProvider(Color.White),
                    modifier = GlanceModifier
                        .defaultWeight()
                        .clickable(actionStartActivity(startMeasureIntent))
                )
                if (tier == WidgetSizeTier.LARGE) {
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    WidgetActionChip(
                        label = "Analytics",
                        bgColor = panelColor,
                        textColor = cyanAccent,
                        modifier = GlanceModifier
                            .defaultWeight()
                            .clickable(actionStartActivity(openAnalyticsIntent))
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetMiniTrendBars(
    points: List<Float>,
    barColor: ColorProvider,
    trackColor: ColorProvider
) {
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .height(26.dp)
            .background(trackColor)
            .cornerRadius(8.dp)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        points.forEach { db ->
            val fraction = ((db - 20f) / 90f).coerceIn(0.15f, 1.0f)
            val heightDp = (18f * fraction).dp
            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .padding(horizontal = 1.dp)
            ) {
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .height(heightDp)
                        .background(barColor)
                        .cornerRadius(2.dp)
                ) {}
            }
        }
    }
}

@Composable
private fun WidgetStatPill(
    label: String,
    value: String,
    panelColor: ColorProvider,
    labelColor: ColorProvider,
    valueColor: ColorProvider,
    modifier: GlanceModifier = GlanceModifier
) {
    Column(
        modifier = modifier
            .background(panelColor)
            .cornerRadius(10.dp)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = label, style = TextStyle(color = labelColor, fontSize = 9.sp, fontWeight = FontWeight.Bold))
        Text(text = value, style = TextStyle(color = valueColor, fontSize = 11.sp, fontWeight = FontWeight.Bold))
    }
}

@Composable
private fun WidgetActionChip(
    label: String,
    bgColor: ColorProvider,
    textColor: ColorProvider,
    modifier: GlanceModifier = GlanceModifier
) {
    Box(
        modifier = modifier
            .background(bgColor)
            .cornerRadius(12.dp)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = textColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        )
    }
}

private fun formatMiniDb(value: Float, hidden: Boolean): String = when {
    hidden -> "--"
    !value.isFinite() || value <= 0f -> "--"
    else -> String.format(Locale.US, "%.0f", value)
}

private fun resolveStatusColor(state: SoundWidgetState): Color = when {
    state.hideMeasurements -> Color(0xFF94A3B8)
    state.meterStatus == "PERMISSION_REQUIRED" -> Color(0xFFF59E0B)
    state.latestDb >= 85f -> Color(0xFFEF4444)
    state.latestDb >= 70f -> Color(0xFFF59E0B)
    else -> Color(0xFF2DD4BF)
}
