package com.example.ota

import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.io.File
import java.io.FileInputStream

sealed interface OtaInstallEvent {
    data object PendingUserAction : OtaInstallEvent
    data object Succeeded : OtaInstallEvent
    data object Cancelled : OtaInstallEvent
    data class Failed(val message: String) : OtaInstallEvent
}

sealed interface OtaNotificationAction {
    data object DownloadNow : OtaNotificationAction
    data class RemindLater(val versionCode: Long) : OtaNotificationAction
}

object OtaUpdateBus {
    private val _installEvents = MutableSharedFlow<OtaInstallEvent>(extraBufferCapacity = 8)
    val installEvents: SharedFlow<OtaInstallEvent> = _installEvents.asSharedFlow()

    private val _notificationActions = MutableSharedFlow<OtaNotificationAction>(extraBufferCapacity = 8)
    val notificationActions: SharedFlow<OtaNotificationAction> = _notificationActions.asSharedFlow()

    fun emitInstallEvent(event: OtaInstallEvent) {
        _installEvents.tryEmit(event)
    }

    fun emitNotificationAction(action: OtaNotificationAction) {
        _notificationActions.tryEmit(action)
    }
}

class OtaPackageInstaller(private val context: Context) {

    fun detectInstallSource(): OtaInstallSource {
        val installer = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getInstallerPackageName(context.packageName)
            }
        }.getOrNull()

        return if (installer == "com.android.vending") {
            OtaInstallSource.PLAY_STORE
        } else {
            OtaInstallSource.DIRECT_GITHUB_OTA
        }
    }

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun createUnknownAppSourcesSettingsIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createPlayStoreFallbackIntent(): Intent {
        return Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://play.google.com/store/apps/details?id=${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun startPlayInAppUpdateIfAvailable(
        activity: Activity,
        isImmediate: Boolean,
        onFallbackToPlayListing: () -> Unit,
    ) {
        val appUpdateManager = AppUpdateManagerFactory.create(context)
        val updateType = if (isImmediate) AppUpdateType.IMMEDIATE else AppUpdateType.FLEXIBLE
        appUpdateManager.appUpdateInfo
            .addOnSuccessListener { info ->
                if (info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                    info.isUpdateTypeAllowed(updateType)
                ) {
                    runCatching {
                        appUpdateManager.startUpdateFlow(
                            info,
                            activity,
                            AppUpdateOptions.newBuilder(updateType).build(),
                        )
                    }.onFailure { onFallbackToPlayListing() }
                } else {
                    onFallbackToPlayListing()
                }
            }
            .addOnFailureListener {
                onFallbackToPlayListing()
            }
    }

    fun commitVerifiedApkInstall(apkFile: File): Result<Int> {
        return runCatching {
            val packageInstaller = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL,
            ).apply {
                setAppPackageName(context.packageName)
                setSize(apkFile.length())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
                }
            }

            val sessionId = packageInstaller.createSession(params)
            val session = packageInstaller.openSession(sessionId)
            session.use { activeSession ->
                activeSession.openWrite("audio_os_ota.apk", 0, apkFile.length()).use { out ->
                    FileInputStream(apkFile).use { input ->
                        input.copyTo(out)
                    }
                    activeSession.fsync(out)
                }

                val callbackIntent = Intent(context, OtaInstallResultReceiver::class.java).apply {
                    action = ACTION_INSTALL_RESULT
                }
                val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                } else {
                    PendingIntent.FLAG_UPDATE_CURRENT
                }
                val statusIntent = PendingIntent.getBroadcast(
                    context,
                    sessionId,
                    callbackIntent,
                    flags,
                )
                activeSession.commit(statusIntent.intentSender)
            }
            sessionId
        }
    }

    companion object {
        const val ACTION_INSTALL_RESULT = "com.example.ota.ACTION_INSTALL_RESULT"
    }
}

class OtaInstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != OtaPackageInstaller.ACTION_INSTALL_RESULT) return

        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val statusMsg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirmIntent = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                if (confirmIntent != null) {
                    confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    OtaUpdateBus.emitInstallEvent(OtaInstallEvent.PendingUserAction)
                    runCatching { context.startActivity(confirmIntent) }
                        .onFailure {
                            OtaUpdateBus.emitInstallEvent(
                                OtaInstallEvent.Failed(it.message ?: "Unable to launch system installer."),
                            )
                        }
                } else {
                    OtaUpdateBus.emitInstallEvent(
                        OtaInstallEvent.Failed("Missing confirmation intent from Android PackageInstaller."),
                    )
                }
            }
            PackageInstaller.STATUS_SUCCESS -> {
                OtaUpdateBus.emitInstallEvent(OtaInstallEvent.Succeeded)
            }
            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                OtaUpdateBus.emitInstallEvent(OtaInstallEvent.Cancelled)
            }
            else -> {
                OtaUpdateBus.emitInstallEvent(
                    OtaInstallEvent.Failed(statusMsg ?: "PackageInstaller returned status $status."),
                )
            }
        }
    }
}
