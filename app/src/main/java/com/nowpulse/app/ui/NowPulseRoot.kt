package com.nowpulse.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nowpulse.app.ui.components.NowPulseCard
import com.nowpulse.app.ui.screens.HomeScreen
import com.nowpulse.app.ui.screens.LogsScreen
import com.nowpulse.app.ui.screens.ModuleDetailSheet
import com.nowpulse.app.ui.screens.SetupScreen
import com.nowpulse.app.module.ModuleId
import com.nowpulse.app.ui.theme.LocalNowPulsePalette

private enum class Tab(val label: String, val icon: ImageVector) {
    MODULES("Modules", Icons.Filled.Dashboard),
    LOGS("Logs", Icons.Filled.ListAlt),
    SETUP("Setup", Icons.Filled.Tune),
}

@Composable
fun NowPulseRoot() {
    val vm: NowPulseViewModel = viewModel()
    val palette = LocalNowPulsePalette.current
    var tab by remember { mutableStateOf(Tab.MODULES) }
    var detail by remember { mutableStateOf<ModuleId?>(null) }

    Box(
        Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        Box(Modifier.fillMaxSize()) {
            when (tab) {
                Tab.MODULES -> HomeScreen(
                    vm = vm,
                    onOpenModule = { detail = it },
                )
                Tab.LOGS -> LogsScreen(vm)
                Tab.SETUP -> SetupScreen(vm)
            }
        }

        FloatingNavBar(
            current = tab,
            onSelect = { tab = it },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    detail?.let { module ->
        ModuleDetailSheet(
            module = module,
            vm = vm,
            onDismiss = { detail = null },
        )
    }
}

@Composable
private fun FloatingNavBar(current: Tab, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalNowPulsePalette.current
    Box(modifier = modifier.fillMaxWidth().navigationBarsPadding(), contentAlignment = Alignment.BottomCenter) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
                .height(64.dp)
                .clip(RoundedCornerShape(50)),
            shape = RoundedCornerShape(50),
            color = palette.surface3.copy(alpha = 0.92f),
            shadowElevation = 12.dp,
        ) {
            Row(
                Modifier.padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Tab.entries.forEach { tab ->
                    val selected = tab == current
                    val fg = if (selected) palette.onPrimary else palette.textSecondary
                    val bg = if (selected) palette.primary else Color.Transparent
                    Surface(
                        onClick = { onSelect(tab) },
                        modifier = Modifier
                            .height(48.dp)
                            .width(96.dp)
                            .clip(RoundedCornerShape(50)),
                        color = bg,
                    ) {
                        Row(
                            Modifier.padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(tab.icon, contentDescription = tab.label, tint = fg, modifier = Modifier.size(22.dp))
                            if (selected) {
                                Text(
                                    tab.label,
                                    color = fg,
                                    style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.W700,
                                    modifier = Modifier.padding(start = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}