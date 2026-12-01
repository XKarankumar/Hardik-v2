package com.example.ota

import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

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

        // First call returns incomplete stream (content-length exceeds actual bytes sent), causing EOF/IOException
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Length", fullPayload.size.toString())
                .setBody(Buffer().write(firstHalf))
                .setBodyDelay(10, java.util.concurrent.TimeUnit.MILLISECONDS),
        )

        // Note: OkHttp sees EOF on short body or socketPolicy DISCONNECT_AT_END; simulate abrupt truncation:
        val partFile = File(targetDir, "audio_os_v7.apk.part")
        partFile.writeBytes(firstHalf)

        server.takeRequest(0, java.util.concurrent.TimeUnit.MILLISECONDS) // drain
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

        val resumed = downloader.downloadApk(manifest, targetDir) { _, _ -> }
        assertTrue(resumed is ApkDownloadResult.Completed)

        val finalApk = (resumed as ApkDownloadResult.Completed).apkFile
        assertEquals(expectedSha, ApkSecurityVerifier.calculateFileSha256(finalApk))

        val req = server.takeRequest()
        assertEquals("bytes=$splitPoint-", req.getHeader("Range"))
    }
}
