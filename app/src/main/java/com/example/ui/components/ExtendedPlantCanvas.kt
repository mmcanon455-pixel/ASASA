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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.EXTENDED_PLANT_SPECS
import com.example.game.ExtendedPlantSpec
import com.example.game.ExtendedPlantState
import com.example.game.ExtendedTopology
import com.example.game.PlantId
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PipeIdle
import com.example.ui.theme.ScadaAmber
import com.example.ui.theme.ScadaBgDeep
import com.example.ui.theme.ScadaBorder
import com.example.ui.theme.ScadaBorderSubtle
import com.example.ui.theme.ScadaCyan
import com.example.ui.theme.ScadaSurface
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusNormal
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private data class ExtHotspot(val id: String, val nx: Float, val ny: Float)

private val EXT_HOTSPOTS = listOf(
    ExtHotspot("e_press", 0.14f, 0.42f),
    ExtHotspot("e_pump", 0.27f, 0.56f),
    ExtHotspot("e_temp", 0.41f, 0.72f),
    ExtHotspot("e_cool", 0.61f, 0.28f),
    ExtHotspot("e_relief", 0.56f, 0.14f),
    ExtHotspot("e_out", 0.84f, 0.52f),
)

@Composable
fun ExtendedPlantSchematicCanvas(
    plant: PlantId,
    state: ExtendedPlantState,
    onControlTap: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spec = EXTENDED_PLANT_SPECS.getValue(plant)
    val accent = Color(spec.accentHex)
    val fluid = Color(spec.fluidHex)
    val textMeasurer = rememberTextMeasurer()

    val transition = rememberInfiniteTransition(label = "ext_scada_anim")
    val flowPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "ext_flow",
    )
    val rotorAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
        label = "ext_rotor",
    )
    val pulse by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(520, easing = LinearEasing), RepeatMode.Reverse),
        label = "ext_pulse",
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(ScadaBgDeep)
            .border(1.dp, ScadaBorder, RoundedCornerShape(14.dp))
            .testTag("extended_schematic_canvas"),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(plant) {
                    detectTapGestures { pos ->
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        val best = EXT_HOTSPOTS.minByOrNull { hs ->
                            val dx = pos.x - hs.nx * w
                            val dy = pos.y - hs.ny * h
                            dx * dx + dy * dy
                        }
                        if (best != null) {
                            val dx = pos.x - best.nx * w
                            val dy = pos.y - best.ny * h
                            if (dx * dx + dy * dy < (56.dp.toPx() * 56.dp.toPx())) {
                                onControlTap(best.id)
                            }
                        }
                    }
                },
        ) {
            val w = size.width
            val h = size.height
            val px = { nx: Float -> nx * w }
            val py = { ny: Float -> ny * h }

            // Background ISA-101 subtle grid
            val step = 28.dp.toPx()
            var gx = step
            while (gx < w) {
                drawLine(ScadaBorderSubtle.copy(alpha = 0.26f), Offset(gx, 0f), Offset(gx, h), 1f)
                gx += step
            }
            var gy = step
            while (gy < h) {
                drawLine(ScadaBorderSubtle.copy(alpha = 0.26f), Offset(0f, gy), Offset(w, gy), 1f)
                gy += step
            }

            // Pipes
            val feedActive = state.pumpOn && !state.pumpTripped && state.actPress > 6f
            val outActive = state.actOut > 8f && state.level > 8f
            val coolActive = state.actCool > 8f && state.valveCoolJamAt == null
            val heatActive = state.actTemp > 8f
            val reliefActive = state.actRelief > 6f

            // Feed pipe (left -> pump -> vessel)
            drawPipe(Offset(px(0.05f), py(0.56f)), Offset(px(0.46f), py(0.56f)), feedActive, fluid, flowPhase)
            // Output pipe (vessel -> right)
            drawPipe(Offset(px(0.58f), py(0.52f)), Offset(px(0.95f), py(0.52f)), outActive, accent, flowPhase)
            // Cool / Reflux loop (top right -> vessel)
            drawPipe(Offset(px(0.76f), py(0.28f)), Offset(px(0.56f), py(0.28f)), coolActive, Color(0xFF38BDF8), flowPhase)
            // Relief vent (vessel top -> flare/stack)
            drawPipe(Offset(px(0.52f), py(0.22f)), Offset(px(0.52f), py(0.08f)), reliefActive, ScadaAmber, flowPhase)
            drawPipe(Offset(px(0.52f), py(0.08f)), Offset(px(0.68f), py(0.08f)), reliefActive, ScadaAmber, flowPhase)
            // Heater/Thermal pipe (bottom -> vessel)
            drawPipe(
                Offset(px(0.32f), py(0.72f)),
                Offset(px(0.50f), py(0.72f)),
                heatActive,
                if (spec.isCoolingTarget) Color(0xFF22D3EE) else Color(0xFFFF6B35),
                flowPhase,
            )

            // Main vessel silhouette based on topology
            drawMainVessel(spec, state, accent, fluid, pulse, flowPhase, px, py, textMeasurer)

            // Steam / Relief puffs when safety vent is open
            if (reliefActive) {
                for (i in 0..3) {
                    val shift = ((flowPhase + i * 0.25f) % 1f)
                    val cx = px(0.68f) + shift * 22.dp.toPx()
                    val cy = py(0.08f) - shift * 16.dp.toPx()
                    drawCircle(
                        color = ScadaAmber.copy(alpha = (1f - shift) * 0.55f),
                        radius = (3f + shift * 5f).dp.toPx(),
                        center = Offset(cx, cy),
                    )
                }
            }

            // Pump / Compressor / Fan
            val pumpFault = state.pumpTripped
            drawEquipmentHalo(Offset(px(0.27f), py(0.56f)), 24.dp.toPx(), state.selectedControlId == "e_pump", pumpFault, pulse)
            drawRotor(
                center = Offset(px(0.27f), py(0.56f)),
                radius = 16.dp.toPx(),
                active = state.pumpOn && !state.pumpTripped,
                faulted = pumpFault,
                angle = rotorAngle * (0.4f + state.pumpSpeed / 120f),
                accent = accent,
            )
            drawTagBadge(textMeasurer, spec.pumpTag, Offset(px(0.27f), py(0.45f)), if (pumpFault) StatusCritical else if (state.pumpOn) StatusNormal else TextSecondary)

            // Valves
            drawValveNode(
                center = Offset(px(0.14f), py(0.56f)),
                tag = spec.actPressTag,
                pct = state.actPress,
                selected = state.selectedControlId == "e_press",
                isAuto = state.pidPressAuto,
                isFaulted = false,
                pulse = pulse,
                tm = textMeasurer,
            )
            drawValveNode(
                center = Offset(px(0.41f), py(0.72f)),
                tag = spec.actTempTag,
                pct = state.actTemp,
                selected = state.selectedControlId == "e_temp",
                isAuto = state.pidTempAuto,
                isFaulted = false,
                pulse = pulse,
                tm = textMeasurer,
                isHeater = !spec.isCoolingTarget,
            )
            drawValveNode(
                center = Offset(px(0.65f), py(0.28f)),
                tag = spec.actCoolTag,
                pct = state.actCool,
                selected = state.selectedControlId == "e_cool",
                isAuto = false,
                isFaulted = state.valveCoolJamAt != null,
                pulse = pulse,
                tm = textMeasurer,
            )
            drawValveNode(
                center = Offset(px(0.56f), py(0.11f)),
                tag = spec.reliefTag,
                pct = state.actRelief,
                selected = state.selectedControlId == "e_relief",
                isAuto = false,
                isFaulted = false,
                pulse = pulse,
                tm = textMeasurer,
            )
            drawValveNode(
                center = Offset(px(0.84f), py(0.52f)),
                tag = spec.actOutTag,
                pct = state.actOut,
                selected = state.selectedControlId == "e_out",
                isAuto = false,
                isFaulted = false,
                pulse = pulse,
                tm = textMeasurer,
            )

            // Top-left PID mode indicator pill
            drawPidBadge(
                tm = textMeasurer,
                topLeft = Offset(px(0.03f), py(0.05f)),
                label = "ПИД-T",
                auto = state.pidTempAuto,
                spText = "${String.format("%.1f", state.pidTempSp)}${spec.tempUnit}",
            )
            drawPidBadge(
                tm = textMeasurer,
                topLeft = Offset(px(0.03f), py(0.165f)),
                label = "ПИД-P",
                auto = state.pidPressAuto,
                spText = "${String.format("%.1f", state.pidPressSp)}${spec.pressUnit}",
            )

            // Bottom telemetry pills (4 balanced cards)
            val badgeW = (w * 0.225f).coerceIn(58.dp.toPx(), 108.dp.toPx())
            val badgeH = 38.dp.toPx()
            val bottomY = h - badgeH - 8.dp.toPx()

            val tempOk = state.temp in spec.tempNormMin..spec.tempNormMax
            val pressOk = state.press in spec.pressNormMin..spec.pressNormMax
            val lvlOk = state.level in 22f..90f
            val qualOk = state.qualityPct >= 80f

            val items = listOf(
                Triple(spec.tempTag, "${String.format("%.1f", state.temp)} ${spec.tempUnit}", if (tempOk) StatusNormal else if (state.temp >= spec.tempCritHigh || state.temp <= spec.tempCritLow) StatusCritical else StatusWarning),
                Triple(spec.pressTag, "${String.format("%.1f", state.press)} ${spec.pressUnit}", if (pressOk) StatusNormal else if (state.press >= spec.pressCritHigh) StatusCritical else StatusWarning),
                Triple(spec.levelTag, "${state.level.toInt()}%", if (lvlOk) StatusNormal else StatusWarning),
                Triple("КАЧ.", "${state.qualityPct.toInt()}%", if (qualOk) StatusNormal else if (state.qualityPct < 55f) StatusCritical else StatusWarning),
            )
            val gap = (w - badgeW * 4f) / 5f
            items.forEachIndexed { i, (tag, value, col) ->
                val x = gap + i * (badgeW + gap)
                drawRoundRect(ScadaSurface.copy(alpha = 0.94f), Offset(x, bottomY), Size(badgeW, badgeH), CornerRadius(7.dp.toPx()))
                drawRoundRect(col.copy(alpha = 0.72f), Offset(x, bottomY), Size(badgeW, badgeH), CornerRadius(7.dp.toPx()), style = Stroke(1.dp.toPx()))
                val tRes = textMeasurer.measure(tag, TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 8.sp, fontWeight = FontWeight.Bold, color = TextSecondary))
                val vRes = textMeasurer.measure(value, TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = col))
                drawText(tRes, topLeft = Offset(x + (badgeW - tRes.size.width) / 2f, bottomY + 3.dp.toPx()))
                drawText(vRes, topLeft = Offset(x + (badgeW - vRes.size.width) / 2f, bottomY + 17.dp.toPx()))
            }
        }
    }
}

