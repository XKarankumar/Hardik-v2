package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.EqPreset
import com.example.data.FitTestResult
import com.example.data.HardikUiState
import com.example.data.RingSide
import com.example.data.TouchAction
import com.example.data.TouchGesture
import com.example.ui.theme.LocalStudioGlass
import com.example.ui.theme.MonoSmallStyle

enum class DashboardSheetType {
    MASTER_EQ,
    TOUCH_CONTROLS,
    FIND_AND_FIT,
    MULTIPOINT,
    DEVICE_INFO,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProFeatureModalSheet(
    sheetType: DashboardSheetType,
    uiState: HardikUiState,
    onDismiss: () -> Unit,
    onSelectEqPreset: (EqPreset) -> Unit,
    onUpdateEqBand: (Int, Float) -> Unit,
    onCycleGesture: (TouchGesture) -> Unit,
    onToggleRing: (RingSide) -> Unit,
    onRunFitTest: () -> Unit,
    onToggleMultipoint: (Boolean) -> Unit,
    onSwitchMultipointDevice: (String) -> Unit,
    onOpenDeviceDetail: () -> Unit,
) {
    val glass = LocalStudioGlass.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = glass.glassSurfaceElevated,
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (sheetType) {
                DashboardSheetType.MASTER_EQ -> MasterEqContent(
                    uiState = uiState,
                    onClose = onDismiss,
                    onSelectPreset = onSelectEqPreset,
                    onUpdateBand = onUpdateEqBand,
                )
                DashboardSheetType.TOUCH_CONTROLS -> TouchControlsContent(
                    mappings = uiState.gestureMappings,
                    onClose = onDismiss,
                    onCycleGesture = onCycleGesture,
                )
                DashboardSheetType.FIND_AND_FIT -> FindAndFitContent(
                    ringingSide = uiState.ringingSide,
                    fitTestResult = uiState.fitTestResult,
                    onClose = onDismiss,
                    onToggleRing = onToggleRing,
                    onRunFitTest = onRunFitTest,
                )
                DashboardSheetType.MULTIPOINT -> MultipointContent(
                    uiState = uiState,
                    onClose = onDismiss,
                    onToggleMultipoint = onToggleMultipoint,
                    onSwitchDevice = onSwitchMultipointDevice,
                )
                DashboardSheetType.DEVICE_INFO -> DeviceInfoContent(
                    uiState = uiState,
                    onClose = onDismiss,
                    onOpenFullDetail = {
                        onDismiss()
                        onOpenDeviceDetail()
                    },
                )
            }
        }
    }
}

@Composable
private fun SheetHeader(
    title: String,
    onClose: () -> Unit,
) {
    val glass = LocalStudioGlass.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        IconButton(
            onClick = onClose,
            modifier = Modifier
                .size(48.dp)
                .testTag("sheet_close_button"),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(glass.glassInnerSurface),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(id = R.string.cd_close_sheet),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun MasterEqContent(
    uiState: HardikUiState,
    onClose: () -> Unit,
    onSelectPreset: (EqPreset) -> Unit,
    onUpdateBand: (Int, Float) -> Unit,
) {
    val glass = LocalStudioGlass.current
    val presets = listOf(EqPreset.BASSWAVE, EqPreset.BALANCED, EqPreset.SERENADE, EqPreset.BOLD)
    val freqLabels = listOf("60Hz", "230", "910", "3.6k", "8k", "14k")

    SheetHeader(title = "Master EQ & BassWave", onClose = onClose)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        presets.forEach { preset ->
            val selected = uiState.eqPreset == preset
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary else glass.glassInnerSurface,
                    )
                    .clickable { onSelectPreset(preset) }
                    .testTag("eq_preset_${preset.name.lowercase()}")
                    .padding(vertical = 10.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = preset.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(glass.glassInnerSurface)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Bottom,
    ) {
        uiState.customEqGains.forEachIndexed { index, gain ->
            val dbValue = ((gain - 0.5f) * 12f).toInt()
            val dbLabel = if (dbValue >= 0) "+$dbValue" else "$dbValue"
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = dbLabel,
                    style = MonoSmallStyle,
                    color = MaterialTheme.colorScheme.primary,
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 10.dp, height = (72.dp * gain).coerceAtLeast(14.dp))
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (gain >= 0.65f) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.secondary,
                            ),
                    )
                }
                Text(
                    text = freqLabels[index],
                    style = MonoSmallStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "BassWave Sub-Bass (60Hz)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = uiState.eqPreset.displayName,
                style = MonoSmallStyle,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = uiState.customEqGains.firstOrNull() ?: 0.85f,
            onValueChange = { onUpdateBand(0, it) },
            valueRange = 0.2f..1.0f,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            ),
            modifier = Modifier.testTag("eq_bass_slider"),
        )
    }
}

