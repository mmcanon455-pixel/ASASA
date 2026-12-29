package com.example.game

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.random.Random

data class MultiStepResult(
    val state: MultiPlantState,
    val phaseOverride: GamePhase? = null,
    val playBatchSound: Boolean = false,
)

object MultiPlantEngine {

    fun initialState(plant: PlantId, scenario: ShiftScenario): MultiPlantState {
        val defaultCtrl = when (plant) {
            PlantId.DOSING_02 -> "v_a"
            PlantId.CEMENT_03 -> "f_clinker"
            PlantId.BOILER_04 -> "fuel"
            PlantId.WATER_05 -> "w_chlor"
            PlantId.TEPLO_01 -> ""
        }
        val base = MultiPlantState(
            selectedControlId = defaultCtrl,
            remainingSec = scenario.durationSec,
            quota = scenario.quotaM3,
        )
        val firstPt = when (plant) {
            PlantId.DOSING_02 -> TrendPoint(0f, base.dRatioAPct, base.dMixerTemp, base.dMixerLevel, base.dQualityPct)
            PlantId.CEMENT_03 -> TrendPoint(0f, base.cClinkerPct, base.cMillTemp, base.cGypsumPct, base.cAdditivesPct)
            PlantId.BOILER_04 -> TrendPoint(0f, base.bSteamTemp, base.bSteamPressure, base.bDrumLevel, base.bPowerMw)
            PlantId.WATER_05 -> TrendPoint(0f, base.wNetworkPressure, base.wChlorineMgL, base.wClearTankLevel, base.wFilterClog)
            PlantId.TEPLO_01 -> TrendPoint(0f, 84f, 4f, 56f, 64f)
        }
        return base.copy(history = listOf(firstPt))
    }

    fun step(
        plant: PlantId,
        current: MultiPlantState,
        scenario: ShiftScenario,
        dt: Float,
        onLog: (AlarmSeverity, String, String) -> Unit,
    ): MultiStepResult {
        val next = when (plant) {
            PlantId.DOSING_02 -> stepDosing(current, dt, onLog)
            PlantId.CEMENT_03 -> stepCement(current, dt, onLog)
            PlantId.BOILER_04 -> stepBoiler(current, dt, onLog)
            PlantId.WATER_05 -> stepWater(current, dt, onLog)
            PlantId.TEPLO_01 -> current
        }

        val elapsed = current.elapsedSec + dt
        val remaining = max(0f, scenario.durationSec - elapsed)

        val sampleNow = current.history.isEmpty() || (elapsed - current.history.last().timeSec >= 0.6f)
        val updatedHistory = if (sampleNow) {
            val pt = when (plant) {
                PlantId.DOSING_02 -> TrendPoint(elapsed, next.dRatioAPct, next.dMixerTemp, next.dMixerLevel, next.dQualityPct)
                PlantId.CEMENT_03 -> TrendPoint(elapsed, next.cClinkerPct, next.cMillTemp, next.cGypsumPct, next.cAdditivesPct)
                PlantId.BOILER_04 -> TrendPoint(elapsed, next.bSteamTemp, next.bSteamPressure, next.bDrumLevel, next.bPowerMw)
                PlantId.WATER_05 -> TrendPoint(elapsed, next.wNetworkPressure, next.wChlorineMgL, next.wClearTankLevel, next.wFilterClog)
                PlantId.TEPLO_01 -> TrendPoint(elapsed, 84f, 4f, 56f, 64f)
            }
            (current.history + pt).takeLast(90)
        } else current.history

        var failureReason = next.failureReason
        val phase = when {
            next.integrity <= 0f -> GamePhase.FAILED
            next.delivered >= next.quota -> GamePhase.WON
            remaining <= 0f -> {
                failureReason = "Смена окончена: план ${next.delivered.toInt()}/${next.quota.toInt()} ${plant.unitLabel} не выполнен"
                GamePhase.FAILED
            }
            else -> null
        }

        val finalScore = if (phase == GamePhase.WON) {
            next.score + (remaining * 2f).toInt() + (next.integrity * 2f).toInt()
        } else next.score

        return MultiStepResult(
            state = next.copy(
                elapsedSec = elapsed,
                remainingSec = remaining,
                history = updatedHistory,
                failureReason = failureReason,
                score = finalScore,
            ),
            phaseOverride = phase,
        )
    }

