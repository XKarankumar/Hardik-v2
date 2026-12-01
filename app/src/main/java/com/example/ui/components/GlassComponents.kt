package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.HearingDisabled
import androidx.compose.material.icons.rounded.NoiseControlOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ListeningMode
import com.example.ui.theme.LocalStudioGlass
import com.example.ui.theme.MonoMediumStyle
import com.example.ui.theme.MonoSmallStyle

@Composable
fun StudioBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val glass = LocalStudioGlass.current
    val baseBg = MaterialTheme.colorScheme.background
    val accentGlow = if (glass.isDark) {
        Color.White.copy(alpha = 0.05f)
    } else {
        Color.White.copy(alpha = 0.75f)
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        baseBg,
                        MaterialTheme.colorScheme.surfaceDim.copy(alpha = 0.38f),
                        baseBg,
                    ),
                ),
            )
            .drawWithContent {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accentGlow, Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.12f),
                        radius = size.width * 0.9f,
                    ),
                )
                drawContent()
            },
    ) {
        content()
    }
}

@Composable
fun FrostedGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    showSheen: Boolean = false,
    onClick: (() -> Unit)? = null,
    testTag: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val glass = LocalStudioGlass.current
    val shape = RoundedCornerShape(cornerRadius)
    val sheenTransition = rememberInfiniteTransition(label = "glass_sheen")
    val sheenProgress by sheenTransition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "sheen_offset",
    )

    val taggedModifier = if (testTag != null) modifier.testTag(testTag) else modifier

    Surface(
        modifier = taggedModifier
            .clip(shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            ),
        shape = shape,
        color = glass.glassSurface,
        border = BorderStroke(1.dp, glass.glassBorder),
        tonalElevation = 0.dp,
    ) {
        Box(
            modifier = Modifier.drawWithContent {
                drawContent()
                if (showSheen) {
                    val startX = size.width * sheenProgress
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                glass.glassSheen,
                                Color.Transparent,
                            ),
                            start = Offset(startX - size.width * 0.35f, 0f),
                            end = Offset(startX + size.width * 0.2f, size.height),
                        ),
                    )
                }
            },
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                content = content,
            )
        }
    }
}

@Composable
fun EarbudsStudioArtwork(
    modifier: Modifier = Modifier,
) {
    val glass = LocalStudioGlass.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF111114))
            .border(1.dp, glass.glassBorder, RoundedCornerShape(20.dp)),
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

