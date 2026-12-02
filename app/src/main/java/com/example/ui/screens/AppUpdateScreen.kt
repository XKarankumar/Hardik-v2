package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.ota.OtaCheckInterval
import com.example.ota.OtaInstallSource
import com.example.ota.OtaManagerState
import com.example.ota.OtaNotificationManager
import com.example.ota.OtaStatus
import com.example.ota.OtaUpdateManager
import com.example.ui.components.FrostedGlassCard
import com.example.ui.components.GlowingStatusBeacon
import com.example.ui.components.MonochromeSwitch
import com.example.ui.components.SegmentedPillSelector
import com.example.ui.components.StatusBadgePill
import com.example.ui.theme.LocalStudioGlass
import com.example.ui.theme.MonoSmallStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AppUpdateScreen(
    otaState: OtaManagerState,
    onBack: () -> Unit,
    onCheckAgain: () -> Unit,
    onStartOrResumeDownload: (Activity?) -> Unit,
    onPauseDownload: () -> Unit,
    onInstallVerified: (Activity?) -> Unit,
    onRemindLater: () -> Unit,
    onOpenUnknownSourcesSettings: () -> Unit,
    onToggleAutoUpdate: (Boolean) -> Unit,
    onSelectCheckInterval: (OtaCheckInterval) -> Unit,
    onSaveManifestUrl: (String) -> Unit,
    onRefreshPermissions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = LocalStudioGlass.current
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current

    val notifHelper = remember(context) { OtaNotificationManager(context) }
    var hasNotificationPerm by remember { mutableStateOf(notifHelper.hasNotificationPermission()) }
    var showEndpointEditor by remember { mutableStateOf(false) }
    var urlDraft by remember(otaState.configuredManifestUrl) {
        mutableStateOf(otaState.configuredManifestUrl)
    }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotificationPerm = granted
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshPermissions()
                hasNotificationPerm = notifHelper.hasNotificationPermission()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(glass.glassSurface)
                        .border(1.dp, glass.glassBorder, CircleShape)
                        .clickable(role = Role.Button, onClick = onBack)
                        .testTag("ota_back_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(id = R.string.cd_back),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column {
                    Text(
                        text = "AUDIO OS Update",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "SYSTEM OTA · ${otaState.installSource.label.uppercase()}",
                        style = MonoSmallStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            StatusBadgePill(
                text = "v${otaState.installedVersionName}",
                textColor = MaterialTheme.colorScheme.primary,
                backgroundColor = glass.glassSurface,
                borderColor = glass.glassBorder,
            )
        }

        // Primary AUDIO OS Update Hero Card
        FrostedGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 32.dp,
            showSheen = otaState.status !is OtaStatus.UpdateFailed,
            testTag = "ota_hero_card",
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF111114))
                        .border(1.dp, glass.glassBorder, RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_art_1796119801331),
                        contentDescription = "AUDIO OS logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "AUDIO OS",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        GlowingStatusBeacon(
                            active = otaState.status is OtaStatus.UpdateAvailable ||
                                otaState.status is OtaStatus.ReadyToInstall,
                        )
                    }
                    Text(
                        text = "Installed: v${otaState.installedVersionName} (${otaState.installedVersionCode})",
                        style = MonoSmallStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = otaState.latestManifest?.let {
                            "Latest: v${it.versionName} (${it.versionCode})"
                        } ?: "Latest: Not checked yet",
                        style = MonoSmallStyle,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Status Pill Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(glass.glassInnerSurface)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    when (otaState.status) {
                        OtaStatus.CheckingForUpdates,
                        OtaStatus.VerifyingPackage,
                        OtaStatus.InstallationPending -> {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        OtaStatus.UpToDate,
                        OtaStatus.ReadyToInstall,
                        OtaStatus.DownloadCompleted -> {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = glass.success,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        is OtaStatus.UpdateFailed -> {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        else -> {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Text(
                        text = otaState.statusLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("ota_status_label"),
                    )
                }

                otaState.latestManifest?.let { manifest ->
                    Text(
                        text = OtaUpdateManager.formatMegabytes(manifest.fileSizeBytes),
                        style = MonoSmallStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Mandatory Security Update Banner
            AnimatedVisibility(visible = otaState.isMandatoryRequired && otaState.latestManifest != null) {
                Column {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Mandatory Security Update",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Text(
                                text = "Minimum supported version is v${otaState.latestManifest?.minimumSupportedVersion ?: ""}. Install to keep AUDIO OS protected.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }
            }

            // Download Progress Bar
            val downloadBytesPair: Pair<Long, Long>? = when (val st = otaState.status) {
                is OtaStatus.Downloading -> st.downloadedBytes to st.totalBytes
                is OtaStatus.DownloadPaused -> st.downloadedBytes to st.totalBytes
                else -> null
            }
            if (downloadBytesPair != null) {
                val (downloaded, total) = downloadBytesPair
                val targetProgress = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                val animatedProgress by animateFloatAsState(
                    targetValue = targetProgress,
                    animationSpec = tween(160),
                    label = "ota_dl_progress",
                )
                val pct = (targetProgress * 100f).toInt()
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${OtaUpdateManager.formatMegabytes(downloaded)} / ${OtaUpdateManager.formatMegabytes(total)}",
                            style = MonoSmallStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "$pct%",
                            style = MonoSmallStyle,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedProgress)
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.primary),
                        )
                    }
                }
            }

            // Release Notes
            otaState.latestManifest?.let { manifest ->
                Spacer(modifier = Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(glass.glassInnerSurface)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "RELEASE NOTES · v${manifest.versionName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = manifest.releaseDate,
                            style = MonoSmallStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = manifest.releaseNotes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            // Error Card with Recovery & Rollback Guidance
            if (otaState.status is OtaStatus.UpdateFailed) {
                val err = otaState.status.error
                Spacer(modifier = Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = err.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    Text(
                        text = err.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    Text(
                        text = "Recovery: ${err.recoveryHint}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }

            // Unknown App Sources Explanation (when sideloading on Android 8+)
            if (otaState.installSource == OtaInstallSource.DIRECT_GITHUB_OTA &&
                !otaState.canInstallUnknownSources &&
                (otaState.status is OtaStatus.ReadyToInstall || otaState.status is OtaStatus.UpdateAvailable)
            ) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(glass.glassInnerSurface)
                        .border(1.dp, glass.glassBorder, RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Install Permission Needed",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Android requires enabling \"Install unknown apps\" for AUDIO OS before opening the official installer.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenUnknownSourcesSettings,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.testTag("ota_unknown_sources_button"),
                    ) {
                        Text("Allow", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Primary Action Buttons
            when (otaState.status) {
                is OtaStatus.Downloading -> {
                    OutlinedButton(
                        onClick = onPauseDownload,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("ota_pause_button"),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, glass.glassBorder),
                    ) {
                        Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Pause Download",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
                is OtaStatus.DownloadPaused -> {
                    Button(
                        onClick = { onStartOrResumeDownload(activity) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("ota_resume_button"),
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Resume Download",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
                OtaStatus.ReadyToInstall -> {
                    Button(
                        onClick = {
                            if (!otaState.canInstallUnknownSources && otaState.installSource == OtaInstallSource.DIRECT_GITHUB_OTA) {
                                onOpenUnknownSourcesSettings()
                            } else {
                                onInstallVerified(activity)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("ota_install_verified_button"),
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    ) {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            text = if (otaState.canInstallUnknownSources || otaState.installSource == OtaInstallSource.PLAY_STORE) {
                                "Install Update"
                            } else {
                                "Allow Install Permission"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
                OtaStatus.UpdateAvailable -> {
                    Button(
                        onClick = { onStartOrResumeDownload(activity) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("ota_download_button"),
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            text = if (otaState.installSource == OtaInstallSource.PLAY_STORE) {
                                "Update via Google Play"
                            } else {
                                "Download & Verify Update"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
                else -> Unit
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onCheckAgain,
                    enabled = otaState.status !is OtaStatus.CheckingForUpdates &&
                        otaState.status !is OtaStatus.Downloading,
                    modifier = Modifier.testTag("ota_check_again_button"),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Check Again",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }

                if (otaState.status is OtaStatus.UpdateAvailable && !otaState.isMandatoryRequired) {
                    TextButton(
                        onClick = onRemindLater,
                        modifier = Modifier.testTag("ota_remind_later_button"),
                    ) {
                        Text(
                            text = "Remind Me Later",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }

        // Update Manager Settings Card
        FrostedGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 20.dp,
            testTag = "ota_settings_card",
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Update Manager",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                StatusBadgePill(
                    text = if (otaState.hasPinnedCert) "Cert Pinned" else "Pin Missing",
                    textColor = if (otaState.hasPinnedCert) glass.success else glass.warning,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Automatic Update Checks",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Last checked: ${formatTimestamp(otaState.lastCheckEpochMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                MonochromeSwitch(
                    checked = otaState.autoUpdateEnabled,
                    onCheckedChange = onToggleAutoUpdate,
                    testTag = "ota_auto_update_switch",
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Background Check Interval",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(6.dp))
            SegmentedPillSelector(
                items = OtaCheckInterval.entries,
                selectedItem = otaState.checkInterval,
                labelFor = {
                    when (it) {
                        OtaCheckInterval.SIX_HOURS -> "6h"
                        OtaCheckInterval.TWELVE_HOURS -> "12h"
                        OtaCheckInterval.DAILY -> "Daily"
                        OtaCheckInterval.WEEKLY -> "Weekly"
                    }
                },
                onSelect = onSelectCheckInterval,
                testTagPrefix = "ota_interval",
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPerm) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = {
                        notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("ota_notification_permission_button"),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, glass.glassBorder),
                ) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Enable Update Notifications",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(glass.glassInnerSurface)
                    .clickable { showEndpointEditor = !showEndpointEditor }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "HTTPS Manifest Endpoint",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = otaState.configuredManifestUrl.ifBlank { "Not configured — tap to set HTTPS URL" },
                        style = MonoSmallStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Configure manifest URL",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }

            AnimatedVisibility(visible = showEndpointEditor) {
                Column(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = urlDraft,
                        onValueChange = { urlDraft = it },
                        label = { Text("GitHub Pages / HTTPS Manifest URL") },
                        placeholder = { Text("https://user.github.io/audio-os/update-manifest.json") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ota_manifest_url_input"),
                    )
                    Button(
                        onClick = {
                            onSaveManifestUrl(urlDraft)
                            showEndpointEditor = false
                        },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .align(Alignment.End)
                            .testTag("ota_save_manifest_url_button"),
                    ) {
                        Text("Save Endpoint")
                    }
                }
            }
        }

        // Update History Card
        FrostedGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 20.dp,
            testTag = "ota_history_card",
        ) {
            Text(
                text = "Update History",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (otaState.updateHistory.isEmpty()) {
                Text(
                    text = "No updates applied yet. Current build v${otaState.installedVersionName} (${otaState.installedVersionCode}).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    otaState.updateHistory.take(5).forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(glass.glassInnerSurface)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "v${item.versionName} (${item.versionCode})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = formatTimestamp(item.timestampEpochMs),
                                    style = MonoSmallStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = item.outcome,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

private fun formatTimestamp(epochMs: Long): String {
    if (epochMs <= 0L) return "Never"
    val fmt = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
    return fmt.format(Date(epochMs))
}
