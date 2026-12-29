package com.example.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.ScadaAudioEngine
import com.example.audio.ScadaAudioEngine.AlarmSoundMode
import com.example.data.ProgressStorage
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random

data class UiState(
    val screen: AppScreen = AppScreen.MENU,
    val activeTab: GameTab = GameTab.SCADA,
    val gamePhase: GamePhase = GamePhase.RUNNING,
    val selectedScenario: ShiftScenario = SHIFT_SCENARIOS.first(),
    val scada: ScadaState = ScadaState(),
    val isMuted: Boolean = false,
    val showHelp: Boolean = false,
    val bestScores: Map<Int, Int> = emptyMap(),
    val completedShifts: Set<Int> = emptySet(),
    val unackedAlarmCount: Int = 0,
    val activeFaultCount: Int = 0,
)

class ScadaViewModel(application: Application) : AndroidViewModel(application) {
    private val storage = ProgressStorage(application.applicationContext)
    private val audio = ScadaAudioEngine()

    private val _uiState = MutableStateFlow(
        UiState(
            isMuted = storage.isMuted(),
            bestScores = SHIFT_SCENARIOS.associate { it.id to storage.getBestScore(it.id) },
            completedShifts = SHIFT_SCENARIOS.filter { storage.isShiftCompleted(it.id) }.map { it.id }.toSet(),
        ),
    )
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private var simJob: Job? = null
    private var alarmIdCounter = 1L
    private var faultIdCounter = 1L
    private var nextFaultAtSec = 16f
    private var esdActive = false

    init {
        audio.isMuted = storage.isMuted()
    }

    fun selectScenario(scenario: ShiftScenario) {
        audio.playClick(true)
        _uiState.update { it.copy(selectedScenario = scenario) }
    }

    fun startShift(scenario: ShiftScenario = _uiState.value.selectedScenario) {
        audio.stopAll()
        audio.playClick(true)
        alarmIdCounter = 1L
        faultIdCounter = 1L
        esdActive = false
        nextFaultAtSec = scenario.firstFaultDelaySec

        val initialLog = listOf(
            AlarmEntry(
                id = alarmIdCounter++,
                timeSec = 0f,
                severity = AlarmSeverity.INFO,
                tag = "АСУ ТП",
                message = "Смена «${scenario.name}» запущена. План: ${scenario.quotaM3.toInt()} м³",
                acknowledged = true,
                cleared = true,
            ),
        )
        val initialHistory = listOf(
            TrendPoint(0f, 84f, 4.0f, 56f, 64f),
        )

        _uiState.update {
            it.copy(
                screen = AppScreen.GAME,
                activeTab = GameTab.SCADA,
                gamePhase = GamePhase.RUNNING,
                selectedScenario = scenario,
                showHelp = false,
                scada = ScadaState(
                    remainingSec = scenario.durationSec,
                    alarmLog = initialLog,
                    history = initialHistory,
                    selectedEquipment = EquipmentId.HEATER,
                ),
                unackedAlarmCount = 0,
                activeFaultCount = 0,
            )
        }
        startSimLoop()
    }

    fun returnToMenu() {
        simJob?.cancel()
        simJob = null
        audio.stopAll()
        audio.playClick(false)
        refreshStoredStats()
        _uiState.update { it.copy(screen = AppScreen.MENU, showHelp = false) }
    }