private fun DrawScope.drawMainVessel(
    spec: ExtendedPlantSpec,
    state: ExtendedPlantState,
    accent: Color,
    fluid: Color,
    pulse: Float,
    flowPhase: Float,
    px: (Float) -> Float,
    py: (Float) -> Float,
    tm: TextMeasurer,
) {
    val fillFrac = (state.level / 100f).coerceIn(0.06f, 0.94f)
    val crit = state.temp >= spec.tempCritHigh || state.temp <= spec.tempCritLow || state.press >= spec.pressCritHigh
    val borderCol = if (crit) StatusCritical.copy(alpha = 0.55f + 0.45f * pulse) else accent.copy(alpha = 0.85f)

    when (spec.topology) {
        ExtendedTopology.COLUMN -> {
            // Tall rectification column
            val vw = 68.dp.toPx()
            val vh = 148.dp.toPx()
            val left = px(0.52f) - vw / 2f
            val top = py(0.49f) - vh / 2f
            drawRoundRect(ScadaSurface, Offset(left, top), Size(vw, vh), CornerRadius(vw / 2f))
            // Liquid at bottom
            val liqH = vh * fillFrac * 0.65f
            drawRoundRect(fluid.copy(alpha = 0.45f), Offset(left + 4f, top + vh - liqH), Size(vw - 8f, liqH), CornerRadius(12.dp.toPx()))
            // Distillation trays
            for (t in 1..4) {
                val ty = top + vh * (t * 0.16f + 0.08f)
                drawLine(accent.copy(alpha = 0.55f), Offset(left + 8f, ty), Offset(left + vw - 8f, ty), 2.dp.toPx())
            }
            drawRoundRect(borderCol, Offset(left, top), Size(vw, vh), CornerRadius(vw / 2f), style = Stroke(2.2.dp.toPx()))
            // Label inside
            drawVesselTitle(tm, spec, Offset(left + vw / 2f, top + vh * 0.42f), borderCol)
        }

        ExtendedTopology.FURNACE -> {
            // High-temp arched furnace + glowing flame
            val vw = 96.dp.toPx()
            val vh = 104.dp.toPx()
            val left = px(0.52f) - vw / 2f
            val top = py(0.52f) - vh / 2f
            drawRoundRect(ScadaSurface, Offset(left, top), Size(vw, vh), CornerRadius(14.dp.toPx()))
            // Glowing magma/metal level
            val moltenH = vh * fillFrac * 0.52f
            val heatBrush = Brush.verticalGradient(listOf(Color(0xFFFFB020).copy(alpha = 0.7f), Color(0xFFEF4444).copy(alpha = 0.85f)))
            drawRoundRect(heatBrush, Offset(left + 5f, top + vh - moltenH), Size(vw - 10f, moltenH), CornerRadius(8.dp.toPx()))
            // Burner flame indicator
            if (state.actTemp > 10f) {
                val flameScale = 0.6f + (state.actTemp / 100f) * 0.6f + sin(flowPhase * 6.28f) * 0.08f
                val fx = left + vw * 0.30f
                val fy = top + vh * 0.40f
                val flame = Path().apply {
                    moveTo(fx, fy - 14.dp.toPx() * flameScale)
                    quadraticTo(fx + 10.dp.toPx(), fy, fx, fy + 8.dp.toPx())
                    quadraticTo(fx - 10.dp.toPx(), fy, fx, fy - 14.dp.toPx() * flameScale)
                    close()
                }
                drawPath(flame, Color(0xFFFF9D2E).copy(alpha = 0.9f))
            }
            drawRoundRect(borderCol, Offset(left, top), Size(vw, vh), CornerRadius(14.dp.toPx()), style = Stroke(2.2.dp.toPx()))
            drawVesselTitle(tm, spec, Offset(left + vw * 0.62f, top + vh * 0.36f), borderCol)
        }

        ExtendedTopology.COMPRESSOR -> {
            // Gas / NH3 separator vessel + cooling coil
            val vw = 90.dp.toPx()
            val vh = 96.dp.toPx()
            val left = px(0.52f) - vw / 2f
            val top = py(0.50f) - vh / 2f
            drawRoundRect(ScadaSurface, Offset(left, top), Size(vw, vh), CornerRadius(22.dp.toPx()))
            val liqH = vh * fillFrac * 0.5f
            drawRoundRect(fluid.copy(alpha = 0.38f), Offset(left + 5f, top + vh - liqH), Size(vw - 10f, liqH), CornerRadius(14.dp.toPx()))
            // Internal serpentine coil
            val coilPath = Path().apply {
                moveTo(left + 12.dp.toPx(), top + 20.dp.toPx())
                for (i in 0..3) {
                    val y = top + (22f + i * 14f).dp.toPx()
                    lineTo(left + vw - 12.dp.toPx(), y)
                    if (i < 3) lineTo(left + 12.dp.toPx(), y + 10.dp.toPx())
                }
            }
            val coilCol = if (spec.isCoolingTarget) Color(0xFF22D3EE) else accent
            drawPath(coilPath, coilCol.copy(alpha = 0.6f), style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round))
            drawRoundRect(borderCol, Offset(left, top), Size(vw, vh), CornerRadius(22.dp.toPx()), style = Stroke(2.2.dp.toPx()))
            drawVesselTitle(tm, spec, Offset(left + vw / 2f, top + vh * 0.55f), TextPrimary)
        }

        ExtendedTopology.LINE_THERMAL -> {
            // Plate heat exchanger / continuous digester block
            val vw = 104.dp.toPx()
            val vh = 88.dp.toPx()
            val left = px(0.52f) - vw / 2f
            val top = py(0.51f) - vh / 2f
            drawRoundRect(ScadaSurface, Offset(left, top), Size(vw, vh), CornerRadius(10.dp.toPx()))
            // Heat-exchanger vertical plates
            for (i in 1..5) {
                val lx = left + vw * i / 6f
                drawLine(
                    if (i % 2 == 0) accent.copy(alpha = 0.65f) else fluid.copy(alpha = 0.45f),
                    Offset(lx, top + 10.dp.toPx()),
                    Offset(lx, top + vh - 10.dp.toPx()),
                    2.5.dp.toPx(),
                )
            }
            drawRoundRect(borderCol, Offset(left, top), Size(vw, vh), CornerRadius(10.dp.toPx()), style = Stroke(2.2.dp.toPx()))
            drawVesselTitle(tm, spec, Offset(left + vw / 2f, top + vh * 0.50f), TextPrimary)
        }

        ExtendedTopology.VESSEL_HVAC -> {
            // Conical/Jacketed fermenter or AHU chamber
            val vw = 88.dp.toPx()
            val vh = 108.dp.toPx()
            val left = px(0.52f) - vw / 2f
            val top = py(0.49f) - vh / 2f
            drawRoundRect(ScadaSurface, Offset(left, top), Size(vw, vh), CornerRadius(18.dp.toPx()))
            val liqH = vh * fillFrac * 0.72f
            drawRoundRect(fluid.copy(alpha = 0.40f), Offset(left + 5f, top + vh - liqH), Size(vw - 10f, liqH), CornerRadius(12.dp.toPx()))
            // Bubbling dots for fermentation / HVAC airflow
            if (state.pumpOn && !state.pumpTripped) {
                for (i in 0..4) {
                    val bx = left + (18f + i * 14f).dp.toPx()
                    val by = top + vh - 14.dp.toPx() - ((flowPhase + i * 0.21f) % 1f) * (liqH.coerceAtLeast(18f) * 0.8f)
                    drawCircle(accent.copy(alpha = 0.65f), 2.5.dp.toPx(), Offset(bx, by))
                }
            }
            drawRoundRect(borderCol, Offset(left, top), Size(vw, vh), CornerRadius(18.dp.toPx()), style = Stroke(2.2.dp.toPx()))
            drawVesselTitle(tm, spec, Offset(left + vw / 2f, top + vh * 0.36f), TextPrimary)
        }
    }
}