@Composable
fun BatteryRingGauge(
    percent: Int,
    label: String,
    isSecondaryRing: Boolean = false,
    sublabel: String? = null,
    ringSize: Dp = 62.dp,
    modifier: Modifier = Modifier,
) {
    val glass = LocalStudioGlass.current
    val clamped = percent.coerceIn(0, 100)
    val animatedProgress by animateFloatAsState(
        targetValue = clamped / 100f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "battery_progress",
    )
    val animatedPercent by animateIntAsState(
        targetValue = clamped,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "battery_digits",
    )
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f)
    val activeColor by animateColorAsState(
        targetValue = when {
            clamped <= 20 -> glass.warning
            isSecondaryRing -> MaterialTheme.colorScheme.secondary
            else -> MaterialTheme.colorScheme.primary
        },
        animationSpec = tween(220),
        label = "battery_ring_color",
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(glass.glassInnerSurface)
            .border(1.dp, glass.glassBorder.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier.size(ringSize),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 3.5.dp.toPx()
                drawArc(
                    color = trackColor,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
                drawArc(
                    color = activeColor,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
            }
            Text(
                text = "$animatedPercent%",
                style = MonoMediumStyle,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (sublabel != null) {
            Text(
                text = sublabel,
                style = MonoSmallStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun ListeningModeTabs(
    selectedMode: ListeningMode,
    onSelectMode: (ListeningMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = LocalStudioGlass.current
    val modes = listOf(
        Triple(ListeningMode.ANC, Icons.Rounded.NoiseControlOff, "ANC"),
        Triple(ListeningMode.OFF, Icons.Rounded.HearingDisabled, "Off"),
        Triple(ListeningMode.TRANSPARENT, Icons.Rounded.Hearing, "Transparent"),
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(999.dp))
            .background(glass.glassInnerSurface)
            .border(1.dp, glass.glassBorder, RoundedCornerShape(999.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        modes.forEach { (mode, icon, title) ->
            val selected = mode == selectedMode
            val bg by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                animationSpec = tween(120),
                label = "tab_bg",
            )
            val contentColor by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = tween(120),
                label = "tab_fg",
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(999.dp))
                    .background(bg)
                    .clickable(role = Role.Tab) { onSelectMode(mode) }
                    .testTag("listening_mode_${mode.name.lowercase()}")
                    .padding(vertical = 8.dp, horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun <T> SegmentedPillSelector(
    items: List<T>,
    selectedItem: T,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit,
    testTagPrefix: String,
    useElevatedPill: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val glass = LocalStudioGlass.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(999.dp))
            .background(glass.glassInnerSurface)
            .border(1.dp, glass.glassBorder, RoundedCornerShape(999.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items.forEach { item ->
            val selected = item == selectedItem
            val bgColor by animateColorAsState(
                targetValue = when {
                    !selected -> Color.Transparent
                    useElevatedPill && glass.isDark -> MaterialTheme.colorScheme.surfaceContainerHigh
                    useElevatedPill -> MaterialTheme.colorScheme.surfaceContainerLowest
                    else -> MaterialTheme.colorScheme.primary
                },
                animationSpec = tween(120),
                label = "pill_bg",
            )
            val fgColor by animateColorAsState(
                targetValue = when {
                    !selected -> MaterialTheme.colorScheme.onSurfaceVariant
                    useElevatedPill -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onPrimary
                },
                animationSpec = tween(120),
                label = "pill_fg",
            )
            val borderMod = if (selected && useElevatedPill) {
                Modifier.border(1.dp, glass.glassBorder, RoundedCornerShape(999.dp))
            } else {
                Modifier
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(999.dp))
                    .background(bgColor)
                    .then(borderMod)
                    .clickable(role = Role.Tab) { onSelect(item) }
                    .testTag("${testTagPrefix}_${labelFor(item).lowercase().replace(" ", "_")}")
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = labelFor(item),
                    style = MaterialTheme.typography.labelSmall,
                    color = fgColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun MonochromeSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val trackColor by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
        animationSpec = tween(120),
        label = "switch_track",
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.outline,
        animationSpec = tween(120),
        label = "switch_thumb",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 0.dp,
        animationSpec = tween(120),
        label = "switch_offset",
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
            .clickable(role = Role.Switch) { onCheckedChange(!checked) },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = 48.dp, height = 28.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(trackColor)
                .then(
                    if (!checked) {
                        Modifier.border(1.dp, LocalStudioGlass.current.glassBorder, RoundedCornerShape(999.dp))
                    } else {
                        Modifier
                    },
                )
                .padding(4.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(thumbColor),
            )
        }
    }
}

@Composable
fun GlowingStatusBeacon(
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val glass = LocalStudioGlass.current
    val pulseTransition = rememberInfiniteTransition(label = "spatial_beacon_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.28f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "beacon_alpha",
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (active) pulseAlpha else 0f,
        animationSpec = tween(220),
        label = "beacon_active_alpha",
    )
    val coreColor by animateColorAsState(
        targetValue = if (active) glass.success else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = tween(180),
        label = "beacon_core",
    )

    Box(
        modifier = modifier
            .size(18.dp)
            .drawWithContent {
                if (glowAlpha > 0.01f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                glass.success.copy(alpha = glowAlpha),
                                glass.success.copy(alpha = glowAlpha * 0.35f),
                                Color.Transparent,
                            ),
                            center = Offset(size.width / 2f, size.height / 2f),
                            radius = size.minDimension * 0.95f,
                        ),
                    )
                }
                drawContent()
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(coreColor),
        )
    }
}

@Composable
fun GlowingSpatialSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val glass = LocalStudioGlass.current
    val glowTransition = rememberInfiniteTransition(label = "spatial_switch_glow")
    val pulse by glowTransition.animateFloat(
        initialValue = 0.24f,
        targetValue = 0.48f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "switch_glow_pulse",
    )
    val activeGlow by animateFloatAsState(
        targetValue = if (checked) pulse else 0f,
        animationSpec = tween(220),
        label = "switch_glow_alpha",
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
        animationSpec = tween(150),
        label = "spatial_track",
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.outline,
        animationSpec = tween(150),
        label = "spatial_thumb",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 0.dp,
        animationSpec = tween(150),
        label = "spatial_offset",
    )
    val primaryColor = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
            .drawWithContent {
                if (activeGlow > 0.01f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                glass.success.copy(alpha = activeGlow),
                                primaryColor.copy(alpha = activeGlow * 0.45f),
                                Color.Transparent,
                            ),
                            center = Offset(size.width / 2f, size.height / 2f),
                            radius = size.maxDimension * 0.78f,
                        ),
                    )
                }
                drawContent()
            }
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .padding(horizontal = 4.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = 52.dp, height = 30.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(trackColor)
                .border(
                    width = 1.dp,
                    color = if (checked) glass.success.copy(alpha = 0.65f) else glass.glassBorder,
                    shape = RoundedCornerShape(999.dp),
                )
                .padding(4.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(thumbColor),
                contentAlignment = Alignment.Center,
            ) {
                if (checked) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(glass.success),
                    )
                }
            }
        }
    }
}

