package com.example.game

import kotlin.math.abs
import kotlin.math.max
import kotlin.random.Random

data class ExtendedStepResult(
    val state: ExtendedPlantState,
    val phaseOverride: GamePhase? = null,
)

/**
 * Unified simulation engine with real discrete PID controllers (P + I + D + anti-windup)
 * powering all 10 new SCADA plants (NEFT_06 .. BIOGAZ_15).
 */
object ExtendedPlantEngine {

    fun initialState(plant: PlantId, scenario: ShiftScenario): ExtendedPlantState {
        val spec = EXTENDED_PLANT_SPECS.getValue(plant)
        return ExtendedPlantState(
            temp = spec.tempStart,
            press = spec.pressStart,
            level = 58f,
            actTemp = 54f,
            actCool = 36f,
            actPress = 60f,
            actOut = 64f,
            actRelief = 0f,
            pidTempSp = spec.tempSetpointStart,
            pidPressSp = spec.pressSetpointStart,
            remainingSec = scenario.durationSec,
            quota = scenario.quotaM3,
            selectedControlId = "e_temp",
            history = listOf(TrendPoint(0f, spec.tempStart, spec.pressStart, 58f, 96f)),
        )
    }

    fun step(
        plant: PlantId,
        current: ExtendedPlantState,
        scenario: ShiftScenario,
        dt: Float,
        onLog: (AlarmSeverity, String, String) -> Unit,
    ): ExtendedStepResult {
        val spec = EXTENDED_PLANT_SPECS.getValue(plant)
        val hasTempFault = current.activeFaults.any { it.code == "EXT_TEMP" }
        val hasPressFault = current.activeFaults.any { it.code == "EXT_PRESS" }

        val tempSpan = (spec.tempMax - spec.tempMin).coerceAtLeast(1f)
        val pressSpan = (spec.pressMax - spec.pressMin).coerceAtLeast(0.5f)

        // --- Discrete PID Controller 1: Temperature Loop ---
        var actTemp = current.actTemp
        var tInt = current.pidTempIntegral
        var tLastErr = current.pidTempLastErr
        if (current.pidTempAuto) {
            // Normalized error in [-1..1]
            val rawErr = if (spec.isCoolingTarget) {
                (current.temp - current.pidTempSp) / tempSpan
            } else {
                (current.pidTempSp - current.temp) / tempSpan
            }
            val kp = when (current.pidTempGainPreset) { 0 -> 130f; 2 -> 320f; else -> 220f }
            val ki = when (current.pidTempGainPreset) { 0 -> 26f; 2 -> 75f; else -> 48f }
            val kd = when (current.pidTempGainPreset) { 0 -> 16f; 2 -> 38f; else -> 26f }
            tInt = (tInt + rawErr * dt).coerceIn(-1.2f, 1.2f)
            val deriv = (rawErr - tLastErr) / dt.coerceAtLeast(0.02f)
            val out = (50f + kp * rawErr + ki * tInt + kd * deriv).coerceIn(0f, 100f)
            actTemp = actTemp + (out - actTemp) * (5f * dt).coerceAtMost(1f)
            tLastErr = rawErr
        } else {
            tInt *= 0.9f
            tLastErr = 0f
        }

        // --- Discrete PID Controller 2: Pressure / Valve Loop ---
        var actPress = current.actPress
        var pInt = current.pidPressIntegral
        var pLastErr = current.pidPressLastErr
        if (current.pidPressAuto) {
            val rawErr = (current.pidPressSp - current.press) / pressSpan
            val kp = when (current.pidPressGainPreset) { 0 -> 130f; 2 -> 310f; else -> 215f }
            val ki = when (current.pidPressGainPreset) { 0 -> 24f; 2 -> 70f; else -> 46f }
            val kd = when (current.pidPressGainPreset) { 0 -> 14f; 2 -> 34f; else -> 24f }
            pInt = (pInt + rawErr * dt).coerceIn(-1.2f, 1.2f)
            val deriv = (rawErr - pLastErr) / dt.coerceAtLeast(0.02f)
            val out = (55f + kp * rawErr + ki * pInt + kd * deriv).coerceIn(0f, 100f)
            actPress = actPress + (out - actPress) * (5f * dt).coerceAtMost(1f)
            pLastErr = rawErr
        } else {
            pInt *= 0.9f
            pLastErr = 0f
        }

        val effCool = current.valveCoolJamAt ?: current.actCool
        val pumpFactor = if (current.pumpOn && !current.pumpTripped) (current.pumpSpeed / 100f) else 0f

        // --- Thermal Process Dynamics ---
        val midTemp = spec.tempSetpointStart
        val driveDir = if (spec.isCoolingTarget) -1f else 1f
        val tempEffect = ((actTemp - 52f) / 48f) * tempSpan * 0.24f * driveDir
        val coolEffect = ((effCool - 36f) / 50f) * tempSpan * 0.22f * (-driveDir)
        val faultTempPush = if (hasTempFault) tempSpan * 0.20f else 0f
        val naturalPull = (midTemp - current.temp) * 0.08f
        val targetTemp = (current.temp + tempEffect + coolEffect + faultTempPush + naturalPull).coerceIn(spec.tempMin, spec.tempMax)
        val dTemp = (targetTemp - current.temp) * 0.55f
        val nextTemp = (current.temp + dTemp * dt).coerceIn(spec.tempMin, spec.tempMax)

        // --- Pressure & Level Dynamics ---
        val feedTerm = ((actPress - 60f) / 50f) * pressSpan * 0.28f
        val pumpBoost = (pumpFactor - 0.70f) * pressSpan * 0.24f
        val outVent = ((current.actOut - 64f) / 50f) * pressSpan * 0.16f
        val reliefVent = (current.actRelief / 100f) * pressSpan * 0.45f
        val faultPressPush = if (hasPressFault) pressSpan * 0.22f else 0f
        val pEq = (spec.pressSetpointStart + feedTerm + pumpBoost - outVent - reliefVent + faultPressPush).coerceIn(spec.pressMin, spec.pressMax)
        val nextPress = (current.press + (pEq - current.press) * 0.72f * dt).coerceIn(spec.pressMin, spec.pressMax)

        val dLevel = (pumpFactor * actPress * 0.16f - current.actOut * 0.105f - current.actRelief * 0.08f)
        val nextLevel = (current.level + dLevel * dt).coerceIn(5f, 99f)

        // --- Spec Evaluation ---
        val tempOk = nextTemp in spec.tempNormMin..spec.tempNormMax
        val pressOk = nextPress in spec.pressNormMin..spec.pressNormMax
        val lvlOk = nextLevel in 22f..90f
        val isInSpec = tempOk && pressOk && lvlOk && !current.pumpTripped

        val isCritTemp = nextTemp >= spec.tempCritHigh || nextTemp <= spec.tempCritLow
        val isCritPress = nextPress >= spec.pressCritHigh

        val outFlow = if (nextLevel > 8f) (current.actOut / 100f) * 12.5f else 0f
        val prodDelta = outFlow * 0.068f * dt
        val credit = when {
            isInSpec -> prodDelta
            !isCritTemp && !isCritPress -> prodDelta * 0.56f
            else -> prodDelta * 0.20f
        }

        val targetQual = when {
            isInSpec -> 99f
            !isCritTemp && !isCritPress -> 72f
            else -> 32f
        }
        val nextQual = current.qualityPct + (targetQual - current.qualityPct) * 0.9f * dt

        // --- Integrity Damage ---
        var integrity = current.integrity
        var failReason: String? = null
        if (isCritTemp) {
            integrity = (integrity - 4.2f * dt).coerceAtLeast(0f)
            if (integrity <= 0f) failReason = "Критический выход температуры ${spec.tempTag} (${nextTemp.toInt()} ${spec.tempUnit})"
        } else if (isCritPress) {
            integrity = (integrity - 4.4f * dt).coerceAtLeast(0f)
            if (integrity <= 0f) failReason = "Превышение предельного давления ${spec.pressTag} (${String.format("%.1f", nextPress)} ${spec.pressUnit})"
        } else if (nextLevel < 12f || nextLevel > 96f) {
            integrity = (integrity - 2.6f * dt).coerceAtLeast(0f)
            if (integrity <= 0f) failReason = "Аварийный уровень ${spec.levelTag} (${nextLevel.toInt()}%)"
        } else if (isInSpec && integrity < 100f && current.activeFaults.isEmpty()) {
            integrity = (integrity + 0.35f * dt).coerceAtMost(100f)
        }

        // --- Timed Fault Resolution ---
        val keptFaults = mutableListOf<GenericFault>()
        var resolved = 0
        var clearedAny = false
        for (f in current.activeFaults) {
            val rem = max(0f, f.remainingSec - dt)
            val autoCleared = when (f.code) {
                "EXT_TEMP" -> rem <= 0f || tempOk
                "EXT_PRESS" -> rem <= 0f || pressOk
                else -> false
            }
            if (autoCleared) {
                resolved++
                clearedAny = true
                onLog(AlarmSeverity.INFO, f.targetTag, "Сбой устранён: ${f.title}")
            } else {
                keptFaults.add(f.copy(remainingSec = rem))
            }
        }

        val elapsed = current.elapsedSec + dt
        val remaining = max(0f, scenario.durationSec - elapsed)
        val updatedLog = if (clearedAny) {
            val activeTags = keptFaults.map { it.targetTag }.toSet()
            current.alarmLog.map {
                if (it.severity != AlarmSeverity.INFO && !it.cleared && it.tag !in activeTags) it.copy(cleared = true) else it
            }
        } else current.alarmLog

        val history = if (current.history.isEmpty() || (elapsed - current.history.last().timeSec >= 0.6f)) {
            (current.history + TrendPoint(elapsed, nextTemp, nextPress, nextLevel, nextQual)).takeLast(90)
        } else current.history

        val delivered = current.delivered + credit
        val phase = when {
            integrity <= 0f -> GamePhase.FAILED
            delivered >= current.quota -> GamePhase.WON
            remaining <= 0f -> {
                failReason = "Смена окончена: план ${delivered.toInt()}/${current.quota.toInt()} ${plant.unitLabel} не выполнен"
                GamePhase.FAILED
            }
            else -> null
        }

        var score = current.score + (if (isInSpec) (credit * 14f).toInt() else 0) + resolved * 50
        if (phase == GamePhase.WON) score += (remaining * 2f).toInt() + (integrity * 2f).toInt()

        val statusLabel = when {
            isCritTemp || isCritPress -> "АВАРИЯ"
            isInSpec -> "НОРМА"
            else -> "ОТКЛ."
        }

        return ExtendedStepResult(
            state = current.copy(
                temp = nextTemp,
                press = nextPress,
                level = nextLevel,
                outFlow = outFlow,
                qualityPct = nextQual,
                actTemp = actTemp,
                actCool = effCool,
                actPress = actPress,
                pidTempIntegral = tInt,
                pidTempLastErr = tLastErr,
                pidPressIntegral = pInt,
                pidPressLastErr = pLastErr,
                activeFaults = keptFaults,
                alarmLog = updatedLog,
                history = history,
                elapsedSec = elapsed,
                remainingSec = remaining,
                delivered = delivered,
                integrity = integrity,
                score = score,
                faultsResolved = current.faultsResolved + resolved,
                isInSpec = isInSpec,
                statusLabel = statusLabel,
                failureReason = failReason ?: current.failureReason,
            ),
            phaseOverride = phase,
        )
    }

