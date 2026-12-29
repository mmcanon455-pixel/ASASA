package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.MultiPlantState
import com.example.game.PlantId
import com.example.ui.theme.FluidCold
import com.example.ui.theme.FluidCoolant
import com.example.ui.theme.FluidHot
import com.example.ui.theme.FluidProduct
import com.example.ui.theme.FluidSteam
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ManropeFontFamily
import com.example.ui.theme.PipeIdle
import com.example.ui.theme.PipeSteel
import com.example.ui.theme.ScadaAmber
import com.example.ui.theme.ScadaBgDeep
import com.example.ui.theme.ScadaBorder
import com.example.ui.theme.ScadaBorderSubtle
import com.example.ui.theme.ScadaCyan
import com.example.ui.theme.ScadaSurface
import com.example.ui.theme.ScadaSurfaceElevated
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusNormal
import com.example.ui.theme.StatusOff
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private data class MultiHotSpot(val id: String, val nx: Float, val ny: Float, val r: Float = 0.09f)

@Composable
fun MultiPlantSchematicCanvas(
    plant: PlantId,
    state: MultiPlantState,
    onControlTap: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer()
    val anim = rememberInfiniteTransition(label = "multi_scada")
    val phase by anim.animateFloat(0f, 1f, infiniteRepeatable(tween(1150, easing = LinearEasing), RepeatMode.Restart), "flow")
    val spin by anim.animateFloat(0f, 360f, infiniteRepeatable(tween(1050, easing = LinearEasing), RepeatMode.Restart), "spin")
    val pulse by anim.animateFloat(0f, 1f, infiniteRepeatable(tween(800, easing = LinearEasing), RepeatMode.Reverse), "pulse")
    val wave by anim.animateFloat(0f, (2f * PI).toFloat(), infiniteRepeatable(tween(2100, easing = LinearEasing), RepeatMode.Restart), "wave")

    val spots = when (plant) {
        PlantId.DOSING_02 -> listOf(
            MultiHotSpot("ref_a", 0.09f, 0.14f), MultiHotSpot("ref_b", 0.09f, 0.44f),
            MultiHotSpot("p_a", 0.25f, 0.25f), MultiHotSpot("v_a", 0.36f, 0.25f),
            MultiHotSpot("p_b", 0.25f, 0.56f), MultiHotSpot("v_b", 0.36f, 0.56f),
            MultiHotSpot("agit", 0.56f, 0.42f, 0.11f), MultiHotSpot("v_out", 0.77f, 0.52f),
        )
        PlantId.CEMENT_03 -> listOf(
            MultiHotSpot("c_refill", 0.30f, 0.09f, 0.10f),
            MultiHotSpot("f_clinker", 0.15f, 0.46f),
            MultiHotSpot("f_gypsum", 0.31f, 0.46f),
            MultiHotSpot("f_add", 0.47f, 0.46f),
            MultiHotSpot("mill", 0.62f, 0.56f, 0.11f),
            MultiHotSpot("vent", 0.68f, 0.19f),
            MultiHotSpot("sep", 0.80f, 0.43f),
        )
        PlantId.BOILER_04 -> listOf(
            MultiHotSpot("b_pump", 0.16f, 0.56f),
            MultiHotSpot("fuel", 0.31f, 0.70f),
            MultiHotSpot("air", 0.46f, 0.70f),
            MultiHotSpot("b_relief", 0.47f, 0.14f),
            MultiHotSpot("b_steam", 0.64f, 0.32f),
        )
        PlantId.WATER_05 -> listOf(
            MultiHotSpot("w_p1", 0.26f, 0.34f),
            MultiHotSpot("w_p2", 0.26f, 0.59f),
            MultiHotSpot("w_chlor", 0.41f, 0.20f),
            MultiHotSpot("w_back", 0.53f, 0.68f),
            MultiHotSpot("w_net", 0.84f, 0.50f),
        )
        PlantId.TEPLO_01 -> emptyList()
    }

    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 240.dp, max = 380.dp)
            .clip(shape)
            .background(ScadaBgDeep)
            .border(1.dp, ScadaBorder, shape)
            .padding(4.dp),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(plant) {
                    detectTapGestures { off ->
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val nx = off.x / w
                        val ny = off.y / h
                        val hit = spots
                            .map { it to hypot(it.nx - nx, (it.ny - ny) * (h / w)) }
                            .filter { it.second <= it.first.r * 1.15f }
                            .minByOrNull { it.second }?.first
                        if (hit != null) onControlTap(hit.id)
                    }
                },
        ) {
            drawGrid()
            val stamp = "${plant.code}  •  P&ID"
            drawText(
                measurer.measure(stamp, TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, color = TextMuted)),
                topLeft = Offset(size.width * 0.025f, size.height * 0.028f),
            )
            when (plant) {
                PlantId.DOSING_02 -> drawDosing(state, phase, spin, pulse, wave, measurer)
                PlantId.CEMENT_03 -> drawCement(state, phase, spin, pulse, measurer)
                PlantId.BOILER_04 -> drawBoiler(state, phase, spin, pulse, wave, measurer)
                PlantId.WATER_05 -> drawWater(state, phase, spin, pulse, wave, measurer)
                PlantId.TEPLO_01 -> Unit
            }
        }
    }
}

