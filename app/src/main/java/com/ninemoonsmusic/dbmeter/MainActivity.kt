package com.ninemoonsmusic.dbmeter

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.ninemoonsmusic.dbmeter.data.ads.AdsManager
import com.ninemoonsmusic.dbmeter.data.audio.AudioCaptureManager
import com.ninemoonsmusic.dbmeter.data.audio.AudioMeterState
import com.ninemoonsmusic.dbmeter.ui.SoundMeterApp
import com.ninemoonsmusic.dbmeter.ui.intro.StartupIntroSession
import com.ninemoonsmusic.dbmeter.ui.theme.SoundDbMeterTheme
import com.ninemoonsmusic.dbmeter.ui.viewmodel.CalibrationViewModel
import com.ninemoonsmusic.dbmeter.ui.viewmodel.HistoryViewModel
import com.ninemoonsmusic.dbmeter.ui.viewmodel.MeterViewModel
import com.ninemoonsmusic.dbmeter.ui.viewmodel.SettingsViewModel
import com.ninemoonsmusic.dbmeter.ui.viewmodel.UpdateViewModel
import com.ninemoonsmusic.dbmeter.widget.SoundWidgetContract
import com.ninemoonsmusic.dbmeter.widget.SoundWidgetUpdater

class MainActivity : ComponentActivity() {

    private val meterViewModel: MeterViewModel by viewModels()
    private val historyViewModel: HistoryViewModel by viewModels()
    private val calibrationViewModel: CalibrationViewModel by viewModels()
    private val settingsViewModel: SettingsViewModel by viewModels()
    private val updateViewModel: UpdateViewModel by viewModels()

    private var pendingWidgetAction by mutableStateOf<String?>(null)
    private var widgetActionNonce by mutableIntStateOf(0)
    private var showStartupIntro by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        captureWidgetAction(intent)
        showStartupIntro = StartupIntroSession.tryClaimColdStartIntro(
            hasSavedInstanceState = savedInstanceState != null,
            hasWidgetLaunchAction = pendingWidgetAction != null
        )
        AdsManager.requestConsentAndInitialize(this)
        lifecycleScope.launch(Dispatchers.IO) {
            SoundWidgetUpdater.schedulePeriodicRefresh(applicationContext)
        }

        lifecycle.addObserver(LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                meterViewModel.onAppPaused()
                calibrationViewModel.stopTest()
                AudioCaptureManager.getInstance().setAnalyzerActive(false)
            }
        })

        setContent {
            val settings by settingsViewModel.preferences.collectAsStateWithLifecycle()
            val isRunning by androidx.compose.runtime.produceState(initialValue = false, meterViewModel) {
                meterViewModel.uiState.collect { state ->
                    val active = state.meterState == AudioMeterState.RUNNING
                    if (value != active) value = active
                }
            }
            val keepAwake = settings.keepScreenOn && isRunning
            androidx.compose.runtime.DisposableEffect(keepAwake) {
                if (keepAwake) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                onDispose {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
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
                        updateViewModel = updateViewModel,
                        widgetAction = pendingWidgetAction,
                        widgetActionNonce = widgetActionNonce,
                        onWidgetActionConsumed = { pendingWidgetAction = null },
                        showStartupIntro = showStartupIntro,
                        onStartupIntroFinished = { showStartupIntro = false }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureWidgetAction(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) {
            AdsManager.releaseAll()
        }
    }

    private fun captureWidgetAction(intent: Intent?) {
        val action = intent?.getStringExtra(SoundWidgetContract.EXTRA_WIDGET_ACTION) ?: return
        pendingWidgetAction = action
        widgetActionNonce++
        intent.removeExtra(SoundWidgetContract.EXTRA_WIDGET_ACTION)
    }
}
