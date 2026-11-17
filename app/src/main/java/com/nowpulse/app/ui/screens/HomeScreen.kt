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
                            "$activeCount / 6",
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
    val segments = state?.segments?.takeIf { it.isNotEmpty() }
        ?: listOf(com.nowpulse.app.module.NowBarSegment(100, NowColors.Primary))
    val points = state?.points ?: emptyList()

    NowPulseCard(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        surface = palette.surface2,
        contentPadding = PaddingValues(20.dp),
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(visual.icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        state?.headline ?: visual.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.W600,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        state?.chipText ?: "Live module",
                        style = NowPulseTextStyles.labelCaps,
                        color = palette.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "$percent",
                        style = NowPulseTextStyles.tabularStatLarge.copy(fontSize = 28.sp),
                        color = palette.textPrimary,
                        fontWeight = FontWeight.W700,
                    )
                    Text("%", style = NowPulseTextStyles.labelCaps, color = palette.textTertiary)
                }
            }
            SegmentedBar(
                segments = segments,
                percent = percent,
                points = points,
                modifier = Modifier.fillMaxWidth(),
                height = 6.dp,
            )
            Text(
                state?.subtitle ?: "Live telemetry preview",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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
    val surface = if (enabled) palette.surface1 else palette.surface1.copy(alpha = 0.6f)

    NowPulseCard(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        surface = surface,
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
            Text(
                visual.label,
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary,
                fontWeight = FontWeight.W700,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val valueText = when {
                !enabled -> "Off • Tap to configure"
                active && !state?.chipText.isNullOrBlank() -> state!!.chipText
                active && !state?.subtitle.isNullOrBlank() -> state!!.subtitle
                else -> "Idle • Tap to configure"
            }
            Text(
                valueText,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 1.dp),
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