@Composable
private fun TouchControlsContent(
    mappings: Map<TouchGesture, TouchAction>,
    onClose: () -> Unit,
    onCycleGesture: (TouchGesture) -> Unit,
) {
    val glass = LocalStudioGlass.current
    SheetHeader(title = "Touch Controls", onClose = onClose)
    Text(
        text = "Tap any gesture row to cycle its hardware action.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TouchGesture.entries.forEach { gesture ->
            val action = mappings[gesture] ?: TouchAction.PLAY_PAUSE
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(glass.glassInnerSurface)
                    .clickable { onCycleGesture(gesture) }
                    .testTag("gesture_${gesture.name.lowercase()}")
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = gesture.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = action.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun FindAndFitContent(
    ringingSide: RingSide,
    fitTestResult: FitTestResult,
    onClose: () -> Unit,
    onToggleRing: (RingSide) -> Unit,
    onRunFitTest: () -> Unit,
) {
    val glass = LocalStudioGlass.current
    SheetHeader(title = "Find My Earbuds & Fit", onClose = onClose)
    Text(
        text = "Plays an isolated stereo chime to locate a misplaced earbud.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val leftRinging = ringingSide == RingSide.LEFT
        OutlinedButton(
            onClick = { onToggleRing(RingSide.LEFT) },
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("sheet_ring_left"),
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, glass.glassBorder),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = if (leftRinging) MaterialTheme.colorScheme.primary else glass.glassInnerSurface,
                contentColor = if (leftRinging) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            ),
            contentPadding = PaddingValues(horizontal = 10.dp),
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

        val rightRinging = ringingSide == RingSide.RIGHT
        OutlinedButton(
            onClick = { onToggleRing(RingSide.RIGHT) },
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("sheet_ring_right"),
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, glass.glassBorder),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = if (rightRinging) MaterialTheme.colorScheme.primary else glass.glassInnerSurface,
                contentColor = if (rightRinging) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            ),
            contentPadding = PaddingValues(horizontal = 10.dp),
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

    Button(
        onClick = onRunFitTest,
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .testTag("sheet_fit_test_button"),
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
            text = if (fitTestResult == FitTestResult.IDLE) {
                stringResource(id = R.string.action_test_fit)
            } else {
                fitTestResult.label
            },
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@Composable
private fun MultipointContent(
    uiState: HardikUiState,
    onClose: () -> Unit,
    onToggleMultipoint: (Boolean) -> Unit,
    onSwitchDevice: (String) -> Unit,
) {
    val glass = LocalStudioGlass.current
    SheetHeader(title = "Multipoint & Hi-Res Codec", onClose = onClose)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(glass.glassInnerSurface)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(
                text = "Dual-Device Connection",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Auto-switch between phone & laptop",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        MonochromeSwitch(
            checked = uiState.multipointEnabled,
            onCheckedChange = onToggleMultipoint,
            testTag = "multipoint_toggle",
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        uiState.multipointDevices.forEach { dev ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(glass.glassInnerSurface)
                    .border(
                        width = if (dev.isActive) 1.dp else 0.dp,
                        color = if (dev.isActive) glass.glassBorder else glass.glassInnerSurface,
                        shape = RoundedCornerShape(16.dp),
                    )
                    .clickable { onSwitchDevice(dev.id) }
                    .testTag("multipoint_device_${dev.id}")
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = dev.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = dev.codecOrStatus,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (dev.isActive) glass.success else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (dev.isActive) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Active device",
                        tint = glass.success,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    Text(
                        text = "Switch",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun DeviceInfoContent(
    uiState: HardikUiState,
    onClose: () -> Unit,
    onOpenFullDetail: () -> Unit,
) {
    val glass = LocalStudioGlass.current
    val device = uiState.activeDevice
    SheetHeader(title = "${device.fullName} Info", onClose = onClose)

    val firmwareText = if (uiState.otaState.isInstalled) {
        "${uiState.otaState.currentVersion} (Latest)"
    } else {
        "${uiState.otaState.currentVersion} · v2.5.0 Ready"
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        InfoRow(label = "Firmware Version", value = firmwareText)
        InfoRow(label = "Audio Codec", value = "${device.codec} · 96kHz/24bit")
        InfoRow(label = "Serial Number", value = device.serial)
    }

    Button(
        onClick = onOpenFullDetail,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("sheet_open_device_detail"),
        shape = RoundedCornerShape(999.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
    ) {
        Text(
            text = "Open Device Details",
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
) {
    val glass = LocalStudioGlass.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(glass.glassInnerSurface)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MonoSmallStyle,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}
