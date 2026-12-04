package com.ninemoonsmusic.dbmeter.widget

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

enum class WidgetSizeTier {
    SMALL,
    MEDIUM,
    LARGE
}

data class SoundWidgetState(
    val latestDb: Float = 0.0f,
    val minDb: Float = 0.0f,
    val avgDb: Float = 0.0f,
    val maxDb: Float = 0.0f,
    val laeqDb: Float? = null,
    val categoryTitle: String = "Very Quiet",
    val meterStatus: String = "IDLE",
    val lastUpdatedMs: Long = 0L,
    val trendPoints: List<Float> = emptyList(),
    val hideMeasurements: Boolean = false,
    val weightingModeCode: String = "Z"
)

object SoundWidgetContract {
    const val EXTRA_WIDGET_ACTION = "com.ninemoonsmusic.dbmeter.WIDGET_ACTION"
    const val ACTION_OPEN_METER = "open_meter"
    const val ACTION_START_MEASURE = "start_measure"
    const val ACTION_OPEN_ANALYTICS = "open_analytics"

    val SMALL_SIZE = DpSize(110.dp, 110.dp)
    val MEDIUM_SIZE = DpSize(220.dp, 110.dp)
    val LARGE_SIZE = DpSize(260.dp, 190.dp)

    fun resolveSizeTier(size: DpSize): WidgetSizeTier = when {
        size.width >= 250.dp && size.height >= 170.dp -> WidgetSizeTier.LARGE
        size.width >= 200.dp -> WidgetSizeTier.MEDIUM
        else -> WidgetSizeTier.SMALL
    }
}
