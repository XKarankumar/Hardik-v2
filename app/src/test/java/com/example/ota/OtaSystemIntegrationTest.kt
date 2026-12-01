package com.example.ota

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class OtaSystemIntegrationTest {

    private lateinit var context: Context
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        server = MockWebServer()
        server.start()
        OtaUpdateWorker.downloaderFactory = {
            OtaNetworkDownloader(
                client = OkHttpClient(),
                requireHttps = false,
            )
        }
    }

    @After
    fun tearDown() {
        OtaUpdateWorker.downloaderFactory = { OtaNetworkDownloader() }
        server.shutdown()
    }

    @Test
    fun `notification manager creates channels and posts update notification with actions`() {
        val shadowApp = shadowOf(context.applicationContext as android.app.Application)
        shadowApp.grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = shadowOf(nm)

        val otaNotifs = OtaNotificationManager(context)
        val manifest = OtaManifest(
            versionName = "2.2.0",
            versionCode = 10L,
            apkDownloadUrl = "https://github.com/hardik/audio-os/releases/download/v2.2.0/app.apk",
            apkSha256 = "D".repeat(64),
            fileSizeBytes = 12_000_000L,
            releaseNotes = "New Spatial Stage + OTA improvements.",
            releaseDate = "2026-12-01",
            minimumSupportedVersion = "1.0",
            mandatoryUpdate = false,
            rolloutPercentage = 100,
        )

        otaNotifs.showUpdateAvailableNotification(manifest)

        assertNotNull(nm.getNotificationChannel(OtaNotificationConstants.CHANNEL_UPDATES))
        assertNotNull(nm.getNotificationChannel(OtaNotificationConstants.CHANNEL_PROGRESS))

        val posted = shadowNm.getNotification(OtaNotificationConstants.NOTIFICATION_ID_AVAILABLE)
        assertNotNull(posted)
        assertEquals(2, posted.actions.size)
        assertEquals("Download Update", posted.actions[0].title.toString())
        assertEquals("Later", posted.actions[1].title.toString())

        otaNotifs.showDownloadProgress("2.2.0", 42, "5.0 MB", "12.0 MB")
        val progressNotif = shadowNm.getNotification(OtaNotificationConstants.NOTIFICATION_ID_PROGRESS)
        assertNotNull(progressNotif)

        otaNotifs.cancelProgressNotification()
        assertEquals(null, shadowNm.getNotification(OtaNotificationConstants.NOTIFICATION_ID_PROGRESS))
    }

    @Test
    fun `package installer detects install source and builds unknown sources intent`() {
        val installer = OtaPackageInstaller(context)
        assertEquals(OtaInstallSource.DIRECT_GITHUB_OTA, installer.detectInstallSource())

        val settingsIntent = installer.createUnknownAppSourcesSettingsIntent()
        assertEquals(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, settingsIntent.action)
        assertTrue(settingsIntent.dataString?.contains(context.packageName) == true)

        val playIntent = installer.createPlayStoreFallbackIntent()
        assertEquals(Intent.ACTION_VIEW, playIntent.action)
        assertTrue(playIntent.dataString?.contains(context.packageName) == true)
    }

    @Test
    fun `background worker checks manifest caches result and notifies once per version`() = runTest {
        val shadowApp = shadowOf(context.applicationContext as android.app.Application)
        shadowApp.grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)

        val manifestJson = """
            {
              "versionName": "3.0.0",
              "versionCode": 99,
              "apkDownloadUrl": "https://github.com/hardik/audio-os/releases/download/v3.0.0/app.apk",
              "apkSha256": "${"E".repeat(64)}",
              "fileSize": 15000000,
              "releaseNotes": "Major AUDIO OS update",
              "releaseDate": "2026-12-01",
              "minimumSupportedVersion": "1.0",
              "mandatoryUpdate": false,
              "rolloutPercentage": 100
            }
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(manifestJson))

        val prefs = OtaPreferencesStore(context)
        prefs.setAutoUpdateEnabled(true)
        prefs.setManifestUrlOverride(server.url("/update-manifest.json").toString())

        val worker = TestListenableWorkerBuilder<OtaUpdateWorker>(context).build()
        val result = worker.doWork()
        assertEquals(ListenableWorker.Result.success(), result)

        val saved = prefs.stateFlow.first()
        assertEquals(99L, saved.lastNotifiedVersionCode)
        assertTrue(saved.cachedManifestJson.contains("3.0.0"))

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertNotNull(shadowOf(nm).getNotification(OtaNotificationConstants.NOTIFICATION_ID_AVAILABLE))
    }
}