    private fun stepDosing(
        s: MultiPlantState,
        dt: Float,
        onLog: (AlarmSeverity, String, String) -> Unit,
    ): MultiPlantState {
        val hasSurge = s.activeFaults.any { it.code == "RATIO_SURGE" }
        val hasOverheat = s.activeFaults.any { it.code == "MIX_OVERHEAT" }

        val effValveB = s.dValveBJamAt ?: s.dValveB
        val flowA = if (s.dPumpAOn && !s.dPumpATripped && s.dTankA > 2f) {
            (s.dPumpASpeed / 100f) * (s.dValveA / 100f) * (if (hasSurge) 1.45f else 1f) * 15f
        } else 0f
        val flowB = if (s.dPumpBOn && !s.dPumpBTripped && s.dTankB > 2f) {
            (s.dPumpBSpeed / 100f) * (effValveB / 100f) * 14f
        } else 0f
        val totalIn = flowA + flowB
        val targetRatioA = if (totalIn > 0.3f) (flowA / totalIn) * 100f else s.dRatioAPct
        val ratioA = s.dRatioAPct + (targetRatioA - s.dRatioAPct) * (1.2f * dt).coerceAtMost(1f)

        val tankA = (s.dTankA + ((if (s.dRefillA) 9.5f else 0f) - flowA) * 0.45f * dt).coerceIn(0f, 100f)
        val tankB = (s.dTankB + ((if (s.dRefillB) 7.5f else 0f) - flowB) * 0.45f * dt).coerceIn(0f, 100f)

        val flowOut = if (s.dPumpOutOn && s.dMixerLevel > 8f) (s.dValveOut / 100f) * 15.5f else 0f
        val mixerLvl = (s.dMixerLevel + (totalIn - flowOut) * 0.48f * dt).coerceIn(0f, 100f)

        // Exothermic mixing reaction
        val tempTarget = 26f + (totalIn * 1.4f) + (s.dAgitatorSpeed * 0.14f) - (s.dAgitatorSpeed * 0.08f)
        val dTemp = (tempTarget - s.dMixerTemp) * 0.35f + (if (hasOverheat) 3.4f else 0f) -
            (if (mixerLvl > 40f && s.dAgitatorSpeed > 75f) 1.2f else 0f)
        val mixerTemp = (s.dMixerTemp + dTemp * dt).coerceIn(18f, 105f)

        val ratioOk = ratioA in 56f..70f
        val tempOk = mixerTemp in 32f..64f
        val lvlOk = mixerLvl in 22f..88f
        val isInSpec = ratioOk && tempOk && lvlOk && s.dAgitatorSpeed >= 30f

        val targetQual = when {
            isInSpec -> 98f
            ratioA in 48f..78f && mixerTemp < 74f -> 68f
            else -> 25f
        }
        val quality = s.dQualityPct + (targetQual - s.dQualityPct) * 0.8f * dt

        val prodDelta = flowOut * 0.056f * dt
        val credit = when {
            isInSpec -> prodDelta
            ratioA in 48f..78f -> prodDelta * 0.48f
            else -> prodDelta * 0.12f
        }
        val prodTank = ((s.dProductTank + prodDelta * 3.8f) % 100f)

        var integrity = s.integrity
        var failReason: String? = null
        if (mixerTemp >= 82f) {
            integrity = (integrity - 4.4f * dt).coerceAtLeast(0f)
            if (integrity <= 0f) failReason = "Перегрев мешалки С-201 (${mixerTemp.toInt()}°C)"
        } else if (mixerLvl >= 96f) {
            integrity = (integrity - 2.8f * dt).coerceAtLeast(0f)
            if (integrity <= 0f) failReason = "Перелив смесителя С-201"
        } else if (!ratioOk && abs(ratioA - 63f) > 20f) {
            integrity = (integrity - 1.6f * dt).coerceAtLeast(0f)
            if (integrity <= 0f) failReason = "Критическое нарушение пропорции реагентов А:Б"
        } else if (isInSpec && integrity < 100f && s.activeFaults.isEmpty()) {
            integrity = (integrity + 0.35f * dt).coerceAtMost(100f)
        }

        val (faults, resolved, cleared) = updateTimedFaults(s.activeFaults, dt, onLog) { f, rem ->
            when (f.code) {
                "RATIO_SURGE" -> rem <= 0f || ratioOk
                "MIX_OVERHEAT" -> rem <= 0f || mixerTemp < 56f
                else -> false
            }
        }

        val statusText = when {
            mixerTemp >= 80f -> "ПЕРЕГРЕВ"
            !ratioOk -> "ДОЗА!"
            isInSpec -> "НОРМА"
            else -> "ОТКЛ."
        }

        return s.copy(
            dTankA = tankA,
            dTankB = tankB,
            dMixerLevel = mixerLvl,
            dProductTank = prodTank,
            dValveB = effValveB,
            dFlowA = flowA,
            dFlowB = flowB,
            dFlowOut = flowOut,
            dRatioAPct = ratioA,
            dMixerTemp = mixerTemp,
            dQualityPct = quality,
            delivered = s.delivered + credit,
            score = s.score + if (isInSpec) (credit * 14f).toInt() else 0 + resolved * 45,
            integrity = integrity,
            isInSpec = isInSpec,
            statusBadgeText = statusText,
            failureReason = failReason ?: s.failureReason,
            activeFaults = faults,
            faultsResolved = s.faultsResolved + resolved,
            alarmLog = if (cleared) markClearedLog(s.alarmLog, faults) else s.alarmLog,
            metric1 = ratioA,
            metric2 = mixerTemp,
            metric3 = mixerLvl,
        )
    }

