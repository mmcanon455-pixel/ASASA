package com.example.game

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

data class SimulationResult(
    val state: ScadaState,
    val newAlarmSeverity: AlarmSeverity? = null,
    val dispatchedBatch: Boolean = false,
    val gamePhaseOverride: GamePhase? = null,
)

/**
 * Pure physics & abnormal-event simulation step for Unit TEPLO-01.
 * Runs deterministically at ~10 Hz so trends, flows, and alarm responses feel authentic.
 */
object ScadaSimulationEngine {
    fun step(
        current: ScadaState,
        scenario: ShiftScenario,
        dt: Float,
        nextAlarmId: () -> Long,
        onLog: (AlarmSeverity, String, String) -> Unit,
    ): SimulationResult {
        val elapsed = current.elapsedSec + dt
        val remaining = max(0f, scenario.durationSec - elapsed)

        // Check active faults modifiers
        val hasOverheat = current.activeFaults.any { it.type == FaultType.REACTOR_OVERHEAT }
        val hasPressureDrop = current.activeFaults.any { it.type == FaultType.PRESSURE_DROP }
        val hasOverpressure = current.activeFaults.any { it.type == FaultType.OVERPRESSURE_SPIKE }
        val hasFeedSurge = current.activeFaults.any { it.type == FaultType.FEED_SURGE }
        val hasColdSlug = current.activeFaults.any { it.type == FaultType.COLD_SLUG }

        // Apply simple Auto-PID loops if operator left controllers in AUTO
        var v101 = current.valveV101
        var v103 = current.v103JammedAt ?: current.valveV103
        var h101Speed = current.pumpH101Speed
        var heater = current.heaterPower

        if (current.autoModes[EquipmentId.V101] == ControlMode.AUTO && !hasFeedSurge) {
            val err = 62f - current.levelT101
            v101 = (v101 + err * 1.15f * dt).coerceIn(10f, 95f)
        }
        if (current.autoModes[EquipmentId.V103] == ControlMode.AUTO && current.v103JammedAt == null && !hasOverheat) {
            val err = current.tempR201 - 85f
            v103 = (v103 + err * 1.8f * dt).coerceIn(8f, 95f)
        }
        if (current.autoModes[EquipmentId.H101] == ControlMode.AUTO && !current.pumpH101Tripped) {
            val err = 58f - current.levelR201
            h101Speed = (h101Speed + err * 1.5f * dt).coerceIn(20f, 95f)
        }
        if (current.autoModes[EquipmentId.HEATER] == ControlMode.AUTO && !hasColdSlug) {
            val err = 85f - current.tempR201
            heater = (heater + err * 1.2f * dt).coerceIn(10f, 95f)
        }

        // External disturbances
        val supplyPressureMult = when {
            hasFeedSurge -> 1.85f
            hasPressureDrop -> 0.52f
            else -> 1f
        }
        val feedTemp = if (hasColdSlug) 8f else 22f

        // Flows (m³/h)
        val flowSupply = (v101 / 100f) * 16.5f * supplyPressureMult
        val pumpHeadFactor = if (hasPressureDrop) 0.58f else 1f
        val effectiveH101 = if (current.pumpH101On && !current.pumpH101Tripped && current.levelT101 > 2.5f) {
            (h101Speed / 100f)
        } else 0f

        val flowFeed = effectiveH101 * (current.valveV102 / 100f) * pumpHeadFactor * 21.5f
        val pressureP101 = (
            effectiveH101 * 5.3f * pumpHeadFactor +
                (if (hasFeedSurge) 0.8f else 0f) -
                (current.valveV102 / 100f) * 0.45f
            ).coerceIn(0f, 8.2f)

        val effectiveH102 = if (current.pumpH102On) (current.pumpH102Speed / 100f) else 0f
        val flowCoolant = effectiveH102 * (v103 / 100f) * 18.0f

        val pressureFactor = sqrt(max(0.15f, current.pressureP201 / 4.0f))
        val flowProduct = if (current.levelR201 > 8f) {
            (current.valveV104 / 100f) * pressureFactor * 12.2f
        } else 0f

        val flowRelief = (current.valveV105 / 100f) * max(0f, current.pressureP201 - 0.8f) * 4.4f

        // Tank levels (%)
        val dL101 = (flowSupply - flowFeed) * 0.46f
        val levelT101 = (current.levelT101 + dL101 * dt).coerceIn(0f, 100f)

        val dL201 = (flowFeed - flowProduct - flowRelief * 0.45f) * 0.42f
        val levelR201 = (current.levelR201 + dL201 * dt).coerceIn(0f, 100f)

        // Thermal balance in R-201 (°C)
        val thermalMass = (0.45f + levelR201 / 100f).coerceIn(0.45f, 1.45f)
        val heaterGain = (heater / 100f) * 7.6f / thermalMass
        val exothermicFault = if (hasOverheat) 3.4f / thermalMass else 0f
        val feedCooling = (flowFeed / 12f) * (current.tempR201 - feedTemp) * 0.042f
        val coilCooling = (flowCoolant / 10f) * (current.tempR201 - 18f) * 0.068f
        val ambientLoss = (current.tempR201 - 24f) * 0.008f
        val dTemp = heaterGain + exothermicFault - feedCooling - coilCooling - ambientLoss
        val tempR201 = (current.tempR201 + dTemp * dt).coerceIn(15f, 132f)

        // Pressure balance in R-201 (bar)
        val targetVaporP = when {
            tempR201 < 45f -> 0.8f + tempR201 * 0.025f
            else -> 1.8f + (tempR201 - 45f) * 0.062f
        }
        val pumpBoost = (pressureP101 - current.pressureP201) * (current.valveV102 / 100f) * 0.34f
        val vaporSurge = if (hasOverpressure) 0.92f else 0f
        val leakDrop = if (hasPressureDrop) -0.88f else 0f
        val productVent = (flowProduct / 12f) * 0.32f
        val reliefVent = flowRelief * 0.24f
        val dPressure = (targetVaporP - current.pressureP201) * 0.45f +
            pumpBoost + vaporSurge + leakDrop - productVent - reliefVent
        val pressureP201 = (current.pressureP201 + dPressure * dt).coerceIn(0.2f, 8.6f)

        // Operating Spec Check
        val tempOk = tempR201 in PROCESS_TARGETS.tempMin..PROCESS_TARGETS.tempMax
        val pressureOk = pressureP201 in PROCESS_TARGETS.pressureMin..PROCESS_TARGETS.pressureMax
        val levelOk = levelR201 in PROCESS_TARGETS.levelReactorMin..PROCESS_TARGETS.levelReactorMax
        val isInSpec = tempOk && pressureOk && levelOk

        // Product Delivery & Score
        var deliveredM3 = current.deliveredM3
        var totalDischargedM3 = current.totalDischargedM3
        var levelT301 = current.levelT301
        var batchesDispatched = current.batchesDispatched
        var score = current.score
        var dispatchedBatch = false

        val prodDeltaM3 = flowProduct * 0.072f * dt
        val isCriticalState = tempR201 >= PROCESS_TARGETS.tempCritHigh || pressureP201 >= PROCESS_TARGETS.pressureCritHigh
        if (prodDeltaM3 > 0f) {
            totalDischargedM3 += prodDeltaM3
            val specCredit = when {
                isInSpec -> prodDeltaM3
                isCriticalState -> prodDeltaM3 * 0.25f
                else -> prodDeltaM3 * 0.55f
            }
            deliveredM3 += specCredit
            levelT301 += prodDeltaM3 * 4.2f
            if (isInSpec) {
                score += (prodDeltaM3 * 12f).toInt().coerceAtLeast(0)
            }
            if (levelT301 >= 100f) {
                levelT301 -= 88f
                batchesDispatched += 1
                score += 65
                dispatchedBatch = true
                onLog(AlarmSeverity.INFO, "Т-301", "Партия #$batchesDispatched отгружена в магистраль")
            }
        }

        // Plant Integrity Damage Check
        var integrity = current.integrity
        var failureReason: String? = null
        val damages = mutableListOf<Pair<Float, String>>()

        if (tempR201 >= PROCESS_TARGETS.tempCritHigh) {
            damages.add(4.8f to "Термический перегрев реактора Р-201 (${tempR201.toInt()}°C)")
        } else if (tempR201 >= PROCESS_TARGETS.tempWarnHigh) {
            damages.add(1.3f to "Перегрев реактора Р-201 (${tempR201.toInt()}°C)")
        }
        if (pressureP201 >= PROCESS_TARGETS.pressureCritHigh) {
            damages.add(5.2f to "Превышение предельного давления Р-201 (${String.format("%.1f", pressureP201)} бар)")
        } else if (pressureP201 >= PROCESS_TARGETS.pressureWarnHigh) {
            damages.add(1.4f to "Высокое давление в Р-201 (${String.format("%.1f", pressureP201)} бар)")
        }
        if (levelR201 < 13f && heater > 25f) {
            damages.add(3.6f to "Сухой ход нагревателя ТЭН-1 (L-201: ${levelR201.toInt()}%)")
        }
        if (levelR201 > 96f) {
            damages.add(2.0f to "Перелив реактора Р-201 (L-201: ${levelR201.toInt()}%)")
        }
        if (levelT101 > 96f) {
            damages.add(1.6f to "Переполнение сырьевого бака Т-101")
        }
        if (pressureP201 < 1.2f && hasPressureDrop) {
            damages.add(1.8f to "Глубокая просадка давления в контуре")
        }

        if (damages.isNotEmpty()) {
            val worst = damages.maxBy { it.first }
            integrity = (integrity - damages.sumOf { it.first.toDouble() }.toFloat() * dt).coerceIn(0f, 100f)
            if (integrity <= 0f) {
                failureReason = worst.second
            }
        } else if (isInSpec && integrity < 100f && current.activeFaults.isEmpty()) {
            // Very slow stabilization credit when plant runs cleanly
            integrity = (integrity + 0.35f * dt).coerceAtMost(100f)
        }

        // Update active faults timers & auto-clear when operator stabilizes the condition
        var faultsResolved = current.faultsResolved
        val updatedFaults = mutableListOf<ActiveFault>()
        var clearedLogCount = false

        for (fault in current.activeFaults) {
            val newRem = max(0f, fault.remainingSec - dt)
            val resolvedNaturally = when (fault.type) {
                FaultType.REACTOR_OVERHEAT ->
                    (newRem <= 0f) || (tempR201 < 82f && flowCoolant > 9.5f && heater < 38f)
                FaultType.PRESSURE_DROP ->
                    (newRem <= 0f) || (pressureP201 > 3.6f && current.valveV105 < 5f && current.valveV104 < 40f)
                FaultType.OVERPRESSURE_SPIKE ->
                    (newRem <= 0f) || (pressureP201 < 4.5f && (current.valveV105 >= 25f || flowCoolant > 10f))
                FaultType.FEED_SURGE ->
                    (newRem <= 0f) || (v101 < 25f && levelT101 < 78f)
                FaultType.COLD_SLUG ->
                    (newRem <= 0f) || (tempR201 > 81f && heater > 75f)
                FaultType.PUMP_TRIP, FaultType.VALVE_JAM -> false // Must be cleared by operator action!
            }

            if (resolvedNaturally) {
                faultsResolved += 1
                score += 40
                clearedLogCount = true
                onLog(AlarmSeverity.INFO, fault.type.targetEquipment.tag, "Сбой устранён: ${fault.type.title}")
            } else {
                updatedFaults.add(fault.copy(remainingSec = newRem))
            }
        }

        // Determine if any parameter-level alarm should be raised if not already in active alarms
        val alarmSeverityTriggered: AlarmSeverity? = when {
            tempR201 >= PROCESS_TARGETS.tempCritHigh || pressureP201 >= PROCESS_TARGETS.pressureCritHigh -> AlarmSeverity.CRITICAL
            tempR201 >= PROCESS_TARGETS.tempWarnHigh || pressureP201 >= PROCESS_TARGETS.pressureWarnHigh -> AlarmSeverity.WARNING
            else -> null
        }

        val updatedAlarmLog = if (clearedLogCount) {
            current.alarmLog.map { entry ->
                val stillActive = updatedFaults.any { entry.tag == it.type.targetEquipment.tag && entry.message.contains(it.type.title) }
                if (!stillActive && entry.severity != AlarmSeverity.INFO && !entry.cleared &&
                    (entry.message.contains("Перегрев") || entry.message.contains("Падение давления") ||
                        entry.message.contains("Скачок давления") || entry.message.contains("Перелив") ||
                        entry.message.contains("Холодный"))
                ) {
                    entry.copy(cleared = true)
                } else entry
            }
        } else current.alarmLog

        // Sample trends every ~0.5s
        val shouldSample = current.history.isEmpty() || (elapsed - current.history.last().timeSec >= 0.55f)
        val updatedHistory = if (shouldSample) {
            (current.history + TrendPoint(
                timeSec = elapsed,
                tempC = tempR201,
                pressureBar = pressureP201,
                levelReactor = levelR201,
                levelFeed = levelT101,
            )).takeLast(90)
        } else current.history

        // Check Win / Fail conditions
        val phaseOverride = when {
            integrity <= 0f -> GamePhase.FAILED
            deliveredM3 >= scenario.quotaM3 -> GamePhase.WON
            remaining <= 0f -> {
                failureReason = "Смена окончена: план не выполнен (${deliveredM3.toInt()}/${scenario.quotaM3.toInt()} м³)"
                GamePhase.FAILED
            }
            else -> null
        }

        // Smooth trend delta indicators
        fun smooth(prev: Float, next: Float): Float = prev * 0.72f + next * 0.28f

        val nextState = current.copy(
            levelT101 = levelT101,
            levelR201 = levelR201,
            levelT301 = levelT301.coerceIn(0f, 100f),
            tempR201 = tempR201,
            pressureP101 = pressureP101,
            pressureP201 = pressureP201,
            feedTempC = feedTemp,
            tempTrend = smooth(current.tempTrend, dTemp),
            pressureTrend = smooth(current.pressureTrend, dPressure),
            levelT101Trend = smooth(current.levelT101Trend, dL101),
            levelR201Trend = smooth(current.levelR201Trend, dL201),
            flowSupply = flowSupply,
            flowFeed = flowFeed,
            flowCoolant = flowCoolant,
            flowProduct = flowProduct,
            flowRelief = flowRelief,
            valveV101 = v101,
            valveV103 = v103,
            pumpH101Speed = h101Speed,
            heaterPower = heater,
            activeFaults = updatedFaults,
            alarmLog = updatedAlarmLog,
            history = updatedHistory,
            elapsedSec = elapsed,
            remainingSec = remaining,
            deliveredM3 = deliveredM3,
            totalDischargedM3 = totalDischargedM3,
            integrity = integrity,
            score = if (phaseOverride == GamePhase.WON) score + (remaining * 2f).toInt() + (integrity * 2f).toInt() else score,
            batchesDispatched = batchesDispatched,
            faultsResolved = faultsResolved,
            isInSpec = isInSpec,
            failureReason = failureReason ?: current.failureReason,
        )

        return SimulationResult(
            state = nextState,
            newAlarmSeverity = if (abs(dTemp) > 0f) alarmSeverityTriggered else null,
            dispatchedBatch = dispatchedBatch,
            gamePhaseOverride = phaseOverride,
        )
    }
}
