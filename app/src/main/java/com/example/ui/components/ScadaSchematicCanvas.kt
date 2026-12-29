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
import androidx.compose.runtime.remember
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.EquipmentId
import com.example.game.PROCESS_TARGETS
import com.example.game.ScadaState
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

private data class HotSpot(val id: EquipmentId, val nx: Float, val ny: Float, val radius: Float = 0.088f)

private val SCHEMATIC_HOTSPOTS = listOf(
    HotSpot(EquipmentId.V101, 0.135f, 0.17f, 0.085f),
    HotSpot(EquipmentId.H102, 0.355f, 0.17f, 0.085f),
    HotSpot(EquipmentId.V103, 0.470f, 0.17f, 0.085f),
    HotSpot(EquipmentId.V105, 0.675f, 0.15f, 0.085f),
    HotSpot(EquipmentId.H101, 0.295f, 0.57f, 0.092f),
    HotSpot(EquipmentId.V102, 0.405f, 0.57f, 0.085f),
    HotSpot(EquipmentId.HEATER, 0.590f, 0.62f, 0.105f),
    HotSpot(EquipmentId.V104, 0.765f, 0.57f, 0.085f),
)

@Composable
fun ScadaSchematicCanvas(
    state: ScadaState,
    onEquipmentTap: (EquipmentId) -> Unit,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    val transition = rememberInfiniteTransition(label = "scada_anim")

    val flowPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart),
        label = "flow_phase",
    )
    val pulsePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulse_phase",
    )
    val impellerDeg by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Restart),
        label = "impeller_deg",
    )
    val wavePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart),
        label = "wave_phase",
    )

    val faultedTags = remember(state.activeFaults) {
        state.activeFaults.map { it.type.targetEquipment }.toSet()
    }

    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 240.dp, max = 380.dp)
            .clip(shape)
            .background(ScadaBgDeep)
            .border(1.dp, ScadaBorder, shape)
            .padding(4.dp)
            .semantics { contentDescription = "Интерактивная мнемосхема АСУ ТП установки ТЕПЛО-01" },
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val nx = offset.x / w
                        val ny = offset.y / h
                        val hit = SCHEMATIC_HOTSPOTS
                            .map { it to hypot(it.nx - nx, (it.ny - ny) * (h / w)) }
                            .filter { it.second <= it.first.radius * 1.1f }
                            .minByOrNull { it.second }
                            ?.first
                        if (hit != null) {
                            onEquipmentTap(hit.id)
                        }
                    }
                },
        ) {
            val w = size.width
            val h = size.height
            fun p(nx: Float, ny: Float) = Offset(nx * w, ny * h)

            // 1. Subtle engineering grid backdrop
            drawEngineeringGrid(w, h)

            // Unit title stamp in top-left corner
            drawTagText(
                textMeasurer,
                "БЛОК ТЕПЛО-01  •  P&ID",
                Offset(w * 0.025f, h * 0.028f),
                TextStyle(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextMuted,
                    letterSpacing = 0.8.sp,
                ),
            )

            // 2. Draw Pipelines (base steel + animated fluid flow streams)
            // Supply -> V-101 -> T-101
            val supplyPts = listOf(p(0.02f, 0.17f), p(0.135f, 0.17f), p(0.135f, 0.30f))
            drawPipe(supplyPts, state.flowSupply, FluidCold, flowPhase, maxFlow = 15f)

            // T-101 -> H-101 -> V-102 -> R-201
            val feedPts = listOf(p(0.21f, 0.57f), p(0.49f, 0.57f))
            drawPipe(feedPts, state.flowFeed, FluidCold, flowPhase, maxFlow = 18f)

            // Cooling Loop: Header -> H-102 -> V-103 -> R-201 coil
            val coolInPts = listOf(p(0.27f, 0.17f), p(0.515f, 0.17f), p(0.515f, 0.35f))
            drawPipe(coolInPts, state.flowCoolant, FluidCoolant, flowPhase, maxFlow = 16f)

            // Cooling coil return exiting right side of R-201
            val coolOutPts = listOf(p(0.665f, 0.45f), p(0.73f, 0.45f), p(0.73f, 0.35f))
            drawPipe(coolOutPts, state.flowCoolant, FluidCoolant.copy(alpha = 0.85f), flowPhase, maxFlow = 16f)

            // Relief Vent: R-201 top -> V-105 -> atmosphere
            val reliefPts = listOf(p(0.61f, 0.27f), p(0.61f, 0.15f), p(0.76f, 0.15f), p(0.76f, 0.08f))
            drawPipe(reliefPts, state.flowRelief, FluidSteam, flowPhase, maxFlow = 14f)

            // Product Output: R-201 -> V-104 -> T-301
            val prodColor = if (state.isInSpec) FluidProduct else FluidHot
            val prodPts = listOf(p(0.69f, 0.57f), p(0.84f, 0.57f))
            drawPipe(prodPts, state.flowProduct, prodColor, flowPhase, maxFlow = 12f)

            // 3. Draw Tanks & Reactor Vessel
            val t101Crit = state.levelT101 > PROCESS_TARGETS.levelFeedMax
            drawTank(
                topLeft = p(0.06f, 0.30f),
                size = Size(w * 0.15f, h * 0.39f),
                levelPct = state.levelT101,
                fluidColor = FluidCold,
                label = "Т-101",
                subLabel = "СЫРЬЁ",
                wavePhase = wavePhase,
                alarmColor = if (t101Crit) StatusWarning else null,
                pulsePhase = pulsePhase,
                textMeasurer = textMeasurer,
                isActiveFlow = state.flowSupply > 1f || state.flowFeed > 1f,
            )

            // Reactor R-201 with thermal glow, cooling coil, bubbles, and heater element
            val tempColor = when {
                state.tempR201 >= PROCESS_TARGETS.tempCritHigh -> StatusCritical
                state.tempR201 >= PROCESS_TARGETS.tempWarnHigh -> StatusWarning
                state.tempR201 in PROCESS_TARGETS.tempMin..PROCESS_TARGETS.tempMax -> FluidHot
                else -> FluidCold
            }
            val reactorAlarm = when {
                state.tempR201 >= PROCESS_TARGETS.tempCritHigh || state.pressureP201 >= PROCESS_TARGETS.pressureCritHigh -> StatusCritical
                state.tempR201 >= PROCESS_TARGETS.tempWarnHigh || state.pressureP201 >= PROCESS_TARGETS.pressureWarnHigh || state.levelR201 < 18f -> StatusWarning
                else -> null
            }
            drawReactor(
                topLeft = p(0.49f, 0.27f),
                size = Size(w * 0.20f, h * 0.44f),
                levelPct = state.levelR201,
                fluidColor = tempColor,
                coolantFlow = state.flowCoolant,
                heaterPower = state.heaterPower,
                tempC = state.tempR201,
                isInSpec = state.isInSpec,
                wavePhase = wavePhase,
                flowPhase = flowPhase,
                pulsePhase = pulsePhase,
                alarmColor = reactorAlarm,
                heaterSelected = state.selectedEquipment == EquipmentId.HEATER,
                textMeasurer = textMeasurer,
            )

            // Product Tank T-301
            drawTank(
                topLeft = p(0.84f, 0.36f),
                size = Size(w * 0.125f, h * 0.33f),
                levelPct = state.levelT301,
                fluidColor = FluidProduct,
                label = "Т-301",
                subLabel = "ПРОДУКТ",
                wavePhase = wavePhase + 1.2f,
                alarmColor = null,
                pulsePhase = pulsePhase,
                textMeasurer = textMeasurer,
                isActiveFlow = state.flowProduct > 0.5f,
            )

            // 4. Steam Plume from Relief Vent when V-105 is open
            if (state.flowRelief > 0.6f) {
                val base = p(0.76f, 0.08f)
                for (i in 0..4) {
                    val t = (flowPhase + i * 0.2f) % 1f
                    val px = base.x + sin(t * 6f + i) * w * 0.02f + t * w * 0.03f
                    val py = base.y - t * h * 0.085f
                    drawCircle(
                        color = FluidSteam.copy(alpha = (1f - t) * 0.55f),
                        radius = (4f + t * 10f).dp.toPx(),
                        center = Offset(px, py),
                    )
                }
            }

            // 5. Draw Interactive Valves & Pumps
            drawValveSymbol(
                center = p(0.135f, 0.17f),
                openingPct = state.valveV101,
                tag = "V-101",
                selected = state.selectedEquipment == EquipmentId.V101,
                faulted = EquipmentId.V101 in faultedTags,
                jammed = false,
                pulsePhase = pulsePhase,
                textMeasurer = textMeasurer,
                labelAbove = true,
            )

            drawPumpSymbol(
                center = p(0.355f, 0.17f),
                isOn = state.pumpH102On,
                tripped = false,
                speedPct = state.pumpH102Speed,
                tag = "Н-102",
                impellerDeg = impellerDeg,
                selected = state.selectedEquipment == EquipmentId.H102,
                faulted = EquipmentId.H102 in faultedTags,
                pulsePhase = pulsePhase,
                textMeasurer = textMeasurer,
                labelAbove = true,
            )

            drawValveSymbol(
                center = p(0.470f, 0.17f),
                openingPct = state.valveV103,
                tag = "V-103",
                selected = state.selectedEquipment == EquipmentId.V103,
                faulted = EquipmentId.V103 in faultedTags,
                jammed = state.v103JammedAt != null,
                pulsePhase = pulsePhase,
                textMeasurer = textMeasurer,
                labelAbove = true,
            )

            drawValveSymbol(
                center = p(0.675f, 0.15f),
                openingPct = state.valveV105,
                tag = "V-105",
                selected = state.selectedEquipment == EquipmentId.V105,
                faulted = EquipmentId.V105 in faultedTags,
                jammed = false,
                pulsePhase = pulsePhase,
                textMeasurer = textMeasurer,
                labelAbove = false,
                isRelief = true,
            )

            drawPumpSymbol(
                center = p(0.295f, 0.57f),
                isOn = state.pumpH101On,
                tripped = state.pumpH101Tripped,
                speedPct = state.pumpH101Speed,
                tag = "Н-101",
                impellerDeg = impellerDeg,
                selected = state.selectedEquipment == EquipmentId.H101,
                faulted = EquipmentId.H101 in faultedTags || state.pumpH101Tripped,
                pulsePhase = pulsePhase,
                textMeasurer = textMeasurer,
                labelAbove = false,
            )

            drawValveSymbol(
                center = p(0.405f, 0.57f),
                openingPct = state.valveV102,
                tag = "V-102",
                selected = state.selectedEquipment == EquipmentId.V102,
                faulted = EquipmentId.V102 in faultedTags,
                jammed = false,
                pulsePhase = pulsePhase,
                textMeasurer = textMeasurer,
                labelAbove = false,
            )

            drawValveSymbol(
                center = p(0.765f, 0.57f),
                openingPct = state.valveV104,
                tag = "V-104",
                selected = state.selectedEquipment == EquipmentId.V104,
                faulted = EquipmentId.V104 in faultedTags,
                jammed = false,
                pulsePhase = pulsePhase,
                textMeasurer = textMeasurer,
                labelAbove = false,
            )

            // 6. Leader lines to bottom telemetry row
            val leaderColor = PipeSteel.copy(alpha = 0.55f)
            drawLine(leaderColor, p(0.135f, 0.69f), p(0.12f, 0.78f), 1.5f)
            drawLine(leaderColor, p(0.53f, 0.71f), p(0.33f, 0.78f), 1.5f)
            drawLine(leaderColor, p(0.59f, 0.71f), p(0.52f, 0.78f), 1.5f)
            drawLine(leaderColor, p(0.65f, 0.71f), p(0.71f, 0.78f), 1.5f)
            drawLine(leaderColor, p(0.902f, 0.69f), p(0.90f, 0.78f), 1.5f)
            // Feed header pressure badge leader
            drawLine(leaderColor, p(0.35f, 0.57f), p(0.35f, 0.45f), 1.5f)

            // 7. Live Sensor Readout Pills (Temperature, Pressure, Level)
            val badgeWidth = (w * 0.168f).coerceIn(48.dp.toPx(), 78.dp.toPx())
            drawSensorBadge(
                center = p(0.35f, 0.39f),
                tag = "P-101",
                value = "${String.format("%.1f", state.pressureP101)} б",
                statusColor = when {
                    state.pressureP101 < 1.8f -> StatusCritical
                    state.pressureP101 > 6.2f -> StatusWarning
                    else -> ScadaCyan
                },
                trend = 0f,
                textMeasurer = textMeasurer,
                customWidth = badgeWidth,
                compact = true,
            )

            drawSensorBadge(
                center = p(0.12f, 0.85f),
                tag = "L-101",
                value = "${state.levelT101.toInt()}%",
                statusColor = when {
                    state.levelT101 > PROCESS_TARGETS.levelFeedMax -> StatusWarning
                    state.levelT101 < 14f -> StatusCritical
                    else -> StatusNormal
                },
                trend = state.levelT101Trend,
                textMeasurer = textMeasurer,
                customWidth = badgeWidth,
            )

            drawSensorBadge(
                center = p(0.33f, 0.85f),
                tag = "T-201",
                value = "${state.tempR201.toInt()}°C",
                statusColor = when {
                    state.tempR201 >= PROCESS_TARGETS.tempCritHigh -> StatusCritical
                    state.tempR201 >= PROCESS_TARGETS.tempWarnHigh || state.tempR201 < 68f -> StatusWarning
                    state.tempR201 in PROCESS_TARGETS.tempMin..PROCESS_TARGETS.tempMax -> StatusNormal
                    else -> ScadaAmber
                },
                trend = state.tempTrend,
                textMeasurer = textMeasurer,
                customWidth = badgeWidth,
            )

            drawSensorBadge(
                center = p(0.52f, 0.85f),
                tag = "P-201",
                value = "${String.format("%.1f", state.pressureP201)} б",
                statusColor = when {
                    state.pressureP201 >= PROCESS_TARGETS.pressureCritHigh || state.pressureP201 < 1.4f -> StatusCritical
                    state.pressureP201 >= PROCESS_TARGETS.pressureWarnHigh || state.pressureP201 < PROCESS_TARGETS.pressureMin -> StatusWarning
                    else -> StatusNormal
                },
                trend = state.pressureTrend,
                textMeasurer = textMeasurer,
                customWidth = badgeWidth,
            )

            drawSensorBadge(
                center = p(0.71f, 0.85f),
                tag = "L-201",
                value = "${state.levelR201.toInt()}%",
                statusColor = when {
                    state.levelR201 < 18f || state.levelR201 > 94f -> StatusCritical
                    state.levelR201 !in PROCESS_TARGETS.levelReactorMin..PROCESS_TARGETS.levelReactorMax -> StatusWarning
                    else -> StatusNormal
                },
                trend = state.levelR201Trend,
                textMeasurer = textMeasurer,
                customWidth = badgeWidth,
            )

            drawSensorBadge(
                center = p(0.90f, 0.85f),
                tag = "L-301",
                value = "${state.levelT301.toInt()}%",
                statusColor = FluidProduct,
                trend = if (state.flowProduct > 1f) 1f else 0f,
                textMeasurer = textMeasurer,
                customWidth = badgeWidth,
            )
        }
    }
}

