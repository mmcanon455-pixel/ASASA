package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.game.ActiveFault
import com.example.game.EquipmentId
import com.example.game.GamePhase
import com.example.game.GameTab
import com.example.game.UiState
import com.example.ui.components.AlarmBanner
import com.example.ui.components.EquipmentControlDeck
import com.example.ui.components.ScadaSchematicCanvas
import com.example.ui.components.TopHudBar
import com.example.ui.theme.ScadaBgDeep
import com.example.ui.theme.ScadaCyan
import com.example.ui.theme.ScadaCyanDim
import com.example.ui.theme.ScadaSurface
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun GameScreen(
    uiState: UiState,
    onSelectTab: (GameTab) -> Unit,
    onToggleMute: () -> Unit,
    onOpenHelp: () -> Unit,
    onCloseHelp: () -> Unit,
    onPause: () -> Unit,
    onRestart: () -> Unit,
    onMenu: () -> Unit,
    onSelectEquipment: (EquipmentId) -> Unit,
    onValveChange: (EquipmentId, Float) -> Unit,
    onHeaterChange: (Float) -> Unit,
    onPumpSpeedChange: (EquipmentId, Float) -> Unit,
    onTogglePump: (EquipmentId) -> Unit,
    onToggleAuto: (EquipmentId) -> Unit,
    onResetPumpTrip: () -> Unit,
    onUnjamV103: () -> Unit,
    onEmergencyShutdown: () -> Unit,
    onAcknowledgeFault: (Long) -> Unit,
    onQuickActionFault: (ActiveFault) -> Unit,
    onAcknowledgeAll: () -> Unit,
) {
    BackHandler {
        when {
            uiState.showHelp -> onCloseHelp()
            uiState.gamePhase == GamePhase.PAUSED -> onPause()
            uiState.activeTab != GameTab.SCADA -> onSelectTab(GameTab.SCADA)
            else -> onPause()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ScadaBgDeep),
    ) {
        val isWide = maxWidth >= 720.dp

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            ) {
                ScadaNavigationRail(
                    activeTab = uiState.activeTab,
                    unackedCount = uiState.unackedAlarmCount,
                    onSelectTab = onSelectTab,
                )
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    TopHudBar(
                        scenario = uiState.selectedScenario,
                        state = uiState.scada,
                        isMuted = uiState.isMuted,
                        onToggleMute = onToggleMute,
                        onOpenHelp = onOpenHelp,
                        onPause = onPause,
                    )
                    AlarmBanner(
                        activeFaults = uiState.scada.activeFaults,
                        onAcknowledge = onAcknowledgeFault,
                        onQuickAction = onQuickActionFault,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        when (uiState.activeTab) {
                            GameTab.SCADA -> Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                ScadaSchematicCanvas(
                                    state = uiState.scada,
                                    onEquipmentTap = onSelectEquipment,
                                    modifier = Modifier
                                        .weight(1.35f)
                                        .fillMaxHeight(),
                                )
                                EquipmentControlDeck(
                                    state = uiState.scada,
                                    onSelectEquipment = onSelectEquipment,
                                    onValveChange = onValveChange,
                                    onHeaterChange = onHeaterChange,
                                    onPumpSpeedChange = onPumpSpeedChange,
                                    onTogglePump = onTogglePump,
                                    onToggleAuto = onToggleAuto,
                                    onResetPumpTrip = onResetPumpTrip,
                                    onUnjamV103 = onUnjamV103,
                                    onEmergencyShutdown = onEmergencyShutdown,
                                    modifier = Modifier
                                        .weight(1f)
                                        .verticalScroll(rememberScrollState()),
                                )
                            }
                            GameTab.TRENDS -> TrendsScreen(state = uiState.scada)
                            GameTab.ALARMS -> AlarmJournalScreen(
                                entries = uiState.scada.alarmLog,
                                unackedCount = uiState.unackedAlarmCount,
                                onAcknowledgeAll = onAcknowledgeAll,
                            )
                        }
                    }
                }
            }
        } else {
            Scaffold(
                containerColor = ScadaBgDeep,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    ScadaBottomNavBar(
                        activeTab = uiState.activeTab,
                        unackedCount = uiState.unackedAlarmCount,
                        onSelectTab = onSelectTab,
                    )
                },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    TopHudBar(
                        scenario = uiState.selectedScenario,
                        state = uiState.scada,
                        isMuted = uiState.isMuted,
                        onToggleMute = onToggleMute,
                        onOpenHelp = onOpenHelp,
                        onPause = onPause,
                    )
                    AlarmBanner(
                        activeFaults = uiState.scada.activeFaults,
                        onAcknowledge = onAcknowledgeFault,
                        onQuickAction = onQuickActionFault,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        when (uiState.activeTab) {
                            GameTab.SCADA -> Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ScadaSchematicCanvas(
                                    state = uiState.scada,
                                    onEquipmentTap = onSelectEquipment,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1.42f),
                                )
                                EquipmentControlDeck(
                                    state = uiState.scada,
                                    onSelectEquipment = onSelectEquipment,
                                    onValveChange = onValveChange,
                                    onHeaterChange = onHeaterChange,
                                    onPumpSpeedChange = onPumpSpeedChange,
                                    onTogglePump = onTogglePump,
                                    onToggleAuto = onToggleAuto,
                                    onResetPumpTrip = onResetPumpTrip,
                                    onUnjamV103 = onUnjamV103,
                                    onEmergencyShutdown = onEmergencyShutdown,
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                            GameTab.TRENDS -> TrendsScreen(state = uiState.scada)
                            GameTab.ALARMS -> AlarmJournalScreen(
                                entries = uiState.scada.alarmLog,
                                unackedCount = uiState.unackedAlarmCount,
                                onAcknowledgeAll = onAcknowledgeAll,
                            )
                        }
                    }
                }
            }
        }
    }

    if (uiState.showHelp) {
        HelpDialog(onClose = onCloseHelp)
    }

    when (uiState.gamePhase) {
        GamePhase.PAUSED -> PauseDialog(
            onResume = onPause,
            onRestart = onRestart,
            onMenu = onMenu,
        )
        GamePhase.WON, GamePhase.FAILED -> ShiftResultDialog(
            phase = uiState.gamePhase,
            scenario = uiState.selectedScenario,
            state = uiState.scada,
            onRestart = onRestart,
            onMenu = onMenu,
        )
        GamePhase.RUNNING -> Unit
    }
}