    private fun stepCement(
        s: MultiPlantState,
        dt: Float,
        onLog: (AlarmSeverity, String, String) -> Unit,
    ): MultiPlantState {
        val hasHeat = s.activeFaults.any { it.code == "MILL_OVERHEAT" }
        val hasLowClinker = s.activeFaults.any { it.code == "LOW_CLINKER" }

        val effGypsum = s.cFeederGypsumJamAt ?: s.cFeederGypsum
        val millActive = s.cMillOn && !s.cMillTripped

        // Realistic cement tonnage ratios: clinker ~82%, gypsum ~6%, additives ~12%
        val feedClinker = if (s.cHopperClinker > 2f) s.cFeederClinker * 0.145f else 0f
        val feedGypsum = if (s.cHopperGypsum > 2f) effGypsum * 0.034f else 0f
        val feedAdd = if (s.cHopperAdditives > 2f) s.cFeederAdditives * 0.045f else 0f
        val totalFeed = feedClinker + feedGypsum + feedAdd

        val refillBase = (s.cRefillValve / 100f) * 14f
        val hClinker = (s.cHopperClinker + ((if (hasLowClinker) refillBase * 0.25f else refillBase) - feedClinker * 0.9f) * 0.36f * dt).coerceIn(0f, 100f)
        val hGypsum = (s.cHopperGypsum + (refillBase * 0.16f - feedGypsum) * 0.55f * dt).coerceIn(0f, 100f)
        val hAdd = (s.cHopperAdditives + (refillBase * 0.22f - feedAdd) * 0.52f * dt).coerceIn(0f, 100f)

        // Blend chemical lab analysis with mill residence delay
        val rawC = if (totalFeed > 0.4f) (feedClinker / totalFeed) * 100f else s.cClinkerPct
        val rawG = if (totalFeed > 0.4f) (feedGypsum / totalFeed) * 100f else s.cGypsumPct
        val rawA = if (totalFeed > 0.4f) (100f - rawC - rawG).coerceAtLeast(0f) else s.cAdditivesPct

        val mixRate = (0.72f * dt).coerceAtMost(1f)
        val pctC = s.cClinkerPct + (rawC - s.cClinkerPct) * mixRate
        val pctG = s.cGypsumPct + (rawG - s.cGypsumPct) * mixRate
        val pctA = (100f - pctC - pctG).coerceIn(0f, 100f)

        // Mill load & temperature
        val targetLoad = if (millActive) ((totalFeed / 17f) * 100f * (1.25f - s.cSeparatorSpeed / 300f)).coerceIn(0f, 115f) else 0f
        val load = s.cMillLoad + (targetLoad - s.cMillLoad) * 0.9f * dt

        val tempTarget = if (millActive) 40f + load * 0.62f - s.cVentValve * 0.28f else 30f
        val dTemp = (tempTarget - s.cMillTemp) * 0.36f + (if (hasHeat) 3.8f else 0f)
        val millTemp = (s.cMillTemp + dTemp * dt).coerceIn(22f, 132f)

        // Lab quality check! Overfeeding ANY component ruins cement analysis!
        val cOk = pctC in 77f..87f
        val gOk = pctG in 3.8f..8.5f
        val aOk = pctA in 8.5f..15.5f
        val tempOk = millTemp <= 104f
        val loadOk = load in 25f..88f
        val analysisOk = cOk && gOk && aOk
        val isInSpec = analysisOk && tempOk && loadOk && millActive

        val analysisLabel = when {
            !millActive -> "СТОП"
            !cOk || !gOk || !aOk -> {
                if (pctC < 72f || pctC > 91f || pctG < 2.2f || pctG > 11.5f || pctA > 20f) "БРАК"
                else "ОТКЛ."
            }
            else -> "ГОСТ"
        }

        val outRate = if (millActive) (totalFeed * 0.048f * (0.65f + s.cSeparatorSpeed / 220f)) else 0f
        val credit = when {
            analysisLabel == "ГОСТ" && tempOk -> outRate * dt
            analysisLabel == "ОТКЛ." -> outRate * 0.45f * dt
            else -> outRate * 0.08f * dt
        }
        val silo = (s.cSiloLevel + outRate * 1.4f * dt) % 100f

        var integrity = s.integrity
        var failReason: String? = null
        if (millTemp >= 116f) {
            integrity = (integrity - 4.5f * dt).coerceAtLeast(0f)
            if (integrity <= 0f) failReason = "Перегрев подшипников мельницы ШМ-1 (${millTemp.toInt()}°C)"
        } else if (load >= 98f && millActive) {
            integrity = (integrity - 3.6f * dt).coerceAtLeast(0f)
            if (integrity <= 0f) failReason = "Завал и перегрузка цементной мельницы ШМ-1"
        } else if (analysisLabel == "БРАК" && millActive) {
            integrity = (integrity - 1.5f * dt).coerceAtLeast(0f)
            if (integrity <= 0f) failReason = "Выпуск бракованного цемента (К:${pctC.toInt()}% Г:${pctG.toInt()}% Д:${pctA.toInt()}%)"
        } else if (isInSpec && integrity < 100f && s.activeFaults.isEmpty()) {
            integrity = (integrity + 0.35f * dt).coerceAtMost(100f)
        }

        val (faults, resolved, cleared) = updateTimedFaults(s.activeFaults, dt, onLog) { f, rem ->
            when (f.code) {
                "MILL_OVERHEAT" -> rem <= 0f || (millTemp < 86f && s.cVentValve >= 65f)
                "LOW_CLINKER" -> rem <= 0f || hClinker > 55f
                else -> false
            }
        }

        return s.copy(
            cHopperClinker = hClinker,
            cHopperGypsum = hGypsum,
            cHopperAdditives = hAdd,
            cFeederGypsum = effGypsum,
            cMillLoad = load,
            cMillTemp = millTemp,
            cClinkerPct = pctC,
            cGypsumPct = pctG,
            cAdditivesPct = pctA,
            cAnalysisLabel = analysisLabel,
            cSiloLevel = silo,
            cOutputRate = outRate,
            delivered = s.delivered + credit,
            score = s.score + if (isInSpec) (credit * 16f).toInt() else 0 + resolved * 50,
            integrity = integrity,
            isInSpec = isInSpec,
            statusBadgeText = analysisLabel,
            failureReason = failReason ?: s.failureReason,
            activeFaults = faults,
            faultsResolved = s.faultsResolved + resolved,
            alarmLog = if (cleared) markClearedLog(s.alarmLog, faults) else s.alarmLog,
            metric1 = pctC,
            metric2 = millTemp,
            metric3 = load,
        )
    }

    private fun stepBoiler(
        s: MultiPlantState,
        dt: Float,
        onLog: (AlarmSeverity, String, String) -> Unit,
    ): MultiPlantState {
        val hasOverP = s.activeFaults.any { it.code == "DRUM_OVERP" }
        val hasTempSurge = s.activeFaults.any { it.code == "STEAM_SURGE" }

        val fuelEff = if (s.bBurnerTripped) 0f else s.bFuelValve
        val combustionQuality = (1f - abs(s.bAirDamper - fuelEff) / 140f).coerceIn(0.4f, 1.05f)
        val heatIn = (fuelEff / 100f) * combustionQuality

        val feedFlow = if (s.bFeedPumpOn && !s.bFeedPumpTripped) (s.bFeedPumpSpeed / 100f) * 14f else 0f
        val steamOut = (s.bSteamValve / 100f) * sqrt(max(0.2f, s.bSteamPressure / 40f)) * 11f
        val reliefOut = (s.bReliefValve / 100f) * max(0f, s.bSteamPressure - 15f) * 0.4f

        val drumLvl = (s.bDrumLevel + (feedFlow - steamOut - reliefOut * 0.8f) * 0.65f * dt).coerceIn(0f, 100f)
        val thermalMass = (0.5f + drumLvl / 100f).coerceIn(0.5f, 1.4f)

        val tempTarget = 120f + heatIn * 490f / thermalMass + (if (hasTempSurge) 75f else 0f) - (feedFlow * 4.5f)
        val steamTemp = (s.bSteamTemp + (tempTarget - s.bSteamTemp) * 0.42f * dt).coerceIn(90f, 560f)

        val pTarget = 10f + (steamTemp - 100f) * 0.118f + (if (hasOverP) 16f else 0f) - steamOut * 0.85f - reliefOut * 2.2f
        val steamP = (s.bSteamPressure + (pTarget - s.bSteamPressure) * 0.52f * dt).coerceIn(2f, 74f)

        val rpmTarget = ((s.bSteamValve / 100f) * (steamP / 40f) * 4400f).coerceIn(0f, 3800f)
        val rpm = s.bTurbineRpm + (rpmTarget - s.bTurbineRpm) * 0.8f * dt
        val powerMw = ((rpm / 3000f) * (steamTemp / 415f) * (s.bSteamValve / 65f) * 44f).coerceIn(0f, 75f)
        val condLvl = (s.bCondenserLevel + (steamOut - feedFlow) * 0.35f * dt).coerceIn(15f, 95f)

        val isInSpec = drumLvl in 30f..82f && steamTemp in 360f..470f && steamP in 32f..54f && rpm in 2750f..3250f && !s.bBurnerTripped
        val credit = (powerMw / 80f) * (if (isInSpec) 1.0f else 0.35f) * dt

        var integrity = s.integrity
        var failReason: String? = null
        if (steamP >= 62f) {
            integrity = (integrity - 4.8f * dt).coerceAtLeast(0f)
            if (integrity <= 0f) failReason = "Разрыв барабана КБ-1: критическое давление (${steamP.toInt()} бар)"
        } else if (steamTemp >= 510f) {
            integrity = (integrity - 4.2f * dt).coerceAtLeast(0f)
            if (integrity <= 0f) failReason = "Прогар пароперегревателя (${steamTemp.toInt()}°C)"
        } else if (drumLvl < 16f) {
            integrity = (integrity - 4.6f * dt).coerceAtLeast(0f)
            if (integrity <= 0f) failReason = "Упуск уровня воды в барабане КБ-1"
        } else if (rpm >= 3550f) {
            integrity = (integrity - 4.0f * dt).coerceAtLeast(0f)
            if (integrity <= 0f) failReason = "Разнос турбины ТГ-1 (${rpm.toInt()} об/мин)"
        } else if (isInSpec && integrity < 100f && s.activeFaults.isEmpty()) {
            integrity = (integrity + 0.35f * dt).coerceAtMost(100f)
        }

        val (faults, resolved, cleared) = updateTimedFaults(s.activeFaults, dt, onLog) { f, rem ->
            when (f.code) {
                "DRUM_OVERP" -> rem <= 0f || steamP < 48f
                "STEAM_SURGE" -> rem <= 0f || steamTemp < 435f
                else -> false
            }
        }

        return s.copy(
            bDrumLevel = drumLvl,
            bSteamTemp = steamTemp,
            bSteamPressure = steamP,
            bTurbineRpm = rpm,
            bPowerMw = powerMw,
            bCondenserLevel = condLvl,
            delivered = s.delivered + credit,
            score = s.score + if (isInSpec) (credit * 15f).toInt() else 0 + resolved * 55,
            integrity = integrity,
            isInSpec = isInSpec,
            statusBadgeText = if (steamP >= 60f || steamTemp >= 500f || drumLvl < 20f) "АВАРИЯ" else if (isInSpec) "НОРМА" else "ОТКЛ.",
            failureReason = failReason ?: s.failureReason,
            activeFaults = faults,
            faultsResolved = s.faultsResolved + resolved,
            alarmLog = if (cleared) markClearedLog(s.alarmLog, faults) else s.alarmLog,
            metric1 = steamTemp,
            metric2 = steamP,
            metric3 = drumLvl,
        )
    }

