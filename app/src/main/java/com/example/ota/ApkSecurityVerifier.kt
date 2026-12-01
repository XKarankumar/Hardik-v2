package com.example.ota

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

data class ParsedApkMetadata(
    val packageName: String,
    val versionCode: Long,
    val signingCertSha256s: List<String>,
    val minSdkVersion: Int,
)

interface ApkArchiveInspector {
    fun inspect(apkFile: File): ParsedApkMetadata?
}

class AndroidApkArchiveInspector(private val context: Context) : ApkArchiveInspector {
    @Suppress("DEPRECATION")
    override fun inspect(apkFile: File): ParsedApkMetadata? {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }

        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(
                apkFile.absolutePath,
                PackageManager.PackageInfoFlags.of(flags.toLong()),
            )
        } else {
            pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
        } ?: return null

        val rawSignatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo
            if (signingInfo == null) {
                emptyList()
            } else if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners.toList()
            } else {
                signingInfo.signingCertificateHistory.toList()
            }
        } else {
            info.signatures?.toList().orEmpty()
        }

        val certFingerprints = rawSignatures.map { sig ->
            ApkSecurityVerifier.sha256Hex(sig.toByteArray())
        }

        val minSdk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            info.applicationInfo?.minSdkVersion ?: 1
        } else {
            1
        }

        return ParsedApkMetadata(
            packageName = info.packageName,
            versionCode = PackageInfoCompat.getLongVersionCode(info),
            signingCertSha256s = certFingerprints,
            minSdkVersion = minSdk,
        )
    }
}

sealed interface ApkVerificationResult {
    data class Verified(val computedSha256: String, val metadata: ParsedApkMetadata) : ApkVerificationResult
    data class Rejected(val error: OtaError) : ApkVerificationResult
}

class ApkSecurityVerifier(
    private val expectedPackageName: String,
    private val pinnedCertSha256: String,
    private val archiveInspector: ApkArchiveInspector,
    private val deviceSdkInt: Int = Build.VERSION.SDK_INT,
) {
    private val sha256Pattern = Regex("^[A-F0-9]{64}$")

    fun normalizedPinnedFingerprint(): String {
        val cleaned = pinnedCertSha256.replace(":", "").trim().uppercase()
        return if (cleaned == "MY_OTA_SIGNING_CERT_SHA256") "" else cleaned
    }

    fun isPinConfigured(): Boolean = sha256Pattern.matches(normalizedPinnedFingerprint())

    fun verify(
        apkFile: File,
        manifest: OtaManifest,
        installedVersionCode: Long,
    ): ApkVerificationResult {
        if (!isPinConfigured()) {
            return ApkVerificationResult.Rejected(OtaError.SigningCertNotPinned)
        }
        if (!OtaManifestParser.isValidHttpsUrl(manifest.apkDownloadUrl)) {
            return ApkVerificationResult.Rejected(OtaError.UnavailableReleaseUrl())
        }
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            return ApkVerificationResult.Rejected(OtaError.DownloadInterrupted)
        }

        val actualFileSha256 = calculateFileSha256(apkFile)
        val expectedFileSha256 = manifest.apkSha256.trim().uppercase()
        if (!constantTimeEqualsHex(actualFileSha256, expectedFileSha256)) {
            return ApkVerificationResult.Rejected(OtaError.ChecksumMismatch)
        }

        val metadata = archiveInspector.inspect(apkFile)
            ?: return ApkVerificationResult.Rejected(
                OtaError.InstallFailed("Unable to parse downloaded APK archive."),
            )

        if (metadata.packageName != expectedPackageName) {
            return ApkVerificationResult.Rejected(OtaError.InvalidPackageName)
        }
        if (metadata.minSdkVersion > deviceSdkInt) {
            return ApkVerificationResult.Rejected(OtaError.UnsupportedAndroidVersion)
        }
        if (metadata.versionCode <= installedVersionCode || metadata.versionCode != manifest.versionCode) {
            return ApkVerificationResult.Rejected(OtaError.DowngradeOrSameVersion)
        }

        val pinned = normalizedPinnedFingerprint()
        val hasTrustedSigner = metadata.signingCertSha256s.any { certSha ->
            constantTimeEqualsHex(certSha.uppercase(), pinned)
        }
        if (!hasTrustedSigner) {
            return ApkVerificationResult.Rejected(OtaError.UntrustedSigningCertificate)
        }

        return ApkVerificationResult.Verified(actualFileSha256, metadata)
    }

    companion object {
        fun calculateFileSha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(16 * 1024)
            FileInputStream(file).use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
            }
            return digest.digest().joinToString("") { "%02X".format(it) }
        }

        fun sha256Hex(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            return digest.joinToString("") { "%02X".format(it) }
        }

        private fun constantTimeEqualsHex(a: String, b: String): Boolean {
            if (a.length != b.length) return false
            return MessageDigest.isEqual(a.toByteArray(Charsets.UTF_8), b.toByteArray(Charsets.UTF_8))
        }
    }
}
