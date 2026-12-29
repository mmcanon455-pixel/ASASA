package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.EXTENDED_PLANT_SPECS
import com.example.game.ExtendedPlantEngine
import com.example.game.ExtendedPlantState
import com.example.game.MultiPlantEngine
import com.example.game.MultiPlantState
import com.example.game.PROCESS_TARGETS
import com.example.game.PlantId
import com.example.game.ScadaState
import com.example.game.TrendPoint
import com.example.ui.theme.FluidCold
import com.example.ui.theme.FluidHot
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ScadaAmber
import com.example.ui.theme.ScadaBgDeep
import com.example.ui.theme.ScadaBorder
import com.example.ui.theme.ScadaBorderSubtle
import com.example.ui.theme.ScadaCyan
import com.example.ui.theme.ScadaSurface
import com.example.ui.theme.StatusNormal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun TrendsScreen(
    plant: PlantId,
    teploState: ScadaState,
    multiState: MultiPlantState,
    extState: ExtendedPlantState,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Тренды: ${plant.code}",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
        )

        when {
            plant == PlantId.TEPLO_01 -> {
                TrendChartCard("Температура реактора T-201", "${teploState.tempR201.toInt()} °C", "НОРМА: 72–98 °C", FluidHot, teploState.history, 20f, 130f, PROCESS_TARGETS.tempMin, PROCESS_TARGETS.tempMax) { it.tempC }
                TrendChartCard("Давление в аппарате P-201", "${String.format("%.2f", teploState.pressureP201)} бар", "НОРМА: 2.8–5.5 бар", ScadaCyan, teploState.history, 0f, 8.5f, PROCESS_TARGETS.pressureMin, PROCESS_TARGETS.pressureMax) { it.pressureBar }
                DualLevelChartCard(teploState.history, teploState.levelR201, teploState.levelT101)
            }
            plant.isExtendedPidPlant -> {
                val spec = EXTENDED_PLANT_SPECS.getValue(plant)
                val configs = ExtendedPlantEngine.trendConfigsFor(plant)
                val colors = listOf(Color(spec.accentHex), ScadaCyan, StatusNormal)
                val setpoints = listOf(extState.pidTempSp, extState.pidPressSp, null)
                val autoFlags = listOf(extState.pidTempAuto, extState.pidPressAuto, false)
                val extractors: List<(TrendPoint) -> Float> = listOf(
                    { it.tempC },
                    { it.pressureBar },
                    { it.levelReactor },
                )
                configs.forEachIndexed { i, cfg ->
                    val latest = extState.history.lastOrNull()?.let(extractors[i]) ?: 0f
                    val valStr = if (cfg.maxVal <= 15f) String.format("%.2f %s", latest, cfg.unit) else "${String.format("%.1f", latest)} ${cfg.unit}"
                    val sp = setpoints[i]
                    val rangeLabel = if (sp != null) {
                        val spStr = if (cfg.maxVal <= 15f) String.format("%.2f", sp) else String.format("%.1f", sp)
                        "${cfg.rangeLabel} • SP $spStr${if (autoFlags[i]) " (АВТО)" else ""}"
                    } else cfg.rangeLabel
                    TrendChartCard(
                        title = cfg.title,
                        valueText = valStr,
                        rangeText = rangeLabel,
                        lineColor = colors[i],
                        points = extState.history,
                        minVal = cfg.minVal,
                        maxVal = cfg.maxVal,
                        bandMin = cfg.bandMin,
                        bandMax = cfg.bandMax,
                        setpoint = sp,
                        extractor = extractors[i],
                    )
                }
            }
            else -> {
                val configs = MultiPlantEngine.trendConfigsFor(plant)
                val colors = listOf(ScadaCyan, ScadaAmber, StatusNormal)
                val extractors: List<(TrendPoint) -> Float> = listOf(
                    { it.tempC },
                    { it.pressureBar },
                    { it.levelReactor },
                )
                configs.forEachIndexed { i, cfg ->
                    val latest = multiState.history.lastOrNull()?.let(extractors[i]) ?: 0f
                    val valStr = if (cfg.maxVal <= 10f) String.format("%.2f %s", latest, cfg.unit) else "${latest.toInt()} ${cfg.unit}"
                    TrendChartCard(
                        title = cfg.title,
                        valueText = valStr,
                        rangeText = cfg.rangeLabel,
                        lineColor = colors[i],
                        points = multiState.history,
                        minVal = cfg.minVal,
                        maxVal = cfg.maxVal,
                        bandMin = cfg.bandMin,
                        bandMax = cfg.bandMax,
                        extractor = extractors[i],
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun TrendChartCard(
    title: String,
    valueText: String,
    rangeText: String,
    lineColor: Color,
    points: List<TrendPoint>,
    minVal: Float,
    maxVal: Float,
    bandMin: Float,
    bandMax: Float,
    setpoint: Float? = null,
    extractor: (TrendPoint) -> Float,
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ScadaSurface)
            .border(1.dp, ScadaBorder, shape)
            .padding(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text(text = rangeText, fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = StatusNormal)
            }
            Text(text = valueText, fontFamily = JetBrainsMonoFontFamily, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = lineColor)
        }
        Spacer(modifier = Modifier.height(10.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(ScadaBgDeep)
                .padding(4.dp),
        ) {
            val w = size.width; val h = size.height
            fun yFor(v: Float) = h * (1f - ((v - minVal) / (maxVal - minVal)).coerceIn(0f, 1f))
            for (i in 1..3) drawLine(ScadaBorderSubtle, Offset(0f, h * i / 4f), Offset(w, h * i / 4f), 1f)
            val bTop = yFor(bandMax); val bBot = yFor(bandMin)
            drawRect(StatusNormal.copy(alpha = 0.14f), Offset(0f, bTop), Size(w, (bBot - bTop).coerceAtLeast(2f)))
            val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
            drawLine(StatusNormal.copy(alpha = 0.55f), Offset(0f, bTop), Offset(w, bTop), 1.2f, pathEffect = dash)
            drawLine(StatusNormal.copy(alpha = 0.55f), Offset(0f, bBot), Offset(w, bBot), 1.2f, pathEffect = dash)
            if (setpoint != null) {
                val spY = yFor(setpoint)
                val spDash = PathEffect.dashPathEffect(floatArrayOf(12f, 6f))
                drawLine(ScadaAmber, Offset(0f, spY), Offset(w, spY), 1.8.dp.toPx(), pathEffect = spDash)
            }
            if (points.size >= 2) {
                val path = Path()
                points.forEachIndexed { idx, pt ->
                    val x = (w * idx) / (points.size - 1).coerceAtLeast(1)
                    val y = yFor(extractor(pt))
                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, lineColor, style = Stroke(2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawCircle(lineColor, 4.dp.toPx(), Offset(w, yFor(extractor(points.last()))))
            }
        }
    }
}

@Composable
private fun DualLevelChartCard(points: List<TrendPoint>, reactorLevel: Float, feedLevel: Float) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ScadaSurface)
            .border(1.dp, ScadaBorder, shape)
            .padding(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Уровни резервуаров", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("L-201: ${reactorLevel.toInt()}%", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = StatusNormal)
                Text("L-101: ${feedLevel.toInt()}%", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = FluidCold)
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(ScadaBgDeep)
                .padding(4.dp),
        ) {
            val w = size.width; val h = size.height
            fun yFor(v: Float) = h * (1f - (v / 100f).coerceIn(0f, 1f))
            for (i in 1..3) drawLine(ScadaBorderSubtle, Offset(0f, h * i / 4f), Offset(w, h * i / 4f), 1f)
            if (points.size >= 2) {
                val pR = Path(); val pF = Path()
                points.forEachIndexed { idx, pt ->
                    val x = (w * idx) / (points.size - 1).coerceAtLeast(1)
                    if (idx == 0) { pR.moveTo(x, yFor(pt.levelReactor)); pF.moveTo(x, yFor(pt.levelFeed)) }
                    else { pR.lineTo(x, yFor(pt.levelReactor)); pF.lineTo(x, yFor(pt.levelFeed)) }
                }
                drawPath(pF, FluidCold, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(pR, StatusNormal, style = Stroke(2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text("Обновление в реальном времени", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
    }
}
