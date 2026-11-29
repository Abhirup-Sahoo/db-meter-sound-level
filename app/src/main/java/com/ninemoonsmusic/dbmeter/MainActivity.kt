package com.ninemoonsmusic.dbmeter

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ninemoonsmusic.dbmeter.data.audio.AudioMeterState
import com.ninemoonsmusic.dbmeter.ui.SoundMeterApp
import com.ninemoonsmusic.dbmeter.ui.theme.SoundDbMeterTheme
import com.ninemoonsmusic.dbmeter.ui.viewmodel.CalibrationViewModel
import com.ninemoonsmusic.dbmeter.ui.viewmodel.HistoryViewModel
import com.ninemoonsmusic.dbmeter.ui.viewmodel.MeterViewModel
import com.ninemoonsmusic.dbmeter.ui.viewmodel.SettingsViewModel
import com.ninemoonsmusic.dbmeter.ui.viewmodel.UpdateViewModel

class MainActivity : ComponentActivity() {

    private val meterViewModel: MeterViewModel by viewModels()
    private val historyViewModel: HistoryViewModel by viewModels()
    private val calibrationViewModel: CalibrationViewModel by viewModels()
    private val settingsViewModel: SettingsViewModel by viewModels()
    private val updateViewModel: UpdateViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        lifecycle.addObserver(LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                meterViewModel.onAppPaused()
                calibrationViewModel.stopTest()
            }
        })

        setContent {
            val settings by settingsViewModel.preferences.collectAsStateWithLifecycle()
            val meterUiState by meterViewModel.uiState.collectAsStateWithLifecycle()

            val shouldKeepScreenOn = settings.keepScreenOn && meterUiState.meterState == AudioMeterState.RUNNING
            if (shouldKeepScreenOn) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }

            SoundDbMeterTheme(themeMode = settings.themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize()
                ) {
                    SoundMeterApp(
                        meterViewModel = meterViewModel,
                        historyViewModel = historyViewModel,
                        calibrationViewModel = calibrationViewModel,
                        settingsViewModel = settingsViewModel,
                        updateViewModel = updateViewModel
                    )
                }
            }
        }
    }
}
