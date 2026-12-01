package com.example.ota

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.BuildConfig
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class OtaUpdateWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefsStore = OtaPreferencesStore(applicationContext)
        val persisted = prefsStore.stateFlow.first()

        if (!persisted.autoUpdateEnabled) {
            return Result.success()
        }

        val manifestUrl = prefsStore.resolveEffectiveManifestUrl(persisted)
        if (manifestUrl.isBlank()) {
            return Result.success()
        }

        val now = System.currentTimeMillis()
        val elapsedSinceSuccess = now - persisted.lastSuccessfulCheckEpochMs
        if (persisted.lastSuccessfulCheckEpochMs > 0L && elapsedSinceSuccess < persisted.checkInterval.toMillis()) {
            return Result.success()
        }

        prefsStore.recordCheckAttempt(now)
        val downloader = downloaderFactory()
        return when (val fetchResult = downloader.fetchManifest(manifestUrl)) {
            is ManifestFetchResult.Success -> {
                val manifest = fetchResult.manifest
                prefsStore.recordSuccessfulCheck(now, manifest)

                val installedCode = BuildConfig.VERSION_CODE.toLong()
                val installedName = BuildConfig.VERSION_NAME
                val rolloutSeed = prefsStore.getOrCreateRolloutSeed()

                val isNewer = VersionComparator.isUpdateAvailable(installedCode, manifest)
                val eligible = VersionComparator.isEligibleForRollout(rolloutSeed, manifest, installedName)
                val alreadyNotified = persisted.lastNotifiedVersionCode >= manifest.versionCode

                if (isNewer && eligible && !alreadyNotified) {
                    OtaNotificationManager(applicationContext).showUpdateAvailableNotification(manifest)
                    prefsStore.markVersionNotified(manifest.versionCode)
                }
                Result.success()
            }
            is ManifestFetchResult.Failure -> {
                when (fetchResult.error) {
                    is OtaError.NoInternet,
                    is OtaError.SlowOrTimedOutNetwork -> Result.retry()
                    else -> Result.failure()
                }
            }
        }
    }

    companion object {
        internal var downloaderFactory: () -> OtaNetworkDownloader = { OtaNetworkDownloader() }
    }
}

class OtaWorkScheduler(private val context: Context) {
    fun scheduleOrCancel(enabled: Boolean, interval: OtaCheckInterval) {
        val workManager = WorkManager.getInstance(context)
        if (!enabled) {
            workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
            return
        }

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()

        val request = PeriodicWorkRequestBuilder<OtaUpdateWorker>(
            repeatInterval = interval.hours.coerceAtLeast(1L),
            repeatIntervalTimeUnit = TimeUnit.HOURS,
        )
            .setConstraints(constraints)
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                30L,
                TimeUnit.SECONDS,
            )
            .build()

        workManager.enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    companion object {
        const val UNIQUE_WORK_NAME = "audio_os_ota_periodic_check"
    }
}