private fun DrawScope.drawEngineeringGrid(w: Float, h: Float) {
    val step = 28.dp.toPx()
    val lineColor = ScadaBorderSubtle.copy(alpha = 0.45f)
    var x = 0f
    while (x <= w) {
        drawLine(lineColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
        x += step
    }
    var y = 0f
    while (y <= h) {
        drawLine(lineColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
        y += step
    }
}

private fun DrawScope.drawPipe(
    points: List<Offset>,
    flow: Float,
    fluidColor: Color,
    phase: Float,
    maxFlow: Float,
) {
    if (points.size < 2) return
    val path = Path().apply {
        moveTo(points.first().x, points.first().y)
        for (i in 1 until points.size) {
            lineTo(points[i].x, points[i].y)
        }
    }

    val outerWidth = 9.dp.toPx()
    val innerWidth = 5.dp.toPx()

    // Outer steel casing
    drawPath(
        path = path,
        color = PipeIdle,
        style = Stroke(width = outerWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )

    // Subtle colored core if fluid is moving
    val intensity = (flow / maxFlow).coerceIn(0f, 1f)
    if (intensity > 0.03f) {
        drawPath(
            path = path,
            color = fluidColor.copy(alpha = 0.28f + intensity * 0.35f),
            style = Stroke(width = innerWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        // Animated dashed flow stream
        val dashLen = 10.dp.toPx()
        val gapLen = 12.dp.toPx()
        val totalPeriod = dashLen + gapLen
        val speedMult = 0.7f + intensity * 1.4f
        drawPath(
            path = path,
            color = fluidColor.copy(alpha = 0.85f),
            style = Stroke(
                width = 2.6.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
                pathEffect = PathEffect.dashPathEffect(
                    floatArrayOf(dashLen, gapLen),
                    phase = -phase * totalPeriod * speedMult * 2f,
                ),
            ),
        )
    } else {
        drawPath(
            path = path,
            color = PipeSteel.copy(alpha = 0.35f),
            style = Stroke(width = innerWidth * 0.65f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

private fun DrawScope.drawTank(
    topLeft: Offset,
    size: Size,
    levelPct: Float,
    fluidColor: Color,
    label: String,
    subLabel: String,
    wavePhase: Float,
    alarmColor: Color?,
    pulsePhase: Float,
    textMeasurer: TextMeasurer,
    isActiveFlow: Boolean,
) {
    val corner = CornerRadius(10.dp.toPx(), 10.dp.toPx())
    val fillFrac = (levelPct / 100f).coerceIn(0f, 1f)

    // Outer alarm glow
    if (alarmColor != null) {
        drawRoundRect(
            color = alarmColor.copy(alpha = 0.18f + pulsePhase * 0.28f),
            topLeft = Offset(topLeft.x - 4.dp.toPx(), topLeft.y - 4.dp.toPx()),
            size = Size(size.width + 8.dp.toPx(), size.height + 8.dp.toPx()),
            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
        )
    }

    // Tank body interior
    drawRoundRect(
        color = ScadaSurface,
        topLeft = topLeft,
        size = size,
        cornerRadius = corner,
    )

    // Liquid fill
    if (fillFrac > 0.01f) {
        val liquidTop = topLeft.y + size.height * (1f - fillFrac)
        val liquidHeight = size.height * fillFrac
        val clipPath = Path().apply {
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    left = topLeft.x + 2f,
                    top = topLeft.y + 2f,
                    right = topLeft.x + size.width - 2f,
                    bottom = topLeft.y + size.height - 2f,
                    cornerRadius = CornerRadius(9.dp.toPx(), 9.dp.toPx()),
                ),
            )
        }
        val waveAmp = if (isActiveFlow) 2.6.dp.toPx() else 1.0.dp.toPx()
        val wavePath = Path().apply {
            moveTo(topLeft.x, topLeft.y + size.height)
            lineTo(topLeft.x, liquidTop)
            val segs = 10
            for (i in 0..segs) {
                val tx = topLeft.x + (size.width * i) / segs
                val ty = liquidTop + sin(wavePhase + i * 0.75f) * waveAmp
                lineTo(tx, ty)
            }
            lineTo(topLeft.x + size.width, topLeft.y + size.height)
            close()
        }
        drawContext.canvas.save()
        drawContext.canvas.clipPath(clipPath)
        drawPath(
            path = wavePath,
            brush = Brush.verticalGradient(
                colors = listOf(fluidColor.copy(alpha = 0.72f), fluidColor.copy(alpha = 0.34f)),
                startY = liquidTop,
                endY = liquidTop + liquidHeight,
            ),
        )
        drawContext.canvas.restore()
    }

    // Steel rim border
    drawRoundRect(
        color = alarmColor ?: PipeSteel,
        topLeft = topLeft,
        size = size,
        cornerRadius = corner,
        style = Stroke(width = if (alarmColor != null) 2.5.dp.toPx() else 1.8.dp.toPx()),
    )

    // Tick marks inside tank
    for (pct in listOf(0.25f, 0.5f, 0.75f)) {
        val ty = topLeft.y + size.height * (1f - pct)
        drawLine(
            color = TextMuted.copy(alpha = 0.55f),
            start = Offset(topLeft.x + 2.dp.toPx(), ty),
            end = Offset(topLeft.x + 7.dp.toPx(), ty),
            strokeWidth = 1.dp.toPx(),
        )
    }

    // Labels
    drawCenteredText(
        textMeasurer,
        label,
        Offset(topLeft.x + size.width / 2f, topLeft.y + size.height * 0.28f),
        TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
        ),
    )
    drawCenteredText(
        textMeasurer,
        subLabel,
        Offset(topLeft.x + size.width / 2f, topLeft.y + size.height * 0.45f),
        TextStyle(
            fontFamily = ManropeFontFamily,
            fontSize = 7.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextSecondary,
        ),
    )
}

private fun DrawScope.drawReactor(
    topLeft: Offset,
    size: Size,
    levelPct: Float,
    fluidColor: Color,
    coolantFlow: Float,
    heaterPower: Float,
    tempC: Float,
    isInSpec: Boolean,
    wavePhase: Float,
    flowPhase: Float,
    pulsePhase: Float,
    alarmColor: Color?,
    heaterSelected: Boolean,
    textMeasurer: TextMeasurer,
) {
    val corner = CornerRadius(20.dp.toPx(), 20.dp.toPx())
    val fillFrac = (levelPct / 100f).coerceIn(0f, 1f)

    // Alarm halo
    if (alarmColor != null) {
        drawRoundRect(
            color = alarmColor.copy(alpha = 0.20f + pulsePhase * 0.30f),
            topLeft = Offset(topLeft.x - 5.dp.toPx(), topLeft.y - 5.dp.toPx()),
            size = Size(size.width + 10.dp.toPx(), size.height + 10.dp.toPx()),
            cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
        )
    }

    // Vessel interior
    drawRoundRect(
        color = ScadaSurface,
        topLeft = topLeft,
        size = size,
        cornerRadius = corner,
    )

    // Thermal fluid + boiling bubbles
    val clipPath = Path().apply {
        addRoundRect(
            androidx.compose.ui.geometry.RoundRect(
                left = topLeft.x + 2f,
                top = topLeft.y + 2f,
                right = topLeft.x + size.width - 2f,
                bottom = topLeft.y + size.height - 2f,
                cornerRadius = CornerRadius(19.dp.toPx(), 19.dp.toPx()),
            ),
        )
    }
    if (fillFrac > 0.01f) {
        val liquidTop = topLeft.y + size.height * (1f - fillFrac)
        val waveAmp = if (tempC > 82f) 3.0.dp.toPx() else 1.2.dp.toPx()
        val wavePath = Path().apply {
            moveTo(topLeft.x, topLeft.y + size.height)
            lineTo(topLeft.x, liquidTop)
            val segs = 12
            for (i in 0..segs) {
                val tx = topLeft.x + (size.width * i) / segs
                val ty = liquidTop + sin(wavePhase * 1.4f + i * 0.8f) * waveAmp
                lineTo(tx, ty)
            }
            lineTo(topLeft.x + size.width, topLeft.y + size.height)
            close()
        }
        drawContext.canvas.save()
        drawContext.canvas.clipPath(clipPath)
        drawPath(
            path = wavePath,
            brush = Brush.verticalGradient(
                colors = listOf(fluidColor.copy(alpha = 0.70f), fluidColor.copy(alpha = 0.25f)),
                startY = liquidTop,
                endY = topLeft.y + size.height,
            ),
        )
        // Rising bubbles when hot
        if (tempC > 72f) {
            val count = if (tempC > 95f) 8 else 5
            for (i in 0 until count) {
                val bt = (flowPhase + i * 0.19f) % 1f
                val bx = topLeft.x + size.width * (0.20f + ((i * 37) % 60) / 100f)
                val by = (topLeft.y + size.height * 0.85f) - bt * (size.height * fillFrac * 0.75f)
                if (by > liquidTop) {
                    drawCircle(
                        color = Color.White.copy(alpha = (1f - bt) * 0.45f),
                        radius = (1.6f + (i % 3) * 0.8f).dp.toPx(),
                        center = Offset(bx, by),
                    )
                }
            }
        }
        drawContext.canvas.restore()
    }

    // Cooling Coil zigzag across upper middle
    val coilColor = if (coolantFlow > 1.2f) FluidCoolant else PipeSteel.copy(alpha = 0.7f)
    val coilPath = Path().apply {
        val leftX = topLeft.x + size.width * 0.11f
        val rightX = topLeft.x + size.width * 0.89f
        val y1 = topLeft.y + size.height * 0.20f
        val y2 = topLeft.y + size.height * 0.28f
        val y3 = topLeft.y + size.height * 0.36f
        moveTo(leftX, y1)
        lineTo(rightX, y1)
        lineTo(rightX, y2)
        lineTo(leftX, y2)
        lineTo(leftX, y3)
        lineTo(rightX, y3)
    }
    drawPath(
        path = coilPath,
        color = coilColor,
        style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
    )

    // Interactive Heater Element ТЭН-1 at bottom of reactor
    val hTop = topLeft.y + size.height * 0.73f
    val hBot = topLeft.y + size.height * 0.88f
    val hLeft = topLeft.x + size.width * 0.16f
    val hRight = topLeft.x + size.width * 0.84f
    val heaterAlpha = (heaterPower / 100f).coerceIn(0f, 1f)
    val heaterColor = when {
        heaterPower > 82f -> StatusCritical
        heaterPower > 20f -> ScadaAmber
        else -> StatusOff
    }

    if (heaterSelected) {
        drawRoundRect(
            color = ScadaCyan,
            topLeft = Offset(hLeft - 4.dp.toPx(), hTop - 4.dp.toPx()),
            size = Size(hRight - hLeft + 8.dp.toPx(), hBot - hTop + 8.dp.toPx()),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
            style = Stroke(width = 1.6.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))),
        )
    }
    if (heaterAlpha > 0.05f) {
        drawRoundRect(
            color = heaterColor.copy(alpha = 0.25f * heaterAlpha),
            topLeft = Offset(hLeft - 2.dp.toPx(), hTop - 2.dp.toPx()),
            size = Size(hRight - hLeft + 4.dp.toPx(), hBot - hTop + 4.dp.toPx()),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
        )
    }
    val heaterZig = Path().apply {
        val midY = (hTop + hBot) / 2f
        val segs = 5
        moveTo(hLeft, midY)
        for (i in 1..segs) {
            val sx = hLeft + ((hRight - hLeft) * i) / segs
            val sy = if (i % 2 == 1) hTop + 3.dp.toPx() else hBot - 3.dp.toPx()
            lineTo(sx, sy)
        }
    }
    drawPath(
        path = heaterZig,
        color = heaterColor,
        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
    )

    // Vessel border
    drawRoundRect(
        color = alarmColor ?: if (isInSpec) StatusNormal.copy(alpha = 0.85f) else PipeSteel,
        topLeft = topLeft,
        size = size,
        cornerRadius = corner,
        style = Stroke(width = if (alarmColor != null) 2.8.dp.toPx() else 2.2.dp.toPx()),
    )

    // Vessel tag & status
    drawCenteredText(
        textMeasurer,
        "Р-201",
        Offset(topLeft.x + size.width / 2f, topLeft.y + size.height * 0.50f),
        TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
        ),
    )
    drawCenteredText(
        textMeasurer,
        "ТЭН ${heaterPower.toInt()}%",
        Offset(topLeft.x + size.width / 2f, topLeft.y + size.height * 0.66f),
        TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (heaterPower > 1f) ScadaAmber else TextMuted,
        ),
    )
}

private fun DrawScope.drawValveSymbol(
    center: Offset,
    openingPct: Float,
    tag: String,
    selected: Boolean,
    faulted: Boolean,
    jammed: Boolean,
    pulsePhase: Float,
    textMeasurer: TextMeasurer,
    labelAbove: Boolean,
    isRelief: Boolean = false,
) {
    val sz = 11.dp.toPx()
    val stateColor = when {
        jammed || faulted -> StatusCritical
        isRelief && openingPct > 5f -> ScadaAmber
        openingPct >= 65f -> StatusNormal
        openingPct > 5f -> ScadaCyan
        else -> StatusOff
    }

    if (faulted || jammed) {
        drawCircle(
            color = StatusCritical.copy(alpha = 0.25f + pulsePhase * 0.35f),
            radius = sz * 1.9f,
            center = center,
        )
    }
    if (selected) {
        drawCircle(
            color = ScadaCyan,
            radius = sz * 1.65f,
            center = center,
            style = Stroke(width = 1.8.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 5f))),
        )
    }

    // Bowtie valve triangles
    val path = Path().apply {
        moveTo(center.x - sz, center.y - sz * 0.72f)
        lineTo(center.x - sz, center.y + sz * 0.72f)
        lineTo(center.x + sz, center.y - sz * 0.72f)
        lineTo(center.x + sz, center.y + sz * 0.72f)
        close()
    }
    drawPath(path, color = ScadaSurfaceElevated)
    drawPath(path, color = stateColor, style = Stroke(width = 2.dp.toPx(), join = StrokeJoin.Round))

    // Center fill dot indicating open
    if (openingPct > 5f) {
        drawCircle(color = stateColor, radius = 3.2.dp.toPx(), center = center)
    }

    val dy = if (labelAbove) -sz * 2.1f else sz * 2.15f
    drawCenteredText(
        textMeasurer,
        "$tag ${openingPct.toInt()}%",
        Offset(center.x, center.y + dy),
        TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (faulted || jammed) StatusCritical else if (selected) ScadaCyan else TextPrimary,
        ),
    )
}

