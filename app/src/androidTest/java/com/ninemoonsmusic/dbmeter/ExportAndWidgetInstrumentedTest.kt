package com.ninemoonsmusic.dbmeter

import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ninemoonsmusic.dbmeter.data.export.CsvExportManager
import com.ninemoonsmusic.dbmeter.data.export.PdfReportGenerator
import com.ninemoonsmusic.dbmeter.data.preferences.UserPreferencesRepository
import com.ninemoonsmusic.dbmeter.data.preferences.dataStore
import com.ninemoonsmusic.dbmeter.data.repository.SavedSessionRepository
import com.ninemoonsmusic.dbmeter.data.update.ApkDownloadAndVerifier
import com.ninemoonsmusic.dbmeter.data.update.ApkPrepareResult
import com.ninemoonsmusic.dbmeter.data.update.ApkVerificationPolicy
import com.ninemoonsmusic.dbmeter.data.update.ApkVerificationResult
import com.ninemoonsmusic.dbmeter.data.update.AppUpdateInfo
import com.ninemoonsmusic.dbmeter.data.update.PackageMetadataReader
import com.ninemoonsmusic.dbmeter.domain.export.SessionExportPayload
import com.ninemoonsmusic.dbmeter.domain.model.MeasurementSample
import com.ninemoonsmusic.dbmeter.domain.model.ResponseSpeed
import com.ninemoonsmusic.dbmeter.domain.model.SavedSession
import com.ninemoonsmusic.dbmeter.domain.model.ThemeMode
import com.ninemoonsmusic.dbmeter.widget.SoundWidgetRepository
import com.ninemoonsmusic.dbmeter.widget.SoundWidgetState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

@RunWith(AndroidJUnit4::class)
class ExportAndWidgetInstrumentedTest {

