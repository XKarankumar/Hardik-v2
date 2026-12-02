package com.example.ota

enum class OtaCheckInterval(val label: String, val hours: Long) {
    SIX_HOURS("Every 6 hours", 6L),
    TWELVE_HOURS("Every 12 hours", 12L),
    DAILY("Daily", 24L),
    WEEKLY("Weekly", 168L);

    fun toMillis(): Long = hours * 3_600_000L
}

enum class OtaInstallSource(val label: String) {
    DIRECT_GITHUB_OTA("GitHub Releases OTA"),
    PLAY_STORE("Google Play Store"),
}

data class OtaManifest(
    val versionName: String,
    val versionCode: Long,
    val apkDownloadUrl: String,
    val apkSha256: String,
    val fileSizeBytes: Long,
    val releaseNotes: String,
    val releaseDate: String,
    val minimumSupportedVersion: String,
    val mandatoryUpdate: Boolean,
    val rolloutPercentage: Int,
)

sealed class OtaError(
    val title: String,
    val message: String,
    val canRetry: Boolean = true,
    val recoveryHint: String = "Your current AUDIO OS version and settings remain unchanged. Tap Check Again to retry.",
) {
    data object ManifestUrlNotConfigured : OtaError(
        title = "Update endpoint not configured",
        message = "Configure an HTTPS manifest URL (OTA_MANIFEST_URL) in Secrets or Update Manager Settings.",
        canRetry = false,
        recoveryHint = "Open HTTPS Manifest Endpoint below and set your GitHub Pages update-manifest.json URL.",
    )

    data object SigningCertNotPinned : OtaError(
        title = "Signing certificate not pinned",
        message = "Configure OTA_SIGNING_CERT_SHA256 in Secrets / .env before installing sideloaded updates.",
        canRetry = false,
        recoveryHint = "Pin your release certificate SHA-256 in Secrets / .env and rebuild the signed release APK.",
    )

    data object NoInternet : OtaError(
        title = "No internet connection",
        message = "Reconnect to Wi-Fi or mobile data and check again.",
    )

    data object SlowOrTimedOutNetwork : OtaError(
        title = "Connection timed out",
        message = "The update server took too long to respond. Tap Check Again to retry.",
    )

    data class InvalidManifest(val detail: String) : OtaError(
        title = "Invalid update manifest",
        message = detail,
    )

    data class UnavailableReleaseUrl(val httpCode: Int? = null) : OtaError(
        title = "Release asset unavailable",
        message = if (httpCode != null) {
            "Release endpoint returned HTTP $httpCode. Verify the GitHub Release asset URL."
        } else {
            "Release asset URL could not be reached or failed HTTPS validation."
        },
        recoveryHint = "Wait for the GitHub Actions release workflow to finish uploading assets, then tap Check Again.",
    )

    data class InsufficientStorage(val requiredMb: Long, val availableMb: Long) : OtaError(
        title = "Insufficient storage",
        message = "Need at least ${requiredMb} MB free to download safely (${availableMb} MB available).",
        recoveryHint = "Free at least ${requiredMb} MB of device storage and resume the update.",
    )

    data object DownloadInterrupted : OtaError(
        title = "Download interrupted",
        message = "Partial progress was preserved. Tap Resume Download to continue.",
    )

    data object ChecksumMismatch : OtaError(
        title = "Checksum verification failed",
        message = "The downloaded APK SHA-256 did not match the manifest. The file was rejected and removed.",
        canRetry = true,
        recoveryHint = "Re-download on a stable connection. If this persists, verify checksums.sha256 in GitHub Releases.",
    )

    data object InvalidPackageName : OtaError(
        title = "Package identity mismatch",
        message = "The APK applicationId does not match AUDIO OS. Installation blocked.",
        canRetry = false,
        recoveryHint = "Your installed AUDIO OS build was not modified. Only install APKs built for this package ID.",
    )

    data object UntrustedSigningCertificate : OtaError(
        title = "Untrusted signing certificate",
        message = "APK signing certificate does not match the pinned AUDIO OS certificate. Installation blocked.",
        canRetry = false,
        recoveryHint = "Keep your current version. Release APKs must be signed with the exact pinned upload key.",
    )

    data object DowngradeOrSameVersion : OtaError(
        title = "Version check rejected",
        message = "The APK versionCode is not newer than the installed version.",
        canRetry = false,
        recoveryHint = "Android blocks in-place downgrades. To roll back manually, back up settings, uninstall, and install an older signed GitHub Release APK, or publish a higher versionCode fix.",
    )

    data object UnsupportedAndroidVersion : OtaError(
        title = "Incompatible Android version",
        message = "This update requires a newer Android OS version than your device supports.",
        canRetry = false,
        recoveryHint = "Remain on your current AUDIO OS version until your device OS is upgraded.",
    )

    data object UnknownAppSourcesDenied : OtaError(
        title = "Install permission required",
        message = "Allow AUDIO OS to install unknown apps in Android Settings to apply this verified update.",
        canRetry = true,
        recoveryHint = "Tap Allow above to grant permission, then tap Install Update again.",
    )

    data object InstallationCancelled : OtaError(
        title = "Installation cancelled",
        message = "Your existing AUDIO OS installation and settings remain intact.",
        canRetry = true,
        recoveryHint = "No changes were applied. You can install later from the verified package or re-check anytime.",
    )

    data class InstallFailed(val detail: String) : OtaError(
        title = "Installation failed",
        message = detail,
        canRetry = true,
        recoveryHint = "Your previous AUDIO OS installation remains intact. Retry installation or download the release APK directly from GitHub Releases if needed.",
    )
}

