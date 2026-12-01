package com.example.ota

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ApkSecurityVerifierTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val expectedPkg = "com.aistudio.hardikaudio.knprd3"
    private val trustedCert = "1234567890ABCDEF".repeat(4)

    private fun writePayload(content: ByteArray): Pair<File, String> {
        val file = tempFolder.newFile("test-release.apk")
        file.writeBytes(content)
        val sha = ApkSecurityVerifier.calculateFileSha256(file)
        return file to sha
    }

    private fun manifestFor(sha: String, versionCode: Long = 5L, size: Long = 16L): OtaManifest {
        return OtaManifest(
            versionName = "2.0.0",
            versionCode = versionCode,
            apkDownloadUrl = "https://github.com/hardik/audio-os/releases/download/v2.0.0/app.apk",
            apkSha256 = sha,
            fileSizeBytes = size,
            releaseNotes = "Security release",
            releaseDate = "2026-12-01",
            minimumSupportedVersion = "1.0",
            mandatoryUpdate = false,
            rolloutPercentage = 100,
        )
    }

    private fun fakeInspector(
        pkg: String = expectedPkg,
        versionCode: Long = 5L,
        certs: List<String> = listOf(trustedCert),
        minSdk: Int = 24,
    ): ApkArchiveInspector {
        return object : ApkArchiveInspector {
            override fun inspect(apkFile: File): ParsedApkMetadata {
                return ParsedApkMetadata(
                    packageName = pkg,
                    versionCode = versionCode,
                    signingCertSha256s = certs,
                    minSdkVersion = minSdk,
                )
            }
        }
    }

    @Test
    fun `accepts verified apk with matching sha256 package version and pinned certificate`() {
        val (file, sha) = writePayload("valid-apk-binary".toByteArray())
        val verifier = ApkSecurityVerifier(
            expectedPackageName = expectedPkg,
            pinnedCertSha256 = "12:34:56:78:90:ab:cd:ef".repeat(4).removeSuffix(":").let {
                trustedCert.chunked(2).joinToString(":")
            },
            archiveInspector = fakeInspector(),
            deviceSdkInt = 36,
        )

        val result = verifier.verify(file, manifestFor(sha), installedVersionCode = 1L)
        assertTrue(result is ApkVerificationResult.Verified)
    }

    @Test
    fun `rejects apk when file sha256 does not match manifest`() {
        val (file, _) = writePayload("tampered-apk-binary".toByteArray())
        val verifier = ApkSecurityVerifier(
            expectedPackageName = expectedPkg,
            pinnedCertSha256 = trustedCert,
            archiveInspector = fakeInspector(),
            deviceSdkInt = 36,
        )

        val result = verifier.verify(file, manifestFor("F".repeat(64)), installedVersionCode = 1L)
        assertTrue(result is ApkVerificationResult.Rejected)
        assertEquals(OtaError.ChecksumMismatch, (result as ApkVerificationResult.Rejected).error)
    }

    @Test
    fun `fails closed when signing certificate fingerprint is not pinned`() {
        val (file, sha) = writePayload("apk-binary".toByteArray())
        val verifier = ApkSecurityVerifier(
            expectedPackageName = expectedPkg,
            pinnedCertSha256 = "",
            archiveInspector = fakeInspector(),
            deviceSdkInt = 36,
        )

        val result = verifier.verify(file, manifestFor(sha), installedVersionCode = 1L)
        assertEquals(
            ApkVerificationResult.Rejected(OtaError.SigningCertNotPinned),
            result,
        )
    }

    @Test
    fun `rejects apk signed by untrusted certificate`() {
        val (file, sha) = writePayload("apk-binary".toByteArray())
        val wrongCert = "9".repeat(64)
        val verifier = ApkSecurityVerifier(
            expectedPackageName = expectedPkg,
            pinnedCertSha256 = trustedCert,
            archiveInspector = fakeInspector(certs = listOf(wrongCert)),
            deviceSdkInt = 36,
        )

        val result = verifier.verify(file, manifestFor(sha), installedVersionCode = 1L)
        assertEquals(
            ApkVerificationResult.Rejected(OtaError.UntrustedSigningCertificate),
            result,
        )
    }

    @Test
    fun `rejects apk with mismatched package name`() {
        val (file, sha) = writePayload("apk-binary".toByteArray())
        val verifier = ApkSecurityVerifier(
            expectedPackageName = expectedPkg,
            pinnedCertSha256 = trustedCert,
            archiveInspector = fakeInspector(pkg = "com.malicious.spoof"),
            deviceSdkInt = 36,
        )

        val result = verifier.verify(file, manifestFor(sha), installedVersionCode = 1L)
        assertEquals(
            ApkVerificationResult.Rejected(OtaError.InvalidPackageName),
            result,
        )
    }

    @Test
    fun `rejects downgrade or same versionCode`() {
        val (file, sha) = writePayload("apk-binary".toByteArray())
        val verifier = ApkSecurityVerifier(
            expectedPackageName = expectedPkg,
            pinnedCertSha256 = trustedCert,
            archiveInspector = fakeInspector(versionCode = 3L),
            deviceSdkInt = 36,
        )

        val result = verifier.verify(file, manifestFor(sha, versionCode = 3L), installedVersionCode = 3L)
        assertEquals(
            ApkVerificationResult.Rejected(OtaError.DowngradeOrSameVersion),
            result,
        )
    }
}
