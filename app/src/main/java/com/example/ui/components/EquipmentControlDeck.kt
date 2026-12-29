package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.ControlMode
import com.example.game.EquipmentId
import com.example.game.FaultType
import com.example.game.ScadaState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ScadaAmber
import com.example.ui.theme.ScadaBgDeep
import com.example.ui.theme.ScadaBorder
import com.example.ui.theme.ScadaCyan
import com.example.ui.theme.ScadaSurface
import com.example.ui.theme.ScadaSurfaceElevated
import com.example.ui.theme.ScadaSurfaceHigh
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusCriticalBg
import com.example.ui.theme.StatusNormal
import com.example.ui.theme.StatusOff
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun EquipmentControlDeck(
    state: ScadaState,
    onSelectEquipment: (EquipmentId) -> Unit,
    onValveChange: (EquipmentId, Float) -> Unit,
    onHeaterChange: (Float) -> Unit,
    onPumpSpeedChange: (EquipmentId, Float) -> Unit,
    onTogglePump: (EquipmentId) -> Unit,
    onToggleAuto: (EquipmentId) -> Unit,
    onResetPumpTrip: () -> Unit,
    onUnjamV103: () -> Unit,
    onEmergencyShutdown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val faultedIds = state.activeFaults.map { it.type.targetEquipment }.toSet()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 1. Selected Equipment Faceplate (Detailed Tactile Control)
        EquipmentFaceplate(
            state = state,
            onValveChange = onValveChange,
            onHeaterChange = onHeaterChange,
            onPumpSpeedChange = onPumpSpeedChange,
            onTogglePump = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onTogglePump(it)
            },
            onToggleAuto = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggleAuto(it)
            },
            onResetPumpTrip = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onResetPumpTrip()
            },
            onUnjamV103 = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onUnjamV103()
            },
        )

        // 2. Quick Selector Grid (2 rows × 4 controls, all 48.dp+ touch targets)
        val row1 = listOf(EquipmentId.V101, EquipmentId.H101, EquipmentId.V102, EquipmentId.HEATER)
        val row2 = listOf(EquipmentId.H102, EquipmentId.V103, EquipmentId.V104, EquipmentId.V105)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (eq in row1) {
                EquipmentChip(
                    id = eq,
                    state = state,
                    isSelected = state.selectedEquipment == eq,
                    isFaulted = eq in faultedIds,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectEquipment(eq)
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (eq in row2) {
                EquipmentChip(
                    id = eq,
                    state = state,
                    isSelected = state.selectedEquipment == eq,
                    isFaulted = eq in faultedIds,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectEquipment(eq)
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // 3. Dedicated ESD (Аварийный останов ПАЗ) bar
        OutlinedButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onEmergencyShutdown()
            },
            border = BorderStroke(1.2.dp, StatusCritical.copy(alpha = 0.8f)),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = StatusCriticalBg.copy(alpha = 0.65f),
                contentColor = StatusCritical,
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("esd_shutdown_button"),
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "АО СТОП (ПАЗ): ТЭН 0% • Н-101 ВЫКЛ • V-105 100%",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun EquipmentChip(
    id: EquipmentId,
    state: ScadaState,
    isSelected: Boolean,
    isFaulted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val valueText = when (id) {
        EquipmentId.V101 -> "${state.valveV101.toInt()}%"
        EquipmentId.V102 -> "${state.valveV102.toInt()}%"
        EquipmentId.V103 -> if (state.v103JammedAt != null) "КЛИН" else "${state.valveV103.toInt()}%"
        EquipmentId.V104 -> "${state.valveV104.toInt()}%"
        EquipmentId.V105 -> "${state.valveV105.toInt()}%"
        EquipmentId.HEATER -> "${state.heaterPower.toInt()}%"
        EquipmentId.H101 -> when {
            state.pumpH101Tripped -> "ОТК"
            state.pumpH101On -> "${state.pumpH101Speed.toInt()}%"
            else -> "СТОП"
        }
        EquipmentId.H102 -> if (state.pumpH102On) "${state.pumpH102Speed.toInt()}%" else "СТОП"
    }

    val accent = when {
        isFaulted || (id == EquipmentId.H101 && state.pumpH101Tripped) || (id == EquipmentId.V103 && state.v103JammedAt != null) -> StatusCritical
        id == EquipmentId.HEATER && state.heaterPower > 1f -> ScadaAmber
        id == EquipmentId.H101 && state.pumpH101On -> StatusNormal
        id == EquipmentId.H102 && state.pumpH102On -> StatusNormal
        id == EquipmentId.V105 && state.valveV105 > 5f -> ScadaAmber
        valueText == "0%" || valueText == "СТОП" -> StatusOff
        else -> ScadaCyan
    }

    val isAuto = state.autoModes[id] == ControlMode.AUTO
    val shape = RoundedCornerShape(10.dp)

    Surface(
        modifier = modifier
            .heightIn(min = 50.dp)
            .clip(shape)
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isFaulted) StatusCritical else if (isSelected) ScadaCyan else ScadaBorder,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .testTag("equip_chip_${id.name.lowercase()}"),
        color = if (isSelected) ScadaSurfaceHigh else ScadaSurface,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = id.tag,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) ScadaCyan else TextPrimary,
                    maxLines = 1,
                )
                if (isAuto) {
                    Text(
                        text = "А",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        color = ScadaBgDeep,
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(StatusNormal)
                            .padding(horizontal = 2.dp),
                    )
                }
            }
            Text(
                text = valueText,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = accent,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun EquipmentFaceplate(
    state: ScadaState,
    onValveChange: (EquipmentId, Float) -> Unit,
    onHeaterChange: (Float) -> Unit,
    onPumpSpeedChange: (EquipmentId, Float) -> Unit,
    onTogglePump: (EquipmentId) -> Unit,
    onToggleAuto: (EquipmentId) -> Unit,
    onResetPumpTrip: () -> Unit,
    onUnjamV103: () -> Unit,
) {
    val eq = state.selectedEquipment
    val isPump = eq == EquipmentId.H101 || eq == EquipmentId.H102
    val supportsAuto = eq in setOf(EquipmentId.V101, EquipmentId.HEATER, EquipmentId.V103, EquipmentId.H101)
    val isAuto = state.autoModes[eq] == ControlMode.AUTO
    val isJammed = eq == EquipmentId.V103 && state.v103JammedAt != null
    val isTripped = eq == EquipmentId.H101 && state.pumpH101Tripped

    val sliderValue = when (eq) {
        EquipmentId.V101 -> state.valveV101
        EquipmentId.V102 -> state.valveV102
        EquipmentId.V103 -> state.valveV103
        EquipmentId.V104 -> state.valveV104
        EquipmentId.V105 -> state.valveV105
        EquipmentId.HEATER -> state.heaterPower
        EquipmentId.H101 -> state.pumpH101Speed
        EquipmentId.H102 -> state.pumpH102Speed
    }

    val liveFlowLabel = when (eq) {
        EquipmentId.V101 -> "Поток: ${String.format("%.1f", state.flowSupply)} м³/ч"
        EquipmentId.V102, EquipmentId.H101 -> "Подача: ${String.format("%.1f", state.flowFeed)} м³/ч • P-101: ${String.format("%.1f", state.pressureP101)} бар"
        EquipmentId.V103, EquipmentId.H102 -> "Охлажд.: ${String.format("%.1f", state.flowCoolant)} м³/ч"
        EquipmentId.V104 -> "Выход: ${String.format("%.1f", state.flowProduct)} м³/ч"
        EquipmentId.V105 -> "Сброс: ${String.format("%.1f", state.flowRelief)} м³/ч"
        EquipmentId.HEATER -> "T-201: ${state.tempR201.toInt()}°C (цель 75–95°C)"
    }

    val accent = when {
        isJammed || isTripped -> StatusCritical
        eq == EquipmentId.HEATER -> ScadaAmber
        eq == EquipmentId.V105 -> ScadaAmber
        else -> ScadaCyan
    }

    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ScadaSurfaceElevated)
            .border(1.dp, if (isJammed || isTripped) StatusCritical else ScadaBorder, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = eq.tag,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                    )
                    Text(
                        text = eq.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = liveFlowLabel,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.5.sp,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (supportsAuto && !isJammed && !isTripped) {
                OutlinedButton(
                    onClick = { onToggleAuto(eq) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    border = BorderStroke(1.dp, if (isAuto) StatusNormal else ScadaBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isAuto) StatusNormal.copy(alpha = 0.16f) else Color.Transparent,
                        contentColor = if (isAuto) StatusNormal else TextSecondary,
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("faceplate_auto_toggle"),
                ) {
                    Text(
                        text = if (isAuto) "АВТО" else "РУЧ",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Fault recovery actions directly in the Faceplate!
        if (isTripped) {
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = onResetPumpTrip,
                colors = ButtonDefaults.buttonColors(containerColor = StatusCritical, contentColor = TextPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("reset_pump_trip_button"),
            ) {
                Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "СБРОСИТЬ ЗАЩИТУ И ЗАПУСТИТЬ Н-101",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        } else if (isJammed) {
            val jamFault = state.activeFaults.firstOrNull { it.type == FaultType.VALVE_JAM }
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = onUnjamV103,
                colors = ButtonDefaults.buttonColors(containerColor = StatusCritical, contentColor = TextPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("unjam_valve_button"),
            ) {
                Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "РАСКЛИНИТЬ V-103 (${jamFault?.fixProgress ?: 0}/${jamFault?.fixRequired ?: 3})",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        } else {
            // Normal slider + preset / power controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Slider(
                    value = sliderValue,
                    onValueChange = { next ->
                        when {
                            eq == EquipmentId.HEATER -> onHeaterChange(next)
                            isPump -> onPumpSpeedChange(eq, next)
                            else -> onValveChange(eq, next)
                        }
                    },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = accent,
                        activeTrackColor = accent,
                        inactiveTrackColor = ScadaSurfaceHigh,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("faceplate_slider"),
                )
                Text(
                    text = "${sliderValue.toInt()}%",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    modifier = Modifier.width(42.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (isPump) {
                    val pumpOn = if (eq == EquipmentId.H101) state.pumpH101On else state.pumpH102On
                    Button(
                        onClick = { onTogglePump(eq) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (pumpOn) StatusNormal else ScadaSurfaceHigh,
                            contentColor = if (pumpOn) ScadaBgDeep else TextPrimary,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1.4f)
                            .heightIn(min = 48.dp)
                            .testTag("faceplate_pump_power"),
                    ) {
                        Icon(Icons.Default.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (pumpOn) "РАБОТА (СТОП)" else "ПУСК НАСОСА",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                    QuickPresetButton("60%", Modifier.weight(0.7f)) { onPumpSpeedChange(eq, 60f) }
                    QuickPresetButton("100%", Modifier.weight(0.7f)) { onPumpSpeedChange(eq, 100f) }
                } else {
                    for (preset in listOf(0, 35, 65, 100)) {
                        QuickPresetButton("$preset%", Modifier.weight(1f)) {
                            if (eq == EquipmentId.HEATER) onHeaterChange(preset.toFloat())
                            else onValveChange(eq, preset.toFloat())
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickPresetButton(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
        border = BorderStroke(1.dp, ScadaBorder),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag("preset_${label.replace("%", "")}"),
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimary,
            maxLines = 1,
        )
    }
}