private fun DrawScope.drawVesselTitle(tm: TextMeasurer, spec: ExtendedPlantSpec, center: Offset, color: Color) {
    val t1 = tm.measure(spec.vesselTag, TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = color))
    val t2 = tm.measure(spec.vesselSub, TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 8.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary))
    val bgW = maxOf(t1.size.width, t2.size.width) + 12.dp.toPx()
    val bgH = t1.size.height + t2.size.height + 6.dp.toPx()
    drawRoundRect(ScadaBgDeep.copy(alpha = 0.78f), Offset(center.x - bgW / 2f, center.y - bgH / 2f), Size(bgW, bgH), CornerRadius(5.dp.toPx()))
    drawText(t1, topLeft = Offset(center.x - t1.size.width / 2f, center.y - bgH / 2f + 2.dp.toPx()))
    drawText(t2, topLeft = Offset(center.x - t2.size.width / 2f, center.y - bgH / 2f + t1.size.height + 3.dp.toPx()))
}

private fun DrawScope.drawPipe(from: Offset, to: Offset, active: Boolean, color: Color, phase: Float) {
    drawLine(PipeIdle, from, to, 9.dp.toPx(), cap = StrokeCap.Round)
    drawLine(ScadaBgDeep, from, to, 5.dp.toPx(), cap = StrokeCap.Round)
    if (active) {
        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), -phase * 36f)
        drawLine(color.copy(alpha = 0.92f), from, to, 3.6.dp.toPx(), cap = StrokeCap.Round, pathEffect = dash)
    }
}

