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
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.HelpOutline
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
import com.example.game.EXTENDED_PLANT_SPECS
import com.example.game.GamePhase
import com.example.game.PlantId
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
    onExitApp: () -> Unit,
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
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("pause_resume_button"),
            ) { Text("Продолжить") }
            OutlinedButton(
                onClick = onRestart,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("pause_restart_button"),
            ) { Text("Перезапустить смену", color = TextPrimary) }
            OutlinedButton(
                onClick = onMenu,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("pause_menu_button"),
            ) { Text("К выбору мнемосхемы", color = TextSecondary) }
            OutlinedButton(
                onClick = onExitApp,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("pause_exit_button"),
            ) {
                Icon(Icons.Default.ExitToApp, contentDescription = null, tint = StatusCritical, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text("Закрыть приложение", color = StatusCritical)
            }
        }
    }
}

@Composable
fun ShiftResultDialog(
    phase: GamePhase,
    plant: PlantId,
    code: String,
    delivered: Float,
    quota: Float,
    integrity: Float,
    faultsResolved: Int,
    alarmsTriggered: Int,
    score: Int,
    failureReason: String?,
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
                text = if (isWon) "Линия $code отработала стабильно." else failureReason ?: "Превышены допустимые пределы.",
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
                ResultMetricRow("Выработка", "${String.format("%.1f", delivered)} / ${quota.toInt()} ${plant.unitLabel}", ScadaCyan)
                ResultMetricRow("Целостность линии", "${integrity.toInt()}%", if (integrity > 40f) StatusNormal else StatusCritical)
                ResultMetricRow("Сбоев устранено", "$faultsResolved / $alarmsTriggered", ScadaAmber)
                ResultMetricRow("Итоговые баллы", "$score", TextPrimary)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onRestart,
                colors = ButtonDefaults.buttonColors(containerColor = ScadaCyan, contentColor = ScadaBgDeep),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("result_restart_button"),
            ) { Text("Повторить смену") }
            OutlinedButton(
                onClick = onMenu,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("result_menu_button"),
            ) { Text("Выбрать другую линию", color = TextPrimary) }
        }
    }
}

@Composable
private fun ResultMetricRow(label: String, value: String, valueColor: Color) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Text(text = value, fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = valueColor)
    }
}

@Composable
fun HelpDialog(plant: PlantId, onClose: () -> Unit) {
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
            Text("Памятка: ${plant.code}", style = MaterialTheme.typography.titleLarge, color = ScadaCyan)
            when (plant) {
                PlantId.TEPLO_01 -> {
                    HelpBullet("Регламент Р-201", "Держите T-201 в 72–98°C, P-201 в 2.8–5.5 бар и L-201 в 25–88%.")
                    HelpBullet("Перегрев и давление", "Снижайте ТЭН-1, включайте Н-102 и открывайте V-103. При скачке давления откройте V-105.")
                    HelpBullet("Отказы", "Сбрасывайте защиту Н-101 или расклинивайте V-103 (3 нажатия).")
                }
                PlantId.DOSING_02 -> {
                    HelpBullet("Пропорция А:Б", "Удерживайте долю реагента А в диапазоне 56–70% с помощью насосов Н-А/Н-Б и клапанов V-А/V-Б.")
                    HelpBullet("Температура и уровень", "Держите температуру смеси С-201 ниже 64°C и уровень 22–88%. Следите за подпиткой баков ПИТ-А/Б.")
                    HelpBullet("Неисправности", "Сбрасывайте Н-А при отказе и расклинивайте V-Б вручную (3 нажатия).")
                }
                PlantId.CEMENT_03 -> {
                    HelpBullet("Хим. анализ (ГОСТ)", "Держите состав: Клинкер 77–87%, Гипс 3.8–8.5%, Добавки (шлак) 8.5–15.5%. Перебор любого компонента даёт БРАК!")
                    HelpBullet("Температура и загрузка ШМ-1", "Следите, чтобы мельница не перегревалась (>104°C) и не перегружалась (>88%). Открывайте аспирацию АСП!")
                    HelpBullet("Отказы", "Расклинивайте дозатор гипса Д-2 (3 нажатия), сбрасывайте привод ШМ-1 при перегрузке.")
                }
                PlantId.BOILER_04 -> {
                    HelpBullet("Баланс котла КБ-1", "Держите T пара 360–470°C, давление 32–54 бар, уровень барабана 30–82% и обороты турбины ~3000 об/мин.")
                    HelpBullet("Горение", "Регулируйте воздух В-101 близко к подаче топлива Г-101. При скачке давления открывайте V-СБР.")
                    HelpBullet("Аварии", "Выполняйте розжиг Г-101 при погасании и сброс питательного насоса НП-1 при отказе.")
                }
                PlantId.WATER_05 -> {
                    HelpBullet("Два насоса и сеть", "Включайте резервный насос Н-2 при отказе Н-1. Держите давление сети 3.0–5.6 бар.")
                    HelpBullet("Фильтр Ф-101", "Когда загрязнение превышает 75%, открывайте промывку ПРОМ, пока фильтр не очистится.")
                    HelpBullet("Качество воды", "Удерживайте остаточный хлор ХЛ-1 строго в пределах 0.35–1.25 мг/л.")
                }
                else -> {
                    val spec = EXTENDED_PLANT_SPECS[plant]
                    if (spec != null) {
                        HelpBullet(
                            "Технологический регламент",
                            "Держите ${spec.tempTag} в диапазоне ${spec.tempNormMin.toInt()}–${spec.tempNormMax.toInt()} ${spec.tempUnit}, " +
                                "${spec.pressTag} в ${String.format("%.1f", spec.pressNormMin)}–${String.format("%.1f", spec.pressNormMax)} ${spec.pressUnit} " +
                                "и ${spec.levelTag} в 22–90%.",
                        )
                        HelpBullet(
                            "ПИД-регулирование (АВТО)",
                            "Включите «АВТО ПИД» на карточках ПИД-Т и ПИД-P, чтобы контроллер сам удерживал клапаны ${spec.actTempTag} и ${spec.actPressTag} на уставке SP.",
                        )
                        HelpBullet(
                            "Отказы и аварии",
                            "При заклинивании ${spec.actCoolTag} нажмите «РАСКЛИНИТЬ» 3 раза. При отказе ${spec.pumpTag} нажмите «СБРОСИТЬ». При скачке давления приоткройте ${spec.reliefTag}.",
                        )
                    }
                }
            }
            HelpBullet("Звук тревоги", "Нажмите «КВИТ» на красном баннере, чтобы подтвердить сбой и отключить сирену.")
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = onClose,
                colors = ButtonDefaults.buttonColors(containerColor = ScadaCyan, contentColor = ScadaBgDeep),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("help_close_button"),
            ) { Text("Понятно") }
        }
    }
}

