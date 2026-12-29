package com.example.game

import androidx.compose.runtime.Immutable

enum class AppScreen { MENU, GAME }

enum class GameTab { SCADA, TRENDS, ALARMS }

enum class GamePhase { RUNNING, PAUSED, WON, FAILED }

enum class ControlMode { MANUAL, AUTO }

enum class EquipmentId(
    val tag: String,
    val title: String,
    val shortTitle: String,
) {
    V101("V-101", "Клапан подачи сырья", "Подача"),
    H101("Н-101", "Питательный насос", "Насос 1"),
    V102("V-102", "Регулирующая задвижка питания", "Питание"),
    HEATER("ТЭН-1", "Нагреватель реактора", "ТЭН"),
    H102("Н-102", "Насос охлаждения", "Насос 2"),
    V103("V-103", "Задвижка контура охлаждения", "Охлажд."),
    V104("V-104", "Выходная задвижка продукции", "Выход"),
    V105("V-105", "Аварийный сбросной клапан", "Сброс"),
}

enum class AlarmSeverity(val label: String, val priority: Int) {
    INFO("ИНФО", 0),
    WARNING("ВНИМ", 1),
    CRITICAL("АВАРИЯ", 2),
}

enum class FaultType(
    val title: String,
    val shortLabel: String,
    val description: String,
    val hint: String,
    val targetEquipment: EquipmentId,
    val severity: AlarmSeverity,
    val requiresManualAction: Boolean = false,
) {
    REACTOR_OVERHEAT(
        title = "Перегрев реактора Р-201",
        shortLabel = "ПЕРЕГРЕВ Р-201",
        description = "Экзотермический скачок температуры в аппарате Р-201",
        hint = "Уменьшите ТЭН-1, включите Н-102 и откройте V-103",
        targetEquipment = EquipmentId.V103,
        severity = AlarmSeverity.CRITICAL,
    ),
    PRESSURE_DROP(
        title = "Падение давления в системе",
        shortLabel = "ПАДЕНИЕ P-201",
        description = "Разгерметизация питательной линии или просадка напора",
        hint = "Прикройте V-104 и V-105, увеличьте обороты Н-101",
        targetEquipment = EquipmentId.H101,
        severity = AlarmSeverity.CRITICAL,
    ),
    OVERPRESSURE_SPIKE(
        title = "Скачок давления в Р-201",
        shortLabel = "ВЫСОКОЕ P-201",
        description = "Лавинообразное парообразование в зоне реакции",
        hint = "Откройте сбросной клапан V-105 и включите охлаждение",
        targetEquipment = EquipmentId.V105,
        severity = AlarmSeverity.CRITICAL,
    ),
    PUMP_TRIP(
        title = "Аварийный останов Н-101",
        shortLabel = "ОТКАЗ Н-101",
        description = "Сработала тепловая защита электродвигателя насоса Н-101",
        hint = "Сбросьте аварию на панели Н-101 и следите за L-201",
        targetEquipment = EquipmentId.H101,
        severity = AlarmSeverity.CRITICAL,
        requiresManualAction = true,
    ),
    VALVE_JAM(
        title = "Заклинивание задвижки V-103",
        shortLabel = "КЛИН V-103",
        description = "Привод задвижки охлаждения заклинило в прикрытом положении",
        hint = "Нажмите «Расклинить» (3 раза) для ручного срыва штока",
        targetEquipment = EquipmentId.V103,
        severity = AlarmSeverity.WARNING,
        requiresManualAction = true,
    ),
    FEED_SURGE(
        title = "Перелив сырьевого бака Т-101",
        shortLabel = "ПЕРЕЛИВ Т-101",
        description = "Скачок давления на входе в установку",
        hint = "Прикройте входной клапан V-101",
        targetEquipment = EquipmentId.V101,
        severity = AlarmSeverity.WARNING,
    ),
    COLD_SLUG(
        title = "Холодный поток сырья",
        shortLabel = "ПАДЕНИЕ T-201",
        description = "Резкое падение температуры поступающего сырья до 8°C",
        hint = "Увеличьте мощность ТЭН-1 и прикройте V-103",
        targetEquipment = EquipmentId.HEATER,
        severity = AlarmSeverity.WARNING,
    ),
}

@Immutable
data class ShiftScenario(
    val id: Int,
    val code: String,
    val name: String,
    val subtitle: String,
    val quotaM3: Float,
    val durationSec: Float,
    val firstFaultDelaySec: Float,
    val faultIntervalMinSec: Float,
    val faultIntervalMaxSec: Float,
    val difficultyTag: String,
    val allowedFaults: List<FaultType>,
)

@Immutable
data class ActiveFault(
    val id: Long,
    val type: FaultType,
    val startTimeSec: Float,
    val remainingSec: Float,
    val totalSec: Float,
    val acknowledged: Boolean = false,
    val fixProgress: Int = 0,
    val fixRequired: Int = 1,
)

@Immutable
data class AlarmEntry(
    val id: Long,
    val timeSec: Float,
    val severity: AlarmSeverity,
    val tag: String,
    val message: String,
    val acknowledged: Boolean = false,
    val cleared: Boolean = false,
)

@Immutable
data class TrendPoint(
    val timeSec: Float,
    val tempC: Float,
    val pressureBar: Float,
    val levelReactor: Float,
    val levelFeed: Float,
)

