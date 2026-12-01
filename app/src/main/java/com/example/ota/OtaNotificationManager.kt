package com.example.ota

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object OtaNotificationConstants {
    const val CHANNEL_UPDATES = "audio_os_ota_updates"
    const val CHANNEL_PROGRESS = "audio_os_ota_progress"
    const val NOTIFICATION_ID_AVAILABLE = 4001
    const val NOTIFICATION_ID_PROGRESS = 4002

    const val ACTION_DOWNLOAD_NOW = "com.example.ota.ACTION_DOWNLOAD_NOW"
    const val ACTION_REMIND_LATER = "com.example.ota.ACTION_REMIND_LATER"
    const val EXTRA_VERSION_CODE = "extra_version_code"
    const val EXTRA_OPEN_UPDATES = "extra_open_updates"
}

class OtaNotificationManager(private val context: Context) {

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

            val updatesChannel = NotificationChannel(
                OtaNotificationConstants.CHANNEL_UPDATES,
                "AUDIO OS Updates",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Notifies when a verified AUDIO OS app update is available."
            }

            val progressChannel = NotificationChannel(
                OtaNotificationConstants.CHANNEL_PROGRESS,
                "Update Downloads",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Shows progress while downloading AUDIO OS updates."
                setShowBadge(false)
            }

            nm.createNotificationChannel(updatesChannel)
            nm.createNotificationChannel(progressChannel)
        }
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @SuppressLint("MissingPermission")
    fun showUpdateAvailableNotification(manifest: OtaManifest) {
        ensureChannels()
        if (!hasNotificationPermission()) return

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(OtaNotificationConstants.EXTRA_OPEN_UPDATES, true)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            101,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val downloadIntent = Intent(context, OtaNotificationActionReceiver::class.java).apply {
            action = OtaNotificationConstants.ACTION_DOWNLOAD_NOW
            putExtra(OtaNotificationConstants.EXTRA_VERSION_CODE, manifest.versionCode)
        }
        val downloadPendingIntent = PendingIntent.getBroadcast(
            context,
            102,
            downloadIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val laterIntent = Intent(context, OtaNotificationActionReceiver::class.java).apply {
            action = OtaNotificationConstants.ACTION_REMIND_LATER
            putExtra(OtaNotificationConstants.EXTRA_VERSION_CODE, manifest.versionCode)
        }
        val laterPendingIntent = PendingIntent.getBroadcast(
            context,
            103,
            laterIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = if (manifest.mandatoryUpdate) {
            "AUDIO OS Security Update Available"
        } else {
            "AUDIO OS Update Available"
        }
        val body = "Version ${manifest.versionName} is ready.\n${manifest.releaseNotes}"

        val builder = NotificationCompat.Builder(context, OtaNotificationConstants.CHANNEL_UPDATES)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText("Version ${manifest.versionName} is ready.")
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .addAction(0, "Download Update", downloadPendingIntent)

        if (!manifest.mandatoryUpdate) {
            builder.addAction(0, "Later", laterPendingIntent)
        }

        NotificationManagerCompat.from(context)
            .notify(OtaNotificationConstants.NOTIFICATION_ID_AVAILABLE, builder.build())
    }

    @SuppressLint("MissingPermission")
    fun showDownloadProgress(versionName: String, percent: Int, downloadedMb: String, totalMb: String) {
        ensureChannels()
        if (!hasNotificationPermission()) return

        val notification = NotificationCompat.Builder(context, OtaNotificationConstants.CHANNEL_PROGRESS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Downloading AUDIO OS $versionName")
            .setContentText("$downloadedMb / $totalMb ($percent%)")
            .setProgress(100, percent.coerceIn(0, 100), false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()

        NotificationManagerCompat.from(context)
            .notify(OtaNotificationConstants.NOTIFICATION_ID_PROGRESS, notification)
    }

    @SuppressLint("MissingPermission")
    fun showReadyToInstall(versionName: String) {
        ensureChannels()
        if (!hasNotificationPermission()) return

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(OtaNotificationConstants.EXTRA_OPEN_UPDATES, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            104,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, OtaNotificationConstants.CHANNEL_UPDATES)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("AUDIO OS $versionName Verified")
            .setContentText("Ready to install safely without losing your settings.")
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).cancel(OtaNotificationConstants.NOTIFICATION_ID_PROGRESS)
        NotificationManagerCompat.from(context)
            .notify(OtaNotificationConstants.NOTIFICATION_ID_AVAILABLE, notification)
    }

    fun cancelProgressNotification() {
        NotificationManagerCompat.from(context).cancel(OtaNotificationConstants.NOTIFICATION_ID_PROGRESS)
    }

    fun cancelAvailableNotification() {
        NotificationManagerCompat.from(context).cancel(OtaNotificationConstants.NOTIFICATION_ID_AVAILABLE)
    }
}

class OtaNotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val versionCode = intent.getLongExtra(OtaNotificationConstants.EXTRA_VERSION_CODE, 0L)
        val notifManager = OtaNotificationManager(context)
        when (action) {
            OtaNotificationConstants.ACTION_DOWNLOAD_NOW -> {
                notifManager.cancelAvailableNotification()
                OtaUpdateBus.emitNotificationAction(OtaNotificationAction.DownloadNow)
                val openIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(OtaNotificationConstants.EXTRA_OPEN_UPDATES, true)
                    putExtra(OtaNotificationConstants.ACTION_DOWNLOAD_NOW, true)
                }
                runCatching { context.startActivity(openIntent) }
            }
            OtaNotificationConstants.ACTION_REMIND_LATER -> {
                notifManager.cancelAvailableNotification()
                OtaUpdateBus.emitNotificationAction(OtaNotificationAction.RemindLater(versionCode))
            }
        }
    }
}