private fun DrawScope.drawDosing(s: MultiPlantState, phase: Float, spin: Float, pulse: Float, wave: Float, m: TextMeasurer) {
    val w = size.width; val h = size.height
    fun p(nx: Float, ny: Float) = Offset(nx * w, ny * h)

    // Pipes
    drawFlowPipe(listOf(p(0.16f, 0.25f), p(0.47f, 0.25f), p(0.47f, 0.36f)), s.dFlowA, FluidCold, phase)
    drawFlowPipe(listOf(p(0.16f, 0.56f), p(0.47f, 0.56f), p(0.47f, 0.50f)), s.dFlowB, ScadaAmber, phase)
    val prodCol = if (s.isInSpec) FluidProduct else FluidHot
    drawFlowPipe(listOf(p(0.66f, 0.52f), p(0.84f, 0.52f)), s.dFlowOut, prodCol, phase)

    // Reagent Tanks A & B
    drawMiniTank(p(0.04f, 0.14f), Size(w * 0.12f, h * 0.24f), s.dTankA, FluidCold, "БАК А", wave, m)
    drawMiniTank(p(0.04f, 0.44f), Size(w * 0.12f, h * 0.24f), s.dTankB, ScadaAmber, "БАК Б", wave + 1f, m)

    // Central Mixer S-201
    val mixCol = when { s.dMixerTemp >= 80f -> StatusCritical; s.isInSpec -> StatusNormal; else -> ScadaAmber }
    drawMiniTank(p(0.47f, 0.22f), Size(w * 0.19f, h * 0.44f), s.dMixerLevel, if (s.isInSpec) FluidCoolant else FluidHot, "С-201", wave + 0.4f, m, borderOverride = mixCol)
    // Spinning agitator shaft + blades
    val cx = w * 0.565f
    drawLine(TextPrimary, Offset(cx, h * 0.21f), Offset(cx, h * 0.56f), strokeWidth = 2.5.dp.toPx())
    rotate(if (s.dAgitatorSpeed > 5f) spin * (0.4f + s.dAgitatorSpeed / 90f) else 0f, Offset(cx, h * 0.53f)) {
        drawLine(ScadaCyan, Offset(cx - w * 0.055f, h * 0.53f), Offset(cx + w * 0.055f, h * 0.53f), 3.dp.toPx(), StrokeCap.Round)
    }

    // Product tank
    drawMiniTank(p(0.84f, 0.30f), Size(w * 0.12f, h * 0.36f), s.dProductTank, FluidProduct, "Т-301", wave + 2f, m)

    // Controls
    drawMiniPump(p(0.25f, 0.25f), s.dPumpAOn, s.dPumpATripped, "Н-А", spin, s.selectedControlId == "p_a", pulse, m, above = true)
    drawMiniValve(p(0.36f, 0.25f), s.dValveA, "V-А", s.selectedControlId == "v_a", false, pulse, m, above = true)
    drawMiniPump(p(0.25f, 0.56f), s.dPumpBOn, s.dPumpBTripped, "Н-Б", spin, s.selectedControlId == "p_b", pulse, m, above = false)
    drawMiniValve(p(0.36f, 0.56f), s.dValveB, "V-Б", s.selectedControlId == "v_b", s.dValveBJamAt != null, pulse, m, above = false)
    drawMiniPump(p(0.76f, 0.52f), s.dPumpOutOn, false, "Н-203", spin, s.selectedControlId == "v_out", pulse, m, above = false)

    // Bottom Telemetry Row
    val bw = (w * 0.21f).coerceIn(58.dp.toPx(), 92.dp.toPx())
    drawBadge(p(0.14f, 0.85f), "ДОЛЯ А", "${s.dRatioAPct.toInt()}%", if (s.dRatioAPct in 56f..70f) StatusNormal else StatusWarning, bw, m)
    drawBadge(p(0.38f, 0.85f), "T СМЕСИ", "${s.dMixerTemp.toInt()}°C", if (s.dMixerTemp >= 80f) StatusCritical else if (s.dMixerTemp <= 64f) StatusNormal else StatusWarning, bw, m)
    drawBadge(p(0.62f, 0.85f), "УР. С-201", "${s.dMixerLevel.toInt()}%", if (s.dMixerLevel in 22f..88f) StatusNormal else StatusWarning, bw, m)
    drawBadge(p(0.86f, 0.85f), "КАЧЕСТВО", "${s.dQualityPct.toInt()}%", if (s.dQualityPct > 85f) StatusNormal else StatusWarning, bw, m)
}