@Immutable
data class ProcessTargets(
    val tempMin: Float = 72f,
    val tempMax: Float = 98f,
    val tempWarnHigh: Float = 106f,
    val tempCritHigh: Float = 118f,
    val pressureMin: Float = 2.8f,
    val pressureMax: Float = 5.5f,
    val pressureWarnHigh: Float = 6.2f,
    val pressureCritHigh: Float = 7.5f,
    val levelReactorMin: Float = 25f,
    val levelReactorMax: Float = 88f,
    val levelFeedMax: Float = 92f,
)

@Immutable
data class ScadaState(
    // Tank & Reactor Telemetry
    val levelT101: Float = 64f,        // % (0..100)
    val levelR201: Float = 56f,        // % (0..100)
    val levelT301: Float = 12f,        // % (0..100)
    val tempR201: Float = 84f,         // °C
    val pressureP101: Float = 4.1f,    // bar (feed header)
    val pressureP201: Float = 4.0f,    // bar (reactor)
    val feedTempC: Float = 22f,        // °C

    // Live Trend Deltas (per second smoothed)
    val tempTrend: Float = 0f,
    val pressureTrend: Float = 0f,
    val levelT101Trend: Float = 0f,
    val levelR201Trend: Float = 0f,

    // Calculated Flow Rates (m³/h)
    val flowSupply: Float = 8.4f,
    val flowFeed: Float = 8.5f,
    val flowCoolant: Float = 5.6f,
    val flowProduct: Float = 7.8f,
    val flowRelief: Float = 0f,

    // Controls: Valves (0..100%)
    val valveV101: Float = 60f,
    val valveV102: Float = 68f,
    val valveV103: Float = 38f,
    val valveV104: Float = 65f,
    val valveV105: Float = 0f,

    // Controls: Pumps & Heater
    val pumpH101On: Boolean = true,
    val pumpH101Speed: Float = 72f,    // 0..100%
    val pumpH101Tripped: Boolean = false,
    val pumpH102On: Boolean = true,
    val pumpH102Speed: Float = 60f,    // 0..100%
    val heaterPower: Float = 52f,      // 0..100%

    // Auto-PID Modes
    val autoModes: Map<EquipmentId, ControlMode> = mapOf(
        EquipmentId.V101 to ControlMode.AUTO,
        EquipmentId.HEATER to ControlMode.MANUAL,
        EquipmentId.V103 to ControlMode.MANUAL,
        EquipmentId.H101 to ControlMode.MANUAL,
    ),

    // Fault flags
    val v103JammedAt: Float? = null,
    val activeFaults: List<ActiveFault> = emptyList(),
    val alarmLog: List<AlarmEntry> = emptyList(),
    val history: List<TrendPoint> = emptyList(),

    // Shift Progress & Scoring
    val elapsedSec: Float = 0f,
    val remainingSec: Float = 180f,
    val deliveredM3: Float = 0f,
    val totalDischargedM3: Float = 0f,
    val integrity: Float = 100f,
    val score: Int = 0,
    val batchesDispatched: Int = 0,
    val faultsResolved: Int = 0,
    val alarmsTriggered: Int = 0,
    val isInSpec: Boolean = true,
    val failureReason: String? = null,

    // UI selection
    val selectedEquipment: EquipmentId = EquipmentId.HEATER,
)

val SHIFT_SCENARIOS = listOf(
    ShiftScenario(
        id = 1,
        code = "СМЕНА-01",
        name = "Пуск линии",
        subtitle = "Освойте баланс температуры, давления и уровня",
        quotaM3 = 30f,
        durationSec = 210f,
        firstFaultDelaySec = 22f,
        faultIntervalMinSec = 28f,
        faultIntervalMaxSec = 38f,
        difficultyTag = "БАЗОВАЯ",
        allowedFaults = listOf(
            FaultType.REACTOR_OVERHEAT,
            FaultType.PRESSURE_DROP,
            FaultType.FEED_SURGE,
            FaultType.COLD_SLUG,
        ),
    ),
    ShiftScenario(
        id = 2,
        code = "СМЕНА-02",
        name = "Пиковая нагрузка",
        subtitle = "Повышенный план, отказы насоса и скачки пара",
        quotaM3 = 48f,
        durationSec = 220f,
        firstFaultDelaySec = 16f,
        faultIntervalMinSec = 20f,
        faultIntervalMaxSec = 28f,
        difficultyTag = "СРЕДНЯЯ",
        allowedFaults = listOf(
            FaultType.REACTOR_OVERHEAT,
            FaultType.PRESSURE_DROP,
            FaultType.OVERPRESSURE_SPIKE,
            FaultType.PUMP_TRIP,
            FaultType.FEED_SURGE,
            FaultType.COLD_SLUG,
        ),
    ),
    ShiftScenario(
        id = 3,
        code = "СМЕНА-03",
        name = "Аварийный режим",
        subtitle = "Заклинивание арматуры и каскадные нештатные ситуации",
        quotaM3 = 64f,
        durationSec = 240f,
        firstFaultDelaySec = 12f,
        faultIntervalMinSec = 16f,
        faultIntervalMaxSec = 23f,
        difficultyTag = "СЛОЖНАЯ",
        allowedFaults = FaultType.entries,
    ),
)

val PROCESS_TARGETS = ProcessTargets()
