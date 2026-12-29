package com.example.game

import androidx.compose.runtime.Immutable

enum class PlantId(
    val code: String,
    val title: String,
    val shortTitle: String,
    val subtitle: String,
    val complexityTag: String,
    val unitLabel: String,
    val baseQuota: Float,
    val baseDurationSec: Float,
) {
    TEPLO_01(
        code = "ТЕПЛО-01",
        title = "Реактор и теплообмен",
        shortTitle = "Теплообмен",
        subtitle = "Баланс температуры, давления и уровня в аппарате Р-201",
        complexityTag = "БАЗОВАЯ",
        unitLabel = "м³",
        baseQuota = 30f,
        baseDurationSec = 210f,
    ),
    DOSING_02(
        code = "ДОЗАЦИЯ-02",
        title = "Станция дозации А+Б",
        shortTitle = "Дозация",
        subtitle = "Две линии насосов, пропорции реагентов и мешалка С-201",
        complexityTag = "СРЕДНЯЯ",
        unitLabel = "м³",
        baseQuota = 38f,
        baseDurationSec = 220f,
    ),
    CEMENT_03(
        code = "ЦЕМЕНТ-03",
        title = "Цементная мельница ШМ-1",
        shortTitle = "Цемент",
        subtitle = "Дозировка клинкера, гипса и добавок с контролем хим. анализа",
        complexityTag = "СЛОЖНАЯ",
        unitLabel = "т",
        baseQuota = 42f,
        baseDurationSec = 235f,
    ),
    BOILER_04(
        code = "ТЭЦ-04",
        title = "Паровой котёл и турбина",
        shortTitle = "Паровой котёл",
        subtitle = "Уровень в барабане КБ-1, перегретый пар и выработка МВт",
        complexityTag = "ЭКСПЕРТ",
        unitLabel = "МВт·ч",
        baseQuota = 36f,
        baseDurationSec = 225f,
    ),
    WATER_05(
        code = "ВОДА-05",
        title = "Очистные сооружения",
        shortTitle = "Водоканал",
        subtitle = "Сдвоенные насосы, хлорирование и промывка скорого фильтра",
        complexityTag = "СРЕДНЯЯ",
        unitLabel = "м³",
        baseQuota = 40f,
        baseDurationSec = 220f,
    ),
    NEFT_06(
        code = "НЕФТЬ-06",
        title = "Ректификационная колонна",
        shortTitle = "Нефть К-1",
        subtitle = "Печь П-1, фракционирование, флегма и ПИД верха колонны",
        complexityTag = "ПИД",
        unitLabel = "м³",
        baseQuota = 40f,
        baseDurationSec = 225f,
    ),
    MILK_07(
        code = "МОЛОКО-07",
        title = "Пастеризация и розлив",
        shortTitle = "Пастеризатор",
        subtitle = "Точный ПИД температуры ПСТ-1, выдерживатель и возврат",
        complexityTag = "ПИД",
        unitLabel = "т",
        baseQuota = 38f,
        baseDurationSec = 215f,
    ),
    GAS_08(
        code = "ГАЗ-08",
        title = "Компрессорная станция КС-1",
        shortTitle = "Газопровод",
        subtitle = "ГПА, АВО газа, антипомпажный клапан и ПИД давления",
        complexityTag = "ПИД",
        unitLabel = "тыс.м³",
        baseQuota = 44f,
        baseDurationSec = 225f,
    ),
    GLASS_09(
        code = "СТЕКЛО-09",
        title = "Стекловаренная печь СП-1",
        shortTitle = "Стекловарение",
        subtitle = "Шихта, регенератор, расплав 1470°C и ПИД горелок",
        complexityTag = "ПИД",
        unitLabel = "т",
        baseQuota = 40f,
        baseDurationSec = 230f,
    ),
    PAPER_10(
        code = "БУМАГА-10",
        title = "Целлюлозная варка ВП-1",
        shortTitle = "Целлюлоза",
        subtitle = "Варочный котёл, щёлок, пар ВД и ПИД клапана нагрева",
        complexityTag = "ПИД",
        unitLabel = "т",
        baseQuota = 42f,
        baseDurationSec = 225f,
    ),
    METAL_11(
        code = "МЕТАЛЛ-11",
        title = "Доменная печь ДП-1",
        shortTitle = "Домна",
        subtitle = "Руда/кокс, воздухонагреватель, фурмы и ПИД дутья",
        complexityTag = "ПИД",
        unitLabel = "т",
        baseQuota = 46f,
        baseDurationSec = 235f,
    ),
    COLD_12(
        code = "ХОЛОД-12",
        title = "Аммиачная холодильная",
        shortTitle = "Холод. склад",
        subtitle = "Компрессор КМ-1, конденсатор, ТРВ и ПИД камеры −18°C",
        complexityTag = "ПИД",
        unitLabel = "Гкал",
        baseQuota = 36f,
        baseDurationSec = 215f,
    ),
    BREW_13(
        code = "ПИВО-13",
        title = "Варочный цех и ЦКТ-1",
        shortTitle = "Пивоварня",
        subtitle = "Сусловарочный котёл, охладитель и ПИД брожения ЦКТ",
        complexityTag = "ПИД",
        unitLabel = "гл",
        baseQuota = 40f,
        baseDurationSec = 220f,
    ),
    HVAC_14(
        code = "АЭРО-14",
        title = "Приточная вентиляция ОВК",
        shortTitle = "Климат ОВК",
        subtitle = "Калорифер, рекуператор, увлажнитель и ПИД притока",
        complexityTag = "ПИД",
        unitLabel = "тыс.м³",
        baseQuota = 42f,
        baseDurationSec = 215f,
    ),
    BIOGAS_15(
        code = "БИОГАЗ-15",
        title = "Метантенк и когенерация",
        shortTitle = "Биогаз",
        subtitle = "Ферментация 38°C, газгольдер CH₄, мини-ТЭЦ и ПИД тепла",
        complexityTag = "ПИД",
        unitLabel = "МВт·ч",
        baseQuota = 38f,
        baseDurationSec = 220f,
    );

    val isExtendedPidPlant: Boolean
        get() = ordinal >= NEFT_06.ordinal
}

