package com.example.ota

import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class OtaNetworkDownloaderTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun unlimitedStorage() = object : StorageSpaceChecker {
        override fun availableBytes(directory: File): Long = 512L * 1024L * 1024L
    }

    @Test
    fun `fetches valid manifest from server and rejects http when requireHttps enabled`() = runTest {
        val validSha = "B".repeat(64)
        val manifestJson = """
            {
              "versionName": "1.4.0",
              "versionCode": 4,
              "apkDownloadUrl": "https://example.com/audio.apk",
              "apkSha256": "$validSha",
              "fileSize": 1024,
              "releaseNotes": "Changelog",
              "releaseDate": "2026-12-01",
              "minimumSupportedVersion": "1.0",
              "mandatoryUpdate": false,
              "rolloutPercentage": 100
            }
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(manifestJson))

        val strictDownloader = OtaNetworkDownloader(requireHttps = true)
        val httpRejected = strictDownloader.fetchManifest(server.url("/update-manifest.json").toString())
        assertTrue(httpRejected is ManifestFetchResult.Failure)

        val testDownloader = OtaNetworkDownloader(
            client = OkHttpClient(),
            storageChecker = unlimitedStorage(),
            requireHttps = false,
        )
        val okResult = testDownloader.fetchManifest(server.url("/update-manifest.json").toString())
        assertTrue(okResult is ManifestFetchResult.Success)
        assertEquals("1.4.0", (okResult as ManifestFetchResult.Success).manifest.versionName)
    }

    @Test
    fun `fails cleanly when available storage is below requirement`() = runTest {
        val lowStorage = object : StorageSpaceChecker {
            override fun availableBytes(directory: File): Long = 5L * 1024L * 1024L
        }
        val downloader = OtaNetworkDownloader(
            client = OkHttpClient(),
            storageChecker = lowStorage,
            requireHttps = false,
        )
        val manifest = OtaManifest(
            versionName = "2.0.0",
            versionCode = 10L,
            apkDownloadUrl = server.url("/release.apk").toString(),
            apkSha256 = "C".repeat(64),
            fileSizeBytes = 20L * 1024L * 1024L,
            releaseNotes = "Notes",
            releaseDate = "2026-12-01",
            minimumSupportedVersion = "1.0",
            mandatoryUpdate = false,
            rolloutPercentage = 100,
        )

        val result = downloader.downloadApk(manifest, tempFolder.newFolder("ota")) { _, _ -> }
        assertTrue(result is ApkDownloadResult.Failure)
        assertTrue((result as ApkDownloadResult.Failure).error is OtaError.InsufficientStorage)
    }

    @Test
    fun `recovers from interrupted partial download using HTTP Range resume`() = runTest {
        val fullPayload = "AUDIO_OS_SIGNED_BINARY_PAYLOAD_".repeat(512).toByteArray()
        val splitPoint = fullPayload.size / 2
        val firstHalf = fullPayload.copyOfRange(0, splitPoint)
        val secondHalf = fullPayload.copyOfRange(splitPoint, fullPayload.size)

        val targetDir = tempFolder.newFolder("ota_resume")
        val apkUrl = server.url("/audio-os.apk").toString()

        // First download drops after sending firstHalf
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(Buffer().write(firstHalf))
                .setHeader("Content-Length", fullPayload.size.toString())
                .setSocketPolicy(SocketPolicy.DISCONNECT_AT_END),
        )
        // Second download resumes from splitPoint via Range header
        server.enqueue(
            MockResponse()
                .setResponseCode(206)
                .setHeader("Content-Length", secondHalf.size.toString())
                .setHeader("Content-Range", "bytes $splitPoint-${fullPayload.size - 1}/${fullPayload.size}")
                .setBody(Buffer().write(secondHalf)),
        )

        val expectedSha = ApkSecurityVerifier.sha256Hex(fullPayload)
        val manifest = OtaManifest(
            versionName = "1.7.0",
            versionCode = 7L,
            apkDownloadUrl = apkUrl,
            apkSha256 = expectedSha,
            fileSizeBytes = fullPayload.size.toLong(),
            releaseNotes = "Resume test",
            releaseDate = "2026-12-01",
            minimumSupportedVersion = "1.0",
            mandatoryUpdate = false,
            rolloutPercentage = 100,
        )

        val downloader = OtaNetworkDownloader(
            client = OkHttpClient(),
            storageChecker = unlimitedStorage(),
            requireHttps = false,
        )

        val firstAttempt = downloader.downloadApk(manifest, targetDir) { _, _ -> }
        assertTrue("Expected interrupted download to pause cleanly, got $firstAttempt", firstAttempt is ApkDownloadResult.Paused)
        assertEquals(firstHalf.size.toLong(), (firstAttempt as ApkDownloadResult.Paused).downloadedBytes)

        val resumed = downloader.downloadApk(manifest, targetDir) { _, _ -> }
        assertTrue("Expected resumed download to complete, got $resumed", resumed is ApkDownloadResult.Completed)

        val finalApk = (resumed as ApkDownloadResult.Completed).apkFile
        assertEquals(expectedSha, ApkSecurityVerifier.calculateFileSha256(finalApk))

        val firstReq = server.takeRequest()
        assertEquals(null, firstReq.getHeader("Range"))
        val secondReq = server.takeRequest()
        assertEquals("bytes=$splitPoint-", secondReq.getHeader("Range"))
    }
}
