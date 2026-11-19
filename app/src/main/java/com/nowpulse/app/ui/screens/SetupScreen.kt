package com.nowpulse.app.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.compose.ui.text.font.FontWeight
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.nowpulse.app.data.prefs.toJson
import com.nowpulse.app.module.ModuleId
import com.nowpulse.app.module.ModuleUiState
import com.nowpulse.app.module.NowBarSegment
import com.nowpulse.app.ui.NowPulseViewModel
import com.nowpulse.app.ui.components.GhostPillButton
import com.nowpulse.app.ui.components.NowPulseCard
import com.nowpulse.app.ui.components.PrimaryPillButton
import kotlinx.coroutines.launch
import com.nowpulse.app.ui.components.SettingToggleRow
import com.nowpulse.app.ui.theme.LocalNowPulsePalette

private enum class GrantState { GRANTED, NEEDS_GRANT, NA }

@Composable
fun SetupScreen(vm: NowPulseViewModel) {
    val palette = LocalNowPulsePalette.current
    val context = LocalContext.current
    val prefs by vm.prefs.collectAsState()
    val states by vm.states.collectAsState()

    var refresh by remember { mutableStateOf(0) }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { refresh++ }

    val notifState = permissionState(context, Manifest.permission.POST_NOTIFICATIONS)
    val activityState = permissionState(context, Manifest.permission.ACTIVITY_RECOGNITION)
    val btState = permissionState(context, Manifest.permission.BLUETOOTH_CONNECT)
    val promoted = remember(refresh, context) {
        val sample = ModuleUiState(
            id = ModuleId.TEST, active = true, headline = "NowPulse",
            percent = 50, segments = listOf(NowBarSegment(100, 0xFF0381FE)),
        )
        vm.container.nowBarNotifier.promotedStatus(sample)
    }
    val batteryUnrestricted = remember(refresh, context) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        pm.isIgnoringBatteryOptimizations(context.packageName)
    }
    val listenerGranted = remember(refresh, context) {
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        flat != null && flat.contains(context.packageName)
    }
    val activeCount = states.values.count { it.active }

    val runtimeReady = notifState == GrantState.GRANTED &&
        activityState != GrantState.NEEDS_GRANT

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = palette.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "SYSTEM TELEMETRY & ACCESS",
                        style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                        color = palette.primary,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text("Now Bar Setup", style = MaterialTheme.typography.headlineMedium, color = palette.textPrimary, fontWeight = FontWeight.W800)
                Text(
                    "Android 16 & One UI 8 Live Activity configuration",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                )
            }
        }

        item {
            NowPulseCard(modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(40.dp).clip(CircleShape).background(palette.surface2), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = palette.emerald, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("RUNTIME STATUS", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = palette.textTertiary)
                            Text(
                                if (runtimeReady) "Core engines linked" else "Setup incomplete",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.W700,
                            )
                        }
                    }
                    StatusBadge(if (runtimeReady) "READY" else "ACTION NEEDED", palette.emerald)
                }
            }
        }

        item {
            NowPulseCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Required Privileges", style = MaterialTheme.typography.headlineSmall, color = palette.textPrimary, fontWeight = FontWeight.W700)
                    PrivilegeRow(
                        title = "Notifications",
                        subtitle = "Android 13+ runtime permission",
                        state = notifState,
                        action = { permLauncher.launch(requiredRuntimePermissions()) },
                    )
                    PrivilegeRow(
                        title = "Promoted Live Notifications",
                        subtitle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) "Android 16 (API 36) Now Bar promotion" else "Requires Android 16",
                        state = when {
                            Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA -> GrantState.NA
                            promoted.canPost == true -> GrantState.GRANTED
                            else -> GrantState.NEEDS_GRANT
                        },
                        action = { openPromotedSettings(context) },
                    )
                    PrivilegeRow(
                        title = "Battery Optimization",
                        subtitle = "Keep engines alive on AOD / lock screen",
                        state = if (batteryUnrestricted) GrantState.GRANTED else GrantState.NEEDS_GRANT,
                        action = { requestIgnoreBatteryOptimizations(context) },
                    )
                    PrivilegeRow(
                        title = "Physical Activity & Bluetooth",
                        subtitle = "Step counter + Galaxy Buds telemetry",
                        state = if (activityState == GrantState.GRANTED && btState == GrantState.GRANTED) GrantState.GRANTED
                        else if (activityState == GrantState.NA && btState == GrantState.NA) GrantState.NA else GrantState.NEEDS_GRANT,
                        action = { permLauncher.launch(requiredRuntimePermissions()) },
                    )
                    PrivilegeRow(
                        title = "Notification Access (Relay)",
                        subtitle = "Required for Notification Bridge module",
                        state = if (listenerGranted) GrantState.GRANTED else GrantState.NEEDS_GRANT,
                        action = {
                            context.startActivity(Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS").apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            })
                        },
                    )
                }
            }
        }

        item {
            NowPulseCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.DeveloperMode, contentDescription = null, tint = palette.primary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Enable Third-Party Now Bar", style = MaterialTheme.typography.headlineSmall, color = palette.textPrimary, fontWeight = FontWeight.W700)
                    }
                    Text(
                        "One UI 8 requires a quick developer bridge activation to host non-system pills in the Now Bar cutout.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                    )
                    StepLine(1, "Settings → About phone", "Tap Build number 7 times to enable Developer Mode")
                    StepLine(2, "Developer Options → Live notifications", "Find 'Live notifications for all apps' and turn it ON")
                    StepLine(3, "Now bar → allow NowPulse", "Settings → Lock screen and AOD → Now bar → enable NowPulse")
                    PrimaryPillButton(
                        text = "Open Developer Options",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) }
                        },
                        icon = Icons.Filled.DeveloperMode,
                    )
                }
            }
        }

        item {
            NowPulseCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Bolt, contentDescription = null, tint = palette.emerald, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Diagnostic Tools", style = MaterialTheme.typography.headlineSmall, color = palette.textPrimary, fontWeight = FontWeight.W700)
                        }
                        Box(Modifier.size(9.dp).clip(CircleShape).background(palette.emerald))
                    }
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(palette.surface2).padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Memory, contentDescription = null, tint = palette.cyan, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("BACKGROUND WORKER", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = palette.textTertiary)
                                Text(
                                    if (activeCount > 0) "NowBar daemon · $activeCount live" else "NowBar daemon standing by",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textPrimary,
                                )
                            }
                        }
                        StatusBadge("API ${Build.VERSION.SDK_INT}", palette.primary)
                    }
                    GhostPillButton(
                        text = "Send 15s Test Now Bar Pill",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { vm.sendTestPill() },
                        accent = palette.emerald,
                        icon = Icons.Filled.Bolt,
                    )
                    SettingToggleRow(
                        title = "System Color Palette",
                        subtitle = "Force all pills to follow the system theme color palette instead of app icon / module colors",
                        checked = prefs.coloredThemePalette,
                        onCheckedChange = { vm.run { vm.container.modulePreferences.setColoredThemePalette(it) } },
                    )
                    SettingToggleRow(
                        title = "Verbose debug logging",
                        subtitle = "Stream raw logcat telemetry for IPC events",
                        checked = prefs.verboseLogging,
                        onCheckedChange = { vm.run { vm.container.modulePreferences.setVerboseLogging(it) } },
                    )
                }
            }
        }

        item {
            var showImportDialog by remember { mutableStateOf(false) }
            var importJsonText by remember { mutableStateOf("") }
            val coroutineScope = rememberCoroutineScope()

            if (showImportDialog) {
                AlertDialog(
                    onDismissRequest = { showImportDialog = false },
                    title = { Text("Restore Configuration", fontWeight = FontWeight.Bold, color = palette.textPrimary) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Paste your exported configuration JSON below to restore preferences:",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                            )
                            OutlinedTextField(
                                value = importJsonText,
                                onValueChange = { importJsonText = it },
                                placeholder = { Text("{\n  \"chargingEnabled\": true...\n}") },
                                modifier = Modifier.fillMaxWidth().height(160.dp),
                            )
                        }
                    },
                    confirmButton = {
                        PrimaryPillButton(
                            text = "Apply",
                            onClick = {
                                coroutineScope.launch {
                                    val success = vm.container.modulePreferences.importJson(importJsonText)
                                    showImportDialog = false
                                    Toast.makeText(
                                        context,
                                        if (success) "Configuration restored successfully!" else "Invalid configuration JSON",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            },
                        )
                    },
                    dismissButton = {
                        GhostPillButton(
                            text = "Cancel",
                            onClick = { showImportDialog = false },
                        )
                    },
                )
            }

            NowPulseCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "SUPPORT NOWPULSE",
                        style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                        color = palette.textTertiary,
                    )
                    Text(
                        "NowPulse is 100% free, open-source, and privacy-first with zero tracking. If you enjoy having live utilities on your Now Bar, consider supporting development via Ko-Fi or UPI!",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GhostPillButton(
                            text = "Ko-Fi",
                            modifier = Modifier.weight(1f),
                            accent = palette.primary,
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://ko-fi.com/peter20"))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            },
                        )
                        GhostPillButton(
                            text = "UPI (India)",
                            modifier = Modifier.weight(1f),
                            accent = palette.emerald,
                            onClick = {
                                val upiUri = Uri.parse("upi://pay?pa=9831060419@fam&pn=NowPulse&cu=INR")
                                val upiIntent = Intent(Intent.ACTION_VIEW, upiUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                val launched = runCatching {
                                    context.startActivity(upiIntent)
                                    true
                                }.getOrDefault(false)

                                if (!launched) {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    clipboard?.setPrimaryClip(ClipData.newPlainText("UPI ID", "9831060419@fam"))
                                    Toast.makeText(context, "UPI ID copied: 9831060419@fam", Toast.LENGTH_SHORT).show()
                                }
                            },
                        )
                    }
                }
            }

            NowPulseCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "BACKUP & RESTORE CONFIGURATION",
                        style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                        color = palette.textTertiary,
                    )
                    Text(
                        "Export your preferences to a JSON backup, or restore a previous configuration across device resets or ROM flashes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GhostPillButton(
                            text = "Export JSON",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                val json = prefs.toJson()
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(ClipData.newPlainText("NowPulse Config", json))
                                Toast.makeText(context, "Configuration copied to clipboard!", Toast.LENGTH_SHORT).show()
                            },
                        )
                        GhostPillButton(
                            text = "Restore JSON",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                importJsonText = ""
                                showImportDialog = true
                            },
                        )
                    }
                }
            }
        }

        item {
            Row(
                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Info, contentDescription = null, tint = palette.textTertiary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "Changes apply immediately across lock screen and AOD.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textTertiary,
                )
            }
        }
    }
}