@Composable
fun FaqDialog(onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose) {
        val shape = RoundedCornerShape(16.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(ScadaSurface)
                .border(1.dp, ScadaCyan.copy(alpha = 0.7f), shape)
                .padding(18.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.HelpOutline, contentDescription = null, tint = ScadaCyan, modifier = Modifier.size(26.dp))
                Text("FAQ — Как играть", style = MaterialTheme.typography.titleLarge, color = ScadaCyan)
            }
            HelpBullet(
                "1. Цель смены",
                "Выберите одну из 15 технологических мнемосхем и уровень сложности. За отведённое время выполните план выработки, сохранив целостность линии выше 0%.",
            )
            HelpBullet(
                "2. Управление схемой",
                "Нажимайте прямо на клапаны, насосы и аппараты на схеме (или на плитки снизу). Регулируйте открытие задвижек ползунком или кнопками 0%–100%.",
            )
            HelpBullet(
                "3. ПИД-регуляторы (10 линий)",
                "На линиях с тегом «ПИД» доступны два дискретных ПИД-контура (ПИД-Т и ПИД-P). Нажмите «АВТО ПИД» для автоудержания уставки SP, двигайте SP кнопками − / + и выбирайте отклик: МЯГКО, НОРМА или АГРЕСС.",
            )
            HelpBullet(
                "4. Аварии и звук (КВИТ)",
                "При сбоях звучит сирена и мигает красный баннер. Нажмите «КВИТ», чтобы подтвердить тревогу и выключить звук, затем устраните причину (расклинить 3 раза, сбросить защиту, сбросить давление).",
            )
            HelpBullet(
                "5. Статусы и тренды",
                "НОРМА / ГОСТ — максимальная выработка и очки. ОТКЛ. / БРАК — падение качества. АВАРИЯ — снижается целостность. Вкладка «Тренды» показывает графики и зелёный коридор нормы (на ПИД-линиях видна пунктирная линия SP).",
            )
            HelpBullet(
                "6. Аварийный останов (ПАЗ)",
                "Кнопка «АО СТОП (ПАЗ)» экстренно закрывает подачу, включает охлаждение и открывает сброс давления — используйте при угрозе аварии.",
            )
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = onClose,
                colors = ButtonDefaults.buttonColors(containerColor = ScadaCyan, contentColor = ScadaBgDeep),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("faq_close_button"),
            ) { Text("Закрыть справку") }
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
        Text(text = title, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ScadaAmber)
        Text(text = body, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
    }
}