    fun setTab(tab: GameTab) {
        audio.playClick(true)
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun togglePause() {
        val current = _uiState.value
        if (current.screen != AppScreen.GAME) return
        if (current.gamePhase == GamePhase.RUNNING) {
            audio.setAlarmMode(AlarmSoundMode.NONE)
            audio.playClick(false)
            _uiState.update { it.copy(gamePhase = GamePhase.PAUSED) }
        } else if (current.gamePhase == GamePhase.PAUSED) {
            audio.playClick(true)
            _uiState.update { it.copy(gamePhase = GamePhase.RUNNING) }
            syncAlarmSound()
        }
    }

    fun setShowHelp(show: Boolean) {
        audio.playClick(show)
        _uiState.update { it.copy(showHelp = show) }
    }

    fun toggleMute() {
        val next = !_uiState.value.isMuted
        audio.isMuted = next
        storage.setMuted(next)
        if (!next) {
            audio.playClick(true)
            syncAlarmSound()
        }
        _uiState.update { it.copy(isMuted = next) }
    }

    fun onAppPaused() {
        audio.setAlarmMode(AlarmSoundMode.NONE)
    }

    fun onAppResumed() {
        if (_uiState.value.screen == AppScreen.GAME && _uiState.value.gamePhase == GamePhase.RUNNING) {
            syncAlarmSound()
        }
    }

    // --- Equipment Controls ---

    fun selectEquipment(id: EquipmentId) {
        audio.playClick(true)
        _uiState.update { it.copy(scada = it.scada.copy(selectedEquipment = id)) }
    }

    fun setValvePosition(id: EquipmentId, value: Float) {
        val clamped = value.coerceIn(0f, 100f)
        _uiState.update { ui ->
            val s = ui.scada
            val updated = when (id) {
                EquipmentId.V101 -> s.copy(
                    valveV101 = clamped,
                    autoModes = s.autoModes + (EquipmentId.V101 to ControlMode.MANUAL),
                )
                EquipmentId.V102 -> s.copy(valveV102 = clamped)
                EquipmentId.V103 -> {
                    if (s.v103JammedAt != null) return@update ui
                    s.copy(
                        valveV103 = clamped,
                        autoModes = s.autoModes + (EquipmentId.V103 to ControlMode.MANUAL),
                    )
                }
                EquipmentId.V104 -> s.copy(valveV104 = clamped)
                EquipmentId.V105 -> s.copy(valveV105 = clamped)
                else -> s
            }
            ui.copy(scada = updated)
        }
    }

    fun setHeaterPower(value: Float) {
        val clamped = value.coerceIn(0f, 100f)
        _uiState.update { ui ->
            val s = ui.scada
            ui.copy(
                scada = s.copy(
                    heaterPower = clamped,
                    autoModes = s.autoModes + (EquipmentId.HEATER to ControlMode.MANUAL),
                ),
            )
        }
    }

    fun setPumpSpeed(id: EquipmentId, value: Float) {
        val clamped = value.coerceIn(0f, 100f)
        _uiState.update { ui ->
            val s = ui.scada
            val updated = when (id) {
                EquipmentId.H101 -> s.copy(
                    pumpH101Speed = clamped,
                    autoModes = s.autoModes + (EquipmentId.H101 to ControlMode.MANUAL),
                )
                EquipmentId.H102 -> s.copy(pumpH102Speed = clamped)
                else -> s
            }
            ui.copy(scada = updated)
        }
    }

    fun togglePump(id: EquipmentId) {
        _uiState.update { ui ->
            val s = ui.scada
            val updated = when (id) {
                EquipmentId.H101 -> {
                    if (s.pumpH101Tripped) {
                        return@update ui
                    }
                    val nextOn = !s.pumpH101On
                    audio.playClick(nextOn)
                    s.copy(
                        pumpH101On = nextOn,
                        alarmLog = prependLog(
                            s.alarmLog,
                            s.elapsedSec,
                            AlarmSeverity.INFO,
                            "Н-101",
                            if (nextOn) "Оператор: запуск насоса Н-101" else "Оператор: останов насоса Н-101",
                        ),
                    )
                }
                EquipmentId.H102 -> {
                    val nextOn = !s.pumpH102On
                    audio.playClick(nextOn)
                    s.copy(
                        pumpH102On = nextOn,
                        alarmLog = prependLog(
                            s.alarmLog,
                            s.elapsedSec,
                            AlarmSeverity.INFO,
                            "Н-102",
                            if (nextOn) "Оператор: запуск охлаждения Н-102" else "Оператор: останов охлаждения Н-102",
                        ),
                    )
                }
                else -> s
            }
            ui.copy(scada = updated)
        }
    }

    fun toggleAutoMode(id: EquipmentId) {
        audio.playClick(true)
        _uiState.update { ui ->
            val s = ui.scada
            val currentMode = s.autoModes[id] ?: ControlMode.MANUAL
            val nextMode = if (currentMode == ControlMode.AUTO) ControlMode.MANUAL else ControlMode.AUTO
            ui.copy(
                scada = s.copy(
                    autoModes = s.autoModes + (id to nextMode),
                    alarmLog = prependLog(
                        s.alarmLog,
                        s.elapsedSec,
                        AlarmSeverity.INFO,
                        id.tag,
                        "Режим ${id.tag}: ${if (nextMode == ControlMode.AUTO) "АВТО (ПИД)" else "РУЧНОЙ"}",
                    ),
                ),
            )
        }
    }

    fun resetPumpTrip() {
        audio.playReset()
        _uiState.update { ui ->
            val s = ui.scada
            if (!s.pumpH101Tripped) return@update ui
            val updatedFaults = s.activeFaults.filterNot { it.type == FaultType.PUMP_TRIP }
            val updatedLog = s.alarmLog.map {
                if (it.tag == "Н-101" && !it.cleared && it.severity != AlarmSeverity.INFO) it.copy(cleared = true, acknowledged = true) else it
            }
            val nextUi = ui.copy(
                scada = s.copy(
                    pumpH101Tripped = false,
                    pumpH101On = true,
                    pumpH101Speed = s.pumpH101Speed.coerceAtLeast(65f),
                    activeFaults = updatedFaults,
                    faultsResolved = s.faultsResolved + 1,
                    score = s.score + 55,
                    alarmLog = prependLog(
                        updatedLog,
                        s.elapsedSec,
                        AlarmSeverity.INFO,
                        "Н-101",
                        "Защита Н-101 сброшена, насос в работе",
                    ),
                ),
            )
            recalcCounts(nextUi)
        }
        syncAlarmSound()
    }

    fun unjamValveV103() {
        _uiState.update { ui ->
            val s = ui.scada
            val jamFault = s.activeFaults.firstOrNull { it.type == FaultType.VALVE_JAM } ?: return@update ui
            val newProgress = jamFault.fixProgress + 1
            if (newProgress >= jamFault.fixRequired) {
                audio.playReset()
                val updatedFaults = s.activeFaults.filterNot { it.id == jamFault.id }
                val updatedLog = s.alarmLog.map {
                    if (it.tag == "V-103" && !it.cleared && it.severity != AlarmSeverity.INFO) it.copy(cleared = true, acknowledged = true) else it
                }
                val nextUi = ui.copy(
                    scada = s.copy(
                        v103JammedAt = null,
                        valveV103 = 65f,
                        activeFaults = updatedFaults,
                        faultsResolved = s.faultsResolved + 1,
                        score = s.score + 60,
                        alarmLog = prependLog(
                            updatedLog,
                            s.elapsedSec,
                            AlarmSeverity.INFO,
                            "V-103",
                            "Задвижка V-103 расклинена вручную",
                        ),
                    ),
                )
                recalcCounts(nextUi)
            } else {
                audio.playClick(true)
                val updatedFaults = s.activeFaults.map {
                    if (it.id == jamFault.id) it.copy(fixProgress = newProgress, acknowledged = true) else it
                }
                val nextUi = ui.copy(scada = s.copy(activeFaults = updatedFaults))
                recalcCounts(nextUi)
            }
        }
        syncAlarmSound()
    }

    fun acknowledgeFault(faultId: Long) {
        audio.playAck()
        _uiState.update { ui ->
            val s = ui.scada
            val targetFault = s.activeFaults.firstOrNull { it.id == faultId }
            val updatedFaults = s.activeFaults.map {
                if (it.id == faultId) it.copy(acknowledged = true) else it
            }
            val updatedLog = s.alarmLog.map {
                if (targetFault != null && it.tag == targetFault.type.targetEquipment.tag && !it.acknowledged) {
                    it.copy(acknowledged = true)
                } else it
            }
            recalcCounts(ui.copy(scada = s.copy(activeFaults = updatedFaults, alarmLog = updatedLog)))
        }
        syncAlarmSound()
    }

    fun acknowledgeAllAlarms() {
        audio.playAck()
        _uiState.update { ui ->
            val s = ui.scada
            val updatedFaults = s.activeFaults.map { it.copy(acknowledged = true) }
            val updatedLog = s.alarmLog.map { it.copy(acknowledged = true) }
            recalcCounts(ui.copy(scada = s.copy(activeFaults = updatedFaults, alarmLog = updatedLog)))
        }
        syncAlarmSound()
    }

    fun triggerEmergencyShutdown() {
        audio.playEsdTrip()
        esdActive = true
        _uiState.update { ui ->
            val s = ui.scada
            val next = ui.copy(
                scada = s.copy(
                    heaterPower = 0f,
                    pumpH101On = false,
                    pumpH102On = true,
                    pumpH102Speed = 100f,
                    valveV101 = 0f,
                    valveV102 = 0f,
                    valveV103 = if (s.v103JammedAt == null) 100f else s.valveV103,
                    valveV104 = 0f,
                    valveV105 = 100f,
                    autoModes = mapOf(
                        EquipmentId.V101 to ControlMode.MANUAL,
                        EquipmentId.HEATER to ControlMode.MANUAL,
                        EquipmentId.V103 to ControlMode.MANUAL,
                        EquipmentId.H101 to ControlMode.MANUAL,
                    ),
                    alarmLog = prependLog(
                        s.alarmLog,
                        s.elapsedSec,
                        AlarmSeverity.WARNING,
                        "ПАЗ / АО",
                        "Аварийный останов: ТЭН выкл, Н-101 стоп, V-105 открыт на 100%",
                    ),
                ),
            )
            recalcCounts(next)
        }
    }

    /**
     * Quick helper for the Alarm Banner action button: jumps to the unit and performs quick fix if applicable.
     */
    fun handleFaultQuickAction(fault: ActiveFault) {
        when (fault.type) {
            FaultType.PUMP_TRIP -> {
                selectEquipment(EquipmentId.H101)
                resetPumpTrip()
            }
            FaultType.VALVE_JAM -> {
                selectEquipment(EquipmentId.V103)
                unjamValveV103()
            }
            else -> {
                selectEquipment(fault.type.targetEquipment)
                if (_uiState.value.activeTab != GameTab.SCADA) {
                    setTab(GameTab.SCADA)
                }
            }
        }
    }

    // --- Simulation Loop ---

    private fun startSimLoop() {
        simJob?.cancel()
        simJob = viewModelScope.launch {
            var lastTimeNs = System.nanoTime()
            while (isActive) {
                delay(90L) // ~11 Hz crisp physics tick
                val nowNs = System.nanoTime()
                val dt = ((nowNs - lastTimeNs) / 1_000_000_000f).coerceIn(0.02f, 0.25f)
                lastTimeNs = nowNs

                val currentUi = _uiState.value
                if (currentUi.screen != AppScreen.GAME || currentUi.gamePhase != GamePhase.RUNNING) {
                    continue
                }

                val pendingLogs = mutableListOf<Triple<AlarmSeverity, String, String>>()
                val result = ScadaSimulationEngine.step(
                    current = currentUi.scada,
                    scenario = currentUi.selectedScenario,
                    dt = dt,
                    nextAlarmId = { alarmIdCounter++ },
                    onLog = { sev, tag, msg -> pendingLogs.add(Triple(sev, tag, msg)) },
                )

                var nextScada = result.state
                if (pendingLogs.isNotEmpty()) {
                    var logList = nextScada.alarmLog
                    for ((sev, tag, msg) in pendingLogs) {
                        logList = prependLog(logList, nextScada.elapsedSec, sev, tag, msg)
                    }
                    nextScada = nextScada.copy(alarmLog = logList)
                }

                // Inject scheduled abnormal fault event
                if (nextScada.elapsedSec >= nextFaultAtSec &&
                    nextScada.activeFaults.size < 2 &&
                    result.gamePhaseOverride == null
                ) {
                    nextScada = injectFault(nextScada, currentUi.selectedScenario)
                    val interval = Random.nextFloat() *
                        (currentUi.selectedScenario.faultIntervalMaxSec - currentUi.selectedScenario.faultIntervalMinSec) +
                        currentUi.selectedScenario.faultIntervalMinSec
                    nextFaultAtSec = nextScada.elapsedSec + interval
                }

                if (result.dispatchedBatch) {
                    audio.playDispatch()
                }

                val nextPhase = result.gamePhaseOverride ?: currentUi.gamePhase
                if (nextPhase == GamePhase.WON) {
                    audio.setAlarmMode(AlarmSoundMode.NONE)
                    audio.playShiftComplete()
                    storage.saveBestScore(currentUi.selectedScenario.id, nextScada.score)
                    storage.markShiftCompleted(currentUi.selectedScenario.id)
                } else if (nextPhase == GamePhase.FAILED) {
                    audio.setAlarmMode(AlarmSoundMode.NONE)
                    audio.playEsdTrip()
                    storage.saveBestScore(currentUi.selectedScenario.id, nextScada.score)
                }

                _uiState.update { ui ->
                    val updated = ui.copy(
                        scada = nextScada,
                        gamePhase = nextPhase,
                        bestScores = if (nextPhase != GamePhase.RUNNING) {
                            SHIFT_SCENARIOS.associate { it.id to storage.getBestScore(it.id) }
                        } else ui.bestScores,
                        completedShifts = if (nextPhase == GamePhase.WON) {
                            ui.completedShifts + ui.selectedScenario.id
                        } else ui.completedShifts,
                    )
                    recalcCounts(updated)
                }

                if (nextPhase == GamePhase.RUNNING) {
                    syncAlarmSound()
                }
            }
        }
    }

    private fun injectFault(state: ScadaState, scenario: ShiftScenario): ScadaState {
        val activeTypes = state.activeFaults.map { it.type }.toSet()
        val candidates = scenario.allowedFaults.filter { it !in activeTypes }
        if (candidates.isEmpty()) return state

        val picked = candidates[Random.nextInt(candidates.size)]
        val duration = when (picked) {
            FaultType.REACTOR_OVERHEAT -> 24f
            FaultType.PRESSURE_DROP -> 22f
            FaultType.OVERPRESSURE_SPIKE -> 20f
            FaultType.FEED_SURGE -> 22f
            FaultType.COLD_SLUG -> 20f
            FaultType.PUMP_TRIP, FaultType.VALVE_JAM -> 999f
        }
        val fault = ActiveFault(
            id = faultIdCounter++,
            type = picked,
            startTimeSec = state.elapsedSec,
            remainingSec = duration,
            totalSec = duration,
            acknowledged = false,
            fixProgress = 0,
            fixRequired = if (picked == FaultType.VALVE_JAM) 3 else 1,
        )

        var updated = state.copy(
            activeFaults = state.activeFaults + fault,
            alarmsTriggered = state.alarmsTriggered + 1,
            alarmLog = prependLog(
                state.alarmLog,
                state.elapsedSec,
                picked.severity,
                picked.targetEquipment.tag,
                "${picked.title} — ${picked.description}",
            ),
        )

        when (picked) {
            FaultType.PUMP_TRIP -> {
                updated = updated.copy(pumpH101Tripped = true, pumpH101On = false)
            }
            FaultType.VALVE_JAM -> {
                val stuckAt = 12f
                updated = updated.copy(v103JammedAt = stuckAt, valveV103 = stuckAt)
            }
            FaultType.FEED_SURGE -> {
                updated = updated.copy(valveV101 = updated.valveV101.coerceAtLeast(80f))
            }
            else -> Unit
        }
        return updated
    }

    private fun prependLog(
        log: List<AlarmEntry>,
        timeSec: Float,
        severity: AlarmSeverity,
        tag: String,
        message: String,
    ): List<AlarmEntry> {
        val entry = AlarmEntry(
            id = alarmIdCounter++,
            timeSec = timeSec,
            severity = severity,
            tag = tag,
            message = message,
            acknowledged = severity == AlarmSeverity.INFO,
            cleared = severity == AlarmSeverity.INFO,
        )
        return (listOf(entry) + log).take(60)
    }

    private fun recalcCounts(ui: UiState): UiState {
        val unackedFaults = ui.scada.activeFaults.count { !it.acknowledged }
        val unackedLog = ui.scada.alarmLog.count { !it.acknowledged && !it.cleared }
        return ui.copy(
            unackedAlarmCount = maxOf(unackedFaults, unackedLog),
            activeFaultCount = ui.scada.activeFaults.size,
        )
    }

    private fun syncAlarmSound() {
        val ui = _uiState.value
        if (ui.screen != AppScreen.GAME || ui.gamePhase != GamePhase.RUNNING) {
            audio.setAlarmMode(AlarmSoundMode.NONE)
            return
        }
        val s = ui.scada
        val hasUnackedCritFault = s.activeFaults.any { !it.acknowledged && it.type.severity == AlarmSeverity.CRITICAL }
        val hasCriticalProcess = s.tempR201 >= PROCESS_TARGETS.tempCritHigh || s.pressureP201 >= PROCESS_TARGETS.pressureCritHigh
        val hasUnackedWarnFault = s.activeFaults.any { !it.acknowledged && it.type.severity == AlarmSeverity.WARNING }

        val mode = when {
            hasUnackedCritFault || hasCriticalProcess -> AlarmSoundMode.CRITICAL
            hasUnackedWarnFault -> AlarmSoundMode.WARNING
            else -> AlarmSoundMode.NONE
        }
        audio.setAlarmMode(mode)
    }

    private fun refreshStoredStats() {
        _uiState.update {
            it.copy(
                bestScores = SHIFT_SCENARIOS.associate { s -> s.id to storage.getBestScore(s.id) },
                completedShifts = SHIFT_SCENARIOS.filter { s -> storage.isShiftCompleted(s.id) }.map { s -> s.id }.toSet(),
            )
        }
    }

    override fun onCleared() {
        simJob?.cancel()
        audio.release()
        super.onCleared()
    }
}
