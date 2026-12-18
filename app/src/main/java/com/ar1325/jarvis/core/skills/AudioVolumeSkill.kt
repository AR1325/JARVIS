package com.ar1325.jarvis.core.skills

import android.content.Context
import android.media.AudioManager

class AudioVolumeSkill(context: Context) {
    private val audioManager = context.applicationContext
        .getSystemService(Context.AUDIO_SERVICE) as AudioManager

    fun raise(): SkillResult = adjust(AudioManager.ADJUST_RAISE, "Subí el volumen.")
    fun lower(): SkillResult = adjust(AudioManager.ADJUST_LOWER, "Bajé el volumen.")

    private fun adjust(direction: Int, message: String): SkillResult = try {
        audioManager.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            direction,
            AudioManager.FLAG_SHOW_UI
        )
        SkillResult(true, message)
    } catch (exception: SecurityException) {
        SkillResult(false, "Android bloqueó el cambio de volumen en segundo plano.")
    } catch (exception: RuntimeException) {
        SkillResult(false, "No pude cambiar el volumen: ${exception.message ?: "error del sistema"}.")
    }
}
