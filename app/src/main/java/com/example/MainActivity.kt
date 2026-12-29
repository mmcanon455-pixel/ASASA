package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.AppScreen
import com.example.game.ScadaViewModel
import com.example.ui.screens.GameScreen
import com.example.ui.screens.MenuScreen
import com.example.ui.theme.AsuTpTheme

class MainActivity : ComponentActivity() {
    private val viewModel: ScadaViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AsuTpTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                when (uiState.screen) {
                    AppScreen.MENU -> MenuScreen(
                        selectedPlant = uiState.selectedPlant,
                        selectedDifficulty = uiState.selectedDifficulty,
                        selectedScenario = uiState.selectedScenario,
                        plantBestScores = uiState.plantBestScores,
                        plantCompleted = uiState.plantCompleted,
                        showFaq = uiState.showFaq,
                        onSelectPlant = viewModel::selectPlant,
                        onSelectDifficulty = viewModel::selectDifficulty,
                        onOpenFaq = { viewModel.setShowFaq(true) },
                        onCloseFaq = { viewModel.setShowFaq(false) },
                        onExitApp = { finishAffinity() },
                        onStartShift = { viewModel.startShift(uiState.selectedPlant, uiState.selectedDifficulty) },
                    )

                    AppScreen.GAME -> GameScreen(
                        uiState = uiState,
                        onSelectTab = viewModel::setTab,
                        onToggleMute = viewModel::toggleMute,
                        onOpenHelp = { viewModel.setShowHelp(true) },
                        onCloseHelp = { viewModel.setShowHelp(false) },
                        onPause = viewModel::togglePause,
                        onRestart = { viewModel.startShift(uiState.selectedPlant, uiState.selectedDifficulty) },
                        onMenu = viewModel::returnToMenu,
                        onSelectEquipment = viewModel::selectEquipment,
                        onValveChange = viewModel::setValvePosition,
                        onHeaterChange = viewModel::setHeaterPower,
                        onPumpSpeedChange = viewModel::setPumpSpeed,
                        onTogglePump = viewModel::togglePump,
                        onToggleAuto = viewModel::toggleAutoMode,
                        onResetPumpTrip = viewModel::resetPumpTrip,
                        onUnjamV103 = viewModel::unjamValveV103,
                        onAcknowledgeFault = viewModel::acknowledgeFault,
                        onQuickActionFault = viewModel::handleFaultQuickAction,
                        onSelectMultiControl = viewModel::selectMultiControl,
                        onMultiValueChange = viewModel::setMultiControlValue,
                        onToggleMultiControl = viewModel::toggleMultiControl,
                        onFixMultiFaultByControl = viewModel::fixMultiFaultByControl,
                        onAcknowledgeMultiFault = viewModel::acknowledgeMultiFault,
                        onQuickActionMultiFault = viewModel::handleMultiFaultAction,
                        onSelectExtControl = viewModel::selectExtControl,
                        onExtValueChange = viewModel::setExtControlValue,
                        onToggleExtPump = viewModel::toggleExtPump,
                        onFixExtFaultByControl = viewModel::fixExtFaultByControl,
                        onAcknowledgeExtFault = viewModel::acknowledgeExtFault,
                        onQuickActionExtFault = viewModel::handleExtFaultAction,
                        onToggleExtPidTempAuto = viewModel::toggleExtPidTempAuto,
                        onAdjustExtPidTempSp = viewModel::adjustExtPidTempSp,
                        onCycleExtPidTempGain = viewModel::cycleExtPidTempGain,
                        onToggleExtPidPressAuto = viewModel::toggleExtPidPressAuto,
                        onAdjustExtPidPressSp = viewModel::adjustExtPidPressSp,
                        onCycleExtPidPressGain = viewModel::cycleExtPidPressGain,
                        onEmergencyShutdown = viewModel::triggerEmergencyShutdown,
                        onAcknowledgeAll = viewModel::acknowledgeAllAlarms,
                        onExitApp = { finishAffinity() },
                    )
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        viewModel.onAppPaused()
    }

    override fun onResume() {
        super.onResume()
        viewModel.onAppResumed()
    }
}