private fun DrawScope.drawCement(s: MultiPlantState, phase: Float, spin: Float, pulse: Float, m: TextMeasurer) {
    val w = size.width; val h = size.height
    fun p(nx: Float, ny: Float) = Offset(nx * w, ny * h)

    // Overhead refill conveyor
    drawFlowPipe(listOf(p(0.06f, 0.09f), p(0.47f, 0.09f)), s.cRefillValve * 0.14f, PipeSteel, phase)

    // 3 Hoppers: Clinker, Gypsum, Additives
    drawHopper(p(0.08f, 0.14f), Size(w * 0.14f, h * 0.26f), s.cHopperClinker, Color(0xFFB45309), "КЛИНКЕР", m)
    drawHopper(p(0.24f, 0.14f), Size(w * 0.14f, h * 0.26f), s.cHopperGypsum, Color(0xFF94A3B8), "ГИПС", m)
    drawHopper(p(0.40f, 0.14f), Size(w * 0.14f, h * 0.26f), s.cHopperAdditives, Color(0xFF0D9488), "ШЛАК", m)

    // Feeder streams onto main belt -> Ball Mill
    drawFlowPipe(listOf(p(0.15f, 0.40f), p(0.15f, 0.57f)), s.cFeederClinker * 0.15f, Color(0xFFF59E0B), phase)
    drawFlowPipe(listOf(p(0.31f, 0.40f), p(0.31f, 0.57f)), s.cFeederGypsum * 0.20f, Color(0xFFE2E8F0), phase)
    drawFlowPipe(listOf(p(0.47f, 0.40f), p(0.47f, 0.57f)), s.cFeederAdditives * 0.18f, Color(0xFF2DD4BF), phase)
    drawFlowPipe(listOf(p(0.12f, 0.57f), p(0.54f, 0.57f)), if (s.cMillOn) 11f else 0f, ScadaAmber, phase)

    // Aspiration vent pipe
    drawFlowPipe(listOf(p(0.64f, 0.40f), p(0.64f, 0.19f), p(0.75f, 0.19f)), s.cVentValve * 0.14f, FluidCold, phase)
    // Mill -> Separator -> Silo
    drawFlowPipe(listOf(p(0.73f, 0.55f), p(0.80f, 0.55f), p(0.80f, 0.41f), p(0.86f, 0.41f)), if (s.cMillOn) 10f else 0f, if (s.cAnalysisLabel == "ГОСТ") StatusNormal else StatusWarning, phase)

    // Ball Mill Drum ШМ-1 (rotating drum with steel grinding balls!)
    val millRect = Size(w * 0.19f, h * 0.26f)
    val millTL = p(0.54f, 0.42f)
    val millCol = when { s.cMillTripped || s.cMillTemp >= 114f -> StatusCritical; s.cMillOn -> StatusNormal; else -> StatusOff }
    drawRoundRect(ScadaSurface, millTL, millRect, CornerRadius(12.dp.toPx(), 12.dp.toPx()))
    drawRoundRect(millCol, millTL, millRect, CornerRadius(12.dp.toPx(), 12.dp.toPx()), style = Stroke(2.4.dp.toPx()))
    if (s.selectedControlId == "mill") {
        drawRoundRect(ScadaCyan, Offset(millTL.x - 4, millTL.y - 4), Size(millRect.width + 8, millRect.height + 8), CornerRadius(14.dp.toPx(), 14.dp.toPx()), style = Stroke(1.6.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))))
    }
    // Tumbling steel balls inside mill
    for (i in 0..5) {
        val ang = ((if (s.cMillOn && !s.cMillTripped) spin else 0f) + i * 60f) * PI / 180.0
        val bx = millTL.x + millRect.width * 0.5f + cos(ang).toFloat() * millRect.width * 0.28f
        val by = millTL.y + millRect.height * 0.54f + sin(ang).toFloat() * millRect.height * 0.20f
        drawCircle(TextSecondary, 3.2.dp.toPx(), Offset(bx, by))
    }
    drawCentered(m, "ШМ-1", Offset(millTL.x + millRect.width / 2f, millTL.y + millRect.height * 0.24f), TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TextPrimary))

    // Cement Silo
    drawMiniTank(p(0.86f, 0.20f), Size(w * 0.11f, h * 0.48f), s.cSiloLevel, Color(0xFF94A3B8), "СИЛОС", 0f, m, borderOverride = if (s.cAnalysisLabel == "ГОСТ") StatusNormal else StatusWarning)

    // Interactive Feeders & Controls
    drawMiniValve(p(0.15f, 0.46f), s.cFeederClinker, "Д-1", s.selectedControlId == "f_clinker", false, pulse, m, above = false)
    drawMiniValve(p(0.31f, 0.46f), s.cFeederGypsum, "Д-2", s.selectedControlId == "f_gypsum", s.cFeederGypsumJamAt != null, pulse, m, above = false)
    drawMiniValve(p(0.47f, 0.46f), s.cFeederAdditives, "Д-3", s.selectedControlId == "f_add", false, pulse, m, above = false)
    drawMiniValve(p(0.68f, 0.19f), s.cVentValve, "АСП", s.selectedControlId == "vent", false, pulse, m, above = true)
    drawMiniPump(p(0.80f, 0.42f), s.cMillOn, false, "СП-1", spin, s.selectedControlId == "sep", pulse, m, above = true)

    // Live Lab Chemical Analysis Bottom Strip!
    val bw = (w * 0.175f).coerceIn(48.dp.toPx(), 82.dp.toPx())
    drawBadge(p(0.11f, 0.85f), "КЛИНК.", "${s.cClinkerPct.toInt()}%", if (s.cClinkerPct in 77f..87f) StatusNormal else StatusCritical, bw, m)
    drawBadge(p(0.305f, 0.85f), "ГИПС", "${String.format("%.1f", s.cGypsumPct)}%", if (s.cGypsumPct in 3.8f..8.5f) StatusNormal else StatusCritical, bw, m)
    drawBadge(p(0.50f, 0.85f), "ШЛАК", "${s.cAdditivesPct.toInt()}%", if (s.cAdditivesPct in 8.5f..15.5f) StatusNormal else StatusCritical, bw, m)
    drawBadge(p(0.695f, 0.85f), "T ШМ-1", "${s.cMillTemp.toInt()}°C", if (s.cMillTemp > 104f) StatusCritical else StatusNormal, bw, m)
    val stCol = when (s.cAnalysisLabel) { "ГОСТ" -> StatusNormal; "ОТКЛ." -> StatusWarning; else -> StatusCritical }
    drawBadge(p(0.89f, 0.85f), "АНАЛИЗ", s.cAnalysisLabel, stCol, bw, m)
}

