package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.ActiveFault
import com.example.game.AlarmSeverity
import com.example.game.FaultType
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ScadaBgDeep
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusCriticalBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AlarmBanner(
    activeFaults: List<ActiveFault>,
    onAcknowledge: (Long) -> Unit,
    onQuickAction: (ActiveFault) -> Unit,
    modifier: Modifier = Modifier,
) {
    val topFault = activeFaults
        .sortedWith(compareByDescending<ActiveFault> { !it.acknowledged }.thenByDescending { it.type.severity.priority })
        .firstOrNull()

    AnimatedVisibility(
        visible = topFault != null,
        enter = expandVertically(),
        exit = shrinkVertically(),
        modifier = modifier,
    ) {
        if (topFault != null) {
            val isCrit = topFault.type.severity == AlarmSeverity.CRITICAL
            val baseBg = if (isCrit) StatusCriticalBg else StatusWarningBg
            val accent = if (isCrit) StatusCritical else StatusWarning

            val transition = rememberInfiniteTransition(label = "alarm_flash")
            val borderColor by transition.animateColor(
                initialValue = accent,
                targetValue = if (!topFault.acknowledged) accent.copy(alpha = 0.25f) else accent.copy(alpha = 0.65f),
                animationSpec = infiniteRepeatable(tween(460, easing = LinearEasing), RepeatMode.Reverse),
                label = "alarm_border",
            )

            val shape = RoundedCornerShape(10.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(baseBg)
                    .border(1.8.dp, borderColor, shape)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (isCrit) Icons.Default.NotificationsActive else Icons.Default.Warning,
                        contentDescription = topFault.type.severity.label,
                        tint = accent,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = topFault.type.severity.label,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = ScadaBgDeep,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(accent)
                                    .padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                            Text(
                                text = topFault.type.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = topFault.type.hint,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!topFault.acknowledged) {
                        OutlinedButton(
                            onClick = { onAcknowledge(topFault.id) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, accent),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("alarm_ack_button"),
                        ) {
                            Text(
                                text = "КВИТ (ЗВУК)",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = accent,
                            )
                        }
                    }

                    val actionText = when (topFault.type) {
                        FaultType.PUMP_TRIP -> "СБРОСИТЬ Н-101"
                        FaultType.VALVE_JAM -> "РАСКЛИНИТЬ (${topFault.fixProgress}/${topFault.fixRequired})"
                        else -> "К ${topFault.type.targetEquipment.tag}"
                    }

                    Button(
                        onClick = { onQuickAction(topFault) },
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = ScadaBgDeep),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("alarm_quick_action_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Build,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = actionText,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }

                if (!topFault.type.requiresManualAction && topFault.totalSec < 500f) {
                    Spacer(modifier = Modifier.height(5.dp))
                    LinearProgressIndicator(
                        progress = { (topFault.remainingSec / topFault.totalSec).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = accent,
                        trackColor = ScadaBgDeep.copy(alpha = 0.5f),
                    )
                }
            }
        }
    }
}
