package com.nowpulse.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Check
import com.nowpulse.app.ui.components.AppPickerSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nowpulse.app.NowPulseConst
import com.nowpulse.app.data.prefs.Prefs
import com.nowpulse.app.module.ModuleId
import com.nowpulse.app.module.ModuleUiState
import com.nowpulse.app.module.NowColors
import com.nowpulse.app.ui.NowPulseViewModel
import com.nowpulse.app.ui.components.GhostPillButton
import com.nowpulse.app.ui.components.NowPulseCard
import com.nowpulse.app.ui.components.PillSwitch
import com.nowpulse.app.ui.components.PrimaryPillButton
import com.nowpulse.app.ui.components.SegmentedBar
import com.nowpulse.app.ui.components.SettingToggleRow
import com.nowpulse.app.ui.components.visualFor
import com.nowpulse.app.ui.theme.LocalNowPulsePalette
import com.nowpulse.app.ui.theme.NowPulseTextStyles
import com.nowpulse.app.ui.theme.NpRadius
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModuleDetailSheet(module: ModuleId, vm: NowPulseViewModel, onDismiss: () -> Unit) {
    val palette = LocalNowPulsePalette.current
    val prefs by vm.prefs.collectAsState()
    val states by vm.states.collectAsState()
    val state = states[module]
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(Unit) { sheetState.show() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surface1,
        dragHandle = {
            Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(width = 40.dp, height = 4.dp).clip(RoundedCornerShape(50)).background(palette.outline))
            }
        },
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Header(module = module, enabled = vm.isEnabled(prefs, module), onToggle = { vm.setModuleEnabled(module, it) })
            LivePreview(state = state, module = module)

            when (module) {
                ModuleId.CHARGING -> ChargingConfig(prefs, vm)
                ModuleId.GITHUB -> GithubConfig(prefs, vm)
                ModuleId.SOT -> SotConfig(prefs, vm)
                ModuleId.POMODORO -> PomodoroConfig(prefs, vm, state)
                ModuleId.BLUETOOTH -> BluetoothConfig(prefs, vm)
                ModuleId.STEPS -> StepsConfig(prefs, vm)
                ModuleId.BRIDGE -> BridgeConfig(prefs, vm)
                ModuleId.TEST -> Unit
            }

            PrimaryPillButton(text = "Done", modifier = Modifier.fillMaxWidth(), onClick = onDismiss)
        }
    }
}