    fun injectFault(
        plant: PlantId,
        s: ExtendedPlantState,
        nextId: () -> Long,
        onLog: (AlarmSeverity, String, String) -> Unit,
    ): ExtendedPlantState {
        val spec = EXTENDED_PLANT_SPECS.getValue(plant)
        val existing = s.activeFaults.map { it.code }.toSet()
        val candidates = listOf(
            GenericFault(nextId(), "EXT_TEMP", spec.faultTempTitle, "Включите ПИД-Т или подстройте ${spec.actTempTag} / ${spec.actCoolTag}", "e_temp", spec.actTempTag, AlarmSeverity.CRITICAL, 22f, 22f),
            GenericFault(nextId(), "EXT_PRESS", spec.faultPressTitle, "Включите ПИД-P или приоткройте ${spec.reliefTag}", "e_relief", spec.reliefTag, AlarmSeverity.CRITICAL, 22f, 22f),
            GenericFault(nextId(), "EXT_JAM", spec.faultJamTitle, "Нажмите «Расклинить» 3 раза на ${spec.actCoolTag}", "e_cool", spec.actCoolTag, AlarmSeverity.WARNING, 999f, 999f, requiresManualFix = true, fixRequired = 3),
            GenericFault(nextId(), "EXT_TRIP", spec.faultTripTitle, "Сбросьте защиту ${spec.pumpTag}", "e_pump", spec.pumpTag, AlarmSeverity.CRITICAL, 999f, 999f, requiresManualFix = true),
        ).filter { it.code !in existing }

        if (candidates.isEmpty()) return s
        val picked = candidates[Random.nextInt(candidates.size)]
        onLog(picked.severity, picked.targetTag, "${picked.title} — ${picked.hint}")

        var upd = s.copy(activeFaults = s.activeFaults + picked, alarmsTriggered = s.alarmsTriggered + 1)
        when (picked.code) {
            "EXT_JAM" -> upd = upd.copy(valveCoolJamAt = 12f, actCool = 12f)
            "EXT_TRIP" -> upd = upd.copy(pumpTripped = true, pumpOn = false)
            else -> Unit
        }
        return upd
    }

