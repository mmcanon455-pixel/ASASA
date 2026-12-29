package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.ScadaState
import com.example.game.ShiftScenario
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ScadaBorder
import com.example.ui.theme.ScadaCyan
import com.example.ui.theme.ScadaSurface
import com.example.ui.theme.ScadaSurfaceElevated
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusNormal
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun TopHudBar(
    scenario: ShiftScenario,
    state: ScadaState,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onOpenHelp: () -> Unit,
    onPause: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val quotaProgress = (state.deliveredM3 / scenario.quotaM3).coerceIn(0f, 1f)
    val mins = (state.remainingSec / 60f).toInt()
    val secs = (state.remainingSec % 60f).toInt()
    val timeText = String.format("%02d:%02d", mins, secs)

    val integrityColor = when {
        state.integrity >= 65f -> StatusNormal
        state.integrity >= 35f -> StatusWarning
        else -> StatusCritical
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(ScadaSurface)
            .border(width = 1.dp, color = ScadaBorder)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = scenario.code,
                        style = MaterialTheme.typography.labelMedium,
                        color = ScadaCyan,
                        maxLines = 1,
                    )
                    val specColor = if (state.isInSpec) StatusNormal else StatusWarning
                    Text(
                        text = if (state.isInSpec) "НОРМА" else "ВНЕ РЕЖИМА",
                        style = MaterialTheme.typography.labelSmall,
                        color = specColor,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(specColor.copy(alpha = 0.16f))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = scenario.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            IconButton(
                onClick = onToggleMute,
                modifier = Modifier.testTag("hud_mute_button"),
            ) {
                Icon(
                    imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = if (isMuted) "Включить звук" else "Выключить звук",
                    tint = if (isMuted) StatusWarning else TextSecondary,
                    modifier = Modifier.size(22.dp),
                )
            }
            IconButton(
                onClick = onOpenHelp,
                modifier = Modifier.testTag("hud_help_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                    contentDescription = "Памятка оператора",
                    tint = TextSecondary,
                    modifier = Modifier.size(22.dp),
                )
            }
            IconButton(
                onClick = onPause,
                modifier = Modifier.testTag("hud_pause_button"),
            ) {
                Icon(
                    imageVector = Icons.Default.Pause,
                    contentDescription = "Пауза",
                    tint = ScadaCyan,
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HudKpiPill(
                label = "ПЛАН",
                value = "${state.deliveredM3.toInt()}/${scenario.quotaM3.toInt()} м³",
                valueColor = ScadaCyan,
                modifier = Modifier.weight(1.2f),
            )
            HudKpiPill(
                label = "ВРЕМЯ",
                value = timeText,
                valueColor = if (state.remainingSec < 25f) StatusWarning else TextPrimary,
                modifier = Modifier.weight(0.9f),
            )
            HudKpiPill(
                label = "ЦЕЛОСТН.",
                value = "${state.integrity.toInt()}%",
                valueColor = integrityColor,
                modifier = Modifier.weight(0.95f),
            )
            HudKpiPill(
                label = "БАЛЛЫ",
                value = "${state.score}",
                valueColor = TextPrimary,
                modifier = Modifier.weight(0.85f),
            )
        }

        Spacer(modifier = Modifier.height(5.dp))

        LinearProgressIndicator(
            progress = { quotaProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp)),
            color = if (state.isInSpec) StatusNormal else ScadaCyan,
            trackColor = ScadaSurfaceElevated,
        )
    }
}

@Composable
private fun HudKpiPill(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(ScadaSurfaceElevated)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 8.sp,
            color = TextSecondary,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.width(1.dp))
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
