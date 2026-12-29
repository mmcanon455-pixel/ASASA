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
import com.example.game.PROCESS_TARGETS
import com.example.game.ScadaState
import com.example.game.TrendPoint
import com.example.ui.theme.FluidCold
import com.example.ui.theme.FluidHot
import com.example.ui.theme.JetBrainsMonoFontFamily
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
    state: ScadaState,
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
            text = "Тренды технологических параметров",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
        )

        TrendChartCard(
            title = "Температура реактора T-201",
            valueText = "${state.tempR201.toInt()} °C",
            rangeText = "НОРМА: 72–98 °C",
            lineColor = FluidHot,
            points = state.history,
            minVal = 20f,
            maxVal = 130f,
            bandMin = PROCESS_TARGETS.tempMin,
            bandMax = PROCESS_TARGETS.tempMax,
            extractor = { it.tempC },
        )

        TrendChartCard(
            title = "Давление в аппарате P-201",
            valueText = "${String.format("%.2f", state.pressureP201)} бар",
            rangeText = "НОРМА: 2.8–5.5 бар",
            lineColor = ScadaCyan,
            points = state.history,
            minVal = 0f,
            maxVal = 8.5f,
            bandMin = PROCESS_TARGETS.pressureMin,
            bandMax = PROCESS_TARGETS.pressureMax,
            extractor = { it.pressureBar },
        )

        DualLevelChartCard(
            points = state.history,
            reactorLevel = state.levelR201,
            feedLevel = state.levelT101,
        )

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
                Text(
                    text = rangeText,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    color = StatusNormal,
                )
            }
            Text(
                text = valueText,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = lineColor,
            )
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
            val w = size.width
            val h = size.height
            fun yFor(v: Float): Float {
                val frac = ((v - minVal) / (maxVal - minVal)).coerceIn(0f, 1f)
                return h * (1f - frac)
            }

            // Grid lines
            for (i in 1..3) {
                val gy = (h * i) / 4f
                drawLine(ScadaBorderSubtle, Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
            }

            // Target band shading
            val bTop = yFor(bandMax)
            val bBot = yFor(bandMin)
            drawRect(
                color = StatusNormal.copy(alpha = 0.14f),
                topLeft = Offset(0f, bTop),
                size = Size(w, (bBot - bTop).coerceAtLeast(2f)),
            )
            val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
            drawLine(StatusNormal.copy(alpha = 0.55f), Offset(0f, bTop), Offset(w, bTop), 1.2f, pathEffect = dash)
            drawLine(StatusNormal.copy(alpha = 0.55f), Offset(0f, bBot), Offset(w, bBot), 1.2f, pathEffect = dash)

            // Series path
            if (points.size >= 2) {
                val path = Path()
                points.forEachIndexed { idx, pt ->
                    val x = (w * idx) / (points.size - 1).coerceAtLeast(1)
                    val y = yFor(extractor(pt))
                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(
                    path = path,
                    color = lineColor,
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                val lastY = yFor(extractor(points.last()))
                drawCircle(color = lineColor, radius = 4.dp.toPx(), center = Offset(w, lastY))
            }
        }
    }
}

@Composable
private fun DualLevelChartCard(
    points: List<TrendPoint>,
    reactorLevel: Float,
    feedLevel: Float,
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
            Text(text = "Уровни резервуаров", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "L-201: ${reactorLevel.toInt()}%",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = StatusNormal,
                )
                Text(
                    text = "L-101: ${feedLevel.toInt()}%",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = FluidCold,
                )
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
            val w = size.width
            val h = size.height
            fun yFor(v: Float) = h * (1f - (v / 100f).coerceIn(0f, 1f))

            for (i in 1..3) {
                val gy = (h * i) / 4f
                drawLine(ScadaBorderSubtle, Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
            }

            if (points.size >= 2) {
                val pReactor = Path()
                val pFeed = Path()
                points.forEachIndexed { idx, pt ->
                    val x = (w * idx) / (points.size - 1).coerceAtLeast(1)
                    val yr = yFor(pt.levelReactor)
                    val yf = yFor(pt.levelFeed)
                    if (idx == 0) {
                        pReactor.moveTo(x, yr)
                        pFeed.moveTo(x, yf)
                    } else {
                        pReactor.lineTo(x, yr)
                        pFeed.lineTo(x, yf)
                    }
                }
                drawPath(pFeed, FluidCold, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(pReactor, StatusNormal, style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Обновление в реальном времени • последние 50 сек",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )
    }
}