private fun DrawScope.drawEquipmentHalo(center: Offset, radius: Float, selected: Boolean, faulted: Boolean, pulse: Float) {
    if (faulted) {
        drawCircle(StatusCritical.copy(alpha = 0.35f + 0.45f * pulse), radius + 5.dp.toPx(), center, style = Stroke(3.dp.toPx()))
    } else if (selected) {
        drawCircle(ScadaCyan.copy(alpha = 0.85f), radius + 3.dp.toPx(), center, style = Stroke(2.2.dp.toPx()))
    }
}

private fun DrawScope.drawRotor(center: Offset, radius: Float, active: Boolean, faulted: Boolean, angle: Float, accent: Color) {
    val bodyCol = if (faulted) StatusCritical else if (active) accent else Color(0xFF475569)
    drawCircle(ScadaSurface, radius, center)
    drawCircle(bodyCol, radius, center, style = Stroke(2.4.dp.toPx()))
    rotate(degrees = if (active) angle else 0f, pivot = center) {
        for (i in 0..2) {
            val rad = Math.toRadians((i * 120).toDouble())
            val end = Offset(center.x + cos(rad).toFloat() * (radius - 4.dp.toPx()), center.y + sin(rad).toFloat() * (radius - 4.dp.toPx()))
            drawLine(bodyCol, center, end, 2.5.dp.toPx(), cap = StrokeCap.Round)
        }
    }
    drawCircle(ScadaBgDeep, 3.dp.toPx(), center)
}

