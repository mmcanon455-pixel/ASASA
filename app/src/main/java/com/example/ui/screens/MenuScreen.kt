package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Factory
import androidx.compose.material.icons.filled.Forest
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.LocalBar
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.OilBarrel
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.game.DifficultyTier
import com.example.game.EXTENDED_PLANT_SPECS
import com.example.game.PlantId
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
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun MenuScreen(
    selectedPlant: PlantId,
    selectedDifficulty: DifficultyTier,
    selectedScenario: ShiftScenario,
    plantBestScores: Map<PlantId, Int>,
    plantCompleted: Set<PlantId>,
    showFaq: Boolean,
    onSelectPlant: (PlantId) -> Unit,
    onSelectDifficulty: (DifficultyTier) -> Unit,
    onOpenFaq: () -> Unit,
    onCloseFaq: () -> Unit,
    onExitApp: () -> Unit,
    onStartShift: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_scada_hero_1798520233375)
    } else null

    var filterTab by remember { mutableIntStateOf(0) } // 0 = All (15), 1 = Classic (5), 2 = PID (10)
    val visiblePlants = remember(filterTab) {
        when (filterTab) {
            1 -> PlantId.entries.filter { !it.isExtendedPidPlant }
            2 -> PlantId.entries.filter { it.isExtendedPidPlant }
            else -> PlantId.entries
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ScadaBgDeep)
            .safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Top Utility Bar with App Title + FAQ (?) + Exit (X)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "АСУ ТП • 15 МНЕМОСХЕМ",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = ScadaCyan,
                        letterSpacing = 0.8.sp,
                    )
                    Text("Пульт диспетчера", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ScadaSurface,
                        modifier = Modifier
                            .border(1.dp, ScadaCyan.copy(alpha = 0.6f), RoundedCornerShape(10.dp)),
                    ) {
                        IconButton(
                            onClick = onOpenFaq,
                            modifier = Modifier.testTag("menu_faq_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.HelpOutline,
                                contentDescription = "FAQ: как играть",
                                tint = ScadaCyan,
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ScadaSurface,
                        modifier = Modifier
                            .border(1.dp, StatusCritical.copy(alpha = 0.6f), RoundedCornerShape(10.dp)),
                    ) {
                        IconButton(
                            onClick = onExitApp,
                            modifier = Modifier.testTag("menu_exit_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Закрыть приложение",
                                tint = StatusCritical,
                            )
                        }
                    }
                }
            }

            // Hero Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, ScadaBorder, RoundedCornerShape(16.dp)),
            ) {
                AsyncImage(
                    model = R.drawable.img_scada_hero_1798520233375,
                    contentDescription = "Технологическая схема АСУ ТП",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, ScadaBgDeep.copy(alpha = 0.94f)))),
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp),
                ) {
                    Text(
                        text = "SCADA • 15 ЛИНИЙ • ПИД-РЕГУЛЯТОРЫ",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = ScadaCyan,
                        letterSpacing = 1.sp,
                    )
                    Text("АСУ ТП: Диспетчер", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                    Text(
                        text = "Классические и 10 новых линий с авто ПИД клапанов и температур.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            }

            // 1. Difficulty Tier Selector
            Text("Уровень сложности", style = MaterialTheme.typography.titleSmall, color = TextSecondary)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DifficultyTier.entries.forEach { tier ->
                    val isSel = tier == selectedDifficulty
                    val col = when (tier) {
                        DifficultyTier.EASY -> StatusNormal
                        DifficultyTier.MEDIUM -> ScadaAmber
                        DifficultyTier.HARD -> StatusCritical
                    }
                    val shape = RoundedCornerShape(10.dp)
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(shape)
                            .border(if (isSel) 2.dp else 1.dp, if (isSel) col else ScadaBorder, shape)
                            .clickable { onSelectDifficulty(tier) }
                            .testTag("diff_tier_${tier.name.lowercase()}"),
                        color = if (isSel) col.copy(alpha = 0.16f) else ScadaSurface,
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                            Text(
                                text = tier.label,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSel) col else TextSecondary,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // 2. Plant / Mimic Schematic Filter & Selector
            Text("Технологическая линия (мнемосхема)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val tabs = listOf("Все (15)", "Базовые (5)", "ПИД-линии (10)")
                tabs.forEachIndexed { idx, label ->
                    val active = filterTab == idx
                    val shape = RoundedCornerShape(10.dp)
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(shape)
                            .border(if (active) 1.6.dp else 1.dp, if (active) ScadaCyan else ScadaBorder, shape)
                            .clickable { filterTab = idx }
                            .testTag("plant_filter_$idx"),
                        color = if (active) ScadaCyan.copy(alpha = 0.16f) else ScadaSurface,
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                            Text(
                                text = label,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (active) ScadaCyan else TextSecondary,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            visiblePlants.forEach { plant ->
                PlantSelectionCard(
                    plant = plant,
                    selected = plant == selectedPlant,
                    bestScore = plantBestScores[plant] ?: 0,
                    completed = plant in plantCompleted,
                    onClick = { onSelectPlant(plant) },
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Start button with computed quota/time preview
            Button(
                onClick = onStartShift,
                colors = ButtonDefaults.buttonColors(containerColor = ScadaCyan, contentColor = ScadaBgDeep),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .testTag("start_shift_button"),
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.Start) {
                    Text(
                        text = "ЗАПУСТИТЬ: ${selectedPlant.code}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "План ${selectedScenario.quotaM3.toInt()} ${selectedPlant.unitLabel} • ${(selectedScenario.durationSec / 60).toInt()}м ${(selectedScenario.durationSec % 60).toInt()}с • ${selectedDifficulty.label}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 9.5.sp,
                        color = ScadaBgDeep.copy(alpha = 0.85f),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }

    if (showFaq) {
        FaqDialog(onClose = onCloseFaq)
    }
}

@Composable
private fun PlantSelectionCard(
    plant: PlantId,
    selected: Boolean,
    bestScore: Int,
    completed: Boolean,
    onClick: () -> Unit,
) {
    val icon: ImageVector = when (plant) {
        PlantId.TEPLO_01 -> Icons.Default.LocalFireDepartment
        PlantId.DOSING_02 -> Icons.Default.Science
        PlantId.CEMENT_03 -> Icons.Default.Factory
        PlantId.BOILER_04 -> Icons.Default.Bolt
        PlantId.WATER_05 -> Icons.Default.WaterDrop
        PlantId.NEFT_06 -> Icons.Default.OilBarrel
        PlantId.MILK_07 -> Icons.Default.LocalDrink
        PlantId.GAS_08 -> Icons.Default.Speed
        PlantId.GLASS_09 -> Icons.Default.Whatshot
        PlantId.PAPER_10 -> Icons.Default.Forest
        PlantId.METAL_11 -> Icons.Default.LocalFireDepartment
        PlantId.COLD_12 -> Icons.Default.AcUnit
        PlantId.BREW_13 -> Icons.Default.LocalBar
        PlantId.HVAC_14 -> Icons.Default.Air
        PlantId.BIOGAS_15 -> Icons.Default.Eco
    }
    val tierCol = if (plant.isExtendedPidPlant) {
        EXTENDED_PLANT_SPECS[plant]?.accentHex?.let { Color(it) } ?: ScadaCyan
    } else when (plant.complexityTag) {
        "БАЗОВАЯ" -> StatusNormal
        "СРЕДНЯЯ" -> ScadaCyan
        "СЛОЖНАЯ" -> ScadaAmber
        else -> StatusWarning
    }
    val shape = RoundedCornerShape(12.dp)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(if (selected) 2.dp else 1.dp, if (selected) ScadaCyan else ScadaBorder, shape)
            .clickable(onClick = onClick)
            .testTag("plant_card_${plant.name.lowercase()}"),
        color = if (selected) ScadaSurfaceElevated else ScadaSurface,
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tierCol.copy(alpha = 0.14f))
                    .border(1.dp, tierCol.copy(alpha = 0.55f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = tierCol, modifier = Modifier.size(26.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = plant.code,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = ScadaCyan,
                    )
                    Text(
                        text = plant.complexityTag,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = tierCol,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(tierCol.copy(alpha = 0.16f))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                    if (bestScore > 0) {
                        Text(
                            text = "★ $bestScore",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 9.sp,
                            color = ScadaAmber,
                        )
                    }
                }
                Text(
                    text = plant.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = plant.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (completed) {
                Icon(Icons.Default.CheckCircle, contentDescription = "Пройдено", tint = StatusNormal, modifier = Modifier.size(20.dp))
            }
        }
    }
}
