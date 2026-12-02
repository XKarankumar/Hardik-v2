package com.example.ota

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class OtaManifestParserTest {

    private val validSha = "a".repeat(64)

    @Test
    fun `parses valid versioned OTA manifest`() {
        val json = """
            {
              "versionName": "2.1.0",
              "versionCode": 12,
              "apkDownloadUrl": "https://github.com/hardik/audio-os/releases/download/v2.1.0/audio-os.apk",
              "apkSha256": "$validSha",
              "fileSize": 18421760,
              "releaseNotes": "- Adaptive Spatial Audio\n- Faster ANC calibration",
              "releaseDate": "2026-12-01",
              "minimumSupportedVersion": "1.0",
              "mandatoryUpdate": true,
              "rolloutPercentage": 50
            }
        """.trimIndent()

        val manifest = OtaManifestParser.parse(json).getOrThrow()
        assertEquals("2.1.0", manifest.versionName)
        assertEquals(12L, manifest.versionCode)
        assertEquals(validSha.uppercase(), manifest.apkSha256)
        assertEquals(18421760L, manifest.fileSizeBytes)
        assertEquals("2026-12-01", manifest.releaseDate)
        assertEquals("1.0", manifest.minimumSupportedVersion)
        assertTrue(manifest.mandatoryUpdate)
        assertEquals(50, manifest.rolloutPercentage)
    }

    @Test
    fun `rejects insecure http manifest download URL`() {
        val json = """
            {
              "versionName": "2.1.0",
              "versionCode": 12,
              "apkDownloadUrl": "http://example.com/audio-os.apk",
              "apkSha256": "$validSha",
              "fileSize": 1024,
              "releaseNotes": "Insecure",
              "releaseDate": "2026-12-01",
              "minimumSupportedVersion": "1.0",
              "mandatoryUpdate": false,
              "rolloutPercentage": 100
            }
        """.trimIndent()

        assertTrue(OtaManifestParser.parse(json).isFailure)
    }

    @Test
    fun `rejects invalid sha256 checksum format`() {
        val json = """
            {
              "versionName": "2.1.0",
              "versionCode": 12,
              "apkDownloadUrl": "https://example.com/audio-os.apk",
              "apkSha256": "not-a-valid-sha256",
              "fileSize": 1024,
              "releaseNotes": "Bad sha",
              "releaseDate": "2026-12-01",
              "minimumSupportedVersion": "1.0",
              "mandatoryUpdate": false,
              "rolloutPercentage": 100
            }
        """.trimIndent()

        assertTrue(OtaManifestParser.parse(json).isFailure)
    }

    @Test
    fun `version comparator detects newer versionCode and mandatory threshold`() {
        val optionalManifest = OtaManifest(
            versionName = "1.2.0",
            versionCode = 3L,
            apkDownloadUrl = "https://example.com/app.apk",
            apkSha256 = validSha.uppercase(),
            fileSizeBytes = 1000L,
            releaseNotes = "Optional update",
            releaseDate = "2026-12-01",
            minimumSupportedVersion = "1.0.0",
            mandatoryUpdate = false,
            rolloutPercentage = 100,
        )

        assertTrue(VersionComparator.isUpdateAvailable(installedVersionCode = 1L, manifest = optionalManifest))
        assertFalse(VersionComparator.isUpdateAvailable(installedVersionCode = 3L, manifest = optionalManifest))
        assertFalse(VersionComparator.isUpdateAvailable(installedVersionCode = 4L, manifest = optionalManifest))
        assertFalse(VersionComparator.isMandatoryUpdate(installedVersionName = "1.0", manifest = optionalManifest))

        val minimumEnforcedManifest = optionalManifest.copy(minimumSupportedVersion = "1.1.0")
        assertTrue(VersionComparator.isMandatoryUpdate(installedVersionName = "1.0", manifest = minimumEnforcedManifest))
        assertFalse(VersionComparator.isMandatoryUpdate(installedVersionName = "1.1.0", manifest = minimumEnforcedManifest))
    }

    @Test
    fun `semantic version comparator handles varying segment counts`() {
        assertTrue(VersionComparator.compareSemanticVersions("1.0", "1.0.0") == 0)
        assertTrue(VersionComparator.compareSemanticVersions("v1.2.3", "1.2.4") < 0)
        assertTrue(VersionComparator.compareSemanticVersions("2.0.0", "1.9.9") > 0)
    }

    @Test
    fun `rollout eligibility respects percentage boundaries and mandatory bypass`() {
        val zeroRollout = OtaManifest(
            versionName = "1.5.0",
            versionCode = 5L,
            apkDownloadUrl = "https://example.com/app.apk",
            apkSha256 = validSha.uppercase(),
            fileSizeBytes = 1000L,
            releaseNotes = "Notes",
            releaseDate = "2026-12-01",
            minimumSupportedVersion = "1.0",
            mandatoryUpdate = false,
            rolloutPercentage = 0,
        )
        assertFalse(VersionComparator.isEligibleForRollout("device-seed-1", zeroRollout, "1.0"))

        val forcedRollout = zeroRollout.copy(mandatoryUpdate = true)
        assertTrue(VersionComparator.isEligibleForRollout("device-seed-1", forcedRollout, "1.0"))
    }
}
