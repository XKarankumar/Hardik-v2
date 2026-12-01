package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AncDepth
import com.example.data.EqPreset
import com.example.data.HardikUiState
import com.example.data.ListeningMode
import com.example.data.RingSide
import com.example.data.SpatialStage
import com.example.data.ThemeMode
import com.example.data.TouchGesture
import com.example.ui.components.BatteryRingGauge
import com.example.ui.components.DashboardSheetType
import com.example.ui.components.EarbudsStudioArtwork
import com.example.ui.components.FrostedGlassCard
import com.example.ui.components.GlowingSpatialSwitch
import com.example.ui.components.GlowingStatusBeacon
import com.example.ui.components.ListeningModeTabs
import com.example.ui.components.MonochromeSwitch
import com.example.ui.components.ProFeatureModalSheet
import com.example.ui.components.SegmentedPillSelector
import com.example.ui.components.StatusBadgePill
import com.example.ui.theme.LocalStudioGlass
import com.example.ui.theme.MonoSmallStyle

@Composable
fun DashboardScreen(
    uiState: HardikUiState,
    onCycleTheme: () -> Unit,
    onSelectListeningMode: (ListeningMode) -> Unit,
    onSelectAncDepth: (AncDepth) -> Unit,
    onToggleVocalEnhancement: (Boolean) -> Unit,
    onToggleSpatialAudio: (Boolean) -> Unit,
    onSelectSpatialStage: (SpatialStage) -> Unit,
    onToggleDynamicHeadTracking: (Boolean) -> Unit,
    onSelectEqPreset: (EqPreset) -> Unit,
    onUpdateEqBand: (Int, Float) -> Unit,
    onCycleGesture: (TouchGesture) -> Unit,
    onToggleRingBud: (RingSide) -> Unit,
    onRunFitTest: () -> Unit,
    onToggleMultipoint: (Boolean) -> Unit,
    onSwitchMultipointDevice: (String) -> Unit,
    onOpenNoiseControlScreen: () -> Unit,
    onOpenDeviceDetailScreen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = LocalStudioGlass.current
    val device = uiState.activeDevice
    var activeSheet by remember { mutableStateOf<DashboardSheetType?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Top Device Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = device.fullName,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (uiState.isPaired) glass.success else glass.warning),
                    )
                    Text(
                        text = if (uiState.isPaired) {
                            "CONNECTED · ${device.codec}"
                        } else {
                            "STANDBY · TAP CONNECT"
                        },
                        style = MonoSmallStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val themeIcon = when (uiState.themeMode) {
                    ThemeMode.AUTO -> Icons.Rounded.Contrast
                    ThemeMode.LIGHT -> Icons.Rounded.LightMode
                    ThemeMode.DARK -> Icons.Rounded.DarkMode
                }
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(999.dp))
                        .background(glass.glassSurface)
                        .border(1.dp, glass.glassBorder, RoundedCornerShape(999.dp))
                        .clickable(role = Role.Button, onClick = onCycleTheme)
                        .testTag("theme_cycle_button")
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = themeIcon,
                        contentDescription = stringResource(id = R.string.cd_theme_toggle),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = uiState.themeMode.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(glass.glassSurface)
                        .border(1.dp, glass.glassBorder, CircleShape)
                        .clickable(role = Role.Button) { activeSheet = DashboardSheetType.DEVICE_INFO }
                        .testTag("header_device_info_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = stringResource(id = R.string.cd_device_info),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        // Telemetry-First Frosted Glass Hero Card
        FrostedGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 32.dp,
            showSheen = true,
            onClick = onOpenDeviceDetailScreen,
            testTag = "hero_telemetry_card",
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EarbudsStudioArtwork(
                    modifier = Modifier
                        .weight(0.42f)
                        .height(114.dp),
                )
                Column(
                    modifier = Modifier.weight(0.58f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            GlowingStatusBeacon(active = uiState.isPaired)
                            Text(
                                text = stringResource(id = R.string.label_live_telemetry),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = "96 kHz",
                            style = MonoSmallStyle,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(
                        text = if (uiState.isPaired) {
                            "Both buds worn. Adaptive acoustic seal active."
                        } else {
                            "Case closed. Open Connect to pair earbuds."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusBadgePill(
                            text = "In-Ear",
                            leadingIcon = Icons.Rounded.Headphones,
                            textColor = MaterialTheme.colorScheme.onSurface,
                            backgroundColor = glass.glassInnerSurface,
                            borderColor = glass.glassBorder,
                        )
                        StatusBadgePill(
                            text = "Hi-Res",
                            leadingIcon = Icons.Rounded.GraphicEq,
                            textColor = MaterialTheme.colorScheme.onSurface,
                            backgroundColor = glass.glassInnerSurface,
                            borderColor = glass.glassBorder,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(glass.glassBorder),
            )
            Spacer(modifier = Modifier.height(12.dp))

            val drainMultiplier = if (uiState.listeningMode == ListeningMode.ANC || uiState.spatialAudioEnabled) 0.068f else 0.095f
            val leftHours = String.format(java.util.Locale.US, "~%.1fh", device.leftBattery * drainMultiplier)
            val rightHours = String.format(java.util.Locale.US, "~%.1fh", device.rightBattery * drainMultiplier)
            val caseHours = String.format(java.util.Locale.US, "~%.0fh", device.caseBattery * 0.36f)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BatteryRingGauge(
                    percent = device.leftBattery,
                    label = stringResource(id = R.string.label_left_bud),
                    sublabel = leftHours,
                    ringSize = 64.dp,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("left_bud_battery_ring"),
                )
                BatteryRingGauge(
                    percent = device.rightBattery,
                    label = stringResource(id = R.string.label_right_bud),
                    sublabel = rightHours,
                    ringSize = 64.dp,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("right_bud_battery_ring"),
                )
                BatteryRingGauge(
                    percent = device.caseBattery,
                    label = stringResource(id = R.string.label_case),
                    sublabel = caseHours,
                    isSecondaryRing = true,
                    ringSize = 58.dp,
                    modifier = Modifier
                        .weight(0.9f)
                        .testTag("case_battery_ring"),
                )
            }
        }

        // Dedicated Spatial Audio Switch Card with Subtle Glowing Indicator
        FrostedGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 20.dp,
            showSheen = uiState.spatialAudioEnabled,
            testTag = "dashboard_spatial_card",
        ) {
            val iconGlowAlpha by animateFloatAsState(
                targetValue = if (uiState.spatialAudioEnabled) 0.34f else 0f,
                animationSpec = tween(220),
                label = "spatial_icon_glow",
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .drawWithContent {
                                if (iconGlowAlpha > 0.01f) {
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                glass.success.copy(alpha = iconGlowAlpha),
                                                Color.Transparent,
                                            ),
                                            center = Offset(size.width / 2f, size.height / 2f),
                                            radius = size.maxDimension * 0.72f,
                                        ),
                                    )
                                }
                                drawContent()
                            }
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .border(
                                width = 1.dp,
                                color = if (uiState.spatialAudioEnabled) {
                                    glass.success.copy(alpha = 0.55f)
                                } else {
                                    glass.glassBorder
                                },
                                shape = RoundedCornerShape(14.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SurroundSound,
                            contentDescription = null,
                            tint = if (uiState.spatialAudioEnabled) glass.success else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = stringResource(id = R.string.label_spatial_audio),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            GlowingStatusBeacon(
                                active = uiState.spatialAudioEnabled,
                                modifier = Modifier.testTag("spatial_glow_indicator"),
                            )
                            Text(
                                text = if (uiState.spatialAudioEnabled) "ACTIVE" else "OFF",
                                style = MonoSmallStyle,
                                color = if (uiState.spatialAudioEnabled) glass.success else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = if (uiState.spatialAudioEnabled) {
                                "360° ${uiState.spatialStage.label} · ${if (uiState.dynamicHeadTracking) "Head Tracking On" else "Fixed Stage"}"
                            } else {
                                "Spatial Audio Off · Stereo Direct"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                GlowingSpatialSwitch(
                    checked = uiState.spatialAudioEnabled,
                    onCheckedChange = onToggleSpatialAudio,
                    testTag = "spatial_master_switch",
                )
            }

            AnimatedVisibility(
                visible = uiState.spatialAudioEnabled,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(glass.glassBorder),
                    )
                    SegmentedPillSelector(
                        items = SpatialStage.entries,
                        selectedItem = uiState.spatialStage,
                        labelFor = { it.label },
                        onSelect = onSelectSpatialStage,
                        testTagPrefix = "spatial_stage",
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Dynamic Head Tracking",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        MonochromeSwitch(
                            checked = uiState.dynamicHeadTracking,
                            onCheckedChange = onToggleDynamicHeadTracking,
                            testTag = "head_tracking_switch",
                        )
                    }
                }
            }
        }

        // Noise Control (ANC) Glass Card
        FrostedGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 20.dp,
            testTag = "dashboard_anc_card",
        ) {
            val statusSubtitle = when (uiState.listeningMode) {
                ListeningMode.ANC -> "Active Cancellation · ${uiState.ancDepth.label}"
                ListeningMode.OFF -> "Noise Control Off"
                ListeningMode.TRANSPARENT -> "Transparency · Natural Ambient"
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClick = onOpenNoiseControlScreen)
                    .testTag("dashboard_open_noise_control")
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(id = R.string.label_noise_control),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = statusSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (uiState.listeningMode != ListeningMode.OFF) {
                        StatusBadgePill(
                            text = if (uiState.listeningMode == ListeningMode.ANC) {
                                "-${uiState.customAncDb} dB"
                            } else {
                                "Ambient"
                            },
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Open full Noise Control",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            ListeningModeTabs(
                selectedMode = uiState.listeningMode,
                onSelectMode = onSelectListeningMode,
            )
            Spacer(modifier = Modifier.height(10.dp))

            when (uiState.listeningMode) {
                ListeningMode.ANC -> {
                    SegmentedPillSelector(
                        items = AncDepth.entries,
                        selectedItem = uiState.ancDepth,
                        labelFor = { it.label },
                        onSelect = onSelectAncDepth,
                        testTagPrefix = "dash_anc_depth",
                    )
                }
                ListeningMode.OFF -> {
                    Text(
                        text = "Passive seal only. Maximizes battery endurance up to 44 hours.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ListeningMode.TRANSPARENT -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(glass.glassInnerSurface)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Vocal Enhancement",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Clarifies nearby speech without removing buds.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        MonochromeSwitch(
                            checked = uiState.vocalEnhancement,
                            onCheckedChange = onToggleVocalEnhancement,
                            testTag = "vocal_enhancement_switch",
                        )
                    }
                }
            }
        }

        // Pro Features 2x2 Glass Grid
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ProFeatureTile(
                    icon = Icons.Rounded.Equalizer,
                    title = stringResource(id = R.string.label_master_eq),
                    subtitle = "${uiState.eqPreset.displayName} · 6-Band",
                    testTag = "tile_master_eq",
                    onClick = { activeSheet = DashboardSheetType.MASTER_EQ },
                    modifier = Modifier.weight(1f),
                )
                ProFeatureTile(
                    icon = Icons.Rounded.TouchApp,
                    title = stringResource(id = R.string.label_touch_controls),
                    subtitle = "L/R Gestures · Hold",
                    testTag = "tile_touch_controls",
                    onClick = { activeSheet = DashboardSheetType.TOUCH_CONTROLS },
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ProFeatureTile(
                    icon = Icons.Rounded.MyLocation,
                    title = stringResource(id = R.string.label_find_fit),
                    subtitle = "Ring Buds · Seal Check",
                    testTag = "tile_find_fit",
                    onClick = { activeSheet = DashboardSheetType.FIND_AND_FIT },
                    modifier = Modifier.weight(1f),
                )
                ProFeatureTile(
                    icon = Icons.Rounded.Devices,
                    title = stringResource(id = R.string.label_multipoint),
                    subtitle = "${uiState.multipointDevices.size} Devices · ${device.codec}",
                    testTag = "tile_multipoint",
                    onClick = { activeSheet = DashboardSheetType.MULTIPOINT },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }

    activeSheet?.let { sheet ->
        ProFeatureModalSheet(
            sheetType = sheet,
            uiState = uiState,
            onDismiss = { activeSheet = null },
            onSelectEqPreset = onSelectEqPreset,
            onUpdateEqBand = onUpdateEqBand,
            onCycleGesture = onCycleGesture,
            onToggleRing = onToggleRingBud,
            onRunFitTest = onRunFitTest,
            onToggleMultipoint = onToggleMultipoint,
            onSwitchMultipointDevice = onSwitchMultipointDevice,
            onOpenDeviceDetail = onOpenDeviceDetailScreen,
        )
    }
}

@Composable
private fun ProFeatureTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FrostedGlassCard(
        modifier = modifier.height(114.dp),
        cornerRadius = 20.dp,
        onClick = onClick,
        testTag = testTag,
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
