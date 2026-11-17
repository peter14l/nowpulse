package com.nowpulse.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nowpulse.app.data.db.ChargeSessionEntity
import com.nowpulse.app.data.db.PomodoroLogEntity
import com.nowpulse.app.data.db.SotSessionEntity
import com.nowpulse.app.data.db.StepDailyEntity
import com.nowpulse.app.ui.NowPulseViewModel
import com.nowpulse.app.ui.components.NowPulseCard
import com.nowpulse.app.ui.theme.LocalNowPulsePalette
import com.nowpulse.app.util.Fmt
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class LogFilter(val label: String) {
    ALL("All"),
    CHARGING("Charging"),
    SOT("SOT"),
    POMODORO("Pomodoro"),
    STEPS("Steps")
}

@Composable
fun LogsScreen(vm: NowPulseViewModel) {
    val palette = LocalNowPulsePalette.current
    var activeFilter by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(LogFilter.ALL) }

    val charges by vm.chargeHistory.collectAsState(initial = emptyList())
    val chargeCount by vm.chargeCount.collectAsState(initial = 0)
    val sot by vm.sotHistory.collectAsState(initial = emptyList())
    val pomodoro by vm.pomodoroHistory.collectAsState(initial = emptyList())
    val focus by vm.completedFocus.collectAsState(initial = 0)
    val steps by vm.stepHistory.collectAsState(initial = emptyList())

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(Modifier.padding(vertical = 4.dp)) {
                Text("Activity Logs", style = MaterialTheme.typography.headlineMedium, color = palette.textPrimary, fontWeight = FontWeight.W800)
                Text(
                    "Charging, screen time, focus and steps history",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LogFilter.entries.forEach { filter ->
                    val selected = filter == activeFilter
                    androidx.compose.material3.Surface(
                        onClick = { activeFilter = filter },
                        shape = RoundedCornerShape(50),
                        color = if (selected) palette.primary else palette.surface2,
                        modifier = Modifier.height(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                            Text(
                                filter.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) palette.onPrimary else palette.textSecondary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }

        if (activeFilter == LogFilter.ALL || activeFilter == LogFilter.CHARGING) {
            item { SectionHeader("Charging Sessions", "$chargeCount total") }
            if (charges.isEmpty()) item { EmptyRow("No charging sessions recorded yet") }
            items(charges.take(20)) { charge -> ChargeRow(charge) }
        }

        if (activeFilter == LogFilter.ALL || activeFilter == LogFilter.SOT) {
            item { SectionHeader("Screen-On Time", "last ${sot.size} days") }
            if (sot.isEmpty()) item { EmptyRow("No screen-time data yet") }
            items(sot.take(14)) { s -> SotRow(s) }
        }

        if (activeFilter == LogFilter.ALL || activeFilter == LogFilter.POMODORO) {
            item { SectionHeader("Pomodoro", "$focus focus sessions") }
            if (pomodoro.isEmpty()) item { EmptyRow("No focus sessions yet") }
            items(pomodoro.take(20)) { p -> PomodoroRow(p) }
        }

        if (activeFilter == LogFilter.ALL || activeFilter == LogFilter.STEPS) {
            item { SectionHeader("Steps", "last ${steps.size} days") }
            if (steps.isEmpty()) item { EmptyRow("No step data yet") }
            items(steps.take(14)) { s -> StepRow(s) }
        }
    }
}

private val dateFmt = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())

@Composable
private fun SectionHeader(title: String, trailing: String) {
    val palette = LocalNowPulsePalette.current
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary, fontWeight = FontWeight.W700)
        Text(trailing, style = MaterialTheme.typography.labelSmall, color = palette.textTertiary)
    }
}

@Composable
private fun EmptyRow(text: String) {
    val palette = LocalNowPulsePalette.current
    NowPulseCard(modifier = Modifier.fillMaxWidth()) {
        Text(text, style = MaterialTheme.typography.bodySmall, color = palette.textTertiary)
    }
}

@Composable
private fun LogRow(icon: androidx.compose.ui.graphics.vector.ImageVector, accent: androidx.compose.ui.graphics.Color, title: String, subtitle: String, trailing: String?) {
    val palette = LocalNowPulsePalette.current
    NowPulseCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(accent.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                androidx.compose.material3.Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary, fontWeight = FontWeight.W600, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (trailing != null) {
                Text(trailing, style = MaterialTheme.typography.labelMedium, color = palette.textTertiary)
            }
        }
    }
}

@Composable
private fun ChargeRow(c: ChargeSessionEntity) = LogRow(
    icon = Icons.Filled.Bolt,
    accent = LocalNowPulsePalette.current.primary,
    title = "${c.startLevel}% → ${c.endLevel}%  •  ${c.chargerTier}",
    subtitle = "Peak ${c.peakWattage.toInt()} W  •  ${c.peakTempC.toInt()}°C",
    trailing = dateFmt.format(Date(c.startedAt)),
)

@Composable
private fun SotRow(s: SotSessionEntity) = LogRow(
    icon = Icons.Filled.Schedule,
    accent = LocalNowPulsePalette.current.emerald,
    title = "SOT ${Fmt.hms(s.screenOnMs / 60_000L)}",
    subtitle = "Battery ${s.batteryStart}% → ${s.batteryEnd}%",
    trailing = s.dateKey,
)

@Composable
private fun PomodoroRow(p: PomodoroLogEntity) = LogRow(
    icon = Icons.Filled.Timer,
    accent = LocalNowPulsePalette.current.violet,
    title = "${p.phase}  •  ${p.durationMs / 60_000L} min",
    subtitle = p.taskLabel,
    trailing = dateFmt.format(Date(p.startedAt)),
)

@Composable
private fun StepRow(s: StepDailyEntity) = LogRow(
    icon = Icons.Filled.DirectionsRun,
    accent = LocalNowPulsePalette.current.green,
    title = "${s.steps} steps",
    subtitle = "${s.cadence} spm  •  ${"%.2f".format(s.steps * 0.000762)} km",
    trailing = s.dateKey,
)