sealed interface OtaStatus {
    data object Idle : OtaStatus
    data object CheckingForUpdates : OtaStatus
    data object UpToDate : OtaStatus
    data object UpdateAvailable : OtaStatus
    data class Downloading(val downloadedBytes: Long, val totalBytes: Long) : OtaStatus
    data class DownloadPaused(val downloadedBytes: Long, val totalBytes: Long, val reason: String) : OtaStatus
    data object DownloadCompleted : OtaStatus
    data object VerifyingPackage : OtaStatus
    data object ReadyToInstall : OtaStatus
    data object InstallationPending : OtaStatus
    data class UpdateFailed(val error: OtaError) : OtaStatus
}

data class OtaHistoryEntry(
    val timestampEpochMs: Long,
    val versionName: String,
    val versionCode: Long,
    val outcome: String,
)

data class OtaManagerState(
    val installedVersionName: String = "1.0",
    val installedVersionCode: Long = 1L,
    val installSource: OtaInstallSource = OtaInstallSource.DIRECT_GITHUB_OTA,
    val status: OtaStatus = OtaStatus.Idle,
    val latestManifest: OtaManifest? = null,
    val isMandatoryRequired: Boolean = false,
    val autoUpdateEnabled: Boolean = true,
    val checkInterval: OtaCheckInterval = OtaCheckInterval.DAILY,
    val configuredManifestUrl: String = "",
    val hasPinnedCert: Boolean = false,
    val lastCheckEpochMs: Long = 0L,
    val lastSuccessfulCheckEpochMs: Long = 0L,
    val canInstallUnknownSources: Boolean = false,
    val snoozedUntilEpochMs: Long = 0L,
    val updateHistory: List<OtaHistoryEntry> = emptyList(),
) {
    val statusLabel: String
        get() = when (status) {
            OtaStatus.Idle -> "Ready to check"
            OtaStatus.CheckingForUpdates -> "Checking for updates..."
            OtaStatus.UpToDate -> "You're up to date"
            OtaStatus.UpdateAvailable -> "Update available"
            is OtaStatus.Downloading -> "Downloading..."
            is OtaStatus.DownloadPaused -> "Download paused"
            OtaStatus.DownloadCompleted -> "Download completed"
            OtaStatus.VerifyingPackage -> "Verifying package..."
            OtaStatus.ReadyToInstall -> "Ready to install"
            OtaStatus.InstallationPending -> "Installation pending"
            is OtaStatus.UpdateFailed -> "Update failed"
        }
}