    @Test
    fun pdfAndCsvExport_writeValidNonEmptyDocumentsViaUri() { runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val cacheDir = context.cacheDir
        val pdfFile = File(cacheDir, "instrumented_report_test.pdf").apply { delete() }
        val csvFile = File(cacheDir, "instrumented_report_test.csv").apply { delete() }

        val samples = List(45) { i ->
            MeasurementSample(
                timestampMs = 1_700_000_000_000L + i * 200L,
                elapsedTimeMs = i * 200L,
                db = 48.0f + (i % 15).toFloat(),
                sampleIntervalMs = 200L,
                calibrationOffset = 1.0f,
                responseSpeedName = "Fast",
                weightingModeCode = "A"
            )
        }
        val payload = SessionExportPayload(
            sessionId = "inst-1",
            sessionName = "Instrumented Studio Check",
            timestampMs = 1_700_000_000_000L,
            formattedDateTime = "2023-11-14 22:13:20",
            durationSeconds = 9L,
            laeqDb = 57.4f,
            lmaxDb = 62.0f,
            lminDb = 48.0f,
            l10Db = 61.0f,
            l50Db = 55.0f,
            l90Db = 49.0f,
            averageDb = 55.0f,
            peakDb = 62.0f,
            calibrationOffsetDb = 1.0f,
            responseSpeedLabel = "Fast",
            weightingModeLabel = "A-Weighting (dBA)",
            weightingModeCode = "A",
            sampleCount = 45,
            deviceModel = "Android Emulator",
            androidVersion = "Android 16+",
            notes = "Automated on-device PDF & CSV validation",
            isLegacySummaryOnly = false,
            samples = samples
        )

        val pdfResult = PdfReportGenerator.exportPdfToUri(context, Uri.fromFile(pdfFile), payload)
        assertTrue("PDF export failed: ${pdfResult.exceptionOrNull()}", pdfResult.isSuccess)
        assertEquals(3, pdfResult.getOrThrow())
        assertTrue(pdfFile.exists() && pdfFile.length() > 1000L)
        assertEquals("%PDF", pdfFile.readBytes().take(4).map { it.toInt().toChar() }.joinToString(""))

        val csvResult = CsvExportManager.exportDetailedSessionToUri(context, Uri.fromFile(csvFile), payload)
        assertTrue("CSV export failed: ${csvResult.exceptionOrNull()}", csvResult.isSuccess)
        assertEquals(45, csvResult.getOrThrow())
        val csvText = csvFile.readText(Charsets.UTF_8)
        assertTrue(csvText.contains(CsvExportManager.DETAILED_CSV_HEADER))

        pdfFile.delete()
        csvFile.delete()
    } }

    @Test
    fun widgetRepositoryAndSavedSessionJsonl_persistCleanly() { runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val widgetRepo = SoundWidgetRepository(context)
        val original = widgetRepo.getState()

        val testState = SoundWidgetState(
            latestDb = 61.4f,
            minDb = 45.2f,
            avgDb = 54.8f,
            maxDb = 72.0f,
            laeqDb = 58.3f,
            categoryTitle = "Moderate Noise",
            meterStatus = "PAUSED",
            lastUpdatedMs = 1_700_000_123_000L,
            trendPoints = listOf(48.0f, 55.0f, 61.4f),
            hideMeasurements = true,
            weightingModeCode = "A"
        )
        widgetRepo.saveState(testState)
        val loaded = widgetRepo.getState()
        assertEquals(61.4f, loaded.latestDb, 0.01f)
        assertEquals(58.3f, loaded.laeqDb!!, 0.01f)
        assertTrue(loaded.hideMeasurements)
        assertEquals("A", loaded.weightingModeCode)
        widgetRepo.saveState(original)

        val sessionRepo = SavedSessionRepository(context)
        val tempSession = SavedSession(
            id = "inst-sess-roundtrip",
            name = "Temp Instrumented",
            durationSeconds = 5L,
            minDb = 40f,
            avgDb = 50f,
            maxDb = 60f,
            laeqDb = 54f,
            l10Db = 59f,
            l50Db = 50f,
            l90Db = 42f,
            hasTimeSeries = true
        )
        val samples = listOf(MeasurementSample(1000L, 0L, 50f, 200L, 0f, "Fast", "Z"))
        sessionRepo.saveSession(tempSession, samples)
        val loadedSamples = sessionRepo.readSessionSamples("inst-sess-roundtrip")
        assertEquals(1, loadedSamples.size)
        sessionRepo.deleteSession("inst-sess-roundtrip")
        assertTrue(sessionRepo.readSessionSamples("inst-sess-roundtrip").isEmpty())
    } }

    @Test
    fun legacyCustomUpdateUrlMigration_preservesAllSettingsAndRemovesDeprecatedKey() { runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val repo = UserPreferencesRepository(context)
        val prev = repo.userPreferencesFlow.first()

        repo.updateCalibrationOffset(7.5f)
        repo.updateResponseSpeed(ResponseSpeed.SLOW)
        repo.updateThemeMode(ThemeMode.LIGHT)
        val legacyKey = stringPreferencesKey("update_source_url")
        context.dataStore.edit { prefs ->
            prefs[legacyKey] = "https://raw.githubusercontent.com/ninemoonsmusic/db-meter/main/release/update_info.json"
        }

        repo.clearLegacyUpdateSourceUrl()

        val rawPrefs = context.dataStore.data.first()
        assertFalse(rawPrefs.contains(legacyKey))
        val migrated = repo.userPreferencesFlow.first()
        assertEquals(7.5f, migrated.calibrationOffset, 0.01f)
        assertEquals(ResponseSpeed.SLOW, migrated.responseSpeed)
        assertEquals(ThemeMode.LIGHT, migrated.themeMode)

        // Restore prior settings cleanly
        repo.updateCalibrationOffset(prev.calibrationOffset)
        repo.updateResponseSpeed(prev.responseSpeed)
        repo.updateThemeMode(prev.themeMode)
    } }

    @Test
    fun interruptedAndCorruptApkDownload_areRejectedAndCleanedUp() { runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val server = ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"))
        thread(isDaemon = true) {
            while (!server.isClosed) {
                try {
                    val client = server.accept()
                    client.use { s ->
                        val reader = s.getInputStream().bufferedReader()
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                        }
                        // Claim Content-Length 5000 but disconnect after 32 bytes
                        val header = "HTTP/1.1 200 OK\r\nContent-Length: 5000\r\n\r\n"
                        s.getOutputStream().write(header.toByteArray())
                        s.getOutputStream().write(ByteArray(32) { 0x41 })
                        s.getOutputStream().flush()
                    }
                } catch (_: Exception) {
                    if (server.isClosed) break
                }
            }
        }
        try {
            val verifier = ApkDownloadAndVerifier(allowLocalhostHttp = true)
            val info = AppUpdateInfo(
                versionCode = 99,
                versionName = "9.9.9",
                downloadUrl = "http://127.0.0.1:${server.localPort}/update.apk"
            )
            val res = verifier.downloadAndPrepareInstall(context, info)
            assertTrue("Expected Failed on truncated download, got $res", res is ApkPrepareResult.Failed)
            assertFalse(File(context.cacheDir, "updates/pending_update.apk.part").exists())
            assertFalse(File(context.cacheDir, "updates/pending_update.apk").exists())
        } finally {
            server.close()
        }
    } }

    @Test
    fun installedPackageMetadata_matchesPackageManager_andFileProviderInstallerIntentPreparesCleanly() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val installedMeta = PackageMetadataReader.readInstalledMetadata(context)
        @Suppress("DEPRECATION")
        val rawPmInfo = context.packageManager.getPackageInfo(context.packageName, 0)
        assertEquals(context.packageName, installedMeta.packageName)
        assertEquals(rawPmInfo.versionName, installedMeta.versionName)
        assertEquals(PackageInfoCompat.getLongVersionCode(rawPmInfo), installedMeta.versionCode)
        assertTrue(installedMeta.certSha256Digests.isNotEmpty())

        // Inspect real installed APK archive via PackageManager.getPackageArchiveInfo
        val selfApkPath = context.applicationInfo.sourceDir
        val archiveMeta = PackageMetadataReader.readArchiveMetadata(context.packageManager, selfApkPath)
        assertNotNull(archiveMeta)
        assertEquals(installedMeta.packageName, archiveMeta!!.packageName)
        assertEquals(installedMeta.versionCode, archiveMeta.versionCode)
        assertEquals(installedMeta.certSha256Digests, archiveMeta.certSha256Digests)

        // Same build archive must be rejected against self, while simulated higher build passes into FileProvider handoff
        val sameReject = ApkVerificationPolicy.verify(
            archivePackageName = archiveMeta.packageName,
            archiveVersionCode = archiveMeta.versionCode,
            archiveCertDigests = archiveMeta.certSha256Digests,
            installedPackageName = installedMeta.packageName,
            installedVersionCode = installedMeta.versionCode,
            installedCertDigests = installedMeta.certSha256Digests,
            expectedSha256 = null,
            actualSha256 = "0".repeat(64)
        )
        assertTrue(sameReject is ApkVerificationResult.Rejected)

        val higherAccept = ApkVerificationPolicy.verify(
            archivePackageName = archiveMeta.packageName,
            archiveVersionCode = archiveMeta.versionCode + 1L,
            archiveCertDigests = archiveMeta.certSha256Digests,
            installedPackageName = installedMeta.packageName,
            installedVersionCode = installedMeta.versionCode,
            installedCertDigests = installedMeta.certSha256Digests,
            expectedSha256 = null,
            actualSha256 = "0".repeat(64)
        )
        assertTrue(higherAccept is ApkVerificationResult.Valid)

        // Verify FileProvider APK URI & PackageInstaller VIEW Intent flags
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val stagedApk = File(updatesDir, "handoff_test.apk")
        File(selfApkPath).copyTo(stagedApk, overwrite = true)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", stagedApk)
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        assertEquals(Intent.ACTION_VIEW, installIntent.action)
        assertEquals("application/vnd.android.package-archive", installIntent.type)
        assertTrue((installIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
        stagedApk.delete()
    }
}
