package com.example.ui.screens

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AncDepth
import com.example.data.CalibrationState
import com.example.data.HardikUiState
import com.example.data.ListeningMode
import com.example.ui.components.AcousticWaveSpectrum
import com.example.ui.components.FrostedGlassCard
import com.example.ui.components.ListeningModeTabs
import com.example.ui.components.MonochromeSwitchRow
import com.example.ui.components.SegmentedPillSelector
import com.example.ui.components.StatusBadgePill
import com.example.ui.theme.DisplayMonoHeroStyle
import com.example.ui.theme.LocalStudioGlass
import com.example.ui.theme.MonoSmallStyle
import kotlin.math.roundToInt

@Composable
fun NoiseControlScreen(
    uiState: HardikUiState,
    onBack: () -> Unit,
    onSelectListeningMode: (ListeningMode) -> Unit,
    onSelectAncDepth: (AncDepth) -> Unit,
    onCustomAncDbChange: (Int) -> Unit,
    onToggleWindNoiseReduction: (Boolean) -> Unit,
    onToggleConversationAwareness: (Boolean) -> Unit,
    onRunCalibration: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = LocalStudioGlass.current
    val badgeText = when (uiState.listeningMode) {
        ListeningMode.ANC -> "-${uiState.customAncDb} dB"
        ListeningMode.OFF -> "Off"
        ListeningMode.TRANSPARENT -> "Ambient"
    }
    val heroTitle = when (uiState.listeningMode) {
        ListeningMode.ANC -> "${uiState.ancDepth.label} Cancellation"
        ListeningMode.OFF -> "Passive Seal Only"
        ListeningMode.TRANSPARENT -> "Natural Transparency"
    }
    val bigDbDisplay = when (uiState.listeningMode) {
        ListeningMode.ANC -> "-${uiState.customAncDb} dB"
        ListeningMode.OFF -> "-14 dB"
        ListeningMode.TRANSPARENT -> "+0 dB"
    }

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
                        .testTag("noise_back_button"),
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
                        text = stringResource(id = R.string.label_noise_control),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${uiState.activeDevice.fullName.uppercase()} · 6-MIC ANC",
                        style = MonoSmallStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            StatusBadgePill(text = badgeText)
        }

        // Acoustic Attenuation Frosted Glass Card
        FrostedGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 32.dp,
            showSheen = true,
            testTag = "noise_attenuation_hero_card",
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "REAL-TIME ATTENUATION",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = heroTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = bigDbDisplay,
                    style = DisplayMonoHeroStyle,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            AcousticWaveSpectrum(
                listeningMode = uiState.listeningMode,
                ancDb = uiState.customAncDb,
                ambientDb = uiState.ambientDb,
                inEarDb = uiState.effectiveInEarDb,
            )
        }

        // Listening Mode Card
        FrostedGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 20.dp,
        ) {
            Text(
                text = "Listening Mode",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(10.dp))
            ListeningModeTabs(
                selectedMode = uiState.listeningMode,
                onSelectMode = onSelectListeningMode,
            )
            Spacer(modifier = Modifier.height(12.dp))

            when (uiState.listeningMode) {
                ListeningMode.ANC -> {
                    SegmentedPillSelector(
                        items = AncDepth.entries,
                        selectedItem = uiState.ancDepth,
                        labelFor = { it.label },
                        onSelect = onSelectAncDepth,
                        testTagPrefix = "noise_anc_depth",
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = uiState.ancDepth.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(glass.glassBorder),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Custom Depth",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "-${uiState.customAncDb} dB",
                            style = MonoSmallStyle,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Slider(
                        value = uiState.customAncDb.toFloat(),
                        onValueChange = { onCustomAncDbChange(it.roundToInt()) },
                        valueRange = 15f..49f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        ),
                        modifier = Modifier.testTag("anc_custom_depth_slider"),
                    )
                }
                ListeningMode.OFF -> {
                    Text(
                        text = "Active microphones powered down. Passive silicone seal blocks ~14 dB and extends battery life.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ListeningMode.TRANSPARENT -> {
                    Text(
                        text = "Natural pass-through lets you hear traffic, announcements, and conversations clearly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Smart Acoustic Toggles
        MonochromeSwitchRow(
            title = "Wind Noise Reduction",
            subtitle = "Suppresses outdoor wind buffeting on mics.",
            checked = uiState.windNoiseReduction,
            onCheckedChange = onToggleWindNoiseReduction,
            testTag = "wind_noise_switch",
        )

        MonochromeSwitchRow(
            title = "Conversation Awareness",
            subtitle = "Pauses ANC when you speak.",
            checked = uiState.conversationAwareness,
            onCheckedChange = onToggleConversationAwareness,
            testTag = "conversation_awareness_switch",
        )

        // Personalized ANC Calibration
        Button(
            onClick = onRunCalibration,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("anc_calibrate_button"),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = when (uiState.calibrationState) {
                    CalibrationState.IDLE -> stringResource(id = R.string.action_calibrate_anc)
                    CalibrationState.RUNNING -> uiState.calibrationState.label
                    CalibrationState.CALIBRATED -> "${uiState.calibrationState.label} (-49 dB)"
                },
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(start = 8.dp),
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}
