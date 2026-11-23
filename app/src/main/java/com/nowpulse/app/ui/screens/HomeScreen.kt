package com.nowpulse.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowpulse.app.data.prefs.Prefs
import com.nowpulse.app.module.ModuleId
import com.nowpulse.app.module.ModuleUiState
import com.nowpulse.app.module.NowColors
import com.nowpulse.app.ui.NowPulseViewModel
import com.nowpulse.app.ui.components.LiveChip
import com.nowpulse.app.ui.components.NowPulseCard
import com.nowpulse.app.ui.components.PillSwitch
import com.nowpulse.app.ui.components.SegmentedBar
import com.nowpulse.app.ui.components.visualFor
import com.nowpulse.app.ui.theme.LocalNowPulsePalette
import com.nowpulse.app.ui.theme.NowPulseTextStyles

private val MODULE_ORDER = listOf(
    ModuleId.CHARGING,
    ModuleId.GITHUB,
    ModuleId.SOT,
    ModuleId.POMODORO,
    ModuleId.BLUETOOTH,
    ModuleId.STEPS,
    ModuleId.BRIDGE,
)

@Composable
fun HomeScreen(vm: NowPulseViewModel, onOpenModule: (ModuleId) -> Unit) {
    val palette = LocalNowPulsePalette.current
    val states by vm.states.collectAsState()
    val prefs by vm.prefs.collectAsState()
    val activeCount = states.values.count { it.active }

    val heroState = states[ModuleId.CHARGING]?.takeIf { it.active }
        ?: states.values.firstOrNull { it.active }
        ?: states[ModuleId.CHARGING]

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Header(activeCount = activeCount)
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            HeroCapsule(state = heroState, onClick = { onOpenModule(heroState?.id ?: ModuleId.CHARGING) })
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Active Modules",
                        style = MaterialTheme.typography.headlineSmall,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.W700,
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(shape = RoundedCornerShape(50), color = palette.surface3) {
                        Text(
                            "$activeCount / ${MODULE_ORDER.size}",
                            color = palette.primary,
                            style = NowPulseTextStyles.labelCaps,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }
        items(MODULE_ORDER, key = { it.key }) { module ->
            ModuleCard(
                module = module,
                state = states[module],
                enabled = vm.isEnabled(prefs, module),
                onToggle = { enabled -> vm.setModuleEnabled(module, enabled) },
                onClick = { onOpenModule(module) },
            )
        }
    }
}

@Composable
private fun Header(activeCount: Int) {
    val palette = LocalNowPulsePalette.current
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            LiveChip(if (activeCount > 0) "Now Bar Active" else "Standing By", accent = palette.emerald)
            Surface(shape = RoundedCornerShape(50), color = palette.surface3) {
                Row(
                    Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(palette.primary))
                    Spacer(Modifier.width(5.dp))
                    Text("AOD Sync", style = NowPulseTextStyles.labelCaps, color = palette.textSecondary)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "NowPulse",
            style = MaterialTheme.typography.headlineMedium,
            color = palette.textPrimary,
            fontWeight = FontWeight.W800,
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
            Text("6 Live Modules", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            Text("  •  ", style = MaterialTheme.typography.bodySmall, color = palette.textTertiary)
            Text("One UI 8/9 Ready", style = MaterialTheme.typography.bodySmall, color = palette.primary, fontWeight = FontWeight.W600)
        }
    }
}