    private fun stepWater(
        s: MultiPlantState,
        dt: Float,
        onLog: (AlarmSeverity, String, String) -> Unit,
    ): MultiPlantState {
        val hasChlorSurge = s.activeFaults.any { it.code == "CHLOR_SURGE" }
        val hasNetDrop = s.activeFaults.any { it.code == "NET_DROP" }

        val p1 = if (s.wPump1On && !s.wPump1Tripped) (s.wPump1Speed / 100f) * 9.5f else 0f
        val p2 = if (s.wPump2On) (s.wPump2Speed / 100f) * 9.5f else 0f
        val intakeFlow = p1 + p2

        // Filter clogging grows with flow, clears rapidly when backwash opens
        val backwashFlow = (s.wBackwashValve / 100f) * 16f
        val filterRate = intakeFlow * (1f - s.wFilterClog / 135f) * 0.92f
        val dClog = (intakeFlow * 0.14f) - (if (s.wBackwashValve > 15f) s.wBackwashValve * 0.18f else 0f)
        val filterClog = (s.wFilterClog + dClog * dt).coerceIn(4f, 100f)

        val intakeLvl = (s.wIntakeLevel + (10.5f - intakeFlow) * 0.4f * dt).coerceIn(5f, 100f)
        val netDemand = (s.wNetworkValve / 100f) * 10.5f
        val clearLvl = (s.wClearTankLevel + (filterRate - netDemand - backwashFlow * 0.25f) * 0.5f * dt).coerceIn(0f, 100f)

        val targetP = ((clearLvl / 60f) * 1.4f + (s.wNetworkValve / 100f) * 4.4f - (if (hasNetDrop) 1.6f else 0f)).coerceIn(0.4f, 7.5f)
        val netP = s.wNetworkPressure + (targetP - s.wNetworkPressure) * 0.9f * dt

        val chlorTarget = ((s.wChlorineValve / 100f) * 1.5f * (if (hasChlorSurge) 1.9f else 1f)) / max(0.4f, filterRate / 6.5f)
        val chlor = (s.wChlorineMgL + (chlorTarget - s.wChlorineMgL) * 0.65f * dt).coerceIn(0f, 3.2f)
        val turbidity = (0.3f + (filterClog / 100f) * 3.8f + (if (s.wBackwashValve > 15f) 0.5f else 0f)).coerceIn(0.2f, 5.0f)

        val isInSpec = netP in 3.0f..5.6f && chlor in 0.35f..1.25f && turbidity <= 2.2f && clearLvl in 22f..92f
        val credit = netDemand * 0.055f * (if (isInSpec) 1.0f else 0.42f) * dt

        var integrity = s.integrity
        var failReason: String? = null
        if (filterClog >= 94f) {
            integrity = (integrity - 3.6f * dt).coerceAtLeast(0f)
            if (integrity <= 0f) failReason = "Закупорка скорого фильтра Ф-101 (откройте промывку)"
        } else if (chlor >= 2.1f) {
            integrity = (integrity - 3.5f * dt).coerceAtLeast(0f)
            if (integrity <= 0f) failReason = "Превышение хлора в питьевой воде (${String.format("%.2f", chlor)} мг/л)"
        } else if (clearLvl < 10f) {
            integrity = (integrity - 3.0f * dt).coerceAtLeast(0f)
            if (integrity <= 0f) failReason = "Опорожнение резервуара чистой воды РЧВ-1"
        } else if (isInSpec && integrity < 100f && s.activeFaults.isEmpty()) {
            integrity = (integrity + 0.35f * dt).coerceAtMost(100f)
        }

        val (faults, resolved, cleared) = updateTimedFaults(s.activeFaults, dt, onLog) { f, rem ->
            when (f.code) {
                "FILTER_CLOG" -> filterClog < 35f
                "CHLOR_SURGE" -> rem <= 0f || chlor < 1.15f
                "NET_DROP" -> rem <= 0f || netP > 3.6f
                else -> false
            }
        }

        return s.copy(
            wIntakeLevel = intakeLvl,
            wFilterClog = filterClog,
            wClearTankLevel = clearLvl,
            wNetworkPressure = netP,
            wChlorineMgL = chlor,
            wTurbidity = turbidity,
            delivered = s.delivered + credit,
            score = s.score + if (isInSpec) (credit * 14f).toInt() else 0 + resolved * 45,
            integrity = integrity,
            isInSpec = isInSpec,
            statusBadgeText = if (chlor >= 1.8f || filterClog >= 86f) "АВАРИЯ" else if (isInSpec) "НОРМА" else "ОТКЛ.",
            failureReason = failReason ?: s.failureReason,
            activeFaults = faults,
            faultsResolved = s.faultsResolved + resolved,
            alarmLog = if (cleared) markClearedLog(s.alarmLog, faults) else s.alarmLog,
            metric1 = netP,
            metric2 = chlor,
            metric3 = clearLvl,
        )
    }

