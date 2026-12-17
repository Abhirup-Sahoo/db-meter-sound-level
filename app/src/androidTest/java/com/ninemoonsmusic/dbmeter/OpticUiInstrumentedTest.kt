package com.ninemoonsmusic.dbmeter

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ninemoonsmusic.dbmeter.data.preferences.UserPreferencesRepository
import com.ninemoonsmusic.dbmeter.domain.model.ThemeMode
import com.ninemoonsmusic.dbmeter.ui.intro.StartupIntroSession
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OpticUiInstrumentedTest {

    @Before
    fun setupPermissionsAndSkipColdIntroReplay() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val uiAutomation = instrumentation.uiAutomation
        val info = uiAutomation.serviceInfo
        if (info != null) {
            info.flags = info.flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            uiAutomation.serviceInfo = info
        }
        val context = instrumentation.targetContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            uiAutomation.grantRuntimePermission(
                context.packageName,
                android.Manifest.permission.POST_NOTIFICATIONS
            )
        }
        uiAutomation.grantRuntimePermission(
            context.packageName,
            android.Manifest.permission.RECORD_AUDIO
        )
    }

    @Test
    fun themeMode_persistsAcrossDarkLightSystemOnDevice() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val repo = UserPreferencesRepository(context)
        val original = repo.userPreferencesFlow.first().themeMode
        try {
            repo.updateThemeMode(ThemeMode.LIGHT)
            assertEquals(ThemeMode.LIGHT, repo.userPreferencesFlow.first().themeMode)

            repo.updateThemeMode(ThemeMode.DARK)
            assertEquals(ThemeMode.DARK, repo.userPreferencesFlow.first().themeMode)

            repo.updateThemeMode(ThemeMode.SYSTEM)
            assertEquals(ThemeMode.SYSTEM, repo.userPreferencesFlow.first().themeMode)
        } finally {
            repo.updateThemeMode(original)
        }
    }

    @Test
    fun opticNavigationTabsAndSplitConfirmDialogsWorkEndToEnd() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        // Ensure deterministic entry into main UI
        StartupIntroSession.tryClaimColdStartIntro(hasSavedInstanceState = false)

        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }

        ActivityScenario.launch<MainActivity>(intent).use {
            // Dismiss first-launch What's New dialog if present (or wait through startup intro)
            if (waitForNodeText("CONTINUE", 7500L)) {
                clickNodeByText("CONTINUE")
                SystemClock.sleep(500L)
            }

            // Wait for OPTIC Liquid Tabs workspace and idle "--" readout on Home/Meter
            assertTrue(
                "Expected Liquid Tabs workspace to appear. Seen=${dumpVisibleTexts()}",
                waitForNodeText("Analytics", 12000L)
            )
            assertTrue("Expected Live FFT tab", waitForNodeText("Live FFT", 2000L))
            assertTrue("Expected Export tab", waitForNodeText("Export", 2000L))
            assertTrue("Expected idle gauge placeholder '--'", waitForNodeText("--", 3000L, exact = true))

            // Verify compact Global Sound News entry on Home opens dedicated editorial News screen
            if (waitForNodeText("Explore Global Sound News", 3000L)) {
                assertTrue(clickNodeByText("Explore Global Sound News"))
                assertTrue("Expected dedicated News header", waitForNodeText("Global Sound News", 4000L))
                assertTrue("Expected Live Search field on News", waitForNodeText("Search sound news", 4000L))
                instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
                SystemClock.sleep(350L)
                assertTrue("Expected Meter workspace after returning from News", waitForNodeText("Analytics", 4000L, exact = true))
            }

            // Micro-Interaction A: Switch through secondary Liquid Tabs
            assertTrue("Click Analytics tab", clickNodeByText("Analytics", exact = true))
            assertTrue("Expected Analytics LAeq/Leq card", waitForNodeText("ESTIMATED", 4000L))

            assertTrue(clickNodeByText("Live FFT", exact = true))
            assertTrue(waitForNodeText("Spectrum", 4000L) || waitForNodeText("Live FFT", 2000L, exact = true))

            assertTrue(clickNodeByText("Export", exact = true))
            assertTrue("Expected Export PDF button", waitForNodeText("SAVE PDF REPORT", 4000L))

            // Navigate to History via bottom dock & verify Liquid Tabs + Saved Search tab
            assertTrue(clickNodeByText("History", exact = true))
            assertTrue(waitForNodeText("Saved (", 4000L))

            // Navigate to Calibration & verify Micro-Interaction H (Split Confirm) on Reset
            assertTrue(clickNodeByText("Calibration", exact = true))
            assertTrue("Expected Reset button on Calibration", waitForNodeText("Reset", 4000L, exact = true))
            assertTrue(clickNodeByText("Reset", exact = true))
            assertTrue("Expected Split Confirm modal title", waitForNodeText("Reset Calibration?", 3000L))
            assertTrue(clickNodeByText("Cancel", exact = true))
            SystemClock.sleep(250L)

            // Navigate to Settings & scroll to Theme Switch (Micro-Interaction G)
            assertTrue(clickNodeByText("Settings", exact = true))
            assertTrue("Expected Acoustic settings", waitForNodeText("Acoustic Response", 4000L))
            repeat(3) {
                val themeNode = findNodeContaining("Theme Mode")
                val lightNode = findNodeContaining("Light", exact = true)
                if (themeNode == null || !themeNode.isVisibleToUser || lightNode == null || !lightNode.isVisibleToUser) {
                    scrollForwardOnce()
                    SystemClock.sleep(350L)
                }
            }
            assertTrue("Expected Theme Mode section on Settings", waitForNodeText("Theme Mode", 4000L))
            assertTrue("Expected Light tab in Theme Switch", waitForNodeText("Light", 3000L, exact = true))
            assertTrue(clickNodeByText("Light", exact = true))
            SystemClock.sleep(500L)
            assertTrue("Expected Dark tab in Theme Switch", waitForNodeText("Dark", 3000L, exact = true))
            assertTrue(clickNodeByText("Dark", exact = true))
            SystemClock.sleep(500L)
            assertTrue("Expected System tab in Theme Switch", waitForNodeText("System", 3000L, exact = true))
            assertTrue(clickNodeByText("System", exact = true))
            SystemClock.sleep(300L)
        }
    }

    private fun scrollForwardOnce() {
        val uiAutomation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val roots = uiAutomation.windows.mapNotNull { it.root } + listOfNotNull(uiAutomation.rootInActiveWindow)
        for (root in roots) {
            val scrollable = findScrollable(root)
            if (scrollable != null) {
                scrollable.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
                return
            }
        }
    }

    private fun findScrollable(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isScrollable) return node
        for (i in 0 until node.childCount) {
            val match = findScrollable(node.getChild(i))
            if (match != null) return match
        }
        return null
    }

    private fun waitForNodeText(substring: String, timeoutMs: Long, exact: Boolean = false): Boolean {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() < deadline) {
            if (findNodeContaining(substring, exact) != null) return true
            SystemClock.sleep(150L)
        }
        return false
    }

    private fun clickNodeByText(substring: String, exact: Boolean = false): Boolean {
        val deadline = SystemClock.uptimeMillis() + 3000L
        while (SystemClock.uptimeMillis() < deadline) {
            val node = findNodeContaining(substring, exact)
            if (node != null) {
                var current: AccessibilityNodeInfo? = node
                while (current != null) {
                    if (current.isClickable) {
                        if (current.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
                        break
                    }
                    current = current.parent
                }
                if (node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
            }
            SystemClock.sleep(120L)
        }
        return false
    }

    private fun findNodeContaining(substring: String, exact: Boolean = false): AccessibilityNodeInfo? {
        val uiAutomation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val roots = uiAutomation.windows.mapNotNull { it.root } + listOfNotNull(uiAutomation.rootInActiveWindow)
        for (root in roots) {
            val match = dfsFind(root, substring, exact)
            if (match != null) return match
        }
        return null
    }

    private fun dfsFind(node: AccessibilityNodeInfo?, query: String, exact: Boolean): AccessibilityNodeInfo? {
        if (node == null) return null
        val text = node.text?.toString().orEmpty()
        val desc = node.contentDescription?.toString().orEmpty()
        val isMatch = if (exact) {
            text == query || desc == query
        } else {
            text.contains(query, ignoreCase = true) || desc.contains(query, ignoreCase = true)
        }
        if (isMatch) {
            return node
        }
        for (i in 0 until node.childCount) {
            val found = dfsFind(node.getChild(i), query, exact)
            if (found != null) return found
        }
        return null
    }

    private fun dumpVisibleTexts(): List<String> {
        val uiAutomation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val out = mutableListOf<String>()
        val roots = uiAutomation.windows.mapNotNull { it.root } + listOfNotNull(uiAutomation.rootInActiveWindow)
        fun walk(node: AccessibilityNodeInfo?) {
            if (node == null || out.size >= 25) return
            node.text?.toString()?.takeIf { it.isNotBlank() }?.let { out.add(it) }
            node.contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let { out.add(it) }
            for (i in 0 until node.childCount) walk(node.getChild(i))
        }
        roots.forEach { walk(it) }
        return out
    }
}
