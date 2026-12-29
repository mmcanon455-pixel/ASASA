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
    val selectedPlant: PlantId = PlantId.TEPLO_01,
    val selectedDifficulty: DifficultyTier = DifficultyTier.EASY,
    val selectedScenario: ShiftScenario = buildScenarioForPlant(PlantId.TEPLO_01, DifficultyTier.EASY),
    val scada: ScadaState = ScadaState(),
    val multi: MultiPlantState = MultiPlantState(),
    val ext: ExtendedPlantState = ExtendedPlantState(),
    val isMuted: Boolean = false,
    val showHelp: Boolean = false,
    val showFaq: Boolean = false,
    val plantBestScores: Map<PlantId, Int> = emptyMap(),
    val plantCompleted: Set<PlantId> = emptySet(),
    val unackedAlarmCount: Int = 0,
    val activeFaultCount: Int = 0,
)

class ScadaViewModel(application: Application) : AndroidViewModel(application) {
    private val storage = ProgressStorage(application.applicationContext)
    private val audio = ScadaAudioEngine()

    private val _uiState = MutableStateFlow(
        UiState(
            isMuted = storage.isMuted(),
            plantBestScores = PlantId.entries.associateWith { storage.getPlantBestScore(it) },
            plantCompleted = PlantId.entries.filter { storage.isPlantCompleted(it) }.toSet(),
        ),
    )
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private var simJob: Job? = null
    private var alarmIdCounter = 1L
    private var faultIdCounter = 1L
    private var nextFaultAtSec = 22f

    init {
        audio.isMuted = storage.isMuted()
    }

    fun selectPlant(plant: PlantId) {
        audio.playClick(true)
        _uiState.update {
            it.copy(
                selectedPlant = plant,
                selectedScenario = buildScenarioForPlant(plant, it.selectedDifficulty),
            )
        }
    }

    fun selectDifficulty(tier: DifficultyTier) {
        audio.playClick(true)
        _uiState.update {
            it.copy(
                selectedDifficulty = tier,
                selectedScenario = buildScenarioForPlant(it.selectedPlant, tier),
            )
        }
    }

