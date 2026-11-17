package com.nowpulse.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowpulse.app.module.ModuleId
import com.nowpulse.app.module.NowBarPoint
import com.nowpulse.app.module.NowBarSegment
import com.nowpulse.app.ui.theme.LocalNowPulsePalette
import com.nowpulse.app.ui.theme.NowPulseNamedStyles
import com.nowpulse.app.ui.theme.NowPulseTextStyles
import com.nowpulse.app.ui.theme.NpRadius

data class ModuleVisual(val icon: ImageVector, val accent: Color, val label: String)

@Composable
fun visualFor(id: ModuleId): ModuleVisual {
    val p = LocalNowPulsePalette.current
    return when (id) {
        ModuleId.CHARGING -> ModuleVisual(Icons.Filled.Bolt, p.primary, "Smart Charging")
        ModuleId.GITHUB -> ModuleVisual(Icons.Filled.Code, p.cyan, "GitHub Actions")
        ModuleId.SOT -> ModuleVisual(Icons.Filled.Schedule, p.emerald, "SOT & Drain")
        ModuleId.POMODORO -> ModuleVisual(Icons.Filled.Timer, p.violet, "Pomodoro")
        ModuleId.BLUETOOTH -> ModuleVisual(Icons.Filled.Headphones, p.cyan, "Bluetooth")
        ModuleId.STEPS -> ModuleVisual(Icons.Filled.DirectionsRun, p.green, "Step Goal")
        ModuleId.BRIDGE -> ModuleVisual(Icons.Filled.NotificationsActive, p.violet, "Notification Relay")
        ModuleId.TEST -> ModuleVisual(Icons.Filled.NotificationsActive, p.primary, "Diagnostics")
    }
}

/** Elevated squircle card with a hairline frosted border (One UI depth layer). */
@Composable
fun NowPulseCard(
    modifier: Modifier = Modifier,
    surface: Color = LocalNowPulsePalette.current.surface1,
    border: androidx.compose.foundation.BorderStroke? = null,
    contentPadding: androidx.compose.foundation.layout.PaddingValues =
        androidx.compose.foundation.layout.PaddingValues(20.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LocalNowPulsePalette.current
    Surface(
        modifier = modifier.clip(RoundedCornerShape(NpRadius.card)),
        shape = RoundedCornerShape(NpRadius.card),
        color = surface,
        border = border ?: androidx.compose.foundation.BorderStroke(1.dp, palette.hairline),
    ) {
        Box(modifier = Modifier.padding(contentPadding), content = content)
    }
}

/** One UI pill switch (52x30 track, spring-animated white thumb with haptics). */
@Composable
fun PillSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val palette = LocalNowPulsePalette.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    Switch(
        checked = checked,
        onCheckedChange = {
            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
            onCheckedChange(it)
        },
        enabled = enabled,
        modifier = modifier,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = palette.primary,
            checkedBorderColor = palette.primary,
            uncheckedThumbColor = palette.textTertiary,
            uncheckedTrackColor = palette.surface3,
            uncheckedBorderColor = palette.outline,
        ),
    )
}

/**
 * Minimal progress bar with milestone ticks. A single accent tone fills the track
 * to [percent]; [points] draw thin milestone markers at their percent positions.
 */
