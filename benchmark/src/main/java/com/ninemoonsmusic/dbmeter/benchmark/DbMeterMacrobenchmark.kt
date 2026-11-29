package com.ninemoonsmusic.dbmeter.benchmark

import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * AndroidX Macrobenchmark suite covering cold/warm/hot startup and frame timing
 * across every screen, navigation dock transition, theme switch, and audio flow
 * of dB Meter – Sound Level (com.ninemoonsmusic.dbmeter).
 */
@RunWith(AndroidJUnit4::class)
class DbMeterMacrobenchmark {

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    private fun MacrobenchmarkScope.dismissWhatsNewIfPresent() {
        device.waitForIdle()
        val continueBtn = device.findObject(By.text("Continue"))
        if (continueBtn != null) {
            continueBtn.click()
            device.waitForIdle()
        }
    }

    private fun MacrobenchmarkScope.navigateTab(label: String) {
        device.findObject(By.text(label))?.click()
        device.waitForIdle()
    }

    private fun MacrobenchmarkScope.flingContentVertical() {
        val centerX = device.displayWidth / 2
        val startY = (device.displayHeight * 0.72f).toInt()
        val endY = (device.displayHeight * 0.28f).toInt()
        device.swipe(centerX, startY, centerX, endY, 18)
        device.waitForIdle()
        device.swipe(centerX, endY, centerX, startY, 18)
        device.waitForIdle()
    }

    @Test
    fun startupCold() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(StartupTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.COLD
    ) {
        pressHome()
        startActivityAndWait()
        dismissWhatsNewIfPresent()
    }

    @Test
    fun startupWarm() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(StartupTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.WARM
    ) {
        startActivityAndWait()
        dismissWhatsNewIfPresent()
    }

    @Test
    fun startupHot() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(StartupTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.HOT
    ) {
        startActivityAndWait()
        dismissWhatsNewIfPresent()
    }

    @Test
    fun meterScrollPerformance() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.WARM,
        setupBlock = {
            pressHome()
            startActivityAndWait()
            dismissWhatsNewIfPresent()
        }
    ) {
        flingContentVertical()
    }

    @Test
    fun historyScrollPerformance() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.WARM,
        setupBlock = {
            pressHome()
            startActivityAndWait()
            dismissWhatsNewIfPresent()
            navigateTab("History")
        }
    ) {
        flingContentVertical()
    }

    @Test
    fun calibrationScrollAndInteraction() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.WARM,
        setupBlock = {
            pressHome()
            startActivityAndWait()
            dismissWhatsNewIfPresent()
            navigateTab("Calibration")
        }
    ) {
        flingContentVertical()
    }

    @Test
    fun settingsScrollAndToggle() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.WARM,
        setupBlock = {
            pressHome()
            startActivityAndWait()
            dismissWhatsNewIfPresent()
            navigateTab("Settings")
        }
    ) {
        flingContentVertical()
    }

    @Test
    fun aboutScrollPerformance() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.WARM,
        setupBlock = {
            pressHome()
            startActivityAndWait()
            dismissWhatsNewIfPresent()
            navigateTab("About")
        }
    ) {
        flingContentVertical()
    }

    @Test
    fun tabSwitchAndNavigationDockMotion() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.WARM,
        setupBlock = {
            pressHome()
            startActivityAndWait()
            dismissWhatsNewIfPresent()
        }
    ) {
        listOf("History", "Calibration", "Settings", "About", "Meter").forEach { tab ->
            navigateTab(tab)
        }
    }

    @Test
    fun themeAndAudioScreenStress() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.WARM,
        setupBlock = {
            pressHome()
            startActivityAndWait()
            dismissWhatsNewIfPresent()
        }
    ) {
        navigateTab("Settings")
        device.findObject(By.text("Dark"))?.click()
        device.waitForIdle()
        device.findObject(By.text("Light"))?.click()
        device.waitForIdle()
        device.findObject(By.text("System"))?.click()
        device.waitForIdle()
        navigateTab("Meter")
        flingContentVertical()
    }

    companion object {
        private const val TARGET_PACKAGE = "com.ninemoonsmusic.dbmeter"
    }
}