private fun DrawScope.drawBoiler(s: MultiPlantState, phase: Float, spin: Float, pulse: Float, wave: Float, m: TextMeasurer) {
    val w = size.width; val h = size.height
    fun p(nx: Float, ny: Float) = Offset(nx * w, ny * h)

    // Feedwater pipe -> Drum Boiler KB-1
    val fwFlow = if (s.bFeedPumpOn && !s.bFeedPumpTripped) s.bFeedPumpSpeed * 0.16f else 0f
    drawFlowPipe(listOf(p(0.03f, 0.56f), p(0.28f, 0.56f)), fwFlow, FluidCold, phase)

    // Fuel + Air pipes into Furnace under KB-1
    drawFlowPipe(listOf(p(0.18f, 0.70f), p(0.38f, 0.70f)), if (s.bBurnerTripped) 0f else s.bFuelValve * 0.14f, ScadaAmber, phase)
    drawFlowPipe(listOf(p(0.54f, 0.70f), p(0.45f, 0.70f)), s.bAirDamper * 0.14f, FluidCold, phase)

    // Steam Relief & Main Steam -> Turbine TG-1
    drawFlowPipe(listOf(p(0.40f, 0.25f), p(0.40f, 0.14f), p(0.57f, 0.14f)), s.bReliefValve * 0.14f, FluidSteam, phase)
    drawFlowPipe(listOf(p(0.52f, 0.32f), p(0.75f, 0.32f)), s.bSteamValve * 0.18f, if (s.bSteamTemp > 475f) StatusCritical else FluidHot, phase)

    // Steam drum boiler КБ-1
    val drumCol = when { s.bSteamPressure >= 60f || s.bSteamTemp >= 500f || s.bDrumLevel < 20f -> StatusCritical; s.isInSpec -> StatusNormal; else -> ScadaAmber }
    drawMiniTank(p(0.28f, 0.25f), Size(w * 0.24f, h * 0.37f), s.bDrumLevel, FluidCold, "КБ-1", wave, m, borderOverride = drumCol)

    // Flickering burner flame beneath drum
    if (!s.bBurnerTripped && s.bFuelValve > 5f) {
        val fx = w * 0.40f; val fy = h * 0.68f
        val fh = (8f + (s.bFuelValve / 100f) * 14f + pulse * 4f).dp.toPx()
        val flame = Path().apply {
            moveTo(fx - 18.dp.toPx(), fy)
            quadraticTo(fx, fy - fh, fx + 18.dp.toPx(), fy)
            close()
        }
        drawPath(flame, brush = Brush.verticalGradient(listOf(StatusCritical, ScadaAmber), fy - fh, fy))
    }

    // Turbine TG-1 symbol
    drawMiniPump(p(0.81f, 0.32f), s.bTurbineRpm > 400f, s.bTurbineRpm > 3500f, "ТГ-1", spin * 1.4f, false, pulse, m, above = true)
    drawCentered(m, "${s.bPowerMw.toInt()} МВт", p(0.81f, 0.50f), TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = StatusNormal))

    // Relief steam puffs
    if (s.bReliefValve > 8f) {
        for (i in 0..3) {
            val t = (phase + i * 0.25f) % 1f
            drawCircle(FluidSteam.copy(alpha = (1f - t) * 0.55f), (3f + t * 8f).dp.toPx(), Offset(w * 0.57f + t * 14f, h * 0.14f - t * 28f))
        }
    }

    // Interactive Controls
    drawMiniPump(p(0.16f, 0.56f), s.bFeedPumpOn, s.bFeedPumpTripped, "НП-1", spin, s.selectedControlId == "b_pump", pulse, m, above = true)
    drawMiniValve(p(0.31f, 0.70f), s.bFuelValve, "Г-101", s.selectedControlId == "fuel", s.bBurnerTripped, pulse, m, above = false)
    drawMiniValve(p(0.46f, 0.70f), s.bAirDamper, "В-101", s.selectedControlId == "air", false, pulse, m, above = false)
    drawMiniValve(p(0.47f, 0.14f), s.bReliefValve, "V-СБР", s.selectedControlId == "b_relief", false, pulse, m, above = false)
    drawMiniValve(p(0.64f, 0.32f), s.bSteamValve, "V-ПАР", s.selectedControlId == "b_steam", false, pulse, m, above = false)

    // Bottom badges
    val bw = (w * 0.21f).coerceIn(58.dp.toPx(), 92.dp.toPx())
    drawBadge(p(0.14f, 0.86f), "T ПАРА", "${s.bSteamTemp.toInt()}°C", if (s.bSteamTemp in 360f..470f) StatusNormal else StatusCritical, bw, m)
    drawBadge(p(0.38f, 0.86f), "P БАР.", "${s.bSteamPressure.toInt()} б", if (s.bSteamPressure in 32f..54f) StatusNormal else StatusCritical, bw, m)
    drawBadge(p(0.62f, 0.86f), "УР. КБ-1", "${s.bDrumLevel.toInt()}%", if (s.bDrumLevel in 30f..82f) StatusNormal else StatusWarning, bw, m)
    drawBadge(p(0.86f, 0.86f), "ОБ/МИН", "${s.bTurbineRpm.toInt()}", if (s.bTurbineRpm in 2750f..3250f) StatusNormal else StatusWarning, bw, m)
}

