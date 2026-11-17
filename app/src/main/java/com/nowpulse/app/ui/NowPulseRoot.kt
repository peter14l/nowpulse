package com.nowpulse.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nowpulse.app.module.ModuleId
import com.nowpulse.app.ui.screens.HomeScreen
import com.nowpulse.app.ui.screens.LogsScreen
import com.nowpulse.app.ui.screens.ModuleDetailSheet
import com.nowpulse.app.ui.screens.SetupScreen
import com.nowpulse.app.ui.theme.LocalNowPulsePalette
import kotlinx.coroutines.launch

private enum class Tab(val label: String, val icon: ImageVector) {
    MODULES("Modules", Icons.Filled.Dashboard),
    LOGS("Logs", Icons.AutoMirrored.Filled.ListAlt),
    SETUP("Setup", Icons.Filled.Tune),
}

@Composable
fun NowPulseRoot() {
    val vm: NowPulseViewModel = viewModel()
    val palette = LocalNowPulsePalette.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { Tab.entries.size })
    var detail by remember { mutableStateOf<ModuleId?>(null) }

    Box(
        Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            when (Tab.entries[page]) {
                Tab.MODULES -> HomeScreen(
                    vm = vm,
                    onOpenModule = { detail = it },
                )
                Tab.LOGS -> LogsScreen(vm)
                Tab.SETUP -> SetupScreen(vm)
            }
        }

        // Soft gradient fade above the navigation dock
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(110.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, palette.canvas.copy(alpha = 0.95f))
                    )
                )
        )

        FloatingNavBar(
            current = Tab.entries[pagerState.currentPage],
            onSelect = { selectedTab ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                scope.launch { pagerState.animateScrollToPage(selectedTab.ordinal) }
            },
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 12.dp)
                .height(60.dp)
                .clip(RoundedCornerShape(50)),
            shape = RoundedCornerShape(50),
            color = palette.surface2.copy(alpha = 0.94f),
            border = androidx.compose.foundation.BorderStroke(1.dp, palette.hairline),
            shadowElevation = 16.dp,
        ) {
            Row(
                Modifier.padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Tab.entries.forEach { tab ->
                    val selected = tab == current
                    val fg by animateColorAsState(
                        if (selected) palette.onPrimary else palette.textSecondary,
                        label = "fg"
                    )
                    val bg by animateColorAsState(
                        if (selected) palette.primary else Color.Transparent,
                        label = "bg"
                    )
                    val targetWidth = if (selected) 104.dp else 56.dp
                    val animatedWidth by animateDpAsState(
                        targetValue = targetWidth,
                        animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f),
                        label = "tabWidth"
                    )

                    Surface(
                        onClick = { onSelect(tab) },
                        modifier = Modifier
                            .height(44.dp)
                            .width(animatedWidth)
                            .clip(RoundedCornerShape(50)),
                        shape = RoundedCornerShape(50),
                        color = bg,
                    ) {
                        Row(
                            Modifier.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(tab.icon, contentDescription = tab.label, tint = fg, modifier = Modifier.size(20.dp))
                            if (selected) {
                                Text(
                                    tab.label,
                                    color = fg,
                                    style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.W700,
                                    maxLines = 1,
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