private fun DrawScope.drawPumpSymbol(
    center: Offset,
    isOn: Boolean,
    tripped: Boolean,
    speedPct: Float,
    tag: String,
    impellerDeg: Float,
    selected: Boolean,
    faulted: Boolean,
    pulsePhase: Float,
    textMeasurer: TextMeasurer,
    labelAbove: Boolean,
) {
    val r = 13.5.dp.toPx()
    val stateColor = when {
        tripped -> StatusCritical
        isOn -> StatusNormal
        else -> StatusOff
    }

    if (tripped || faulted) {
        drawCircle(
            color = StatusCritical.copy(alpha = 0.25f + pulsePhase * 0.35f),
            radius = r * 1.55f,
            center = center,
        )
    }
    if (selected) {
        drawCircle(
            color = ScadaCyan,
            radius = r * 1.38f,
            center = center,
            style = Stroke(width = 1.8.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 5f))),
        )
    }

    drawCircle(color = ScadaSurfaceElevated, radius = r, center = center)
    drawCircle(color = stateColor, radius = r, center = center, style = Stroke(width = 2.2.dp.toPx()))

    // Rotating impeller blades
    val rot = if (isOn && !tripped) impellerDeg * (0.6f + speedPct / 100f) else 0f
    rotate(degrees = rot, pivot = center) {
        for (i in 0..2) {
            val angle = (i * 120.0) * PI / 180.0
            val ex = center.x + (r * 0.68f) * cos(angle).toFloat()
            val ey = center.y + (r * 0.68f) * sin(angle).toFloat()
            drawLine(stateColor, center, Offset(ex, ey), strokeWidth = 2.4.dp.toPx(), cap = StrokeCap.Round)
        }
    }
    drawCircle(color = stateColor, radius = 2.6.dp.toPx(), center = center)

    val dy = if (labelAbove) -r * 1.85f else r * 1.85f
    drawCenteredText(
        textMeasurer,
        if (tripped) "$tag ОТК" else tag,
        Offset(center.x, center.y + dy),
        TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (tripped || faulted) StatusCritical else if (selected) ScadaCyan else TextPrimary,
        ),
    )
}