    private fun updateTimedFaults(
        active: List<GenericFault>,
        dt: Float,
        onLog: (AlarmSeverity, String, String) -> Unit,
        checkResolved: (GenericFault, Float) -> Boolean,
    ): Triple<List<GenericFault>, Int, Boolean> {
        val kept = mutableListOf<GenericFault>()
        var resolved = 0
        var clearedAny = false
        for (f in active) {
            val rem = max(0f, f.remainingSec - dt)
            if (!f.requiresManualFix && checkResolved(f, rem)) {
                resolved++
                clearedAny = true
                onLog(AlarmSeverity.INFO, f.targetTag, "Сбой устранён: ${f.title}")
            } else {
                kept.add(f.copy(remainingSec = rem))
            }
        }
        return Triple(kept, resolved, clearedAny)
    }

    private fun markClearedLog(log: List<AlarmEntry>, remainingFaults: List<GenericFault>): List<AlarmEntry> {
        val activeTags = remainingFaults.map { it.targetTag }.toSet()
        return log.map {
            if (it.severity != AlarmSeverity.INFO && !it.cleared && it.tag !in activeTags) {
                it.copy(cleared = true)
            } else it
        }
    }

    fun injectFault(
        plant: PlantId,
        s: MultiPlantState,
        nextId: () -> Long,
        onLog: (AlarmSeverity, String, String) -> Unit,
    ): MultiPlantState {
        val existing = s.activeFaults.map { it.code }.toSet()
        val candidates = when (plant) {
            PlantId.DOSING_02 -> listOf(
                GenericFault(nextId(), "PUMP_A_TRIP", "Отказ насоса Н-А", "Сбросьте защиту насоса Н-А на панели", "p_a", "Н-А", AlarmSeverity.CRITICAL, 999f, 999f, requiresManualFix = true),
                GenericFault(nextId(), "VALVE_B_JAM", "Клин задвижки V-Б", "Нажмите «Расклинить» 3 раза на V-Б", "v_b", "V-Б", AlarmSeverity.WARNING, 999f, 999f, requiresManualFix = true, fixRequired = 3),
                GenericFault(nextId(), "RATIO_SURGE", "Скачок подачи линии А", "Прикройте V-А или снизьте обороты Н-А", "v_a", "V-А", AlarmSeverity.CRITICAL, 22f, 22f),
                GenericFault(nextId(), "MIX_OVERHEAT", "Перегрев мешалки С-201", "Снизьте подачу и поднимите обороты мешалки", "agit", "М-201", AlarmSeverity.CRITICAL, 22f, 22f),
            )
            PlantId.CEMENT_03 -> listOf(
                GenericFault(nextId(), "GYP_JAM", "Клин дозатора гипса Д-2", "Нажмите «Расклинить» 3 раза на Д-2", "f_gypsum", "Д-2", AlarmSeverity.WARNING, 999f, 999f, requiresManualFix = true, fixRequired = 3),
                GenericFault(nextId(), "MILL_TRIP", "Перегрузка мельницы ШМ-1", "Сбросьте защиту привода ШМ-1", "mill", "ШМ-1", AlarmSeverity.CRITICAL, 999f, 999f, requiresManualFix = true),
                GenericFault(nextId(), "MILL_OVERHEAT", "Перегрев подшипников ШМ-1", "Откройте аспирацию АСП и снизьте подачу", "vent", "АСП", AlarmSeverity.CRITICAL, 22f, 22f),
                GenericFault(nextId(), "LOW_CLINKER", "Просадка бункера клинкера", "Увеличьте загрузку бункеров ПИТ", "c_refill", "ПИТ", AlarmSeverity.WARNING, 22f, 22f),
            )
            PlantId.BOILER_04 -> listOf(
                GenericFault(nextId(), "FPUMP_TRIP", "Отказ питательного насоса НП-1", "Сбросьте защиту НП-1, следите за барабаном", "b_pump", "НП-1", AlarmSeverity.CRITICAL, 999f, 999f, requiresManualFix = true),
                GenericFault(nextId(), "BURNER_TRIP", "Погасание горелки Г-101", "Выполните розжиг (Сброс) на панели Г-101", "fuel", "Г-101", AlarmSeverity.CRITICAL, 999f, 999f, requiresManualFix = true),
                GenericFault(nextId(), "DRUM_OVERP", "Скачок давления в КБ-1", "Откройте сбросной клапан V-СБР", "b_relief", "V-СБР", AlarmSeverity.CRITICAL, 22f, 22f),
                GenericFault(nextId(), "STEAM_SURGE", "Перегрев острого пара", "Уменьшите топливо Г-101 и усильте подпитку", "fuel", "Г-101", AlarmSeverity.CRITICAL, 22f, 22f),
            )
            PlantId.WATER_05 -> listOf(
                GenericFault(nextId(), "WP1_TRIP", "Отказ насоса подъёма Н-1", "Включите резервный Н-2 и сбросьте Н-1", "w_p1", "Н-1", AlarmSeverity.CRITICAL, 999f, 999f, requiresManualFix = true),
                GenericFault(nextId(), "FILTER_CLOG", "Загрязнение фильтра Ф-101", "Откройте промывку ПРОМ до снижения <35%", "w_back", "ПРОМ", AlarmSeverity.WARNING, 999f, 999f),
                GenericFault(nextId(), "CHLOR_SURGE", "Передозировка хлора ХЛ-1", "Прикройте дозатор ХЛ-1 немедленно", "w_chlor", "ХЛ-1", AlarmSeverity.CRITICAL, 22f, 22f),
                GenericFault(nextId(), "NET_DROP", "Падение давления в сети", "Откройте V-СЕТЬ и подключите насос Н-2", "w_net", "V-СЕТЬ", AlarmSeverity.CRITICAL, 22f, 22f),
            )
            PlantId.TEPLO_01 -> emptyList()
        }.filter { it.code !in existing }

        if (candidates.isEmpty()) return s
        val picked = candidates[Random.nextInt(candidates.size)]
        onLog(picked.severity, picked.targetTag, "${picked.title} — ${picked.hint}")

        var upd = s.copy(
            activeFaults = s.activeFaults + picked,
            alarmsTriggered = s.alarmsTriggered + 1,
        )
        when (picked.code) {
            "PUMP_A_TRIP" -> upd = upd.copy(dPumpATripped = true, dPumpAOn = false)
            "VALVE_B_JAM" -> upd = upd.copy(dValveBJamAt = 15f, dValveB = 15f)
            "GYP_JAM" -> upd = upd.copy(cFeederGypsumJamAt = 4f, cFeederGypsum = 4f)
            "MILL_TRIP" -> upd = upd.copy(cMillTripped = true, cMillOn = false)
            "FPUMP_TRIP" -> upd = upd.copy(bFeedPumpTripped = true, bFeedPumpOn = false)
            "BURNER_TRIP" -> upd = upd.copy(bBurnerTripped = true)
            "WP1_TRIP" -> upd = upd.copy(wPump1Tripped = true, wPump1On = false)
            "FILTER_CLOG" -> upd = upd.copy(wFilterClog = upd.wFilterClog.coerceAtLeast(80f))
            else -> Unit
        }
        return upd
    }