private fun DrawScope.drawWater(s: MultiPlantState, phase: Float, spin: Float, pulse: Float, wave: Float, m: TextMeasurer) {
    val w = size.width; val h = size.height
    fun p(nx: Float, ny: Float) = Offset(nx * w, ny * h)

    // Parallel intake pipes through Н-1 and Н-2
    drawFlowPipe(listOf(p(0.15f, 0.34f), p(0.38f, 0.34f), p(0.38f, 0.45f)), if (s.wPump1On && !s.wPump1Tripped) s.wPump1Speed * 0.14f else 0f, FluidCold, phase)
    drawFlowPipe(listOf(p(0.15f, 0.59f), p(0.38f, 0.59f), p(0.38f, 0.45f)), if (s.wPump2On) s.wPump2Speed * 0.14f else 0f, FluidCold, phase)
    drawFlowPipe(listOf(p(0.38f, 0.45f), p(0.46f, 0.45f)), 10f, FluidCold, phase)
    drawFlowPipe(listOf(p(0.41f, 0.20f), p(0.41f, 0.45f)), s.wChlorineValve * 0.12f, StatusNormal, phase)
    drawFlowPipe(listOf(p(0.53f, 0.58f), p(0.53f, 0.72f)), s.wBackwashValve * 0.15f, Color(0xFFB45309), phase)
    drawFlowPipe(listOf(p(0.60f, 0.45f), p(0.68f, 0.45f)), if (s.wFilterClog < 90f) 9f else 2f, FluidCoolant, phase)
    drawFlowPipe(listOf(p(0.80f, 0.50f), p(0.95f, 0.50f)), s.wNetworkValve * 0.14f, FluidProduct, phase)

    // Intake Basin
    drawMiniTank(p(0.03f, 0.25f), Size(w * 0.12f, h * 0.43f), s.wIntakeLevel, FluidCold, "ЗАБОР", wave, m)

    // Rapid Sand Filter Ф-101 (darkens brown as clog increases!)
    val clogFrac = (s.wFilterClog / 100f).coerceIn(0f, 1f)
    val sandColor = Color(
        red = 0.22f + clogFrac * 0.50f,
        green = 0.65f - clogFrac * 0.35f,
        blue = 0.78f - clogFrac * 0.55f,
    )
    val fCol = if (s.wFilterClog >= 85f) StatusCritical else if (s.wFilterClog >= 70f) StatusWarning else ScadaCyan
    drawMiniTank(p(0.46f, 0.32f), Size(w * 0.14f, h * 0.28f), 78f, sandColor, "Ф-101", if (s.wBackwashValve > 10f) wave * 2.5f else wave * 0.3f, m, borderOverride = fCol)

    // Clear Water Tank РЧВ-1
    drawMiniTank(p(0.68f, 0.28f), Size(w * 0.12f, h * 0.40f), s.wClearTankLevel, FluidProduct, "РЧВ-1", wave + 1.5f, m)

    // Controls
    drawMiniPump(p(0.26f, 0.34f), s.wPump1On, s.wPump1Tripped, "Н-1", spin, s.selectedControlId == "w_p1", pulse, m, above = true)
    drawMiniPump(p(0.26f, 0.59f), s.wPump2On, false, "Н-2", spin, s.selectedControlId == "w_p2", pulse, m, above = false)
    drawMiniValve(p(0.41f, 0.20f), s.wChlorineValve, "ХЛ-1", s.selectedControlId == "w_chlor", false, pulse, m, above = true)
    drawMiniValve(p(0.53f, 0.68f), s.wBackwashValve, "ПРОМ", s.selectedControlId == "w_back", s.wFilterClog >= 85f, pulse, m, above = false)
    drawMiniValve(p(0.86f, 0.50f), s.wNetworkValve, "V-СЕТЬ", s.selectedControlId == "w_net", false, pulse, m, above = true)

    // Bottom badges
    val bw = (w * 0.21f).coerceIn(58.dp.toPx(), 92.dp.toPx())
    drawBadge(p(0.14f, 0.86f), "P СЕТИ", "${String.format("%.1f", s.wNetworkPressure)} б", if (s.wNetworkPressure in 3.0f..5.6f) StatusNormal else StatusCritical, bw, m)
    drawBadge(p(0.38f, 0.86f), "ХЛОР", "${String.format("%.2f", s.wChlorineMgL)}", if (s.wChlorineMgL in 0.35f..1.25f) StatusNormal else StatusCritical, bw, m)
    drawBadge(p(0.62f, 0.86f), "ФИЛЬТР", "${s.wFilterClog.toInt()}%", if (s.wFilterClog < 75f) StatusNormal else StatusWarning, bw, m)
    drawBadge(p(0.86f, 0.86f), "РЧВ-1", "${s.wClearTankLevel.toInt()}%", if (s.wClearTankLevel in 22f..92f) StatusNormal else StatusWarning, bw, m)
}