private data class NavTabMeta(
    val tab: GameTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val NAV_ITEMS = listOf(
    NavTabMeta(GameTab.SCADA, "Схема", Icons.Filled.AccountTree, Icons.Outlined.AccountTree),
    NavTabMeta(GameTab.TRENDS, "Тренды", Icons.Filled.ShowChart, Icons.Outlined.ShowChart),
    NavTabMeta(GameTab.ALARMS, "Журнал", Icons.Filled.Notifications, Icons.Outlined.Notifications),
)

@Composable
private fun ScadaBottomNavBar(
    activeTab: GameTab,
    unackedCount: Int,
    onSelectTab: (GameTab) -> Unit,
) {
    NavigationBar(
        containerColor = ScadaSurface,
        contentColor = TextPrimary,
    ) {
        NAV_ITEMS.forEach { item ->
            val selected = item.tab == activeTab
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectTab(item.tab) },
                icon = {
                    if (item.tab == GameTab.ALARMS && unackedCount > 0) {
                        BadgedBox(
                            badge = {
                                Badge(containerColor = StatusCritical, contentColor = TextPrimary) {
                                    Text("$unackedCount")
                                }
                            },
                        ) {
                            Icon(
                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = item.label,
                            )
                        }
                    } else {
                        Icon(
                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                            contentDescription = item.label,
                        )
                    }
                },
                label = { Text(item.label, maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = ScadaCyan,
                    selectedTextColor = ScadaCyan,
                    indicatorColor = ScadaCyanDim,
                    unselectedIconColor = TextSecondary,
                    unselectedTextColor = TextSecondary,
                ),
                modifier = Modifier.testTag("nav_tab_${item.tab.name.lowercase()}"),
            )
        }
    }
}

@Composable
private fun ScadaNavigationRail(
    activeTab: GameTab,
    unackedCount: Int,
    onSelectTab: (GameTab) -> Unit,
) {
    NavigationRail(
        containerColor = ScadaSurface,
        contentColor = TextPrimary,
    ) {
        NAV_ITEMS.forEach { item ->
            val selected = item.tab == activeTab
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectTab(item.tab) },
                icon = {
                    if (item.tab == GameTab.ALARMS && unackedCount > 0) {
                        BadgedBox(
                            badge = {
                                Badge(containerColor = StatusCritical, contentColor = TextPrimary) {
                                    Text("$unackedCount")
                                }
                            },
                        ) {
                            Icon(
                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = item.label,
                            )
                        }
                    } else {
                        Icon(
                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                            contentDescription = item.label,
                        )
                    }
                },
                label = { Text(item.label, maxLines = 1) },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = ScadaCyan,
                    selectedTextColor = ScadaCyan,
                    indicatorColor = ScadaCyanDim,
                    unselectedIconColor = TextSecondary,
                    unselectedTextColor = TextSecondary,
                ),
                modifier = Modifier.testTag("rail_tab_${item.tab.name.lowercase()}"),
            )
        }
    }
}