private fun DrawScope.drawSensorBadge(
    center: Offset,
    tag: String,
    value: String,
    statusColor: Color,
    trend: Float,
    textMeasurer: TextMeasurer,
    customWidth: Float? = null,
    compact: Boolean = false,
) {
    val bw = customWidth ?: (if (compact) 58f else 60f).dp.toPx()
    val bh = (if (compact) 28f else 33f).dp.toPx()
    val topLeft = Offset(center.x - bw / 2f, center.y - bh / 2f)
    val cr = CornerRadius(6.dp.toPx(), 6.dp.toPx())

    drawRoundRect(color = ScadaSurfaceElevated, topLeft = topLeft, size = Size(bw, bh), cornerRadius = cr)
    drawRoundRect(
        color = statusColor.copy(alpha = 0.85f),
        topLeft = topLeft,
        size = Size(bw, bh),
        cornerRadius = cr,
        style = Stroke(width = 1.4.dp.toPx()),
    )

    val arrow = when {
        trend > 0.35f -> "▲"
        trend < -0.35f -> "▼"
        else -> ""
    }

    drawCenteredText(
        textMeasurer,
        "$tag $arrow".trim(),
        Offset(center.x, center.y - bh * 0.22f),
        TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 7.5.sp,
            fontWeight = FontWeight.Medium,
            color = TextSecondary,
        ),
    )
    drawCenteredText(
        textMeasurer,
        value,
        Offset(center.x, center.y + bh * 0.18f),
        TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 9.8.sp,
            fontWeight = FontWeight.Bold,
            color = statusColor,
        ),
    )
}

private fun DrawScope.drawTagText(
    measurer: TextMeasurer,
    text: String,
    topLeft: Offset,
    style: TextStyle,
) {
    val res = measurer.measure(text, style)
    drawText(res, topLeft = topLeft)
}

private fun DrawScope.drawCenteredText(
    measurer: TextMeasurer,
    text: String,
    center: Offset,
    style: TextStyle,
) {
    val res = measurer.measure(text, style)
    drawText(
        res,
        topLeft = Offset(center.x - res.size.width / 2f, center.y - res.size.height / 2f),
    )
}