// --- Shared Crisp Drawing Primitives ---

private fun DrawScope.drawGrid() {
    val step = 28.dp.toPx()
    val c = ScadaBorderSubtle.copy(alpha = 0.4f)
    var x = 0f; while (x <= size.width) { drawLine(c, Offset(x, 0f), Offset(x, size.height), 1f); x += step }
    var y = 0f; while (y <= size.height) { drawLine(c, Offset(0f, y), Offset(size.width, y), 1f); y += step }
}

private fun DrawScope.drawFlowPipe(pts: List<Offset>, flow: Float, col: Color, phase: Float) {
    val path = Path().apply { moveTo(pts.first().x, pts.first().y); for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y) }
    drawPath(path, PipeIdle, style = Stroke(8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    if (flow > 0.3f) {
        drawPath(path, col.copy(alpha = 0.35f), style = Stroke(4.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(path, col.copy(alpha = 0.9f), style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 18f), -phase * 72f)))
    }
}

private fun DrawScope.drawMiniTank(tl: Offset, sz: Size, pct: Float, fluid: Color, label: String, wave: Float, m: TextMeasurer, borderOverride: Color? = null) {
    val cr = CornerRadius(9.dp.toPx(), 9.dp.toPx())
    drawRoundRect(ScadaSurface, tl, sz, cr)
    val f = (pct / 100f).coerceIn(0f, 1f)
    if (f > 0.02f) {
        val topY = tl.y + sz.height * (1f - f)
        val wp = Path().apply {
            moveTo(tl.x + 2, tl.y + sz.height - 2)
            lineTo(tl.x + 2, topY)
            for (i in 0..8) {
                val x = tl.x + (sz.width * i) / 8f
                lineTo(x, topY + sin(wave + i * 0.8f) * 2.dp.toPx())
            }
            lineTo(tl.x + sz.width - 2, tl.y + sz.height - 2)
            close()
        }
        val clip = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(tl.x + 1, tl.y + 1, tl.x + sz.width - 1, tl.y + sz.height - 1, cr)) }
        drawContext.canvas.save(); drawContext.canvas.clipPath(clip)
        drawPath(wp, fluid.copy(alpha = 0.55f))
        drawContext.canvas.restore()
    }
    drawRoundRect(borderOverride ?: PipeSteel, tl, sz, cr, style = Stroke(2.dp.toPx()))
    drawCentered(m, label, Offset(tl.x + sz.width / 2f, tl.y + sz.height * 0.34f), TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = TextPrimary))
    drawCentered(m, "${pct.toInt()}%", Offset(tl.x + sz.width / 2f, tl.y + sz.height * 0.62f), TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 8.5.sp, color = TextSecondary))
}