@Composable
fun MonochromeSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    FrostedGlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        onClick = { onCheckedChange(!checked) },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            MonochromeSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                testTag = testTag,
            )
        }
    }
}

@Composable
fun StatusBadgePill(
    text: String,
    modifier: Modifier = Modifier,
    textColor: Color = MaterialTheme.colorScheme.primary,
    backgroundColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    borderColor: Color? = null,
    leadingDotColor: Color? = null,
    leadingIcon: ImageVector? = null,
) {
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(backgroundColor)
            .then(if (borderColor != null) Modifier.border(1.dp, borderColor, shape) else Modifier)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (leadingDotColor != null) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(leadingDotColor),
            )
        }
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = textColor,
                modifier = Modifier.size(14.dp),
            )
        }
        Text(
            text = text,
            style = MonoSmallStyle,
            color = textColor,
            maxLines = 1,
        )
    }
}

@Composable
fun AcousticWaveSpectrum(
    listeningMode: ListeningMode,
    ancDb: Int,
    ambientDb: Int,
    inEarDb: Int,
    modifier: Modifier = Modifier,
) {
    val glass = LocalStudioGlass.current
    val infiniteTransition = rememberInfiniteTransition(label = "spectrum_pulse")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "wave_phase",
    )

    val baseHeights = listOf(0.36f, 0.58f, 0.82f, 0.70f, 0.96f, 0.65f, 0.50f, 0.72f, 0.86f, 0.54f, 0.42f, 0.30f)
    val activeScale = when (listeningMode) {
        ListeningMode.ANC -> (ancDb / 49f).coerceIn(0.35f, 1.0f)
        ListeningMode.OFF -> 0.25f
        ListeningMode.TRANSPARENT -> 0.78f
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(glass.glassInnerSurface)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            baseHeights.forEachIndexed { index, ratio ->
                val waveOffset = if (index % 2 == 0) phase * 0.14f else (1f - phase) * 0.12f
                val targetFrac = (ratio * activeScale + waveOffset).coerceIn(0.18f, 1.0f)
                val barHeight by animateFloatAsState(
                    targetValue = targetFrac,
                    animationSpec = tween(220),
                    label = "bar_$index",
                )
                val isPrimaryBar = index in 2..8 && listeningMode != ListeningMode.OFF
                val barColor = when {
                    isPrimaryBar && (index == 6) -> MaterialTheme.colorScheme.secondary
                    isPrimaryBar -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.outlineVariant
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(64.dp * barHeight)
                        .clip(RoundedCornerShape(999.dp))
                        .background(barColor),
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(glass.glassBorder),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Ambient",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "$ambientDb dB",
                    style = MonoSmallStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "In-Ear",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "$inEarDb dB",
                    style = MonoSmallStyle,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