    fun startShift(
        plant: PlantId = _uiState.value.selectedPlant,
        tier: DifficultyTier = _uiState.value.selectedDifficulty,
    ) {
        val scenario = buildScenarioForPlant(plant, tier)
        audio.stopAll()
        audio.playClick(true)
        alarmIdCounter = 1L
        faultIdCounter = 1L
        nextFaultAtSec = scenario.firstFaultDelaySec

        val startMsg = "Линия «${plant.title}» (${tier.label}) запущена. План: ${scenario.quotaM3.toInt()} ${plant.unitLabel}"
        val initialLog = listOf(
            AlarmEntry(
                id = alarmIdCounter++,
                timeSec = 0f,
                severity = AlarmSeverity.INFO,
                tag = plant.code,
                message = startMsg,
                acknowledged = true,
                cleared = true,
            ),
        )

        val multiInit = if (!plant.isExtendedPidPlant && plant != PlantId.TEPLO_01) {
            MultiPlantEngine.initialState(plant, scenario).copy(alarmLog = initialLog)
        } else MultiPlantState()

        val extInit = if (plant.isExtendedPidPlant) {
            ExtendedPlantEngine.initialState(plant, scenario).copy(alarmLog = initialLog)
        } else ExtendedPlantState()

        _uiState.update {
            it.copy(
                screen = AppScreen.GAME,
                activeTab = GameTab.SCADA,
                gamePhase = GamePhase.RUNNING,
                selectedPlant = plant,
                selectedDifficulty = tier,
                selectedScenario = scenario,
                showHelp = false,
                showFaq = false,
                scada = ScadaState(
                    remainingSec = scenario.durationSec,
                    alarmLog = initialLog,
                    history = listOf(TrendPoint(0f, 84f, 4.0f, 56f, 64f)),
                    selectedEquipment = EquipmentId.HEATER,
                ),
                multi = multiInit,
                ext = extInit,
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

    fun setShowFaq(show: Boolean) {
        audio.playClick(show)
        _uiState.update { it.copy(showFaq = show) }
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

    // --- TEPLO-01 Equipment Controls ---

    fun selectEquipment(id: EquipmentId) {
        audio.playClick(true)
        _uiState.update { it.copy(scada = it.scada.copy(selectedEquipment = id)) }
    }

    fun setValvePosition(id: EquipmentId, value: Float) {
        val clamped = value.coerceIn(0f, 100f)
        _uiState.update { ui ->
            val s = ui.scada
            val updated = when (id) {
                EquipmentId.V101 -> s.copy(valveV101 = clamped, autoModes = s.autoModes + (EquipmentId.V101 to ControlMode.MANUAL))
                EquipmentId.V102 -> s.copy(valveV102 = clamped)
                EquipmentId.V103 -> {
                    if (s.v103JammedAt != null) return@update ui
                    s.copy(valveV103 = clamped, autoModes = s.autoModes + (EquipmentId.V103 to ControlMode.MANUAL))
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
            ui.copy(scada = s.copy(heaterPower = clamped, autoModes = s.autoModes + (EquipmentId.HEATER to ControlMode.MANUAL)))
        }
    }

    fun setPumpSpeed(id: EquipmentId, value: Float) {
        val clamped = value.coerceIn(0f, 100f)
        _uiState.update { ui ->
            val s = ui.scada
            val updated = when (id) {
                EquipmentId.H101 -> s.copy(pumpH101Speed = clamped, autoModes = s.autoModes + (EquipmentId.H101 to ControlMode.MANUAL))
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
                    if (s.pumpH101Tripped) return@update ui
                    val nextOn = !s.pumpH101On
                    audio.playClick(nextOn)
                    s.copy(
                        pumpH101On = nextOn,
                        alarmLog = prependLog(s.alarmLog, s.elapsedSec, AlarmSeverity.INFO, "Н-101", if (nextOn) "Запуск насоса Н-101" else "Останов насоса Н-101"),
                    )
                }
                EquipmentId.H102 -> {
                    val nextOn = !s.pumpH102On
                    audio.playClick(nextOn)
                    s.copy(
                        pumpH102On = nextOn,
                        alarmLog = prependLog(s.alarmLog, s.elapsedSec, AlarmSeverity.INFO, "Н-102", if (nextOn) "Запуск охлаждения Н-102" else "Останов охлаждения Н-102"),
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
                    alarmLog = prependLog(s.alarmLog, s.elapsedSec, AlarmSeverity.INFO, id.tag, "Режим ${id.tag}: ${if (nextMode == ControlMode.AUTO) "АВТО" else "РУЧНОЙ"}"),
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
            recalcCounts(
                ui.copy(
                    scada = s.copy(
                        pumpH101Tripped = false,
                        pumpH101On = true,
                        pumpH101Speed = s.pumpH101Speed.coerceAtLeast(65f),
                        activeFaults = updatedFaults,
                        faultsResolved = s.faultsResolved + 1,
                        score = s.score + 55,
                        alarmLog = prependLog(updatedLog, s.elapsedSec, AlarmSeverity.INFO, "Н-101", "Защита Н-101 сброшена, насос в работе"),
                    ),
                ),
            )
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
                recalcCounts(
                    ui.copy(
                        scada = s.copy(
                            v103JammedAt = null,
                            valveV103 = 65f,
                            activeFaults = updatedFaults,
                            faultsResolved = s.faultsResolved + 1,
                            score = s.score + 60,
                            alarmLog = prependLog(updatedLog, s.elapsedSec, AlarmSeverity.INFO, "V-103", "Задвижка V-103 расклинена вручную"),
                        ),
                    ),
                )
            } else {
                audio.playClick(true)
                val updatedFaults = s.activeFaults.map { if (it.id == jamFault.id) it.copy(fixProgress = newProgress, acknowledged = true) else it }
                recalcCounts(ui.copy(scada = s.copy(activeFaults = updatedFaults)))
            }
        }
        syncAlarmSound()
    }

    fun acknowledgeFault(faultId: Long) {
        audio.playAck()
        _uiState.update { ui ->
            val s = ui.scada
            val targetFault = s.activeFaults.firstOrNull { it.id == faultId }
            val updatedFaults = s.activeFaults.map { if (it.id == faultId) it.copy(acknowledged = true) else it }
            val updatedLog = s.alarmLog.map {
                if (targetFault != null && it.tag == targetFault.type.targetEquipment.tag && !it.acknowledged) it.copy(acknowledged = true) else it
            }
            recalcCounts(ui.copy(scada = s.copy(activeFaults = updatedFaults, alarmLog = updatedLog)))
        }
        syncAlarmSound()
    }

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
                if (_uiState.value.activeTab != GameTab.SCADA) setTab(GameTab.SCADA)
            }
        }
    }

    // --- Multi-Plant Controls (DOSING_02, CEMENT_03, BOILER_04, WATER_05) ---

    fun selectMultiControl(id: String) {
        audio.playClick(true)
        _uiState.update { it.copy(multi = it.multi.copy(selectedControlId = id)) }
    }

    fun setMultiControlValue(id: String, value: Float) {
        _uiState.update { ui ->
            val upd = MultiPlantEngine.applyControlValue(ui.selectedPlant, ui.multi, id, value)
            ui.copy(multi = upd)
        }
    }

    fun toggleMultiControl(id: String) {
        audio.playClick(true)
        _uiState.update { ui ->
            val upd = MultiPlantEngine.toggleControl(ui.selectedPlant, ui.multi, id)
            ui.copy(multi = upd)
        }
    }

    fun fixMultiFaultByControl(controlId: String) {
        val f = _uiState.value.multi.activeFaults.firstOrNull { it.targetControlId == controlId } ?: return
        handleMultiFaultAction(f)
    }

    fun acknowledgeMultiFault(faultId: Long) {
        audio.playAck()
        _uiState.update { ui ->
            val m = ui.multi
            val target = m.activeFaults.firstOrNull { it.id == faultId }
            val updFaults = m.activeFaults.map { if (it.id == faultId) it.copy(acknowledged = true) else it }
            val updLog = m.alarmLog.map {
                if (target != null && it.tag == target.targetTag && !it.acknowledged) it.copy(acknowledged = true) else it
            }
            recalcCounts(ui.copy(multi = m.copy(activeFaults = updFaults, alarmLog = updLog)))
        }
        syncAlarmSound()
    }

    fun handleMultiFaultAction(fault: GenericFault) {
        selectMultiControl(fault.targetControlId)
        if (fault.requiresManualFix) {
            var completedFix = false
            _uiState.update { ui ->
                val logs = mutableListOf<Triple<AlarmSeverity, String, String>>()
                val (upd, fixed) = MultiPlantEngine.fixFault(ui.multi, fault.id) { sev, tag, msg ->
                    logs.add(Triple(sev, tag, msg))
                }
                completedFix = fixed
                val finalLog = logs.fold(upd.alarmLog) { acc, (sev, tag, msg) ->
                    prependLog(acc, upd.elapsedSec, sev, tag, msg)
                }
                recalcCounts(ui.copy(multi = upd.copy(alarmLog = finalLog)))
            }
            if (completedFix) audio.playReset() else audio.playClick(true)
            syncAlarmSound()
        } else if (_uiState.value.activeTab != GameTab.SCADA) {
            setTab(GameTab.SCADA)
        }
    }

    // --- Extended PID Plants (NEFT_06 .. BIOGAS_15) ---

    fun selectExtControl(id: String) {
        audio.playClick(true)
        _uiState.update { it.copy(ext = it.ext.copy(selectedControlId = id)) }
    }

    fun setExtControlValue(id: String, value: Float) {
        _uiState.update { ui ->
            ui.copy(ext = ExtendedPlantEngine.applyValue(ui.ext, id, value))
        }
    }

    fun toggleExtPump() {
        audio.playClick(true)
        _uiState.update { ui ->
            ui.copy(ext = ExtendedPlantEngine.togglePump(ui.ext))
        }
    }

    fun toggleExtPidTempAuto() {
        audio.playClick(true)
        _uiState.update { ui ->
            val e = ui.ext
            val nextAuto = !e.pidTempAuto
            ui.copy(
                ext = e.copy(
                    pidTempAuto = nextAuto,
                    pidTempIntegral = 0f,
                    pidTempLastErr = 0f,
                    alarmLog = prependLog(
                        e.alarmLog,
                        e.elapsedSec,
                        AlarmSeverity.INFO,
                        "ПИД-T",
                        if (nextAuto) "Включён АВТО ПИД температуры (SP ${String.format("%.1f", e.pidTempSp)})" else "ПИД температуры переведён в РУЧНОЙ",
                    ),
                ),
            )
        }
    }

    fun adjustExtPidTempSp(delta: Float) {
        audio.playClick(true)
        _uiState.update { ui ->
            if (!ui.selectedPlant.isExtendedPidPlant) return@update ui
            val spec = EXTENDED_PLANT_SPECS.getValue(ui.selectedPlant)
            val nextSp = (ui.ext.pidTempSp + delta).coerceIn(spec.tempMin, spec.tempMax)
            ui.copy(ext = ui.ext.copy(pidTempSp = nextSp))
        }
    }

    fun cycleExtPidTempGain() {
        audio.playClick(true)
        _uiState.update { ui ->
            ui.copy(ext = ui.ext.copy(pidTempGainPreset = (ui.ext.pidTempGainPreset + 1) % 3))
        }
    }

    fun toggleExtPidPressAuto() {
        audio.playClick(true)
        _uiState.update { ui ->
            val e = ui.ext
            val nextAuto = !e.pidPressAuto
            ui.copy(
                ext = e.copy(
                    pidPressAuto = nextAuto,
                    pidPressIntegral = 0f,
                    pidPressLastErr = 0f,
                    alarmLog = prependLog(
                        e.alarmLog,
                        e.elapsedSec,
                        AlarmSeverity.INFO,
                        "ПИД-P",
                        if (nextAuto) "Включён АВТО ПИД давления (SP ${String.format("%.1f", e.pidPressSp)})" else "ПИД давления переведён в РУЧНОЙ",
                    ),
                ),
            )
        }
    }

    fun adjustExtPidPressSp(delta: Float) {
        audio.playClick(true)
        _uiState.update { ui ->
            if (!ui.selectedPlant.isExtendedPidPlant) return@update ui
            val spec = EXTENDED_PLANT_SPECS.getValue(ui.selectedPlant)
            val nextSp = (ui.ext.pidPressSp + delta).coerceIn(spec.pressMin, spec.pressMax)
            ui.copy(ext = ui.ext.copy(pidPressSp = nextSp))
        }
    }

    fun cycleExtPidPressGain() {
        audio.playClick(true)
        _uiState.update { ui ->
            ui.copy(ext = ui.ext.copy(pidPressGainPreset = (ui.ext.pidPressGainPreset + 1) % 3))
        }
    }

    fun fixExtFaultByControl(controlId: String) {
        val f = _uiState.value.ext.activeFaults.firstOrNull { it.targetControlId == controlId } ?: return
        handleExtFaultAction(f)
    }

    fun acknowledgeExtFault(faultId: Long) {
        audio.playAck()
        _uiState.update { ui ->
            val e = ui.ext
            val target = e.activeFaults.firstOrNull { it.id == faultId }
            val updFaults = e.activeFaults.map { if (it.id == faultId) it.copy(acknowledged = true) else it }
            val updLog = e.alarmLog.map {
                if (target != null && it.tag == target.targetTag && !it.acknowledged) it.copy(acknowledged = true) else it
            }
            recalcCounts(ui.copy(ext = e.copy(activeFaults = updFaults, alarmLog = updLog)))
        }
        syncAlarmSound()
    }

    fun handleExtFaultAction(fault: GenericFault) {
        selectExtControl(fault.targetControlId)
        if (fault.requiresManualFix) {
            var completedFix = false
            _uiState.update { ui ->
                val logs = mutableListOf<Triple<AlarmSeverity, String, String>>()
                val (upd, fixed) = ExtendedPlantEngine.fixFault(ui.selectedPlant, ui.ext, fault.id) { sev, tag, msg ->
                    logs.add(Triple(sev, tag, msg))
                }
                completedFix = fixed
                val finalLog = logs.fold(upd.alarmLog) { acc, (sev, tag, msg) ->
                    prependLog(acc, upd.elapsedSec, sev, tag, msg)
                }
                recalcCounts(ui.copy(ext = upd.copy(alarmLog = finalLog)))
            }
            if (completedFix) audio.playReset() else audio.playClick(true)
            syncAlarmSound()
        } else if (_uiState.value.activeTab != GameTab.SCADA) {
            setTab(GameTab.SCADA)
        }
    }

    // --- Shared Alarm / ESD Controls ---

    fun acknowledgeAllAlarms() {
        audio.playAck()
        _uiState.update { ui ->
            when {
                ui.selectedPlant == PlantId.TEPLO_01 -> {
                    val s = ui.scada
                    recalcCounts(ui.copy(scada = s.copy(activeFaults = s.activeFaults.map { it.copy(acknowledged = true) }, alarmLog = s.alarmLog.map { it.copy(acknowledged = true) })))
                }
                ui.selectedPlant.isExtendedPidPlant -> {
                    val e = ui.ext
                    recalcCounts(ui.copy(ext = e.copy(activeFaults = e.activeFaults.map { it.copy(acknowledged = true) }, alarmLog = e.alarmLog.map { it.copy(acknowledged = true) })))
                }
                else -> {
                    val m = ui.multi
                    recalcCounts(ui.copy(multi = m.copy(activeFaults = m.activeFaults.map { it.copy(acknowledged = true) }, alarmLog = m.alarmLog.map { it.copy(acknowledged = true) })))
                }
            }
        }
        syncAlarmSound()
    }

    fun triggerEmergencyShutdown() {
        audio.playEsdTrip()
        _uiState.update { ui ->
            when {
                ui.selectedPlant == PlantId.TEPLO_01 -> {
                    val s = ui.scada
                    recalcCounts(
                        ui.copy(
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
                                alarmLog = prependLog(s.alarmLog, s.elapsedSec, AlarmSeverity.WARNING, "ПАЗ / АО", "Аварийный останов ТЕПЛО-01"),
                            ),
                        ),
                    )
                }
                ui.selectedPlant.isExtendedPidPlant -> {
                    val e = ExtendedPlantEngine.emergencyShutdown(ui.ext)
                    recalcCounts(
                        ui.copy(
                            ext = e.copy(
                                alarmLog = prependLog(e.alarmLog, e.elapsedSec, AlarmSeverity.WARNING, "ПАЗ / АО", "Аварийный останов ${ui.selectedPlant.code}"),
                            ),
                        ),
                    )
                }
                else -> {
                    val m = MultiPlantEngine.emergencyShutdown(ui.selectedPlant, ui.multi)
                    recalcCounts(
                        ui.copy(
                            multi = m.copy(
                                alarmLog = prependLog(m.alarmLog, m.elapsedSec, AlarmSeverity.WARNING, "ПАЗ / АО", "Аварийный останов ${ui.selectedPlant.code}"),
                            ),
                        ),
                    )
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
                delay(90L)
                val nowNs = System.nanoTime()
                val dt = ((nowNs - lastTimeNs) / 1_000_000_000f).coerceIn(0.02f, 0.25f)
                lastTimeNs = nowNs

                val currentUi = _uiState.value
                if (currentUi.screen != AppScreen.GAME || currentUi.gamePhase != GamePhase.RUNNING) continue

                when {
                    currentUi.selectedPlant == PlantId.TEPLO_01 -> stepTeploTick(currentUi, dt)
                    currentUi.selectedPlant.isExtendedPidPlant -> stepExtendedTick(currentUi, dt)
                    else -> stepMultiTick(currentUi, dt)
                }
            }
        }
    }

    private fun stepTeploTick(currentUi: UiState, dt: Float) {
        val pendingLogs = mutableListOf<Triple<AlarmSeverity, String, String>>()
        val result = ScadaSimulationEngine.step(
            current = currentUi.scada,
            scenario = currentUi.selectedScenario,
            dt = dt,
            nextAlarmId = { alarmIdCounter++ },
            onLog = { sev, tag, msg -> pendingLogs.add(Triple(sev, tag, msg)) },
        )

        var nextScada = result.state
        for ((sev, tag, msg) in pendingLogs) {
            nextScada = nextScada.copy(alarmLog = prependLog(nextScada.alarmLog, nextScada.elapsedSec, sev, tag, msg))
        }

        if (nextScada.elapsedSec >= nextFaultAtSec && nextScada.activeFaults.size < 2 && result.gamePhaseOverride == null) {
            nextScada = injectTeploFault(nextScada, currentUi.selectedScenario)
            nextFaultAtSec = nextScada.elapsedSec + nextInterval(currentUi.selectedScenario)
        }

        if (result.dispatchedBatch) audio.playDispatch()
        finishTick(currentUi, result.gamePhaseOverride, nextScada.score, nextScada = nextScada, nextMulti = null)
    }

    private fun stepMultiTick(currentUi: UiState, dt: Float) {
        val pendingLogs = mutableListOf<Triple<AlarmSeverity, String, String>>()
        val result = MultiPlantEngine.step(
            plant = currentUi.selectedPlant,
            current = currentUi.multi,
            scenario = currentUi.selectedScenario,
            dt = dt,
            onLog = { sev, tag, msg -> pendingLogs.add(Triple(sev, tag, msg)) },
        )
        var nextMulti = result.state
        for ((sev, tag, msg) in pendingLogs) {
            nextMulti = nextMulti.copy(alarmLog = prependLog(nextMulti.alarmLog, nextMulti.elapsedSec, sev, tag, msg))
        }

        if (nextMulti.elapsedSec >= nextFaultAtSec && nextMulti.activeFaults.size < 2 && result.phaseOverride == null) {
            val faultLogs = mutableListOf<Triple<AlarmSeverity, String, String>>()
            nextMulti = MultiPlantEngine.injectFault(
                plant = currentUi.selectedPlant,
                s = nextMulti,
                nextId = { faultIdCounter++ },
                onLog = { sev, tag, msg -> faultLogs.add(Triple(sev, tag, msg)) },
            )
            for ((sev, tag, msg) in faultLogs) {
                nextMulti = nextMulti.copy(alarmLog = prependLog(nextMulti.alarmLog, nextMulti.elapsedSec, sev, tag, msg))
            }
            nextFaultAtSec = nextMulti.elapsedSec + nextInterval(currentUi.selectedScenario)
        }

        finishTick(currentUi, result.phaseOverride, nextMulti.score, nextScada = null, nextMulti = nextMulti, nextExt = null)
    }

    private fun stepExtendedTick(currentUi: UiState, dt: Float) {
        val pendingLogs = mutableListOf<Triple<AlarmSeverity, String, String>>()
        val result = ExtendedPlantEngine.step(
            plant = currentUi.selectedPlant,
            current = currentUi.ext,
            scenario = currentUi.selectedScenario,
            dt = dt,
            onLog = { sev, tag, msg -> pendingLogs.add(Triple(sev, tag, msg)) },
        )
        var nextExt = result.state
        for ((sev, tag, msg) in pendingLogs) {
            nextExt = nextExt.copy(alarmLog = prependLog(nextExt.alarmLog, nextExt.elapsedSec, sev, tag, msg))
        }

        if (nextExt.elapsedSec >= nextFaultAtSec && nextExt.activeFaults.size < 2 && result.phaseOverride == null) {
            val faultLogs = mutableListOf<Triple<AlarmSeverity, String, String>>()
            nextExt = ExtendedPlantEngine.injectFault(
                plant = currentUi.selectedPlant,
                s = nextExt,
                nextId = { faultIdCounter++ },
                onLog = { sev, tag, msg -> faultLogs.add(Triple(sev, tag, msg)) },
            )
            for ((sev, tag, msg) in faultLogs) {
                nextExt = nextExt.copy(alarmLog = prependLog(nextExt.alarmLog, nextExt.elapsedSec, sev, tag, msg))
            }
            nextFaultAtSec = nextExt.elapsedSec + nextInterval(currentUi.selectedScenario)
        }

        finishTick(currentUi, result.phaseOverride, nextExt.score, nextScada = null, nextMulti = null, nextExt = nextExt)
    }

    private fun finishTick(
        currentUi: UiState,
        phaseOverride: GamePhase?,
        score: Int,
        nextScada: ScadaState?,
        nextMulti: MultiPlantState?,
        nextExt: ExtendedPlantState? = null,
    ) {
        val nextPhase = phaseOverride ?: currentUi.gamePhase
        if (nextPhase == GamePhase.WON) {
            audio.setAlarmMode(AlarmSoundMode.NONE)
            audio.playShiftComplete()
            storage.saveBestScore(currentUi.selectedPlant, currentUi.selectedDifficulty, score)
            storage.markCompleted(currentUi.selectedPlant, currentUi.selectedDifficulty)
        } else if (nextPhase == GamePhase.FAILED) {
            audio.setAlarmMode(AlarmSoundMode.NONE)
            audio.playEsdTrip()
            storage.saveBestScore(currentUi.selectedPlant, currentUi.selectedDifficulty, score)
        }

        _uiState.update { ui ->
            val updated = ui.copy(
                scada = nextScada ?: ui.scada,
                multi = nextMulti ?: ui.multi,
                ext = nextExt ?: ui.ext,
                gamePhase = nextPhase,
                plantBestScores = if (nextPhase != GamePhase.RUNNING) PlantId.entries.associateWith { storage.getPlantBestScore(it) } else ui.plantBestScores,
                plantCompleted = if (nextPhase == GamePhase.WON) ui.plantCompleted + ui.selectedPlant else ui.plantCompleted,
            )
            recalcCounts(updated)
        }
        if (nextPhase == GamePhase.RUNNING) syncAlarmSound()
    }

    private fun nextInterval(scenario: ShiftScenario): Float =
        Random.nextFloat() * (scenario.faultIntervalMaxSec - scenario.faultIntervalMinSec) + scenario.faultIntervalMinSec

    private fun injectTeploFault(state: ScadaState, scenario: ShiftScenario): ScadaState {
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
            fixRequired = if (picked == FaultType.VALVE_JAM) 3 else 1,
        )

        var updated = state.copy(
            activeFaults = state.activeFaults + fault,
            alarmsTriggered = state.alarmsTriggered + 1,
            alarmLog = prependLog(state.alarmLog, state.elapsedSec, picked.severity, picked.targetEquipment.tag, "${picked.title} — ${picked.description}"),
        )
        when (picked) {
            FaultType.PUMP_TRIP -> updated = updated.copy(pumpH101Tripped = true, pumpH101On = false)
            FaultType.VALVE_JAM -> updated = updated.copy(v103JammedAt = 12f, valveV103 = 12f)
            FaultType.FEED_SURGE -> updated = updated.copy(valveV101 = updated.valveV101.coerceAtLeast(80f))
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
        return when {
            ui.selectedPlant == PlantId.TEPLO_01 -> {
                val u = maxOf(ui.scada.activeFaults.count { !it.acknowledged }, ui.scada.alarmLog.count { !it.acknowledged && !it.cleared })
                ui.copy(unackedAlarmCount = u, activeFaultCount = ui.scada.activeFaults.size)
            }
            ui.selectedPlant.isExtendedPidPlant -> {
                val u = maxOf(ui.ext.activeFaults.count { !it.acknowledged }, ui.ext.alarmLog.count { !it.acknowledged && !it.cleared })
                ui.copy(unackedAlarmCount = u, activeFaultCount = ui.ext.activeFaults.size)
            }
            else -> {
                val u = maxOf(ui.multi.activeFaults.count { !it.acknowledged }, ui.multi.alarmLog.count { !it.acknowledged && !it.cleared })
                ui.copy(unackedAlarmCount = u, activeFaultCount = ui.multi.activeFaults.size)
            }
        }
    }

    private fun syncAlarmSound() {
        val ui = _uiState.value
        if (ui.screen != AppScreen.GAME || ui.gamePhase != GamePhase.RUNNING) {
            audio.setAlarmMode(AlarmSoundMode.NONE)
            return
        }
        val mode = when {
            ui.selectedPlant == PlantId.TEPLO_01 -> {
                val s = ui.scada
                val crit = s.activeFaults.any { !it.acknowledged && it.type.severity == AlarmSeverity.CRITICAL } ||
                    s.tempR201 >= PROCESS_TARGETS.tempCritHigh || s.pressureP201 >= PROCESS_TARGETS.pressureCritHigh
                val warn = s.activeFaults.any { !it.acknowledged && it.type.severity == AlarmSeverity.WARNING }
                when {
                    crit -> AlarmSoundMode.CRITICAL
                    warn -> AlarmSoundMode.WARNING
                    else -> AlarmSoundMode.NONE
                }
            }
            ui.selectedPlant.isExtendedPidPlant -> {
                val e = ui.ext
                val spec = EXTENDED_PLANT_SPECS.getValue(ui.selectedPlant)
                val crit = e.activeFaults.any { !it.acknowledged && it.severity == AlarmSeverity.CRITICAL } ||
                    e.temp >= spec.tempCritHigh || e.temp <= spec.tempCritLow || e.press >= spec.pressCritHigh
                val warn = e.activeFaults.any { !it.acknowledged && it.severity == AlarmSeverity.WARNING }
                when {
                    crit -> AlarmSoundMode.CRITICAL
                    warn -> AlarmSoundMode.WARNING
                    else -> AlarmSoundMode.NONE
                }
            }
            else -> {
                val m = ui.multi
                val crit = m.activeFaults.any { !it.acknowledged && it.severity == AlarmSeverity.CRITICAL }
                val warn = m.activeFaults.any { !it.acknowledged && it.severity == AlarmSeverity.WARNING }
                when {
                    crit -> AlarmSoundMode.CRITICAL
                    warn -> AlarmSoundMode.WARNING
                    else -> AlarmSoundMode.NONE
                }
            }
        }
        audio.setAlarmMode(mode)
    }

    private fun refreshStoredStats() {
        _uiState.update {
            it.copy(
                plantBestScores = PlantId.entries.associateWith { p -> storage.getPlantBestScore(p) },
                plantCompleted = PlantId.entries.filter { p -> storage.isPlantCompleted(p) }.toSet(),
            )
        }
    }

    override fun onCleared() {
        simJob?.cancel()
        audio.release()
        super.onCleared()
    }
}
