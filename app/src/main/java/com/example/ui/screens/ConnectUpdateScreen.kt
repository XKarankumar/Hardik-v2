package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.HardikUiState
import com.example.ota.OtaManagerState
import com.example.ota.OtaStatus
import com.example.ui.components.FrostedGlassCard
import com.example.ui.components.GlowingStatusBeacon
import com.example.ui.components.SegmentedPillSelector
import com.example.ui.components.StatusBadgePill
import com.example.ui.theme.LocalStudioGlass
import com.example.ui.theme.MonoLargeStyle
import com.example.ui.theme.MonoSmallStyle

@Composable
fun ConnectUpdateScreen(
    uiState: HardikUiState,
    appOtaState: OtaManagerState,
    hasBluetoothPermission: Boolean,
    onBack: () -> Unit,
    onSelectDevice: (String) -> Unit,
    onReplayAnimation: () -> Unit,
    onSyncBluetooth: () -> Unit,
    onInstallOta: () -> Unit,
    onOpenAppUpdates: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = LocalStudioGlass.current
    val device = uiState.activeDevice
    val ota = uiState.otaState

    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onSyncBluetooth()
        } else {
            onSyncBluetooth()
        }
    }

    val connectPillText = when {
        uiState.isPairingAnimating -> "Pairing..."
        uiState.isPaired -> "Connected"
        else -> "Standby"
    }
    val connectSubtext = when {
        uiState.isPairingAnimating -> "Detecting earbuds & reading battery..."
        uiState.isPaired -> "Paired via Bluetooth 5.4 · Ready"
        else -> "Device unpaired · Tap Replay to pair"
    }

    val infiniteTransition = rememberInfiniteTransition(label = "connect_stage")
    val ripple1 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ripple1",
    )
    val ripple2 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, delayMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ripple2",
    )
    val floatY by infiniteTransition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "floatY",
    )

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
                        .testTag("connect_back_button"),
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
                        text = stringResource(id = R.string.label_connect_update),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "UNIVERSAL FAST-PAIR · OTA",
                        style = MonoSmallStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            StatusBadgePill(
                text = connectPillText,
                textColor = if (uiState.isPaired) glass.success else glass.warning,
                backgroundColor = glass.glassSurface,
                borderColor = glass.glassBorder,
            )
        }

        // Universal Earbuds Connection Animation Frosted Glass Card
        FrostedGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 32.dp,
            showSheen = true,
            testTag = "connect_animation_card",
        ) {
            val switcherDevices = uiState.devices.take(3)
            SegmentedPillSelector(
                items = switcherDevices,
                selectedItem = switcherDevices.firstOrNull { it.id == uiState.selectedDeviceId } ?: switcherDevices.first(),
                labelFor = { it.shortName },
                onSelect = { onSelectDevice(it.id) },
                testTagPrefix = "connect_device",
                useElevatedPill = false,
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Animated Connection Stage
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(glass.glassInnerSurface)
                    .padding(vertical = 20.dp, horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier.size(156.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(116.dp)
                            .scale(0.85f + ripple1 * 0.55f)
                            .alpha((1f - ripple1) * 0.55f)
                            .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape),
                    )
                    Box(
                        modifier = Modifier
                            .size(116.dp)
                            .scale(0.85f + ripple2 * 0.55f)
                            .alpha((1f - ripple2) * 0.50f)
                            .border(2.dp, MaterialTheme.colorScheme.secondary, CircleShape),
                    )
                    Box(
                        modifier = Modifier
                            .offset(y = floatY.dp)
                            .size(108.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF111114))
                            .border(2.dp, glass.glassBorder, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_launcher_art_1796119801331),
                            contentDescription = stringResource(id = R.string.cd_earbuds_hero),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = device.fullName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = connectSubtext,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Instant L / R / Case Battery Pop-up
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PopupBatteryTile(
                    percent = device.leftBattery,
                    label = stringResource(id = R.string.label_left_bud),
                    modifier = Modifier.weight(1f),
                )
                PopupBatteryTile(
                    percent = device.rightBattery,
                    label = stringResource(id = R.string.label_right_bud),
                    modifier = Modifier.weight(1f),
                )
                PopupBatteryTile(
                    percent = device.caseBattery,
                    label = stringResource(id = R.string.label_case),
                    isPrimary = false,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = onReplayAnimation,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("replay_connect_button"),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, glass.glassBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = glass.glassInnerSurface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.BluetoothSearching,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(id = R.string.action_replay_connect),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !hasBluetoothPermission) {
                        bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                    } else {
                        onSyncBluetooth()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sync_bluetooth_button"),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, glass.glassBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = glass.glassInnerSurface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bluetooth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(id = R.string.action_sync_bluetooth),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }

            uiState.bluetoothSyncMessage?.let { msg ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
        }

        // OTA Firmware & Feature Update Card
        FrostedGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 20.dp,
            testTag = "ota_update_card",
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Firmware & Feature Update",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (ota.isInstalled) {
                            "${ota.targetVersion} installed · All optimizations active"
                        } else {
                            "${ota.targetVersion} available · ${ota.sizeMb}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusBadgePill(
                    text = if (ota.isInstalled) "INSTALLED" else "NEW",
                    textColor = if (ota.isInstalled) glass.success else MaterialTheme.colorScheme.primary,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(glass.glassInnerSurface)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "WHAT'S IN THIS UPDATE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "• Universal Fast-Pair animation for any TWS buds",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "• Auto Black & White frosted glass theme",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "• Improved -49 dB ANC wind-noise filtering",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            AnimatedVisibility(visible = ota.isInstalling || ota.isInstalled) {
                val animatedWidth by animateFloatAsState(
                    targetValue = ota.progressPercent / 100f,
                    animationSpec = tween(250),
                    label = "ota_bar",
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (ota.isInstalled) "Firmware verified & active" else "Installing firmware & patches...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "${ota.progressPercent}%",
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
                                .fillMaxWidth(animatedWidth.coerceIn(0f, 1f))
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.primary),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = onInstallOta,
                enabled = !ota.isInstalling && !ota.isInstalled,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("ota_install_button"),
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = when {
                        ota.isInstalled -> "Up to Date (${ota.targetVersion})"
                        ota.isInstalling -> "Updating..."
                        else -> "Install Update ${ota.targetVersion}"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }

        // AUDIO OS App OTA Update Card
        FrostedGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 20.dp,
            testTag = "audio_os_app_update_card",
        ) {
            val hasAppUpdate = appOtaState.status is OtaStatus.UpdateAvailable ||
                appOtaState.status is OtaStatus.ReadyToInstall ||
                appOtaState.status is OtaStatus.DownloadPaused

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(id = R.string.label_app_update),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        GlowingStatusBeacon(active = hasAppUpdate)
                    }
                    Text(
                        text = appOtaState.latestManifest?.let {
                            "Installed v${appOtaState.installedVersionName} · Latest v${it.versionName}"
                        } ?: "Installed v${appOtaState.installedVersionName} · ${appOtaState.statusLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusBadgePill(
                    text = appOtaState.statusLabel,
                    textColor = if (hasAppUpdate) MaterialTheme.colorScheme.primary else glass.success,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = onOpenAppUpdates,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("open_app_update_manager_button"),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, glass.glassBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = glass.glassInnerSurface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(id = R.string.action_open_app_updates),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun PopupBatteryTile(
    percent: Int,
    label: String,
    isPrimary: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val glass = LocalStudioGlass.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(glass.glassInnerSurface)
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = "$percent%",
            style = MonoLargeStyle,
            color = if (isPrimary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
