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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.GenericControlUi
import com.example.game.MultiPlantEngine
import com.example.game.MultiPlantState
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
fun MultiPlantControlDeck(
    plant: PlantId,
    state: MultiPlantState,
    onSelect: (String) -> Unit,
    onValueChange: (String, Float) -> Unit,
    onToggle: (String) -> Unit,
    onFixFault: (String) -> Unit,
    onEmergencyShutdown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val controls = MultiPlantEngine.controlsFor(plant, state)
    val selected = controls.firstOrNull { it.id == state.selectedControlId } ?: controls.firstOrNull()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Faceplate for selected control
        if (selected != null) {
            MultiFaceplate(
                ctrl = selected,
                onValueChange = { onValueChange(selected.id, it) },
                onToggle = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggle(selected.id)
                },
                onFixFault = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onFixFault(selected.id)
                },
            )
        }

        // Control chip grid (4 per row)
        controls.chunked(4).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                rowItems.forEach { item ->
                    val isSel = selected?.id == item.id
                    val accent = when {
                        item.isFaulted -> StatusCritical
                        item.isWarning -> StatusWarning
                        item.isAccentAmber -> ScadaAmber
                        item.isAccentGreen -> StatusNormal
                        item.valueLabel == "СТОП" || item.valueLabel == "0%" || item.valueLabel == "ВЫКЛ" -> StatusOff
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
                                color = if (item.isFaulted) StatusCritical else if (item.isWarning) StatusWarning else if (isSel) ScadaCyan else ScadaBorder,
                                shape = shape,
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(item.id)
                            }
                            .testTag("m_chip_${item.id}"),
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
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = accent,
                                maxLines = 1,
                            )
                        }
                    }
                }
                repeat(4 - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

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
                .testTag("multi_esd_button"),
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
private fun MultiFaceplate(
    ctrl: GenericControlUi,
    onValueChange: (Float) -> Unit,
    onToggle: () -> Unit,
    onFixFault: () -> Unit,
) {
    val accent = when {
        ctrl.isFaulted -> StatusCritical
        ctrl.isWarning -> StatusWarning
        ctrl.isAccentAmber -> ScadaAmber
        ctrl.isAccentGreen -> StatusNormal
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
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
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
                    )
                }
                Text(
                    text = ctrl.subLabel,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.5.sp,
                    color = if (ctrl.isWarning) StatusWarning else TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (ctrl.faultActionLabel != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = onFixFault,
                colors = ButtonDefaults.buttonColors(containerColor = StatusCritical, contentColor = TextPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("multi_fix_fault_button"),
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
            val isBinaryOnly = ctrl.id in setOf("ref_a", "ref_b", "mill")
            if (!isBinaryOnly) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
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
                        modifier = Modifier
                            .weight(1f)
                            .testTag("multi_slider"),
                    )
                    Text(
                        text = "${ctrl.value.toInt()}%",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        modifier = Modifier.width(42.dp),
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(8.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (ctrl.isToggleable) {
                    Button(
                        onClick = onToggle,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (ctrl.isOn) StatusNormal else ScadaSurfaceHigh,
                            contentColor = if (ctrl.isOn) ScadaBgDeep else TextPrimary,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(if (isBinaryOnly) 1f else 1.4f)
                            .heightIn(min = 48.dp)
                            .testTag("multi_toggle_button"),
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
                    if (!isBinaryOnly) {
                        for (preset in listOf(50, 85)) {
                            OutlinedButton(
                                onClick = { onValueChange(preset.toFloat()) },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                border = BorderStroke(1.dp, ScadaBorder),
                                modifier = Modifier
                                    .weight(0.7f)
                                    .heightIn(min = 48.dp),
                            ) {
                                Text("$preset%", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = TextPrimary)
                            }
                        }
                    }
                } else {
                    for (preset in listOf(0, 25, 50, 80, 100)) {
                        OutlinedButton(
                            onClick = { onValueChange(preset.toFloat()) },
                            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 0.dp),
                            border = BorderStroke(1.dp, ScadaBorder),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                        ) {
                            Text("$preset%", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = TextPrimary, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