@Composable
private fun PrivilegeRow(title: String, subtitle: String, state: GrantState, action: () -> Unit) {
    val palette = LocalNowPulsePalette.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(palette.surface2).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(34.dp).clip(CircleShape).background(palette.surface3), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary, fontWeight = FontWeight.W600, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        when (state) {
            GrantState.GRANTED -> StatusBadge("Granted", palette.emerald)
            GrantState.NEEDS_GRANT -> GhostPillButton(text = "Grant", onClick = action, accent = palette.primary)
            GrantState.NA -> StatusBadge("N/A", palette.textTertiary)
        }
    }
}

@Composable
private fun StatusBadge(text: String, accent: androidx.compose.ui.graphics.Color) {
    val palette = LocalNowPulsePalette.current
    Surface(shape = RoundedCornerShape(50), color = accent.copy(alpha = 0.14f)) {
        Text(
            text.uppercase(),
            style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
            color = accent,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun StepLine(number: Int, title: String, subtitle: String) {
    val palette = LocalNowPulsePalette.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(palette.surface2).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(26.dp).clip(CircleShape).background(palette.primary), contentAlignment = Alignment.Center) {
            Text("$number", color = palette.onPrimary, style = androidx.compose.material3.MaterialTheme.typography.labelSmall)
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary, fontWeight = FontWeight.W600)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
        }
    }
}

private fun requiredRuntimePermissions(): Array<String> = buildList {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
    add(Manifest.permission.ACTIVITY_RECOGNITION)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(Manifest.permission.BLUETOOTH_CONNECT)
}.toTypedArray()

private fun permissionState(context: Context, permission: String): GrantState {
    if (permission == Manifest.permission.ACTIVITY_RECOGNITION && Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
        // Activity recognition was install-time below API 29.
        return GrantState.GRANTED
    }
    if (permission == Manifest.permission.BLUETOOTH_CONNECT && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        return GrantState.NA
    }
    if (permission == Manifest.permission.POST_NOTIFICATIONS && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return GrantState.GRANTED
    }
    return if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
        GrantState.GRANTED
    } else {
        GrantState.NEEDS_GRANT
    }
}

private fun openPromotedSettings(context: Context) {
    // Android 16 manages promoted notifications from the per-app promotion settings page.
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

private fun requestIgnoreBatteryOptimizations(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                .setData(Uri.parse("package:${context.packageName}"))
        )
    }
}