    fun applyControlValue(plant: PlantId, s: MultiPlantState, id: String, value: Float): MultiPlantState {
        val v = value.coerceIn(0f, 100f)
        return when (plant) {
            PlantId.DOSING_02 -> when (id) {
                "p_a" -> s.copy(dPumpASpeed = v)
                "v_a" -> s.copy(dValveA = v)
                "p_b" -> s.copy(dPumpBSpeed = v)
                "v_b" -> if (s.dValveBJamAt != null) s else s.copy(dValveB = v)
                "agit" -> s.copy(dAgitatorSpeed = v)
                "v_out" -> s.copy(dValveOut = v)
                "ref_a" -> s.copy(dRefillA = v > 50f)
                "ref_b" -> s.copy(dRefillB = v > 50f)
                else -> s
            }
            PlantId.CEMENT_03 -> when (id) {
                "f_clinker" -> s.copy(cFeederClinker = v)
                "f_gypsum" -> if (s.cFeederGypsumJamAt != null) s else s.copy(cFeederGypsum = v)
                "f_add" -> s.copy(cFeederAdditives = v)
                "sep" -> s.copy(cSeparatorSpeed = v)
                "vent" -> s.copy(cVentValve = v)
                "c_refill" -> s.copy(cRefillValve = v)
                else -> s
            }
            PlantId.BOILER_04 -> when (id) {
                "fuel" -> s.copy(bFuelValve = v)
                "air" -> s.copy(bAirDamper = v)
                "b_pump" -> s.copy(bFeedPumpSpeed = v)
                "b_steam" -> s.copy(bSteamValve = v)
                "b_relief" -> s.copy(bReliefValve = v)
                else -> s
            }
            PlantId.WATER_05 -> when (id) {
                "w_p1" -> s.copy(wPump1Speed = v)
                "w_p2" -> s.copy(wPump2Speed = v)
                "w_chlor" -> s.copy(wChlorineValve = v)
                "w_back" -> s.copy(wBackwashValve = v)
                "w_net" -> s.copy(wNetworkValve = v)
                else -> s
            }
            PlantId.TEPLO_01 -> s
        }
    }

    fun toggleControl(plant: PlantId, s: MultiPlantState, id: String): MultiPlantState = when (plant) {
        PlantId.DOSING_02 -> when (id) {
            "p_a" -> if (s.dPumpATripped) s else s.copy(dPumpAOn = !s.dPumpAOn)
            "p_b" -> if (s.dPumpBTripped) s else s.copy(dPumpBOn = !s.dPumpBOn)
            "v_out" -> s.copy(dPumpOutOn = !s.dPumpOutOn)
            "ref_a" -> s.copy(dRefillA = !s.dRefillA)
            "ref_b" -> s.copy(dRefillB = !s.dRefillB)
            else -> s
        }
        PlantId.CEMENT_03 -> when (id) {
            "mill" -> if (s.cMillTripped) s else s.copy(cMillOn = !s.cMillOn)
            else -> s
        }
        PlantId.BOILER_04 -> when (id) {
            "b_pump" -> if (s.bFeedPumpTripped) s else s.copy(bFeedPumpOn = !s.bFeedPumpOn)
            else -> s
        }
        PlantId.WATER_05 -> when (id) {
            "w_p1" -> if (s.wPump1Tripped) s else s.copy(wPump1On = !s.wPump1On)
            "w_p2" -> s.copy(wPump2On = !s.wPump2On)
            else -> s
        }
        PlantId.TEPLO_01 -> s
    }

    fun fixFault(
        s: MultiPlantState,
        faultId: Long,
        onLog: (AlarmSeverity, String, String) -> Unit,
    ): Pair<MultiPlantState, Boolean> {
        val f = s.activeFaults.firstOrNull { it.id == faultId } ?: return s to false
        val nextProg = f.fixProgress + 1
        if (nextProg < f.fixRequired) {
            return s.copy(
                activeFaults = s.activeFaults.map {
                    if (it.id == faultId) it.copy(fixProgress = nextProg, acknowledged = true) else it
                },
            ) to false
        }
        val remaining = s.activeFaults.filterNot { it.id == faultId }
        onLog(AlarmSeverity.INFO, f.targetTag, "Неисправность устранена: ${f.title}")
        var upd = s.copy(
            activeFaults = remaining,
            faultsResolved = s.faultsResolved + 1,
            score = s.score + 60,
            alarmLog = markClearedLog(s.alarmLog, remaining),
        )
        when (f.code) {
            "PUMP_A_TRIP" -> upd = upd.copy(dPumpATripped = false, dPumpAOn = true)
            "VALVE_B_JAM" -> upd = upd.copy(dValveBJamAt = null, dValveB = 52f)
            "GYP_JAM" -> upd = upd.copy(cFeederGypsumJamAt = null, cFeederGypsum = 24f)
            "MILL_TRIP" -> upd = upd.copy(cMillTripped = false, cMillOn = true)
            "FPUMP_TRIP" -> upd = upd.copy(bFeedPumpTripped = false, bFeedPumpOn = true)
            "BURNER_TRIP" -> upd = upd.copy(bBurnerTripped = false, bFuelValve = 60f)
            "WP1_TRIP" -> upd = upd.copy(wPump1Tripped = false, wPump1On = true)
            else -> Unit
        }
        return upd to true
    }

