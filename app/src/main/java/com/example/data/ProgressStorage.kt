package com.example.data

import android.content.Context

class ProgressStorage(context: Context) {
    private val prefs = context.getSharedPreferences("asutp_scada_prefs", Context.MODE_PRIVATE)

    fun getBestScore(shiftId: Int): Int = prefs.getInt("best_score_$shiftId", 0)

    fun saveBestScore(shiftId: Int, score: Int) {
        if (score > getBestScore(shiftId)) {
            prefs.edit().putInt("best_score_$shiftId", score).apply()
        }
    }

    fun isShiftCompleted(shiftId: Int): Boolean = prefs.getBoolean("shift_done_$shiftId", false)

    fun markShiftCompleted(shiftId: Int) {
        prefs.edit().putBoolean("shift_done_$shiftId", true).apply()
    }

    fun isMuted(): Boolean = prefs.getBoolean("audio_muted", false)

    fun setMuted(muted: Boolean) {
        prefs.edit().putBoolean("audio_muted", muted).apply()
    }
}