    fun applyValue(s: ExtendedPlantState, id: String, value: Float): ExtendedPlantState {
        val v = value.coerceIn(0f, 100f)
        return when (id) {
            "e_temp" -> s.copy(actTemp = v, pidTempAuto = false)
            "e_cool" -> if (s.valveCoolJamAt != null) s else s.copy(actCool = v)
            "e_press" -> s.copy(actPress = v, pidPressAuto = false)
            "e_out" -> s.copy(actOut = v)
            "e_pump" -> s.copy(pumpSpeed = v)
            "e_relief" -> s.copy(actRelief = v)
            else -> s
        }
    }

    fun togglePump(s: ExtendedPlantState): ExtendedPlantState =
        if (s.pumpTripped) s else s.copy(pumpOn = !s.pumpOn)

    fun fixFault(
        plant: PlantId,
        s: ExtendedPlantState,
        faultId: Long,
        onLog: (AlarmSeverity, String, String) -> Unit,
    ): Pair<ExtendedPlantState, Boolean> {
        val f = s.activeFaults.firstOrNull { it.id == faultId } ?: return s to false
        val nextProg = f.fixProgress + 1
        if (nextProg < f.fixRequired) {
            return s.copy(
                activeFaults = s.activeFaults.map {
                    if (it.id == faultId) it.copy(fixProgress = nextProg, acknowledged = true) else it
                },
            ) to false
        }
        val rem = s.activeFaults.filterNot { it.id == faultId }
        val activeTags = rem.map { it.targetTag }.toSet()
        onLog(AlarmSeverity.INFO, f.targetTag, "Неисправность устранена: ${f.title}")
        var upd = s.copy(
            activeFaults = rem,
            faultsResolved = s.faultsResolved + 1,
            score = s.score + 60,
            alarmLog = s.alarmLog.map {
                if (it.severity != AlarmSeverity.INFO && !it.cleared && it.tag !in activeTags) it.copy(cleared = true, acknowledged = true) else it
            },
        )
        if (f.code == "EXT_JAM") upd = upd.copy(valveCoolJamAt = null, actCool = 52f)
        if (f.code == "EXT_TRIP") upd = upd.copy(pumpTripped = false, pumpOn = true)
        return upd to true
    }