    fun emergencyShutdown(plant: PlantId, s: MultiPlantState): MultiPlantState = when (plant) {
        PlantId.DOSING_02 -> s.copy(dPumpAOn = false, dPumpBOn = false, dValveA = 0f, dValveB = if (s.dValveBJamAt == null) 0f else s.dValveB, dValveOut = 0f, dAgitatorSpeed = 100f)
        PlantId.CEMENT_03 -> s.copy(cFeederClinker = 0f, cFeederGypsum = if (s.cFeederGypsumJamAt == null) 0f else s.cFeederGypsum, cFeederAdditives = 0f, cMillOn = false, cVentValve = 100f)
        PlantId.BOILER_04 -> s.copy(bFuelValve = 0f, bSteamValve = 0f, bReliefValve = 100f, bAirDamper = 100f)
        PlantId.WATER_05 -> s.copy(wPump1On = false, wPump2On = false, wChlorineValve = 0f, wNetworkValve = 0f)
        PlantId.TEPLO_01 -> s
    }

    fun controlsFor(plant: PlantId, s: MultiPlantState): List<GenericControlUi> = when (plant) {
        PlantId.DOSING_02 -> listOf(
            GenericControlUi("p_a", "Н-А", "Насос линии А", s.dPumpASpeed, if (s.dPumpATripped) "ОТК" else if (s.dPumpAOn) "${s.dPumpASpeed.toInt()}%" else "СТОП", "Поток А: ${String.format("%.1f", s.dFlowA)} м³/ч", true, s.dPumpAOn, s.dPumpATripped, faultActionLabel = if (s.dPumpATripped) "СБРОСИТЬ Н-А" else null, isAccentGreen = s.dPumpAOn && !s.dPumpATripped),
            GenericControlUi("v_a", "V-А", "Клапан линии А", s.dValveA, "${s.dValveA.toInt()}%", "Доля А: ${s.dRatioAPct.toInt()}% (цель 56–70%)"),
            GenericControlUi("p_b", "Н-Б", "Насос линии Б", s.dPumpBSpeed, if (s.dPumpBOn) "${s.dPumpBSpeed.toInt()}%" else "СТОП", "Поток Б: ${String.format("%.1f", s.dFlowB)} м³/ч", true, s.dPumpBOn, isAccentGreen = s.dPumpBOn),
            GenericControlUi("v_b", "V-Б", "Клапан линии Б", s.dValveB, if (s.dValveBJamAt != null) "КЛИН" else "${s.dValveB.toInt()}%", "Доля Б: ${(100 - s.dRatioAPct).toInt()}%", isFaulted = s.dValveBJamAt != null, faultActionLabel = if (s.dValveBJamAt != null) "РАСКЛИНИТЬ V-Б" else null),
            GenericControlUi("agit", "М-201", "Мешалка С-201", s.dAgitatorSpeed, "${s.dAgitatorSpeed.toInt()}%", "T смеси: ${s.dMixerTemp.toInt()}°C (32–64°C)", isAccentAmber = s.dMixerTemp > 60f),
            GenericControlUi("v_out", "Н-203", "Выход продукции", s.dValveOut, if (s.dPumpOutOn) "${s.dValveOut.toInt()}%" else "СТОП", "Слив: ${String.format("%.1f", s.dFlowOut)} м³/ч", true, s.dPumpOutOn, isAccentGreen = s.dPumpOutOn),
            GenericControlUi("ref_a", "ПИТ-А", "Подпитка бака А", if (s.dRefillA) 100f else 0f, if (s.dRefillA) "ВКЛ" else "ВЫКЛ", "Уровень А: ${s.dTankA.toInt()}%", true, s.dRefillA),
            GenericControlUi("ref_b", "ПИТ-Б", "Подпитка бака Б", if (s.dRefillB) 100f else 0f, if (s.dRefillB) "ВКЛ" else "ВЫКЛ", "Уровень Б: ${s.dTankB.toInt()}%", true, s.dRefillB),
        )
        PlantId.CEMENT_03 -> listOf(
            GenericControlUi("f_clinker", "Д-1", "Дозатор клинкера", s.cFeederClinker, "${s.cFeederClinker.toInt()}%", "Анализ: ${s.cClinkerPct.toInt()}% (ГОСТ 77–87%)", isWarning = s.cClinkerPct !in 77f..87f),
            GenericControlUi("f_gypsum", "Д-2", "Дозатор гипса", s.cFeederGypsum, if (s.cFeederGypsumJamAt != null) "КЛИН" else "${s.cFeederGypsum.toInt()}%", "Анализ: ${String.format("%.1f", s.cGypsumPct)}% (ГОСТ 4–8.5%)", isFaulted = s.cFeederGypsumJamAt != null, isWarning = s.cGypsumPct !in 3.8f..8.5f, faultActionLabel = if (s.cFeederGypsumJamAt != null) "РАСКЛИНИТЬ Д-2" else null),
            GenericControlUi("f_add", "Д-3", "Дозатор добавок (шлак)", s.cFeederAdditives, "${s.cFeederAdditives.toInt()}%", "Анализ: ${s.cAdditivesPct.toInt()}% (ГОСТ 8.5–15.5%)", isWarning = s.cAdditivesPct !in 8.5f..15.5f),
            GenericControlUi("mill", "ШМ-1", "Привод мельницы", if (s.cMillOn) 100f else 0f, if (s.cMillTripped) "ОТК" else if (s.cMillOn) "РАБ" else "СТОП", "Загрузка: ${s.cMillLoad.toInt()}% • ${s.cMillTemp.toInt()}°C", true, s.cMillOn, s.cMillTripped, faultActionLabel = if (s.cMillTripped) "СБРОСИТЬ ШМ-1" else null, isAccentGreen = s.cMillOn && !s.cMillTripped),
            GenericControlUi("sep", "СП-1", "Сепаратор помола", s.cSeparatorSpeed, "${s.cSeparatorSpeed.toInt()}%", "Тонкость и отвод в силос"),
            GenericControlUi("vent", "АСП", "Аспирация / охлажд.", s.cVentValve, "${s.cVentValve.toInt()}%", "Охлаждение ШМ-1 (${s.cMillTemp.toInt()}°C)", isAccentAmber = s.cMillTemp > 96f),
            GenericControlUi("c_refill", "ПИТ", "Конвейер загрузки", s.cRefillValve, "${s.cRefillValve.toInt()}%", "Бункер Кл: ${s.cHopperClinker.toInt()}%"),
        )
        PlantId.BOILER_04 -> listOf(
            GenericControlUi("fuel", "Г-101", "Клапан топлива горелки", s.bFuelValve, if (s.bBurnerTripped) "ОТК" else "${s.bFuelValve.toInt()}%", "T пара: ${s.bSteamTemp.toInt()}°C (360–470°C)", isFaulted = s.bBurnerTripped, faultActionLabel = if (s.bBurnerTripped) "РОЗЖИГ Г-101" else null, isAccentAmber = !s.bBurnerTripped && s.bFuelValve > 10f),
            GenericControlUi("air", "В-101", "Дутьевой воздух", s.bAirDamper, "${s.bAirDamper.toInt()}%", "Держите близко к подаче Г-101"),
            GenericControlUi("b_pump", "НП-1", "Питательный насос", s.bFeedPumpSpeed, if (s.bFeedPumpTripped) "ОТК" else if (s.bFeedPumpOn) "${s.bFeedPumpSpeed.toInt()}%" else "СТОП", "Уровень барабана: ${s.bDrumLevel.toInt()}%", true, s.bFeedPumpOn, s.bFeedPumpTripped, faultActionLabel = if (s.bFeedPumpTripped) "СБРОСИТЬ НП-1" else null, isAccentGreen = s.bFeedPumpOn && !s.bFeedPumpTripped),
            GenericControlUi("b_steam", "V-ПАР", "Задвижка на турбину", s.bSteamValve, "${s.bSteamValve.toInt()}%", "Обороты: ${s.bTurbineRpm.toInt()} • ${s.bPowerMw.toInt()} МВт"),
            GenericControlUi("b_relief", "V-СБР", "Предохр. сброс пара", s.bReliefValve, "${s.bReliefValve.toInt()}%", "Давление: ${s.bSteamPressure.toInt()} бар (32–54)", isAccentAmber = s.bReliefValve > 5f),
        )
        PlantId.WATER_05 -> listOf(
            GenericControlUi("w_p1", "Н-1", "Насос подъёма 1", s.wPump1Speed, if (s.wPump1Tripped) "ОТК" else if (s.wPump1On) "${s.wPump1Speed.toInt()}%" else "СТОП", "Основной подъём", true, s.wPump1On, s.wPump1Tripped, faultActionLabel = if (s.wPump1Tripped) "СБРОСИТЬ Н-1" else null, isAccentGreen = s.wPump1On && !s.wPump1Tripped),
            GenericControlUi("w_p2", "Н-2", "Насос подъёма 2 (резерв)", s.wPump2Speed, if (s.wPump2On) "${s.wPump2Speed.toInt()}%" else "СТОП", "Резервный насос", true, s.wPump2On, isAccentGreen = s.wPump2On),
            GenericControlUi("w_chlor", "ХЛ-1", "Дозатор хлора", s.wChlorineValve, "${s.wChlorineValve.toInt()}%", "Хлор: ${String.format("%.2f", s.wChlorineMgL)} мг/л (0.35–1.25)"),
            GenericControlUi("w_back", "ПРОМ", "Промывка фильтра Ф-101", s.wBackwashValve, "${s.wBackwashValve.toInt()}%", "Загрязнение: ${s.wFilterClog.toInt()}% (очист. <78%)", isWarning = s.wFilterClog > 75f, isAccentAmber = s.wBackwashValve > 10f),
            GenericControlUi("w_net", "V-СЕТЬ", "Подача в город", s.wNetworkValve, "${s.wNetworkValve.toInt()}%", "P сети: ${String.format("%.1f", s.wNetworkPressure)} бар (3.0–5.6)"),
        )
        PlantId.TEPLO_01 -> emptyList()
    }