private fun DrawScope.drawValveNode(
    center: Offset,
    tag: String,
    pct: Float,
    selected: Boolean,
    isAuto: Boolean,
    isFaulted: Boolean,
    pulse: Float,
    tm: TextMeasurer,
    isHeater: Boolean = false,
) {
    val half = 11.dp.toPx()
    drawEquipmentHalo(center, 18.dp.toPx(), selected, isFaulted, pulse)

    val col = when {
        isFaulted -> StatusCritical
        isAuto -> StatusNormal
        isHeater && pct > 10f -> ScadaAmber
        pct > 5f -> ScadaCyan
        else -> Color(0xFF64748B)
    }

    val p1 = Path().apply {
        moveTo(center.x - half, center.y - half * 0.7f)
        lineTo(center.x + half, center.y + half * 0.7f)
        lineTo(center.x + half, center.y - half * 0.7f)
        lineTo(center.x - half, center.y + half * 0.7f)
        close()
    }
    drawPath(p1, ScadaSurface)
    drawPath(p1, col, style = Stroke(2.dp.toPx()))
    drawCircle(col, 2.8.dp.toPx(), center)

    val label = if (isAuto) "$tag •A" else tag
    drawTagBadge(tm, label, Offset(center.x, center.y - 20.dp.toPx()), if (isFaulted) StatusCritical else col)
    drawTagBadge(tm, "${pct.toInt()}%", Offset(center.x, center.y + 19.dp.toPx()), TextPrimary)
}