@Composable
fun SegmentedBar(
    segments: List<NowBarSegment>,
    percent: Int,
    points: List<NowBarPoint>,
    modifier: Modifier = Modifier,
    trackColor: Color = LocalNowPulsePalette.current.surface3,
    height: androidx.compose.ui.unit.Dp = 6.dp,
    animate: Boolean = true,
) {
    val target = percent.coerceIn(0, 100).toFloat()
    val animated by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(450),
        label = "bar",
    )
    Canvas(modifier = modifier.height(height)) {
        val w = size.width
        val h = size.height
        val r = h / 2f
        drawRoundRect(color = trackColor, cornerRadius = CornerRadius(r, r))
        
        val totalWeight = segments.sumOf { it.weight.coerceAtLeast(1) }.toFloat().coerceAtLeast(1f)
        var currentOffset = 0f
        val fillLimit = (animated / 100f * w).coerceIn(0f, w)

        segments.forEach { seg ->
            val segWidth = (seg.weight / totalWeight) * w
            val segStart = currentOffset
            currentOffset += segWidth

            if (fillLimit > segStart) {
                val sliceStart = segStart
                val sliceWidth = (fillLimit - sliceStart).coerceAtMost(segWidth)
                if (sliceWidth > 0.5f) {
                    val cr = r.coerceAtMost(sliceWidth / 2f)
                    drawRoundRect(
                        color = Color(seg.color.toInt()),
                        topLeft = Offset(sliceStart, 0f),
                        size = Size(sliceWidth, h),
                        cornerRadius = CornerRadius(cr, cr),
                    )
                }
            }
        }
        points.forEach { pt ->
            val x = (pt.position.coerceIn(0, 100) / 100f) * w
            drawLine(
                color = Color(pt.color).copy(alpha = 0.9f),
                start = Offset(x, 0f),
                end = Offset(x, h),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

/** Circular ring gauge used by the charging hero and the Pomodoro timer. */
@Composable
fun RingGauge(
    percent: Int,
    accent: Color,
    modifier: Modifier = Modifier,
    trackColor: Color = LocalNowPulsePalette.current.surface3,
    strokeWidth: androidx.compose.ui.unit.Dp = 10.dp,
    center: @Composable BoxScope.() -> Unit,
) {
    val sweep by animateFloatAsState(percent.coerceIn(0, 100).toFloat(), tween(500), label = "ring")
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val strokeSize = strokeWidth.toPx()
            val inset = strokeSize / 2f
            val arcSize = Size(size.width - strokeSize, size.height - strokeSize)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = androidx.compose.ui.graphics.drawscope.Stroke(strokeSize, cap = StrokeCap.Round),
            )
            drawArc(
                color = accent,
                startAngle = -90f,
                sweepAngle = sweep / 100f * 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = androidx.compose.ui.graphics.drawscope.Stroke(strokeSize, cap = StrokeCap.Round),
            )
        }
        center()
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.W700),
            color = LocalNowPulsePalette.current.textPrimary,
        )
        trailing?.invoke()
    }
}

@Composable
fun LiveChip(text: String, accent: Color = LocalNowPulsePalette.current.emerald, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(accent.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(7.dp).clip(RoundedCornerShape(50)).background(accent))
        Spacer(Modifier.width(6.dp))
        Text(
            text.uppercase(),
            style = NowPulseTextStyles.labelCaps,
            color = accent,
            fontWeight = FontWeight.W700,
            maxLines = 1,
        )
    }
}

@Composable
fun MetricTile(label: String, value: String, modifier: Modifier = Modifier, accent: Color = LocalNowPulsePalette.current.textPrimary) {
    val palette = LocalNowPulsePalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(NpRadius.inner))
            .background(palette.surface2)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            label.uppercase(),
            style = NowPulseTextStyles.labelCaps,
            color = palette.textTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            value,
            style = NowPulseTextStyles.tabularStat.copy(fontWeight = FontWeight.W700, fontSize = 17.sp),
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun PrimaryPillButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit, icon: ImageVector? = null) {
    val palette = LocalNowPulsePalette.current
    Surface(
        onClick = onClick,
        modifier = modifier.height(50.dp),
        shape = RoundedCornerShape(50),
        color = palette.primary,
    ) {
        Row(
            Modifier.padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (icon != null) Icon(icon, contentDescription = null, tint = palette.onPrimary, modifier = Modifier.size(20.dp))
            Text(text, color = palette.onPrimary, fontWeight = FontWeight.W700, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun GhostPillButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit, icon: ImageVector? = null, accent: Color = LocalNowPulsePalette.current.primary) {
    val palette = LocalNowPulsePalette.current
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        modifier = modifier.height(50.dp).clip(RoundedCornerShape(50)),
        shape = RoundedCornerShape(50),
        color = palette.surface2,
        border = androidx.compose.foundation.BorderStroke(1.dp, palette.outline),
        interactionSource = interaction,
    ) {
        Row(
            Modifier.padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (icon != null) Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            Text(text, color = accent, fontWeight = FontWeight.W600, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** A tappable label/value setting row used in config sheets. */
@Composable
fun SettingToggleRow(title: String, subtitle: String?, checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalNowPulsePalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(NpRadius.inner))
            .background(palette.surface2)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = palette.textPrimary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.W600)
            if (subtitle != null) {
                Text(subtitle, color = palette.textSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }
        PillSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}