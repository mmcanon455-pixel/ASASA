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
                        selectedScenario = uiState.selectedScenario,
                        bestScores = uiState.bestScores,
                        completedShifts = uiState.completedShifts,
                        onSelectScenario = viewModel::selectScenario,
                        onStartShift = viewModel::startShift,
                    )

                    AppScreen.GAME -> GameScreen(
                        uiState = uiState,
                        onSelectTab = viewModel::setTab,
                        onToggleMute = viewModel::toggleMute,
                        onOpenHelp = { viewModel.setShowHelp(true) },
                        onCloseHelp = { viewModel.setShowHelp(false) },
                        onPause = viewModel::togglePause,
                        onRestart = { viewModel.startShift(uiState.selectedScenario) },
                        onMenu = viewModel::returnToMenu,
                        onSelectEquipment = viewModel::selectEquipment,
                        onValveChange = viewModel::setValvePosition,
                        onHeaterChange = viewModel::setHeaterPower,
                        onPumpSpeedChange = viewModel::setPumpSpeed,
                        onTogglePump = viewModel::togglePump,
                        onToggleAuto = viewModel::toggleAutoMode,
                        onResetPumpTrip = viewModel::resetPumpTrip,
                        onUnjamV103 = viewModel::unjamValveV103,
                        onEmergencyShutdown = viewModel::triggerEmergencyShutdown,
                        onAcknowledgeFault = viewModel::acknowledgeFault,
                        onQuickActionFault = viewModel::handleFaultQuickAction,
                        onAcknowledgeAll = viewModel::acknowledgeAllAlarms,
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
