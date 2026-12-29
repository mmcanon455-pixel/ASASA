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
import com.example.game.GenericFault
import com.example.game.PlantId
import com.example.game.UiState
import com.example.ui.components.AlarmBanner
import com.example.ui.components.EquipmentControlDeck
import com.example.ui.components.ExtendedPlantControlDeck
import com.example.ui.components.ExtendedPlantSchematicCanvas
import com.example.ui.components.GenericAlarmBanner
import com.example.ui.components.MultiPlantControlDeck
import com.example.ui.components.MultiPlantSchematicCanvas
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
    // TEPLO-01 callbacks
    onSelectEquipment: (EquipmentId) -> Unit,
    onValveChange: (EquipmentId, Float) -> Unit,
    onHeaterChange: (Float) -> Unit,
    onPumpSpeedChange: (EquipmentId, Float) -> Unit,
    onTogglePump: (EquipmentId) -> Unit,
    onToggleAuto: (EquipmentId) -> Unit,
    onResetPumpTrip: () -> Unit,
    onUnjamV103: () -> Unit,
    onAcknowledgeFault: (Long) -> Unit,
    onQuickActionFault: (ActiveFault) -> Unit,
    // Multi-plant callbacks
    onSelectMultiControl: (String) -> Unit,
    onMultiValueChange: (String, Float) -> Unit,
    onToggleMultiControl: (String) -> Unit,
    onFixMultiFaultByControl: (String) -> Unit,
    onAcknowledgeMultiFault: (Long) -> Unit,
    onQuickActionMultiFault: (GenericFault) -> Unit,
    // Extended PID-plant callbacks
    onSelectExtControl: (String) -> Unit,
    onExtValueChange: (String, Float) -> Unit,
    onToggleExtPump: () -> Unit,
    onFixExtFaultByControl: (String) -> Unit,
    onAcknowledgeExtFault: (Long) -> Unit,
    onQuickActionExtFault: (GenericFault) -> Unit,
    onToggleExtPidTempAuto: () -> Unit,
    onAdjustExtPidTempSp: (Float) -> Unit,
    onCycleExtPidTempGain: () -> Unit,
    onToggleExtPidPressAuto: () -> Unit,
    onAdjustExtPidPressSp: (Float) -> Unit,
    onCycleExtPidPressGain: () -> Unit,
    // Shared
    onEmergencyShutdown: () -> Unit,
    onAcknowledgeAll: () -> Unit,
    onExitApp: () -> Unit,
) {
    val isTeplo = uiState.selectedPlant == PlantId.TEPLO_01
    val isExt = uiState.selectedPlant.isExtendedPidPlant

    BackHandler {
        when {
            uiState.showHelp -> onCloseHelp()
            uiState.gamePhase == GamePhase.PAUSED -> onPause()
            uiState.activeTab != GameTab.SCADA -> onSelectTab(GameTab.SCADA)
            else -> onPause()
        }
    }

    val hudContent: @Composable () -> Unit = {
        when {
            isTeplo -> {
                TopHudBar(
                    code = uiState.selectedScenario.code,
                    title = uiState.selectedPlant.title,
                    statusLabel = if (uiState.scada.isInSpec) "НОРМА" else "ВНЕ РЕЖИМА",
                    isInSpec = uiState.scada.isInSpec,
                    delivered = uiState.scada.deliveredM3,
                    quota = uiState.selectedScenario.quotaM3,
                    unitLabel = uiState.selectedPlant.unitLabel,
                    remainingSec = uiState.scada.remainingSec,
                    integrity = uiState.scada.integrity,
                    score = uiState.scada.score,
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
            }
            isExt -> {
                TopHudBar(
                    code = uiState.selectedScenario.code,
                    title = uiState.selectedPlant.title,
                    statusLabel = uiState.ext.statusLabel,
                    isInSpec = uiState.ext.isInSpec,
                    delivered = uiState.ext.delivered,
                    quota = uiState.ext.quota,
                    unitLabel = uiState.selectedPlant.unitLabel,
                    remainingSec = uiState.ext.remainingSec,
                    integrity = uiState.ext.integrity,
                    score = uiState.ext.score,
                    isMuted = uiState.isMuted,
                    onToggleMute = onToggleMute,
                    onOpenHelp = onOpenHelp,
                    onPause = onPause,
                )
                GenericAlarmBanner(
                    activeFaults = uiState.ext.activeFaults,
                    onAcknowledge = onAcknowledgeExtFault,
                    onQuickAction = onQuickActionExtFault,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
            else -> {
                TopHudBar(
                    code = uiState.selectedScenario.code,
                    title = uiState.selectedPlant.title,
                    statusLabel = uiState.multi.statusBadgeText,
                    isInSpec = uiState.multi.isInSpec,
                    delivered = uiState.multi.delivered,
                    quota = uiState.multi.quota,
                    unitLabel = uiState.selectedPlant.unitLabel,
                    remainingSec = uiState.multi.remainingSec,
                    integrity = uiState.multi.integrity,
                    score = uiState.multi.score,
                    isMuted = uiState.isMuted,
                    onToggleMute = onToggleMute,
                    onOpenHelp = onOpenHelp,
                    onPause = onPause,
                )
                GenericAlarmBanner(
                    activeFaults = uiState.multi.activeFaults,
                    onAcknowledge = onAcknowledgeMultiFault,
                    onQuickAction = onQuickActionMultiFault,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }

    val schematicView: @Composable (Modifier) -> Unit = { mod ->
        when {
            isTeplo -> ScadaSchematicCanvas(
                state = uiState.scada,
                onEquipmentTap = onSelectEquipment,
                modifier = mod,
            )
            isExt -> ExtendedPlantSchematicCanvas(
                plant = uiState.selectedPlant,
                state = uiState.ext,
                onControlTap = onSelectExtControl,
                modifier = mod,
            )
            else -> MultiPlantSchematicCanvas(
                plant = uiState.selectedPlant,
                state = uiState.multi,
                onControlTap = onSelectMultiControl,
                modifier = mod,
            )
        }
    }

    val controlsView: @Composable (Modifier) -> Unit = { mod ->
        when {
            isTeplo -> EquipmentControlDeck(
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
                modifier = mod,
            )
            isExt -> ExtendedPlantControlDeck(
                plant = uiState.selectedPlant,
                state = uiState.ext,
                onSelect = onSelectExtControl,
                onValueChange = onExtValueChange,
                onTogglePump = onToggleExtPump,
                onFixFault = onFixExtFaultByControl,
                onTogglePidTempAuto = onToggleExtPidTempAuto,
                onAdjustPidTempSp = onAdjustExtPidTempSp,
                onCyclePidTempGain = onCycleExtPidTempGain,
                onTogglePidPressAuto = onToggleExtPidPressAuto,
                onAdjustPidPressSp = onAdjustExtPidPressSp,
                onCyclePidPressGain = onCycleExtPidPressGain,
                onEmergencyShutdown = onEmergencyShutdown,
                modifier = mod,
            )
            else -> MultiPlantControlDeck(
                plant = uiState.selectedPlant,
                state = uiState.multi,
                onSelect = onSelectMultiControl,
                onValueChange = onMultiValueChange,
                onToggle = onToggleMultiControl,
                onFixFault = onFixMultiFaultByControl,
                onEmergencyShutdown = onEmergencyShutdown,
                modifier = mod,
            )
        }
    }

    val activeAlarmLog = when {
        isTeplo -> uiState.scada.alarmLog
        isExt -> uiState.ext.alarmLog
        else -> uiState.multi.alarmLog
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(ScadaBgDeep)) {
        val isWide = maxWidth >= 720.dp

        if (isWide) {
            Row(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                ScadaNavigationRail(uiState.activeTab, uiState.unackedAlarmCount, onSelectTab)
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    hudContent()
                    Box(modifier = Modifier.weight(1f)) {
                        when (uiState.activeTab) {
                            GameTab.SCADA -> Row(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                schematicView(Modifier.weight(1.35f).fillMaxHeight())
                                controlsView(Modifier.weight(1f).verticalScroll(rememberScrollState()))
                            }
                            GameTab.TRENDS -> TrendsScreen(uiState.selectedPlant, uiState.scada, uiState.multi, uiState.ext)
                            GameTab.ALARMS -> AlarmJournalScreen(activeAlarmLog, uiState.unackedAlarmCount, onAcknowledgeAll)
                        }
                    }
                }
            }
        } else {
            Scaffold(
                containerColor = ScadaBgDeep,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = { ScadaBottomNavBar(uiState.activeTab, uiState.unackedAlarmCount, onSelectTab) },
            ) { innerPadding ->
                Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    hudContent()
                    Box(modifier = Modifier.weight(1f)) {
                        when (uiState.activeTab) {
                            GameTab.SCADA -> Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                schematicView(Modifier.fillMaxWidth().aspectRatio(1.42f))
                                controlsView(Modifier.fillMaxWidth())
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                            GameTab.TRENDS -> TrendsScreen(uiState.selectedPlant, uiState.scada, uiState.multi, uiState.ext)
                            GameTab.ALARMS -> AlarmJournalScreen(activeAlarmLog, uiState.unackedAlarmCount, onAcknowledgeAll)
                        }
                    }
                }
            }
        }
    }

    if (uiState.showHelp) {
        HelpDialog(plant = uiState.selectedPlant, onClose = onCloseHelp)
    }

    when (uiState.gamePhase) {
        GamePhase.PAUSED -> PauseDialog(onResume = onPause, onRestart = onRestart, onMenu = onMenu, onExitApp = onExitApp)
        GamePhase.WON, GamePhase.FAILED -> ShiftResultDialog(
            phase = uiState.gamePhase,
            plant = uiState.selectedPlant,
            code = uiState.selectedScenario.code,
            delivered = when { isTeplo -> uiState.scada.deliveredM3; isExt -> uiState.ext.delivered; else -> uiState.multi.delivered },
            quota = when { isTeplo -> uiState.selectedScenario.quotaM3; isExt -> uiState.ext.quota; else -> uiState.multi.quota },
            integrity = when { isTeplo -> uiState.scada.integrity; isExt -> uiState.ext.integrity; else -> uiState.multi.integrity },
            faultsResolved = when { isTeplo -> uiState.scada.faultsResolved; isExt -> uiState.ext.faultsResolved; else -> uiState.multi.faultsResolved },
            alarmsTriggered = when { isTeplo -> uiState.scada.alarmsTriggered; isExt -> uiState.ext.alarmsTriggered; else -> uiState.multi.alarmsTriggered },
            score = when { isTeplo -> uiState.scada.score; isExt -> uiState.ext.score; else -> uiState.multi.score },
            failureReason = when { isTeplo -> uiState.scada.failureReason; isExt -> uiState.ext.failureReason; else -> uiState.multi.failureReason },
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
private fun ScadaBottomNavBar(activeTab: GameTab, unackedCount: Int, onSelectTab: (GameTab) -> Unit) {
    NavigationBar(containerColor = ScadaSurface, contentColor = TextPrimary) {
        NAV_ITEMS.forEach { item ->
            val selected = item.tab == activeTab
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectTab(item.tab) },
                icon = {
                    if (item.tab == GameTab.ALARMS && unackedCount > 0) {
                        BadgedBox(badge = { Badge(containerColor = StatusCritical, contentColor = TextPrimary) { Text("$unackedCount") } }) {
                            Icon(if (selected) item.selectedIcon else item.unselectedIcon, contentDescription = item.label)
                        }
                    } else {
                        Icon(if (selected) item.selectedIcon else item.unselectedIcon, contentDescription = item.label)
                    }
                },
                label = { Text(item.label, maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(selectedIconColor = ScadaCyan, selectedTextColor = ScadaCyan, indicatorColor = ScadaCyanDim, unselectedIconColor = TextSecondary, unselectedTextColor = TextSecondary),
                modifier = Modifier.testTag("nav_tab_${item.tab.name.lowercase()}"),
            )
        }
    }
}

@Composable
private fun ScadaNavigationRail(activeTab: GameTab, unackedCount: Int, onSelectTab: (GameTab) -> Unit) {
    NavigationRail(containerColor = ScadaSurface, contentColor = TextPrimary) {
        NAV_ITEMS.forEach { item ->
            val selected = item.tab == activeTab
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectTab(item.tab) },
                icon = {
                    if (item.tab == GameTab.ALARMS && unackedCount > 0) {
                        BadgedBox(badge = { Badge(containerColor = StatusCritical, contentColor = TextPrimary) { Text("$unackedCount") } }) {
                            Icon(if (selected) item.selectedIcon else item.unselectedIcon, contentDescription = item.label)
                        }
                    } else {
                        Icon(if (selected) item.selectedIcon else item.unselectedIcon, contentDescription = item.label)
                    }
                },
                label = { Text(item.label, maxLines = 1) },
                colors = NavigationRailItemDefaults.colors(selectedIconColor = ScadaCyan, selectedTextColor = ScadaCyan, indicatorColor = ScadaCyanDim, unselectedIconColor = TextSecondary, unselectedTextColor = TextSecondary),
                modifier = Modifier.testTag("rail_tab_${item.tab.name.lowercase()}"),
            )
        }
    }
}