    fun emergencyShutdown(s: ExtendedPlantState): ExtendedPlantState = s.copy(
        pidTempAuto = false,
        pidPressAuto = false,
        actTemp = 0f,
        actCool = if (s.valveCoolJamAt == null) 100f else s.actCool,
        actPress = 0f,
        actOut = 0f,
        actRelief = 100f,
        pumpOn = false,
    )

    fun controlsFor(plant: PlantId, s: ExtendedPlantState): List<GenericControlUi> {
        val spec = EXTENDED_PLANT_SPECS.getValue(plant)
        return listOf(
            GenericControlUi(
                id = "e_temp", tag = spec.actTempTag, title = spec.actTempTitle,
                value = s.actTemp, valueLabel = if (s.pidTempAuto) "ПИД ${s.actTemp.toInt()}%" else "${s.actTemp.toInt()}%",
                subLabel = "${spec.tempTag}: ${String.format("%.1f", s.temp)} ${spec.tempUnit} (SP ${String.format("%.1f", s.pidTempSp)})",
                isAccentAmber = s.actTemp > 10f && !spec.isCoolingTarget,
                isAccentGreen = s.pidTempAuto,
            ),
            GenericControlUi(
                id = "e_cool", tag = spec.actCoolTag, title = spec.actCoolTitle,
                value = s.actCool, valueLabel = if (s.valveCoolJamAt != null) "КЛИН" else "${s.actCool.toInt()}%",
                subLabel = "Контур охлажд. / стабилизации",
                isFaulted = s.valveCoolJamAt != null,
                faultActionLabel = if (s.valveCoolJamAt != null) "РАСКЛИНИТЬ ${spec.actCoolTag}" else null,
            ),
            GenericControlUi(
                id = "e_press", tag = spec.actPressTag, title = spec.actPressTitle,
                value = s.actPress, valueLabel = if (s.pidPressAuto) "ПИД ${s.actPress.toInt()}%" else "${s.actPress.toInt()}%",
                subLabel = "${spec.pressTag}: ${String.format("%.1f", s.press)} ${spec.pressUnit} (SP ${String.format("%.1f", s.pidPressSp)})",
                isAccentGreen = s.pidPressAuto,
            ),
            GenericControlUi(
                id = "e_pump", tag = spec.pumpTag, title = spec.pumpTitle,
                value = s.pumpSpeed, valueLabel = if (s.pumpTripped) "ОТК" else if (s.pumpOn) "${s.pumpSpeed.toInt()}%" else "СТОП",
                subLabel = "${spec.levelTag}: ${s.level.toInt()}%",
                isToggleable = true, isOn = s.pumpOn, isFaulted = s.pumpTripped,
                faultActionLabel = if (s.pumpTripped) "СБРОСИТЬ ${spec.pumpTag}" else null,
                isAccentGreen = s.pumpOn && !s.pumpTripped,
            ),
            GenericControlUi(
                id = "e_out", tag = spec.actOutTag, title = spec.actOutTitle,
                value = s.actOut, valueLabel = "${s.actOut.toInt()}%",
                subLabel = "Выработка: ${String.format("%.1f", s.outFlow)} ед/ч",
            ),
            GenericControlUi(
                id = "e_relief", tag = spec.reliefTag, title = spec.reliefTitle,
                value = s.actRelief, valueLabel = "${s.actRelief.toInt()}%",
                subLabel = "Аварийный сброс давления",
                isAccentAmber = s.actRelief > 5f,
            ),
        )
    }

    fun trendConfigsFor(plant: PlantId): List<TrendChartConfig> {
        val sp = EXTENDED_PLANT_SPECS.getValue(plant)
        return listOf(
            TrendChartConfig("${sp.tempLabel} (${sp.tempTag})", sp.tempUnit, "НОРМА: ${sp.tempNormMin.toInt()}–${sp.tempNormMax.toInt()} ${sp.tempUnit}", sp.tempMin, sp.tempMax, sp.tempNormMin, sp.tempNormMax),
            TrendChartConfig("${sp.pressLabel} (${sp.pressTag})", sp.pressUnit, "НОРМА: ${String.format("%.1f", sp.pressNormMin)}–${String.format("%.1f", sp.pressNormMax)} ${sp.pressUnit}", sp.pressMin, sp.pressMax, sp.pressNormMin, sp.pressNormMax),
            TrendChartConfig("${sp.levelLabel} (${sp.levelTag})", "%", "НОРМА: 22–90%", 0f, 100f, 22f, 90f),
        )
    }
}