@Composable
private fun Header(module: ModuleId, enabled: Boolean, onToggle: (Boolean) -> Unit) {
    val palette = LocalNowPulsePalette.current
    val visual = visualFor(module)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(visual.accent.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(visual.icon, contentDescription = null, tint = visual.accent, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(visual.label, style = MaterialTheme.typography.titleLarge, color = palette.textPrimary, fontWeight = FontWeight.W700)
            Text("Live module configuration", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
        }
        PillSwitch(checked = enabled, onCheckedChange = onToggle)
    }
}

@Composable
private fun LivePreview(state: ModuleUiState?, module: ModuleId) {
    val palette = LocalNowPulsePalette.current
    val visual = visualFor(module)
    val accent = state?.accent?.let { Color(it.toInt()) } ?: visual.accent
    NowPulseCard(modifier = Modifier.fillMaxWidth(), surface = palette.surface1) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(7.dp).clip(CircleShape)
                            .background(if (state?.active == true) accent else palette.textTertiary)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text("LIVE PREVIEW", style = NowPulseTextStyles.labelCaps, color = palette.textTertiary)
                }
                Text(
                    state?.chipText ?: "Idle",
                    style = NowPulseTextStyles.labelCaps,
                    color = accent,
                    fontWeight = FontWeight.W700,
                )
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    state?.headline ?: visual.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.W600,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${state?.percent ?: 0}%",
                    style = NowPulseTextStyles.tabularStat.copy(fontWeight = FontWeight.W700),
                    color = palette.textPrimary,
                )
            }
            SegmentedBar(
                segments = state?.segments?.ifEmpty { null }
                    ?: listOf(com.nowpulse.app.module.NowBarSegment(100, accent.toArgbLong())),
                percent = state?.percent ?: 0,
                points = state?.points ?: emptyList(),
                modifier = Modifier.fillMaxWidth(),
                height = 6.dp,
            )
            state?.subtitle?.takeIf { it.isNotBlank() }?.let { subtitle ->
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (state != null && state.metrics.isNotEmpty()) {
                state.metrics.take(4).chunked(2).forEach { rowItems ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowItems.forEach { m ->
                            Column(
                                Modifier.weight(1f)
                                    .clip(RoundedCornerShape(NpRadius.chip))
                                    .background(palette.surface2)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Text(m.label.uppercase(), style = NowPulseTextStyles.labelCaps, color = palette.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(m.value, style = NowPulseTextStyles.tabularStat.copy(fontWeight = FontWeight.W600, fontSize = 15.sp), color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            state?.alert?.let { alert ->
                Surface(shape = RoundedCornerShape(NpRadius.chip), color = palette.red.copy(alpha = 0.12f), modifier = Modifier.fillMaxWidth()) {
                    Text(alert, color = palette.red, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                }
            }
        }
    }
}

@Composable
private fun ChargingConfig(prefs: Prefs, vm: NowPulseViewModel) {
    ConfigGroup("Charging Parameters") {
        LabeledSlider(
            label = "Target Charge Limit",
            valueText = "${prefs.chargingTargetLimit}%",
            value = prefs.chargingTargetLimit.toFloat(),
            range = 50f..100f,
            onValue = { vm.run { vm.container.modulePreferences.setChargingTargetLimit(it.toInt()) } },
        )
        LabeledSlider(
            label = "Thermal Protection Ceiling",
            valueText = "${prefs.chargingTempLimit}°C",
            value = prefs.chargingTempLimit.toFloat(),
            range = 35f..55f,
            onValue = { vm.run { vm.container.modulePreferences.setChargingTempLimit(it.toInt()) } },
        )
        SettingToggleRow(
            "Charge Limit Chime & Haptic",
            "Prompt when reaching the cap",
            prefs.chargingAlertChime,
            { vm.run { vm.container.modulePreferences.setChargingAlertChime(it) } },
        )
        SettingToggleRow(
            "Auto-Start on Plug",
            "Engage regulator on power connect",
            prefs.chargingAutoStart,
            { vm.run { vm.container.modulePreferences.setChargingAutoStart(it) } },
        )
        SettingToggleRow(
            "Current Unit Auto-Calibration",
            "Auto switch between µA and mA",
            prefs.chargingUnitAuto,
            { vm.run { vm.container.modulePreferences.setChargingUnitAuto(it) } },
        )
    }
}

@Composable
private fun SotConfig(prefs: Prefs, vm: NowPulseViewModel) {
    val context = androidx.compose.ui.platform.LocalContext.current
    ConfigGroup("Screen-Time Budget & Alerts") {
        LabeledSlider(
            label = "Daily Screen-Time Budget",
            valueText = "${prefs.sotBudgetMinutes / 60}h ${prefs.sotBudgetMinutes % 60}m",
            value = prefs.sotBudgetMinutes.toFloat(),
            range = 30f..720f,
            step = 15f,
            onValue = { vm.run { vm.container.modulePreferences.setSotBudget((it / 15f).toInt() * 15) } },
        )
        LabeledSlider(
            label = "Continuous Screen Break Reminder",
            valueText = if (prefs.sotContinuousAlertMinutes == 0) "Off" else "${prefs.sotContinuousAlertMinutes} min",
            value = prefs.sotContinuousAlertMinutes.toFloat(),
            range = 0f..120f,
            step = 15f,
            onValue = { vm.run { vm.container.modulePreferences.setSotContinuousAlert(it.toInt()) } },
        )
    }

    ConfigGroup("Top App Telemetry Access") {
        Text(
            "Grant Android Usage Access to display today's most used application in your Now Bar pill.",
            style = MaterialTheme.typography.bodySmall,
            color = LocalNowPulsePalette.current.textSecondary,
        )
        GhostPillButton(
            text = "Grant Usage Access Permission",
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val intent = Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            },
        )
    }
}

@Composable
private fun StepsConfig(prefs: Prefs, vm: NowPulseViewModel) {
    ConfigGroup("Step Goal") {
        LabeledSlider(
            label = "Daily Step Target",
            valueText = "${prefs.stepsGoal}",
            value = prefs.stepsGoal.toFloat(),
            range = 2000f..30000f,
            step = 500f,
            onValue = { vm.run { vm.container.modulePreferences.setStepsGoal((it / 500f).toInt() * 500) } },
        )
    }
}

@Composable
private fun BluetoothConfig(prefs: Prefs, vm: NowPulseViewModel) {
    ConfigGroup("Range Alert") {
        LabeledSlider(
            label = "Out-of-Range RSSI Threshold",
            valueText = "${prefs.bluetoothAlertRssi} dBm",
            value = prefs.bluetoothAlertRssi.toFloat(),
            range = -100f..-40f,
            onValue = { vm.run { vm.container.modulePreferences.setBluetoothAlertRssi(it.toInt()) } },
        )
    }
}

@Composable
private fun PomodoroConfig(prefs: Prefs, vm: NowPulseViewModel, state: ModuleUiState?) {
    var task by remember { mutableStateOf(prefs.pomodoroTaskLabel) }
    ConfigGroup("Focus Cycle") {
        LabeledSlider("Focus", "${prefs.pomodoroFocusMin} min", prefs.pomodoroFocusMin.toFloat(), 1f..90f) {
            vm.run { vm.container.modulePreferences.setPomodoroFocus(it.toInt()) }
        }
        LabeledSlider("Short Break", "${prefs.pomodoroShortMin} min", prefs.pomodoroShortMin.toFloat(), 1f..30f) {
            vm.run { vm.container.modulePreferences.setPomodoroShort(it.toInt()) }
        }
        LabeledSlider("Long Break", "${prefs.pomodoroLongMin} min", prefs.pomodoroLongMin.toFloat(), 1f..60f) {
            vm.run { vm.container.modulePreferences.setPomodoroLong(it.toInt()) }
        }
        LabeledSlider("Sessions per Set", "${prefs.pomodoroSessionsPerSet}", prefs.pomodoroSessionsPerSet.toFloat(), 1f..8f) {
            vm.run { vm.container.modulePreferences.setPomodoroSessions(it.toInt()) }
        }
        OutlinedTextField(
            value = task,
            onValueChange = { task = it; vm.run { vm.container.modulePreferences.setPomodoroTask(it) } },
            label = { Text("Task label") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryPillButton(
                text = if (state?.active == true) "Running" else "Start",
                modifier = Modifier.weight(1f),
                onClick = { vm.pomodoro(NowPulseConst.BTN_RESUME); vm.startService() },
                icon = Icons.Filled.PlayArrow,
            )
            GhostPillButton("Pause", Modifier.weight(1f), onClick = { vm.pomodoro(NowPulseConst.BTN_PAUSE) })
            GhostPillButton("Skip", Modifier.weight(1f), onClick = { vm.pomodoro(NowPulseConst.BTN_SKIP) })
        }
    }
}

@Composable
private fun GithubConfig(prefs: Prefs, vm: NowPulseViewModel) {
    val palette = LocalNowPulsePalette.current
    val repos by vm.repos.collectAsState(initial = emptyList())
    var token by remember { mutableStateOf(vm.container.secretsStore.githubToken) }
    var repoInput by remember { mutableStateOf("") }

    ConfigGroup("Watch Configuration") {
        Text("PERSONAL ACCESS TOKEN", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = palette.textTertiary)
        OutlinedTextField(
            value = token,
            onValueChange = { token = it },
            label = { Text(if (token.isBlank()) "ghp_…" else "Saved token") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        GhostPillButton(
            text = "Save Token",
            modifier = Modifier.fillMaxWidth(),
            onClick = { vm.saveGithubToken(token.trim()); vm.refreshGithub() },
            icon = Icons.Filled.Check,
        )

        Text("POLLING FREQUENCY", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = palette.textTertiary)
        ChoiceRow(
            options = listOf("15s" to prefs.githubPollActiveSec, "30s" to 30, "60s" to 60),
            selected = prefs.githubPollActiveSec,
            onSelect = { vm.run { vm.container.modulePreferences.setGithubPollActive(it) } },
        )

        Text("WATCHED REPOSITORIES", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = palette.textTertiary)
        OutlinedTextField(
            value = repoInput,
            onValueChange = { repoInput = it },
            label = { Text("owner/repo") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        GhostPillButton(
            text = "Add Repository",
            modifier = Modifier.fillMaxWidth(),
            onClick = { if (repoInput.isNotBlank()) { vm.addRepo(repoInput, ""); repoInput = "" } },
            icon = Icons.Filled.Add,
        )
        repos.forEach { repo ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(palette.surface2).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(repo.fullName, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary, modifier = Modifier.weight(1f))
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "Remove",
                    tint = palette.textTertiary,
                    modifier = Modifier.size(20.dp).clickable { vm.removeRepo(repo.fullName) },
                )
            }
        }
    }
}

@Composable
private fun BridgeConfig(prefs: Prefs, vm: NowPulseViewModel) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var packagesInput by remember(prefs.bridgeWhitelistedPackages) { mutableStateOf(prefs.bridgeWhitelistedPackages) }
    var showAppPicker by remember { mutableStateOf(false) }

    if (showAppPicker) {
        val initialSet = remember(packagesInput) {
            if (packagesInput.isBlank()) emptySet()
            else packagesInput.split(',').map { it.trim() }.filter { it.isNotBlank() }.toSet()
        }
        AppPickerSheet(
            initialSelectedPackages = initialSet,
            onDismiss = { showAppPicker = false },
            onSave = { selectedSet ->
                val joined = selectedSet.joinToString(", ")
                packagesInput = joined
                vm.run { vm.container.modulePreferences.setBridgeWhitelistedPackages(joined) }
            },
        )
    }

    ConfigGroup("Privacy & Debouncing") {
        SettingToggleRow(
            title = "Hide Sensitive Message Bodies",
            subtitle = "Replaces message and chat contents with 'New message' on the lock screen Now Bar pill.",
            checked = prefs.bridgeHideSensitive,
            onCheckedChange = { isChecked ->
                vm.run { vm.container.modulePreferences.setBridgeHideSensitive(isChecked) }
            },
        )
        SettingToggleRow(
            title = "Anti-Flood Burst Debouncing",
            subtitle = "Combines rapid chat messages within 4 seconds into a single grouped update (+X messages) to prevent lock screen jitter.",
            checked = prefs.bridgeDebounceEnabled,
            onCheckedChange = { isChecked ->
                vm.run { vm.container.modulePreferences.setBridgeDebounceEnabled(isChecked) }
            },
        )
    }

    ConfigGroup("Notification Access Permission") {
        Text(
            "Notification Bridge requires Android Notification Listener access to mirror notifications and ongoing status into the Now Bar.",
            style = MaterialTheme.typography.bodyMedium,
            color = LocalNowPulsePalette.current.textSecondary,
        )
        PrimaryPillButton(
            text = "Grant Notification Access",
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val intent = Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            },
        )
    }

    ConfigGroup("App Whitelist Filter (Optional)") {
        Text(
            "Select specific apps to mirror, or leave blank to mirror all active notifications and ongoing activities.",
            style = MaterialTheme.typography.bodySmall,
            color = LocalNowPulsePalette.current.textSecondary,
        )
        PrimaryPillButton(
            text = if (packagesInput.isBlank()) "Choose Installed Apps (All allowed)" else "Choose Installed Apps (${packagesInput.split(',').size} selected)",
            icon = Icons.Filled.Apps,
            modifier = Modifier.fillMaxWidth(),
            onClick = { showAppPicker = true },
        )
        OutlinedTextField(
            value = packagesInput,
            onValueChange = {
                packagesInput = it
                vm.run { vm.container.modulePreferences.setBridgeWhitelistedPackages(it) }
            },
            label = { Text("Allowed package names") },
            placeholder = { Text("com.whatsapp, com.spotify.music") },
            modifier = Modifier.fillMaxWidth(),
        )
    }

    ConfigGroup("Pill Diagnostics & Multi-Pill") {
        Text(
            "Simulate multiple simultaneous app notifications. Each notification appears as its own distinct pill with colors extracted from the app icon, or unified by the system theme palette.",
            style = MaterialTheme.typography.bodySmall,
            color = LocalNowPulsePalette.current.textSecondary,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GhostPillButton(
                text = "WhatsApp Pill",
                modifier = Modifier.weight(1f),
                onClick = { vm.simulateBridgePill() },
            )
            GhostPillButton(
                text = "Instagram Pill",
                modifier = Modifier.weight(1f),
                onClick = { vm.simulateInstagramPill() },
            )
            GhostPillButton(
                text = "Spotify Pill",
                modifier = Modifier.weight(1f),
                onClick = { vm.simulateSpotifyPill() },
            )
        }
    }
}

@Composable
private fun ChoiceRow(options: List<Pair<String, Int>>, selected: Int, onSelect: (Int) -> Unit) {
    val palette = LocalNowPulsePalette.current
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(palette.surface2).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEach { (label, value) ->
            val active = value == selected
            Surface(
                onClick = { onSelect(value) },
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(50)),
                color = if (active) palette.primary else Color.Transparent,
            ) {
                Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                    Text(label, color = if (active) palette.onPrimary else palette.textSecondary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.W700)
                }
            }
        }
    }
}

@Composable
private fun ConfigGroup(title: String, content: @Composable () -> Unit) {
    val palette = LocalNowPulsePalette.current
    NowPulseCard(modifier = Modifier.fillMaxWidth(), surface = palette.surface2) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary, fontWeight = FontWeight.W700)
            content()
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    step: Float = 1f,
    onValue: (Float) -> Unit,
) {
    val palette = LocalNowPulsePalette.current
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary, fontWeight = FontWeight.W600)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    onClick = { onValue((value - step).coerceIn(range.start, range.endInclusive)) },
                    shape = CircleShape,
                    color = palette.surface3,
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("−", color = palette.textPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Surface(shape = RoundedCornerShape(50), color = palette.primary.copy(alpha = 0.16f)) {
                    Text(valueText, style = MaterialTheme.typography.labelMedium, color = palette.primary, fontWeight = FontWeight.W700, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                }
                Surface(
                    onClick = { onValue((value + step).coerceIn(range.start, range.endInclusive)) },
                    shape = CircleShape,
                    color = palette.surface3,
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("+", color = palette.textPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onValue, valueRange = range)
    }
}

private fun Color.toArgbLong(): Long = android.graphics.Color.argb(
    (alpha * 255).toInt(), (red * 255).toInt(), (green * 255).toInt(), (blue * 255).toInt()
).toLong() and 0xFFFFFFFFL