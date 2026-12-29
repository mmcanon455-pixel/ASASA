package com.example.data

import android.content.Context
import com.example.game.DifficultyTier
import com.example.game.PlantId

class ProgressStorage(context: Context) {
    private val prefs = context.getSharedPreferences("asutp_scada_prefs", Context.MODE_PRIVATE)

    fun getBestScore(plant: PlantId, tier: DifficultyTier): Int =
        prefs.getInt("best_score_${plant.name}_${tier.id}", 0)

    fun getPlantBestScore(plant: PlantId): Int =
        DifficultyTier.entries.maxOfOrNull { getBestScore(plant, it) } ?: 0

    fun saveBestScore(plant: PlantId, tier: DifficultyTier, score: Int) {
        if (score > getBestScore(plant, tier)) {
            prefs.edit().putInt("best_score_${plant.name}_${tier.id}", score).apply()
        }
    }

    fun isCompleted(plant: PlantId, tier: DifficultyTier): Boolean =
        prefs.getBoolean("done_${plant.name}_${tier.id}", false)

    fun isPlantCompleted(plant: PlantId): Boolean =
        DifficultyTier.entries.any { isCompleted(plant, it) }

    fun markCompleted(plant: PlantId, tier: DifficultyTier) {
        prefs.edit().putBoolean("done_${plant.name}_${tier.id}", true).apply()
    }

    fun isMuted(): Boolean = prefs.getBoolean("audio_muted", false)

    fun setMuted(muted: Boolean) {
        prefs.edit().putBoolean("audio_muted", muted).apply()
    }
}