private fun DrawScope.drawHopper(tl: Offset, sz: Size, pct: Float, fluid: Color, label: String, m: TextMeasurer) {
    val cone = Path().apply {
        moveTo(tl.x, tl.y)
        lineTo(tl.x + sz.width, tl.y)
        lineTo(tl.x + sz.width, tl.y + sz.height * 0.65f)
        lineTo(tl.x + sz.width * 0.5f, tl.y + sz.height)
        lineTo(tl.x, tl.y + sz.height * 0.65f)
        close()
    }
    drawPath(cone, ScadaSurface)
    drawContext.canvas.save(); drawContext.canvas.clipPath(cone)
    val fillH = sz.height * (pct / 100f).coerceIn(0f, 1f)
    drawRect(fluid.copy(alpha = 0.55f), Offset(tl.x, tl.y + sz.height - fillH), Size(sz.width, fillH))
    drawContext.canvas.restore()
    drawPath(cone, PipeSteel, style = Stroke(1.8.dp.toPx()))
    drawCentered(m, label, Offset(tl.x + sz.width / 2f, tl.y + sz.height * 0.28f), TextStyle(fontFamily = ManropeFontFamily, fontSize = 7.5.sp, fontWeight = FontWeight.Bold, color = TextPrimary))
    drawCentered(m, "${pct.toInt()}%", Offset(tl.x + sz.width / 2f, tl.y + sz.height * 0.52f), TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 8.5.sp, color = TextPrimary))
}

