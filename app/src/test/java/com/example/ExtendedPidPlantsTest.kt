package com.example

import com.example.game.DifficultyTier
import com.example.game.EXTENDED_PLANT_SPECS
import com.example.game.ExtendedPlantEngine
import com.example.game.PlantId
import com.example.game.buildScenarioForPlant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtendedPidPlantsTest {

    @Test
    fun allFifteenPlantsHaveUniqueCodesAndTenPidPlantsHaveSpecs() {
        val allPlants = PlantId.entries
        assertEquals(15, allPlants.size)
        assertEquals(15, allPlants.map { it.code }.toSet().size)

        val pidPlants = allPlants.filter { it.isExtendedPidPlant }
        assertEquals(10, pidPlants.size)
        pidPlants.forEach { plant ->
            val spec = EXTENDED_PLANT_SPECS[plant]
            assertTrue("Missing spec for $plant", spec != null)
            spec!!
            assertTrue("Invalid temp range for $plant", spec.tempNormMin in spec.tempMin..spec.tempNormMax)
            assertTrue("Invalid press range for $plant", spec.pressNormMin in spec.pressMin..spec.pressNormMax)
        }
    }

    @Test
    fun pidTempAndPressureControllersAdjustValvesTowardSetpoint() {
        val plant = PlantId.NEFT_06
        val spec = EXTENDED_PLANT_SPECS.getValue(plant)
        val scenario = buildScenarioForPlant(plant, DifficultyTier.EASY)
        var s = ExtendedPlantEngine.initialState(plant, scenario).copy(
            temp = spec.tempNormMin - 15f,
            press = spec.pressNormMin - 1.2f,
            pidTempAuto = true,
            pidPressAuto = true,
            actTemp = 20f,
            actPress = 20f,
        )
        val startActTemp = s.actTemp
        val startActPress = s.actPress
        repeat(15) {
            s = ExtendedPlantEngine.step(plant, s, scenario, 0.1f) { _, _, _ -> }.state
        }
        assertTrue("PID temp valve should increase when PV < SP", s.actTemp > startActTemp)
        assertTrue("PID press valve should increase when PV < SP", s.actPress > startActPress)
        assertNotEquals(0f, s.pidTempIntegral)
    }

    @Test
    fun coolingPlantPidIncreasesCoolingValveWhenTooWarm() {
        val plant = PlantId.COLD_12
        val spec = EXTENDED_PLANT_SPECS.getValue(plant)
        val scenario = buildScenarioForPlant(plant, DifficultyTier.EASY)
        var s = ExtendedPlantEngine.initialState(plant, scenario).copy(
            temp = spec.tempSetpointStart + 6f, // warmer than target (-18°C)
            pidTempAuto = true,
            actTemp = 30f,
        )
        val startValve = s.actTemp
        repeat(15) {
            s = ExtendedPlantEngine.step(plant, s, scenario, 0.1f) { _, _, _ -> }.state
        }
        assertTrue("Cooling plant PID valve should open when too warm", s.actTemp > startValve)
    }
}