@Composable
private fun HeroCapsule(state: ModuleUiState?, onClick: () -> Unit) {
    val palette = LocalNowPulsePalette.current
    val visual = visualFor(state?.id ?: ModuleId.CHARGING)
    val accent = state?.accent?.let { Color(it.toInt()) } ?: visual.accent
    val percent = state?.percent ?: 0
    val active = state?.active == true
    val segments = state?.segments?.takeIf { it.isNotEmpty() }
        ?: listOf(com.nowpulse.app.module.NowBarSegment(100, NowColors.Primary))
    val points = state?.points ?: emptyList()

    NowPulseCard(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        surface = if (active) palette.surface2 else palette.surface1,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (active) accent.copy(alpha = 0.45f) else palette.hairline
        ),
        contentPadding = PaddingValues(20.dp),
    ) {
        if (active) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(accent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(visual.icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(accent))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "LIVE NOW BAR",
                                style = NowPulseTextStyles.labelCaps,
                                color = accent,
                                fontWeight = FontWeight.W800,
                            )
                        }
                        Text(
                            state?.headline ?: visual.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.W700,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "$percent",
                            style = NowPulseTextStyles.tabularStatLarge.copy(fontSize = 28.sp),
                            color = palette.textPrimary,
                            fontWeight = FontWeight.W800,
                        )
                        Text("%", style = NowPulseTextStyles.labelCaps, color = palette.textTertiary)
                    }
                }
                SegmentedBar(
                    segments = segments,
                    percent = percent,
                    points = points,
                    modifier = Modifier.fillMaxWidth(),
                    height = 8.dp,
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        state?.subtitle ?: "Live telemetry update",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(shape = RoundedCornerShape(50), color = palette.surface3) {
                        Text(
                            state?.chipText ?: "Active",
                            style = NowPulseTextStyles.labelCaps,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            fontWeight = FontWeight.W700
                        )
                    }
                }
            }
        } else {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(palette.surface3),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(androidx.compose.material.icons.Icons.Filled.Bolt, contentDescription = null, tint = palette.primary, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Now Bar Ready",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.W700,
                        )
                        Text(
                            "Standby • Tap to configure",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                        )
                    }
                    Surface(shape = RoundedCornerShape(50), color = palette.primary.copy(alpha = 0.15f)) {
                        Text(
                            "STANDBY",
                            style = NowPulseTextStyles.labelCaps,
                            color = palette.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            fontWeight = FontWeight.W700
                        )
                    }
                }
                Text(
                    "Plug in your charger, connect Galaxy Buds, or start Pomodoro to activate live pills in the Now Bar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textTertiary,
                )
            }
        }
    }
}

@Composable
private fun ModuleCard(
    module: ModuleId,
    state: ModuleUiState?,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    onClick: () -> Unit,
) {
    val palette = LocalNowPulsePalette.current
    val visual = visualFor(module)
    val accent = state?.accent?.let { Color(it.toInt()) } ?: visual.accent
    val active = state?.active == true

    NowPulseCard(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        surface = if (active) palette.surface2 else palette.surface1,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (active) accent.copy(alpha = 0.4f) else palette.hairline
        ),
        contentPadding = PaddingValues(14.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Box(
                    Modifier.size(38.dp).clip(CircleShape).background(accent.copy(alpha = if (enabled) 0.18f else 0.08f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(visual.icon, contentDescription = null, tint = if (enabled) accent else palette.textTertiary, modifier = Modifier.size(20.dp))
                }
                PillSwitch(checked = enabled, onCheckedChange = onToggle)
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (active) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(accent))
                    Spacer(Modifier.width(5.dp))
                }
                Text(
                    visual.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.W700,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val valueText = when {
                !enabled -> "Off • Tap to configure"
                active && !state?.chipText.isNullOrBlank() -> state!!.chipText
                active && !state?.subtitle.isNullOrBlank() -> state!!.subtitle
                else -> "Idle • Tap to configure"
            }
            Text(
                valueText,
                style = MaterialTheme.typography.bodySmall,
                color = if (active) accent else palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 1.dp),
                fontWeight = if (active) FontWeight.W600 else FontWeight.Normal,
            )
            if (active && state != null) {
                Spacer(Modifier.height(8.dp))
                SegmentedBar(
                    segments = state.segments.ifEmpty { listOf(com.nowpulse.app.module.NowBarSegment(100, state.accent)) },
                    percent = state.percent,
                    points = state.points,
                    modifier = Modifier.fillMaxWidth(),
                    height = 6.dp,
                )
            } else {
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)).background(palette.surface3)
                )
            }
        }
    }
}