enum class DifficultyTier(
    val id: Int,
    val label: String,
    val quotaMult: Float,
    val durationMult: Float,
    val firstFaultDelaySec: Float,
    val faultIntervalMinSec: Float,
    val faultIntervalMaxSec: Float,
) {
    EASY(
        id = 1,
        label = "ЛЁГКАЯ",
        quotaMult = 0.85f,
        durationMult = 1.15f,
        firstFaultDelaySec = 24f,
        faultIntervalMinSec = 28f,
        faultIntervalMaxSec = 40f,
    ),
    MEDIUM(
        id = 2,
        label = "СТАНДАРТ",
        quotaMult = 1.0f,
        durationMult = 1.0f,
        firstFaultDelaySec = 16f,
        faultIntervalMinSec = 20f,
        faultIntervalMaxSec = 30f,
    ),
    HARD(
        id = 3,
        label = "СЛОЖНАЯ",
        quotaMult = 1.2f,
        durationMult = 0.92f,
        firstFaultDelaySec = 11f,
        faultIntervalMinSec = 14f,
        faultIntervalMaxSec = 22f,
    ),
}

@Immutable
data class GenericControlUi(
    val id: String,
    val tag: String,
    val title: String,
    val value: Float,
    val valueLabel: String,
    val subLabel: String,
    val isToggleable: Boolean = false,
    val isOn: Boolean = true,
    val isFaulted: Boolean = false,
    val isWarning: Boolean = false,
    val faultActionLabel: String? = null,
    val isAccentAmber: Boolean = false,
    val isAccentGreen: Boolean = false,
)

@Immutable
data class GenericFault(
    val id: Long,
    val code: String,
    val title: String,
    val hint: String,
    val targetControlId: String,
    val targetTag: String,
    val severity: AlarmSeverity,
    val remainingSec: Float,
    val totalSec: Float,
    val acknowledged: Boolean = false,
    val requiresManualFix: Boolean = false,
    val fixProgress: Int = 0,
    val fixRequired: Int = 1,
)

@Immutable
data class TrendChartConfig(
    val title: String,
    val unit: String,
    val rangeLabel: String,
    val minVal: Float,
    val maxVal: Float,
    val bandMin: Float,
    val bandMax: Float,
)

