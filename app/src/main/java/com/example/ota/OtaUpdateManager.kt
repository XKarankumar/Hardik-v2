package com.example.ota

import android.app.Activity
import android.content.Context
import android.content.Intent
import com.example.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

class OtaUpdateManager(
    private val context: Context,
    private val prefsStore: OtaPreferencesStore = OtaPreferencesStore(context),
    private val downloader: OtaNetworkDownloader = OtaNetworkDownloader(),
    private val verifier: ApkSecurityVerifier = ApkSecurityVerifier(
        expectedPackageName = BuildConfig.APPLICATION_ID,
        pinnedCertSha256 = BuildConfig.OTA_SIGNING_CERT_SHA256,
        archiveInspector = AndroidApkArchiveInspector(context),
    ),
    private val notificationManager: OtaNotificationManager = OtaNotificationManager(context),
    private val packageInstaller: OtaPackageInstaller = OtaPackageInstaller(context),
    private val workScheduler: OtaWorkScheduler = OtaWorkScheduler(context),
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(
        OtaManagerState(
            installedVersionName = BuildConfig.VERSION_NAME,
            installedVersionCode = BuildConfig.VERSION_CODE.toLong(),
            installSource = packageInstaller.detectInstallSource(),
            hasPinnedCert = verifier.isPinConfigured(),
            canInstallUnknownSources = packageInstaller.canRequestPackageInstalls(),
        ),
    )
    val state: StateFlow<OtaManagerState> = _state.asStateFlow()

    private var downloadJob: Job? = null
    private var stagedVerifiedApk: File? = null

    init {
        notificationManager.ensureChannels()
        observePersistedSettings()
        observeBusEvents()
    }

    private fun observePersistedSettings() {
        scope.launch {
            prefsStore.stateFlow.collect { persisted ->
                val effectiveUrl = prefsStore.resolveEffectiveManifestUrl(persisted)
                val cachedManifest = persisted.cachedManifestJson
                    .takeIf { it.isNotBlank() }
                    ?.let { OtaManifestParser.parse(it).getOrNull() }

                _state.update { curr ->
                    val resolvedManifest = curr.latestManifest ?: cachedManifest
                    val mandatory = resolvedManifest?.let {
                        VersionComparator.isMandatoryUpdate(curr.installedVersionName, it)
                    } ?: false

                    curr.copy(
                        autoUpdateEnabled = persisted.autoUpdateEnabled,
                        checkInterval = persisted.checkInterval,
                        configuredManifestUrl = effectiveUrl,
                        lastCheckEpochMs = persisted.lastCheckEpochMs,
                        lastSuccessfulCheckEpochMs = persisted.lastSuccessfulCheckEpochMs,
                        snoozedUntilEpochMs = persisted.snoozedUntilEpochMs,
                        updateHistory = persisted.updateHistory,
                        latestManifest = resolvedManifest,
                        isMandatoryRequired = mandatory,
                        canInstallUnknownSources = packageInstaller.canRequestPackageInstalls(),
                    )
                }
            }
        }
    }

    private fun observeBusEvents() {
        scope.launch {
            OtaUpdateBus.installEvents.collect { event ->
                when (event) {
                    OtaInstallEvent.PendingUserAction -> {
                        _state.update { it.copy(status = OtaStatus.InstallationPending) }
                    }
                    OtaInstallEvent.Succeeded -> {
                        val manifest = _state.value.latestManifest
                        if (manifest != null) {
                            prefsStore.appendHistory(
                                OtaHistoryEntry(
                                    timestampEpochMs = System.currentTimeMillis(),
                                    versionName = manifest.versionName,
                                    versionCode = manifest.versionCode,
                                    outcome = "Installed",
                                ),
                            )
                        }
                        _state.update { it.copy(status = OtaStatus.UpToDate) }
                    }
                    OtaInstallEvent.Cancelled -> {
                        val manifest = _state.value.latestManifest
                        if (manifest != null) {
                            prefsStore.appendHistory(
                                OtaHistoryEntry(
                                    timestampEpochMs = System.currentTimeMillis(),
                                    versionName = manifest.versionName,
                                    versionCode = manifest.versionCode,
                                    outcome = "Cancelled by user",
                                ),
                            )
                        }
                        _state.update {
                            it.copy(status = OtaStatus.UpdateFailed(OtaError.InstallationCancelled))
                        }
                    }
                    is OtaInstallEvent.Failed -> {
                        _state.update {
                            it.copy(
                                status = OtaStatus.UpdateFailed(
                                    OtaError.InstallFailed(event.message),
                                ),
                            )
                        }
                    }
                }
            }
        }

        scope.launch {
            OtaUpdateBus.notificationActions.collect { action ->
                when (action) {
                    OtaNotificationAction.DownloadNow -> startOrResumeDownload()
                    is OtaNotificationAction.RemindLater -> remindMeLater()
                }
            }
        }
    }

    fun initializeScheduleAndAutoCheck() {
        scope.launch {
            val persisted = prefsStore.stateFlow.first()
            workScheduler.scheduleOrCancel(persisted.autoUpdateEnabled, persisted.checkInterval)
            if (persisted.autoUpdateEnabled) {
                val now = System.currentTimeMillis()
                val elapsed = now - persisted.lastSuccessfulCheckEpochMs
                if (persisted.lastSuccessfulCheckEpochMs == 0L || elapsed >= persisted.checkInterval.toMillis()) {
                    checkForUpdates(manual = false)
                } else {
                    restoreStatusFromCache(persisted)
                }
            }
        }
    }

    private suspend fun restoreStatusFromCache(persisted: PersistedOtaState) {
        val cached = persisted.cachedManifestJson
            .takeIf { it.isNotBlank() }
            ?.let { OtaManifestParser.parse(it).getOrNull() } ?: return

        val installedCode = BuildConfig.VERSION_CODE.toLong()
        val installedName = BuildConfig.VERSION_NAME
        val seed = prefsStore.getOrCreateRolloutSeed()
        val isNewer = VersionComparator.isUpdateAvailable(installedCode, cached)
        val eligible = VersionComparator.isEligibleForRollout(seed, cached, installedName)
        val mandatory = VersionComparator.isMandatoryUpdate(installedName, cached)

        _state.update {
            it.copy(
                latestManifest = cached,
                isMandatoryRequired = mandatory,
                status = if (isNewer && eligible) OtaStatus.UpdateAvailable else OtaStatus.UpToDate,
            )
        }
    }

    fun refreshPermissionsState() {
        _state.update {
            it.copy(
                canInstallUnknownSources = packageInstaller.canRequestPackageInstalls(),
                hasPinnedCert = verifier.isPinConfigured(),
            )
        }
    }

    fun checkForUpdates(manual: Boolean) {
        scope.launch {
            val persisted = prefsStore.stateFlow.first()
            val url = prefsStore.resolveEffectiveManifestUrl(persisted)
            if (url.isBlank()) {
                if (manual) {
                    _state.update {
                        it.copy(status = OtaStatus.UpdateFailed(OtaError.ManifestUrlNotConfigured))
                    }
                }
                return@launch
            }

            _state.update { it.copy(status = OtaStatus.CheckingForUpdates) }
            val now = System.currentTimeMillis()
            prefsStore.recordCheckAttempt(now)

            when (val result = downloader.fetchManifest(url)) {
                is ManifestFetchResult.Success -> {
                    val manifest = result.manifest
                    prefsStore.recordSuccessfulCheck(now, manifest)

                    val installedCode = BuildConfig.VERSION_CODE.toLong()
                    val installedName = BuildConfig.VERSION_NAME
                    val seed = prefsStore.getOrCreateRolloutSeed()

                    val isNewer = VersionComparator.isUpdateAvailable(installedCode, manifest)
                    val eligible = VersionComparator.isEligibleForRollout(seed, manifest, installedName)
                    val mandatory = VersionComparator.isMandatoryUpdate(installedName, manifest)

                    if (isNewer && eligible) {
                        val isSnoozed = !mandatory &&
                            persisted.snoozedVersionCode == manifest.versionCode &&
                            now < persisted.snoozedUntilEpochMs

                        val existingFile = File(otaDirectory(), "audio_os_v${manifest.versionCode}.apk")
                        val partFile = File(otaDirectory(), "audio_os_v${manifest.versionCode}.apk.part")

                        val nextStatus = when {
                            existingFile.exists() && existingFile.length() > 0L -> {
                                stagedVerifiedApk = existingFile
                                OtaStatus.ReadyToInstall
                            }
                            partFile.exists() && partFile.length() > 0L -> {
                                OtaStatus.DownloadPaused(
                                    downloadedBytes = partFile.length(),
                                    totalBytes = manifest.fileSizeBytes,
                                    reason = "Partial download found — tap Resume",
                                )
                            }
                            else -> OtaStatus.UpdateAvailable
                        }

                        _state.update {
                            it.copy(
                                latestManifest = manifest,
                                isMandatoryRequired = mandatory,
                                status = nextStatus,
                            )
                        }

                        val alreadyNotified = persisted.lastNotifiedVersionCode >= manifest.versionCode
                        if (!isSnoozed && !alreadyNotified) {
                            notificationManager.showUpdateAvailableNotification(manifest)
                            prefsStore.markVersionNotified(manifest.versionCode)
                        }
                    } else {
                        _state.update {
                            it.copy(
                                latestManifest = manifest,
                                isMandatoryRequired = false,
                                status = OtaStatus.UpToDate,
                            )
                        }
                    }
                }

                is ManifestFetchResult.Failure -> {
                    _state.update {
                        it.copy(status = OtaStatus.UpdateFailed(result.error))
                    }
                }
            }
        }
    }

    fun startOrResumeDownload(activity: Activity? = null) {
        val currentState = _state.value
        val manifest = currentState.latestManifest ?: return

        if (currentState.installSource == OtaInstallSource.PLAY_STORE) {
            if (activity != null) {
                packageInstaller.startPlayInAppUpdateIfAvailable(
                    activity = activity,
                    isImmediate = currentState.isMandatoryRequired,
                    onFallbackToPlayListing = {
                        runCatching { context.startActivity(packageInstaller.createPlayStoreFallbackIntent()) }
                    },
                )
            } else {
                runCatching { context.startActivity(packageInstaller.createPlayStoreFallbackIntent()) }
            }
            return
        }

        if (downloadJob?.isActive == true) return
        notificationManager.cancelAvailableNotification()

        downloadJob = scope.launch {
            _state.update {
                it.copy(status = OtaStatus.Downloading(0L, manifest.fileSizeBytes))
            }

            val result = downloader.downloadApk(
                manifest = manifest,
                targetDir = otaDirectory(),
                onProgress = { downloaded, total ->
                    val pct = if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else 0
                    _state.update {
                        it.copy(status = OtaStatus.Downloading(downloaded, total))
                    }
                    notificationManager.showDownloadProgress(
                        versionName = manifest.versionName,
                        percent = pct,
                        downloadedMb = formatMegabytes(downloaded),
                        totalMb = formatMegabytes(total),
                    )
                },
            )

            when (result) {
                is ApkDownloadResult.Completed -> {
                    notificationManager.cancelProgressNotification()
                    _state.update { it.copy(status = OtaStatus.DownloadCompleted) }
                    verifyAndStageApk(result.apkFile, manifest)
                }

                is ApkDownloadResult.Paused -> {
                    notificationManager.cancelProgressNotification()
                    _state.update {
                        it.copy(
                            status = OtaStatus.DownloadPaused(
                                downloadedBytes = result.downloadedBytes,
                                totalBytes = result.totalBytes,
                                reason = result.reason,
                            ),
                        )
                    }
                }

                is ApkDownloadResult.Failure -> {
                    notificationManager.cancelProgressNotification()
                    _state.update { it.copy(status = OtaStatus.UpdateFailed(result.error)) }
                }
            }
        }
    }

    fun pauseDownload() {
        downloadJob?.cancel()
        downloadJob = null
    }

    private suspend fun verifyAndStageApk(apkFile: File, manifest: OtaManifest) {
        _state.update { it.copy(status = OtaStatus.VerifyingPackage) }
        val verification = verifier.verify(
            apkFile = apkFile,
            manifest = manifest,
            installedVersionCode = BuildConfig.VERSION_CODE.toLong(),
        )
        when (verification) {
            is ApkVerificationResult.Verified -> {
                stagedVerifiedApk = apkFile
                notificationManager.showReadyToInstall(manifest.versionName)
                prefsStore.appendHistory(
                    OtaHistoryEntry(
                        timestampEpochMs = System.currentTimeMillis(),
                        versionName = manifest.versionName,
                        versionCode = manifest.versionCode,
                        outcome = "Verified & ready",
                    ),
                )
                _state.update { it.copy(status = OtaStatus.ReadyToInstall) }
            }
            is ApkVerificationResult.Rejected -> {
                stagedVerifiedApk = null
                runCatching { apkFile.delete() }
                prefsStore.appendHistory(
                    OtaHistoryEntry(
                        timestampEpochMs = System.currentTimeMillis(),
                        versionName = manifest.versionName,
                        versionCode = manifest.versionCode,
                        outcome = "Rejected: ${verification.error.title}",
                    ),
                )
                _state.update { it.copy(status = OtaStatus.UpdateFailed(verification.error)) }
            }
        }
    }

    fun installVerifiedUpdate(activity: Activity? = null) {
        val currentState = _state.value
        val manifest = currentState.latestManifest ?: return

        if (currentState.installSource == OtaInstallSource.PLAY_STORE) {
            startOrResumeDownload(activity)
            return
        }

        if (!packageInstaller.canRequestPackageInstalls()) {
            _state.update {
                it.copy(
                    canInstallUnknownSources = false,
                    status = OtaStatus.UpdateFailed(OtaError.UnknownAppSourcesDenied),
                )
            }
            return
        }

        val apkFile = stagedVerifiedApk
            ?: File(otaDirectory(), "audio_os_v${manifest.versionCode}.apk").takeIf { it.exists() }
            ?: run {
                _state.update {
                    it.copy(status = OtaStatus.UpdateFailed(OtaError.DownloadInterrupted))
                }
                return
            }

        scope.launch {
            _state.update { it.copy(status = OtaStatus.VerifyingPackage) }
            val recheck = verifier.verify(
                apkFile = apkFile,
                manifest = manifest,
                installedVersionCode = BuildConfig.VERSION_CODE.toLong(),
            )
            if (recheck is ApkVerificationResult.Rejected) {
                runCatching { apkFile.delete() }
                stagedVerifiedApk = null
                _state.update { it.copy(status = OtaStatus.UpdateFailed(recheck.error)) }
                return@launch
            }

            _state.update { it.copy(status = OtaStatus.InstallationPending) }
            val commitResult = packageInstaller.commitVerifiedApkInstall(apkFile)
            commitResult.onFailure { err ->
                _state.update {
                    it.copy(
                        status = OtaStatus.UpdateFailed(
                            OtaError.InstallFailed(err.message ?: "Unable to open Android installer."),
                        ),
                    )
                }
            }
        }
    }

    fun openUnknownAppSourcesSettings(): Intent = packageInstaller.createUnknownAppSourcesSettingsIntent()

    fun remindMeLater() {
        val manifest = _state.value.latestManifest ?: return
        if (_state.value.isMandatoryRequired) return
        scope.launch {
            val snoozeUntil = System.currentTimeMillis() + 24L * 3_600_000L
            prefsStore.snoozeVersion(manifest.versionCode, snoozeUntil)
            notificationManager.cancelAvailableNotification()
            _state.update { it.copy(snoozedUntilEpochMs = snoozeUntil) }
        }
    }

    fun setAutoUpdateEnabled(enabled: Boolean) {
        scope.launch {
            prefsStore.setAutoUpdateEnabled(enabled)
            workScheduler.scheduleOrCancel(enabled, _state.value.checkInterval)
        }
    }

    fun setCheckInterval(interval: OtaCheckInterval) {
        scope.launch {
            prefsStore.setCheckInterval(interval)
            workScheduler.scheduleOrCancel(_state.value.autoUpdateEnabled, interval)
        }
    }

    fun saveManifestUrl(url: String) {
        scope.launch {
            prefsStore.setManifestUrlOverride(url)
        }
    }

    private fun otaDirectory(): File = File(context.filesDir, "ota_updates")

    companion object {
        fun formatMegabytes(bytes: Long): String {
            val mb = bytes.toDouble() / (1024.0 * 1024.0)
            return String.format(Locale.US, "%.1f MB", mb)
        }
    }
}
