package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.material3.minimumInteractiveComponentSize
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
import com.example.game.EXTENDED_PLANT_SPECS
import com.example.game.ExtendedPlantEngine
import com.example.game.ExtendedPlantState
import com.example.game.GenericControlUi
import com.example.game.PlantId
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
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ExtendedPlantControlDeck(
    plant: PlantId,
    state: ExtendedPlantState,
    onSelect: (String) -> Unit,
    onValueChange: (String, Float) -> Unit,
    onTogglePump: () -> Unit,
    onFixFault: (String) -> Unit,
    onTogglePidTempAuto: () -> Unit,
    onAdjustPidTempSp: (Float) -> Unit,
    onCyclePidTempGain: () -> Unit,
    onTogglePidPressAuto: () -> Unit,
    onAdjustPidPressSp: (Float) -> Unit,
    onCyclePidPressGain: () -> Unit,
    onEmergencyShutdown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val spec = EXTENDED_PLANT_SPECS.getValue(plant)
    val controls = ExtendedPlantEngine.controlsFor(plant, state)
    val selected = controls.firstOrNull { it.id == state.selectedControlId } ?: controls.firstOrNull()

    val tempStep = ((spec.tempMax - spec.tempMin) * 0.03f).coerceAtLeast(0.5f)
    val pressStep = ((spec.pressMax - spec.pressMin) * 0.04f).coerceAtLeast(0.2f)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Two Real Discrete PID Controller Faceplates
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PidControllerCard(
                title = "ПИД-Т • ${spec.actTempTag}",
                pvText = "${String.format("%.1f", state.temp)} ${spec.tempUnit}",
                spText = "${String.format("%.1f", state.pidTempSp)} ${spec.tempUnit}",
                outPct = state.actTemp,
                isAuto = state.pidTempAuto,
                gainPreset = state.pidTempGainPreset,
                inBand = state.temp in spec.tempNormMin..spec.tempNormMax,
                onToggleAuto = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onTogglePidTempAuto()
                },
                onDecSp = { onAdjustPidTempSp(-tempStep) },
                onIncSp = { onAdjustPidTempSp(tempStep) },
                onCycleGain = onCyclePidTempGain,
                testTagPrefix = "pid_temp",
                modifier = Modifier.weight(1f),
            )
            PidControllerCard(
                title = "ПИД-P • ${spec.actPressTag}",
                pvText = "${String.format("%.1f", state.press)} ${spec.pressUnit}",
                spText = "${String.format("%.1f", state.pidPressSp)} ${spec.pressUnit}",
                outPct = state.actPress,
                isAuto = state.pidPressAuto,
                gainPreset = state.pidPressGainPreset,
                inBand = state.press in spec.pressNormMin..spec.pressNormMax,
                onToggleAuto = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onTogglePidPressAuto()
                },
                onDecSp = { onAdjustPidPressSp(-pressStep) },
                onIncSp = { onAdjustPidPressSp(pressStep) },
                onCycleGain = onCyclePidPressGain,
                testTagPrefix = "pid_press",
                modifier = Modifier.weight(1f),
            )
        }

        // Selected Equipment Faceplate
        if (selected != null) {
            ExtFaceplate(
                ctrl = selected,
                onValueChange = { onValueChange(selected.id, it) },
                onTogglePump = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onTogglePump()
                },
                onFixFault = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onFixFault(selected.id)
                },
            )
        }

        // Control chip grid (3 per row x 2 rows)
        controls.chunked(3).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                rowItems.forEach { item ->
                    val isSel = selected?.id == item.id
                    val accent = when {
                        item.isFaulted -> StatusCritical
                        item.isWarning -> StatusWarning
                        item.isAccentGreen -> StatusNormal
                        item.isAccentAmber -> ScadaAmber
                        item.valueLabel == "СТОП" || item.valueLabel == "0%" -> StatusOff
                        else -> ScadaCyan
                    }
                    val shape = RoundedCornerShape(10.dp)
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .clip(shape)
                            .border(
                                width = if (isSel) 2.dp else 1.dp,
                                color = if (item.isFaulted) StatusCritical else if (isSel) ScadaCyan else ScadaBorder,
                                shape = shape,
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(item.id)
                            }
                            .testTag("ext_chip_${item.id}"),
                        color = if (isSel) ScadaSurfaceHigh else ScadaSurface,
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = item.tag,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSel) ScadaCyan else TextPrimary,
                                maxLines = 1,
                            )
                            Text(
                                text = item.valueLabel,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = accent,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        // Emergency Shutdown (ПАЗ)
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
                .testTag("ext_esd_button"),
        ) {
            Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "АО СТОП (ПАЗ): ${plant.code}",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PidControllerCard(
    title: String,
    pvText: String,
    spText: String,
    outPct: Float,
    isAuto: Boolean,
    gainPreset: Int,
    inBand: Boolean,
    onToggleAuto: () -> Unit,
    onDecSp: () -> Unit,
    onIncSp: () -> Unit,
    onCycleGain: () -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier,
) {
    val modeColor = if (isAuto) StatusNormal else TextSecondary
    val pvColor = if (inBand) StatusNormal else StatusWarning
    val gainLabel = when (gainPreset) {
        0 -> "МЯГКО"
        2 -> "АГРЕСС."
        else -> "НОРМА"
    }
    val shape = RoundedCornerShape(12.dp)

    Column(
        modifier = modifier
            .clip(shape)
            .background(ScadaSurfaceElevated)
            .border(1.2.dp, if (isAuto) StatusNormal.copy(alpha = 0.7f) else ScadaBorder, shape)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = title,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = ScadaCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.Default.Tune,
                contentDescription = "ПИД-регулятор",
                tint = modeColor,
                modifier = Modifier.size(14.dp),
            )
        }

        // PV / SP / OUT readout
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "PV $pvText",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = pvColor,
                maxLines = 1,
            )
            Text(
                text = "${outPct.toInt()}%",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                maxLines = 1,
            )
        }

        // AUTO / MANUAL toggle (48dp target)
        Button(
            onClick = onToggleAuto,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isAuto) StatusNormal else ScadaSurfaceHigh,
                contentColor = if (isAuto) ScadaBgDeep else TextPrimary,
            ),
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("${testTagPrefix}_auto_button"),
        ) {
            Text(
                text = if (isAuto) "АВТО ПИД" else "РУЧНОЙ",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }

        // Setpoint SP +/- buttons (each 48dp minimum touch target)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, ScadaBorder, RoundedCornerShape(8.dp))
                    .clickable(onClick = onDecSp)
                    .testTag("${testTagPrefix}_sp_dec"),
                color = ScadaSurface,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Remove, contentDescription = "Уменьшить уставку SP", tint = TextPrimary, modifier = Modifier.size(18.dp))
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Text("SP", fontFamily = JetBrainsMonoFontFamily, fontSize = 8.sp, color = TextSecondary)
                Text(spText, fontFamily = JetBrainsMonoFontFamily, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = ScadaAmber, maxLines = 1)
            }
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, ScadaBorder, RoundedCornerShape(8.dp))
                    .clickable(onClick = onIncSp)
                    .testTag("${testTagPrefix}_sp_inc"),
                color = ScadaSurface,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Add, contentDescription = "Увеличить уставку SP", tint = TextPrimary, modifier = Modifier.size(18.dp))
                }
            }
        }

        // Gain preset cycle chip
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(8.dp))
                .border(1.dp, ScadaBorder, RoundedCornerShape(8.dp))
                .clickable(onClick = onCycleGain)
                .testTag("${testTagPrefix}_gain_button"),
            color = ScadaSurface,
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                Text(
                    text = "Коэф.: $gainLabel",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ScadaCyan,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ExtFaceplate(
    ctrl: GenericControlUi,
    onValueChange: (Float) -> Unit,
    onTogglePump: () -> Unit,
    onFixFault: () -> Unit,
) {
    val accent = when {
        ctrl.isFaulted -> StatusCritical
        ctrl.isWarning -> StatusWarning
        ctrl.isAccentGreen -> StatusNormal
        ctrl.isAccentAmber -> ScadaAmber
        else -> ScadaCyan
    }
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ScadaSurfaceElevated)
            .border(1.dp, if (ctrl.isFaulted) StatusCritical else ScadaBorder, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = ctrl.tag,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
            Text(
                text = ctrl.title,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        Text(
            text = ctrl.subLabel,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        if (ctrl.faultActionLabel != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = onFixFault,
                colors = ButtonDefaults.buttonColors(containerColor = StatusCritical, contentColor = TextPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("ext_fix_fault_button"),
            ) {
                Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = ctrl.faultActionLabel,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Slider(
                    value = ctrl.value.coerceIn(0f, 100f),
                    onValueChange = onValueChange,
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = accent,
                        activeTrackColor = accent,
                        inactiveTrackColor = ScadaSurfaceHigh,
                    ),
                    modifier = Modifier.weight(1f).testTag("ext_slider"),
                )
                Text(
                    text = "${ctrl.value.toInt()}%",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    modifier = Modifier.width(42.dp),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (ctrl.isToggleable) {
                    Button(
                        onClick = onTogglePump,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (ctrl.isOn) StatusNormal else ScadaSurfaceHigh,
                            contentColor = if (ctrl.isOn) ScadaBgDeep else TextPrimary,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1.4f)
                            .heightIn(min = 48.dp)
                            .testTag("ext_toggle_pump_button"),
                    ) {
                        Icon(Icons.Default.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (ctrl.isOn) "РАБОТА (СТОП)" else "ПУСК / ВКЛ",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                    for (preset in listOf(50, 85)) {
                        OutlinedButton(
                            onClick = { onValueChange(preset.toFloat()) },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                            border = BorderStroke(1.dp, ScadaBorder),
                            modifier = Modifier.weight(0.7f).heightIn(min = 48.dp),
                        ) {
                            Text("$preset%", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = TextPrimary)
                        }
                    }
                } else {
                    for (preset in listOf(0, 25, 50, 80, 100)) {
                        OutlinedButton(
                            onClick = { onValueChange(preset.toFloat()) },
                            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 0.dp),
                            border = BorderStroke(1.dp, ScadaBorder),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Text("$preset%", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = TextPrimary, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