@Immutable
data class MultiPlantState(
    // --- DOSING_02 ---
    val dTankA: Float = 74f,
    val dTankB: Float = 70f,
    val dMixerLevel: Float = 54f,
    val dProductTank: Float = 18f,
    val dPumpAOn: Boolean = true,
    val dPumpASpeed: Float = 72f,
    val dPumpATripped: Boolean = false,
    val dPumpBOn: Boolean = true,
    val dPumpBSpeed: Float = 56f,
    val dPumpBTripped: Boolean = false,
    val dValveA: Float = 72f,
    val dValveB: Float = 50f,
    val dAgitatorSpeed: Float = 68f,
    val dPumpOutOn: Boolean = true,
    val dValveOut: Float = 62f,
    val dValveBJamAt: Float? = null,
    val dFlowA: Float = 7.8f,
    val dFlowB: Float = 4.2f,
    val dFlowOut: Float = 11.2f,
    val dRatioAPct: Float = 64f,        // target: 58..69%
    val dMixerTemp: Float = 46f,        // target: 35..60°C
    val dQualityPct: Float = 98f,
    val dRefillA: Boolean = true,
    val dRefillB: Boolean = true,

    // --- CEMENT_03 ---
    val cHopperClinker: Float = 78f,
    val cHopperGypsum: Float = 72f,
    val cHopperAdditives: Float = 75f,
    val cFeederClinker: Float = 76f,    // target share ~82%
    val cFeederGypsum: Float = 24f,     // target share ~6% (scaled 0..100 -> lower capacity)
    val cFeederAdditives: Float = 36f,  // target share ~12%
    val cMillOn: Boolean = true,
    val cMillLoad: Float = 62f,         // % target 35..82%
    val cMillTemp: Float = 78f,         // °C target 55..98°C
    val cSeparatorSpeed: Float = 65f,   // % target 45..82%
    val cVentValve: Float = 45f,        // cooling air/aspiration
    val cRefillValve: Float = 65f,      // silo supply conveyors
    val cSiloLevel: Float = 24f,
    val cClinkerPct: Float = 82f,       // target 78..86%
    val cGypsumPct: Float = 6f,         // target 4..8%
    val cAdditivesPct: Float = 12f,     // target 9..15%
    val cAnalysisLabel: String = "ГОСТ",
    val cFeederGypsumJamAt: Float? = null,
    val cMillTripped: Boolean = false,
    val cOutputRate: Float = 0.6f,

    // --- BOILER_04 ---
    val bDrumLevel: Float = 56f,        // % target 35..78%
    val bSteamTemp: Float = 415f,       // °C target 370..460°C
    val bSteamPressure: Float = 42f,    // bar target 34..52 bar
    val bFuelValve: Float = 62f,
    val bAirDamper: Float = 64f,
    val bFeedPumpOn: Boolean = true,
    val bFeedPumpSpeed: Float = 65f,
    val bFeedPumpTripped: Boolean = false,
    val bSteamValve: Float = 66f,
    val bReliefValve: Float = 0f,
    val bTurbineRpm: Float = 3000f,     // target 2850..3150 rpm
    val bPowerMw: Float = 44f,
    val bCondenserLevel: Float = 60f,
    val bBurnerTripped: Boolean = false,

    // --- WATER_05 ---
    val wIntakeLevel: Float = 72f,
    val wPump1On: Boolean = true,
    val wPump1Speed: Float = 68f,
    val wPump1Tripped: Boolean = false,
    val wPump2On: Boolean = false,
    val wPump2Speed: Float = 60f,
    val wChlorineValve: Float = 46f,    // mg/L target 0.4..1.1
    val wFilterClog: Float = 18f,       // % (>78% needs backwash!)
    val wBackwashValve: Float = 0f,
    val wClearTankLevel: Float = 58f,   // % target 30..88%
    val wNetworkValve: Float = 65f,
    val wNetworkPressure: Float = 4.1f, // bar target 3.2..5.4
    val wChlorineMgL: Float = 0.72f,    // target 0.4..1.1 mg/L
    val wTurbidity: Float = 0.8f,       // NTU target <2.0

    // --- Shared Runtime for Non-Teplo Plants ---
    val selectedControlId: String = "",
    val activeFaults: List<GenericFault> = emptyList(),
    val alarmLog: List<AlarmEntry> = emptyList(),
    val history: List<TrendPoint> = emptyList(),
    val elapsedSec: Float = 0f,
    val remainingSec: Float = 220f,
    val delivered: Float = 0f,
    val quota: Float = 38f,
    val integrity: Float = 100f,
    val score: Int = 0,
    val faultsResolved: Int = 0,
    val alarmsTriggered: Int = 0,
    val isInSpec: Boolean = true,
    val statusBadgeText: String = "НОРМА",
    val failureReason: String? = null,
    val specStreakSec: Float = 0f,
    val metric1: Float = 0f,
    val metric2: Float = 0f,
    val metric3: Float = 0f,
)

fun buildScenarioForPlant(plant: PlantId, tier: DifficultyTier): ShiftScenario {
    return ShiftScenario(
        id = plant.ordinal * 10 + tier.id,
        code = "${plant.code} • ${tier.label}",
        name = plant.title,
        subtitle = plant.subtitle,
        quotaM3 = (plant.baseQuota * tier.quotaMult).toInt().toFloat(),
        durationSec = (plant.baseDurationSec * tier.durationMult).toInt().toFloat(),
        firstFaultDelaySec = tier.firstFaultDelaySec,
        faultIntervalMinSec = tier.faultIntervalMinSec,
        faultIntervalMaxSec = tier.faultIntervalMaxSec,
        difficultyTag = tier.label,
        allowedFaults = FaultType.entries,
    )
}