private fun DrawScope.drawTagBadge(tm: TextMeasurer, text: String, center: Offset, color: Color) {
    val res = tm.measure(text, TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 8.sp, fontWeight = FontWeight.Bold, color = color))
    val bw = res.size.width + 6.dp.toPx()
    val bh = res.size.height + 2.dp.toPx()
    drawRoundRect(ScadaBgDeep.copy(alpha = 0.85f), Offset(center.x - bw / 2f, center.y - bh / 2f), Size(bw, bh), CornerRadius(3.dp.toPx()))
    drawText(res, topLeft = Offset(center.x - res.size.width / 2f, center.y - res.size.height / 2f))
}

private fun DrawScope.drawPidBadge(tm: TextMeasurer, topLeft: Offset, label: String, auto: Boolean, spText: String) {
    val col = if (auto) StatusNormal else TextSecondary
    val text = "$label: ${if (auto) "АВТО" else "РУЧ"} • SP $spText"
    val res = tm.measure(text, TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = col))
    val bw = res.size.width + 10.dp.toPx()
    val bh = res.size.height + 6.dp.toPx()
    drawRoundRect(ScadaSurface.copy(alpha = 0.90f), topLeft, Size(bw, bh), CornerRadius(5.dp.toPx()))
    drawRoundRect(col.copy(alpha = if (auto) 0.9f else 0.4f), topLeft, Size(bw, bh), CornerRadius(5.dp.toPx()), style = Stroke(1.dp.toPx()))
    drawText(res, topLeft = Offset(topLeft.x + 5.dp.toPx(), topLeft.y + 3.dp.toPx()))
}
