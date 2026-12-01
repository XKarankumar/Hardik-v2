package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FitTestResult
import com.example.data.HardikUiState
import com.example.data.RingSide
import com.example.ui.components.EarbudsStudioArtwork
import com.example.ui.components.FrostedGlassCard
import com.example.ui.components.StatusBadgePill
import com.example.ui.theme.LocalStudioGlass
import com.example.ui.theme.MonoLargeStyle
import com.example.ui.theme.MonoSmallStyle

@Composable
fun DeviceDetailScreen(
    uiState: HardikUiState,
    appVersionName: String,
    hasPendingAppUpdate: Boolean,
    onBack: () -> Unit,
    onRunFitTest: () -> Unit,
    onToggleRingBud: (RingSide) -> Unit,
    onCheckFirmware: () -> Unit,
    onOpenAppUpdates: () -> Unit,
    onUnpairDevice: () -> Unit,
    onReconnectDevice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = LocalStudioGlass.current
    val device = uiState.activeDevice
    var showUnpairDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Contextual Header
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
                        .testTag("device_back_button"),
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
                        text = stringResource(id = R.string.label_device_details),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "SERIAL · ${device.serial}",
                        style = MonoSmallStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            StatusBadgePill(
                text = if (uiState.isPaired) "Online" else "Offline",
                textColor = if (uiState.isPaired) glass.success else glass.warning,
                backgroundColor = glass.glassSurface,
                borderColor = glass.glassBorder,
                leadingDotColor = if (uiState.isPaired) glass.success else glass.warning,
            )
        }

        // Hero Frosted Glass Item Card
        FrostedGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 32.dp,
            showSheen = true,
            testTag = "device_detail_hero_card",
        ) {
            EarbudsStudioArtwork(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp),
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = device.fullName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = device.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusBadgePill(text = device.codec)
            }

            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(glass.glassBorder),
            )
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DetailBatteryCell(
                    percent = device.leftBattery,
                    label = stringResource(id = R.string.label_left_bud),
                    modifier = Modifier.weight(1f),
                )
                DetailBatteryCell(
                    percent = device.rightBattery,
                    label = stringResource(id = R.string.label_right_bud),
                    modifier = Modifier.weight(1f),
                )
                DetailBatteryCell(
                    percent = device.caseBattery,
                    label = stringResource(id = R.string.label_case),
                    isPrimary = false,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // 4 Key Hardware Attributes (2x2 Grid)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HardwareSpecCard(
                    eyebrow = "FIRMWARE",
                    value = uiState.otaState.currentVersion,
                    detail = if (uiState.otaState.isInstalled) "Up to date" else "v2.5.0 available",
                    detailColor = if (uiState.otaState.isInstalled) glass.success else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                HardwareSpecCard(
                    eyebrow = "DRIVER UNIT",
                    value = "12.4 mm Titan",
                    detail = "BassWave 2.0",
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HardwareSpecCard(
                    eyebrow = "NOISE REDUCTION",
                    value = "49 dB ANC",
                    detail = "3-Mic Adaptive",
                    modifier = Modifier.weight(1f),
                )
                HardwareSpecCard(
                    eyebrow = "PROTECTION",
                    value = "IP55 Rated",
                    detail = "Dust & Sweat",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Key Actions Panel
        FrostedGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 20.dp,
            testTag = "device_key_actions_card",
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Key Actions",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = uiState.deviceActionStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onRunFitTest,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("device_fit_test_button"),
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Verified,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = if (uiState.fitTestResult == FitTestResult.IDLE) {
                        stringResource(id = R.string.action_test_fit)
                    } else {
                        uiState.fitTestResult.label
                    },
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val leftRinging = uiState.ringingSide == RingSide.LEFT
                OutlinedButton(
                    onClick = { onToggleRingBud(RingSide.LEFT) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("device_ring_left_button"),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, glass.glassBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (leftRinging) MaterialTheme.colorScheme.primary else glass.glassInnerSurface,
                        contentColor = if (leftRinging) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Icon(
                        imageVector = if (leftRinging) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = if (leftRinging) "Stop Left" else stringResource(id = R.string.action_ring_left),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(start = 6.dp),
                        maxLines = 1,
                    )
                }

                val rightRinging = uiState.ringingSide == RingSide.RIGHT
                OutlinedButton(
                    onClick = { onToggleRingBud(RingSide.RIGHT) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("device_ring_right_button"),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, glass.glassBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (rightRinging) MaterialTheme.colorScheme.primary else glass.glassInnerSurface,
                        contentColor = if (rightRinging) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Icon(
                        imageVector = if (rightRinging) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = if (rightRinging) "Stop Right" else stringResource(id = R.string.action_ring_right),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(start = 6.dp),
                        maxLines = 1,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(glass.glassBorder),
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onCheckFirmware,
                    modifier = Modifier.testTag("device_check_firmware_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Check Firmware",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }

                if (uiState.isPaired) {
                    TextButton(
                        onClick = { showUnpairDialog = true },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                        modifier = Modifier.testTag("device_unpair_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LinkOff,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Unpair Device",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                } else {
                    TextButton(
                        onClick = onReconnectDevice,
                        modifier = Modifier.testTag("device_reconnect_button"),
                    ) {
                        Text(
                            text = "Reconnect Device",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            OutlinedButton(
                onClick = onOpenAppUpdates,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("device_open_app_updates_button"),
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
                    text = if (hasPendingAppUpdate) {
                        "AUDIO OS Update Available (v$appVersionName)"
                    } else {
                        "AUDIO OS Update Manager (v$appVersionName)"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }

    if (showUnpairDialog) {
        AlertDialog(
            onDismissRequest = { showUnpairDialog = false },
            title = {
                Text(
                    text = "Unpair ${device.fullName}?",
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Text(
                    text = "This removes the active link in Hardik Audio. You can reconnect anytime from Connect & Update.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showUnpairDialog = false
                        onUnpairDevice()
                    },
                ) {
                    Text(
                        text = "Unpair",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showUnpairDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun DetailBatteryCell(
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
        )
    }
}

@Composable
private fun HardwareSpecCard(
    eyebrow: String,
    value: String,
    detail: String,
    detailColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier: Modifier = Modifier,
) {
    FrostedGlassCard(
        modifier = modifier,
        cornerRadius = 20.dp,
    ) {
        Text(
            text = eyebrow,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = detail,
            style = MaterialTheme.typography.bodySmall,
            color = detailColor,
        )
    }
}
