package com.ninemoonsmusic.dbmeter.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

class SoundWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SoundMeterWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        SoundWidgetUpdater.schedulePeriodicRefresh(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        SoundWidgetUpdater.cancelPeriodicRefresh(context)
    }
}
