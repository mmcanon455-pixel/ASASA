package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.game.GamePhase
import com.example.game.ScadaState
import com.example.game.ShiftScenario
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ScadaAmber
import com.example.ui.theme.ScadaBgDeep
import com.example.ui.theme.ScadaBorder
import com.example.ui.theme.ScadaCyan
import com.example.ui.theme.ScadaSurface
import com.example.ui.theme.ScadaSurfaceElevated
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusNormal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun PauseDialog(
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onMenu: () -> Unit,
) {
    Dialog(onDismissRequest = onResume) {
        val shape = RoundedCornerShape(16.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(ScadaSurface)
                .border(1.dp, ScadaBorder, shape)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Default.PauseCircle, contentDescription = null, tint = ScadaCyan, modifier = Modifier.size(42.dp))
            Text("Смена на паузе", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onResume,
                colors = ButtonDefaults.buttonColors(containerColor = ScadaCyan, contentColor = ScadaBgDeep),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("pause_resume_button"),
            ) { Text("Продолжить") }
            OutlinedButton(
                onClick = onRestart,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("pause_restart_button"),
            ) { Text("Перезапустить смену", color = TextPrimary) }
            OutlinedButton(
                onClick = onMenu,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("pause_menu_button"),
            ) { Text("К выбору смен", color = TextSecondary) }
        }
    }
}

@Composable
fun ShiftResultDialog(
    phase: GamePhase,
    scenario: ShiftScenario,
    state: ScadaState,
    onRestart: () -> Unit,
    onMenu: () -> Unit,
) {
    val isWon = phase == GamePhase.WON
    val accent = if (isWon) StatusNormal else StatusCritical

    Dialog(onDismissRequest = {}) {
        val shape = RoundedCornerShape(18.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(ScadaSurface)
                .border(1.5.dp, accent, shape)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = if (isWon) Icons.Default.CheckCircle else Icons.Default.Error,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(48.dp),
            )
            Text(
                text = if (isWon) "План выполнен!" else "Аварийный останов",
                style = MaterialTheme.typography.headlineMedium,
                color = accent,
            )
            Text(
                text = if (isWon) {
                    "Установка ${scenario.code} отработала стабильно."
                } else {
                    state.failureReason ?: "Превышены допустимые технологические пределы."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ScadaSurfaceElevated)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ResultMetricRow("Произведено (в норме)", "${String.format("%.1f", state.deliveredM3)} / ${scenario.quotaM3.toInt()} м³", ScadaCyan)
                ResultMetricRow("Целостность блока", "${state.integrity.toInt()}%", if (state.integrity > 40f) StatusNormal else StatusCritical)
                ResultMetricRow("Сбоев устранено", "${state.faultsResolved} / ${state.alarmsTriggered}", ScadaAmber)
                ResultMetricRow("Итоговые баллы", "${state.score}", TextPrimary)
            }

            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onRestart,
                colors = ButtonDefaults.buttonColors(containerColor = ScadaCyan, contentColor = ScadaBgDeep),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("result_restart_button"),
            ) { Text("Повторить смену") }
            OutlinedButton(
                onClick = onMenu,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("result_menu_button"),
            ) { Text("К выбору смен", color = TextPrimary) }
        }
    }
}

@Composable
private fun ResultMetricRow(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor,
        )
    }
}

@Composable
fun HelpDialog(onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose) {
        val shape = RoundedCornerShape(16.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(ScadaSurface)
                .border(1.dp, ScadaBorder, shape)
                .padding(18.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Памятка оператора АСУ ТП", style = MaterialTheme.typography.titleLarge, color = ScadaCyan)
            HelpBullet("Регламент Р-201", "Держите T-201 в окне 72–98°C, P-201 в 2.8–5.5 бар и L-201 в 25–88%. Тогда выход через V-104 идёт в зачёт плана на максимальной скорости!")
            HelpBullet("Звуковые тревоги", "При аварии звучит сирена. Нажмите «КВИТ» на красном баннере, чтобы подтвердить и отключить звук тревоги.")
            HelpBullet("Перегрев и скачок давления", "Снижайте ТЭН-1, включайте насос охлаждения Н-102 и открывайте V-103. При критическом давлении приоткройте сброс V-105.")
            HelpBullet("Падение давления", "Прикройте выход V-104 и сброс V-105, увеличьте обороты питательного насоса Н-101.")
            HelpBullet("Отказ Н-101 / Клин V-103", "Используйте кнопку «СБРОСИТЬ Н-101» или 3 раза нажмите «РАСКЛИНИТЬ V-103» прямо на баннере или панели управления.")
            HelpBullet("Режим АВТО (ПИД)", "Кнопка АВТО удерживает параметр в норме, но при серьёзных сбоях требуется ручное вмешательство.")
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = onClose,
                colors = ButtonDefaults.buttonColors(containerColor = ScadaCyan, contentColor = ScadaBgDeep),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("help_close_button"),
            ) { Text("Понятно") }
        }
    }
}

@Composable
private fun HelpBullet(title: String, body: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(ScadaSurfaceElevated)
            .padding(10.dp),
    ) {
        Text(
            text = title,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = ScadaAmber,
        )
        Text(text = body, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
    }
}