    fun trendConfigsFor(plant: PlantId): List<TrendChartConfig> = when (plant) {
        PlantId.DOSING_02 -> listOf(
            TrendChartConfig("Доля реагента А", "%", "НОРМА: 56–70%", 20f, 100f, 56f, 70f),
            TrendChartConfig("Температура смеси С-201", "°C", "НОРМА: 32–64°C", 15f, 100f, 32f, 64f),
            TrendChartConfig("Уровень в смесителе", "%", "НОРМА: 22–88%", 0f, 100f, 22f, 88f),
        )
        PlantId.CEMENT_03 -> listOf(
            TrendChartConfig("Хим. анализ: Клинкер", "%", "ГОСТ: 77–87%", 55f, 100f, 77f, 87f),
            TrendChartConfig("Температура мельницы ШМ-1", "°C", "НОРМА: 45–104°C", 25f, 130f, 45f, 104f),
            TrendChartConfig("Загрузка мельницы", "%", "НОРМА: 25–88%", 0f, 115f, 25f, 88f),
        )
        PlantId.BOILER_04 -> listOf(
            TrendChartConfig("Температура пара", "°C", "НОРМА: 360–470°C", 200f, 560f, 360f, 470f),
            TrendChartConfig("Давление в барабане КБ-1", "бар", "НОРМА: 32–54 бар", 10f, 75f, 32f, 54f),
            TrendChartConfig("Уровень воды в барабане", "%", "НОРМА: 30–82%", 0f, 100f, 30f, 82f),
        )
        PlantId.WATER_05 -> listOf(
            TrendChartConfig("Давление в сети", "бар", "НОРМА: 3.0–5.6 бар", 0f, 7.5f, 3.0f, 5.6f),
            TrendChartConfig("Остаточный хлор", "мг/л", "НОРМА: 0.35–1.25", 0f, 2.8f, 0.35f, 1.25f),
            TrendChartConfig("Уровень РЧВ-1", "%", "НОРМА: 22–92%", 0f, 100f, 22f, 92f),
        )
        PlantId.TEPLO_01 -> emptyList()
    }
}