private fun DrawScope.drawMiniValve(center: Offset, pct: Float, tag: String, sel: Boolean, fault: Boolean, pulse: Float, m: TextMeasurer, above: Boolean) {
    val sz = 10.dp.toPx()
    val c = when { fault -> StatusCritical; pct >= 55f -> StatusNormal; pct > 5f -> ScadaCyan; else -> StatusOff }
    if (fault) drawCircle(StatusCritical.copy(alpha = 0.25f + pulse * 0.35f), sz * 1.9f, center)
    if (sel) drawCircle(ScadaCyan, sz * 1.6f, center, style = Stroke(1.8.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))))
    val p = Path().apply {
        moveTo(center.x - sz, center.y - sz * 0.7f); lineTo(center.x - sz, center.y + sz * 0.7f)
        lineTo(center.x + sz, center.y - sz * 0.7f); lineTo(center.x + sz, center.y + sz * 0.7f); close()
    }
    drawPath(p, ScadaSurfaceElevated)
    drawPath(p, c, style = Stroke(2.dp.toPx(), join = StrokeJoin.Round))
    drawCentered(m, "$tag ${pct.toInt()}%", Offset(center.x, center.y + if (above) -sz * 2.0f else sz * 2.0f), TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 8.sp, fontWeight = FontWeight.Bold, color = if (fault) StatusCritical else if (sel) ScadaCyan else TextPrimary))
}

private fun DrawScope.drawMiniPump(center: Offset, on: Boolean, trip: Boolean, tag: String, spin: Float, sel: Boolean, pulse: Float, m: TextMeasurer, above: Boolean) {
    val r = 12.dp.toPx()
    val c = when { trip -> StatusCritical; on -> StatusNormal; else -> StatusOff }
    if (trip) drawCircle(StatusCritical.copy(alpha = 0.25f + pulse * 0.35f), r * 1.6f, center)
    if (sel) drawCircle(ScadaCyan, r * 1.4f, center, style = Stroke(1.8.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))))
    drawCircle(ScadaSurfaceElevated, r, center)
    drawCircle(c, r, center, style = Stroke(2.dp.toPx()))
    rotate(if (on && !trip) spin else 0f, center) {
        for (i in 0..2) {
            val a = i * 120.0 * PI / 180.0
            drawLine(c, center, Offset(center.x + r * 0.65f * cos(a).toFloat(), center.y + r * 0.65f * sin(a).toFloat()), 2.dp.toPx(), StrokeCap.Round)
        }
    }
    drawCentered(m, if (trip) "$tag ОТК" else tag, Offset(center.x, center.y + if (above) -r * 1.8f else r * 1.85f), TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 8.sp, fontWeight = FontWeight.Bold, color = if (trip) StatusCritical else if (sel) ScadaCyan else TextPrimary))
}

private fun DrawScope.drawBadge(center: Offset, tag: String, valText: String, col: Color, bw: Float, m: TextMeasurer) {
    val bh = 33.dp.toPx()
    val tl = Offset(center.x - bw / 2f, center.y - bh / 2f)
    val cr = CornerRadius(6.dp.toPx(), 6.dp.toPx())
    drawRoundRect(ScadaSurfaceElevated, tl, Size(bw, bh), cr)
    drawRoundRect(col.copy(alpha = 0.85f), tl, Size(bw, bh), cr, style = Stroke(1.4.dp.toPx()))
    drawCentered(m, tag, Offset(center.x, center.y - bh * 0.22f), TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 7.2.sp, fontWeight = FontWeight.Medium, color = TextSecondary))
    drawCentered(m, valText, Offset(center.x, center.y + bh * 0.18f), TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 9.8.sp, fontWeight = FontWeight.Bold, color = col))
}

private fun DrawScope.drawCentered(m: TextMeasurer, text: String, c: Offset, style: TextStyle) {
    val res = m.measure(text, style)
    drawText(res, topLeft = Offset(c.x - res.size.width / 2f, c.y - res.size.height / 2f))
}
