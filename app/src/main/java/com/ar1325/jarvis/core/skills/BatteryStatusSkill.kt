package com.ar1325.jarvis.core.skills

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager

/** Reads battery state through public Android APIs; Shizuku is not required. */
class BatteryStatusSkill(context: Context) {
    private val appContext = context.applicationContext

    fun read(): SkillResult {
        return try {
            val manager = appContext.getSystemService(BatteryManager::class.java)
            val level = manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            if (level !in 0..100) {
                return SkillResult(false, "Android no pudo informar el nivel de batería.")
            }
            val intent = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val state = when (status) {
                BatteryManager.BATTERY_STATUS_CHARGING -> "y está cargando"
                BatteryManager.BATTERY_STATUS_FULL -> "y está completamente cargada"
                BatteryManager.BATTERY_STATUS_DISCHARGING -> "y no está cargando"
                BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "y no está cargando"
                else -> ""
            }
            SkillResult(true, "La batería está al $level por ciento $state.".trim())
        } catch (exception: RuntimeException) {
            SkillResult(false, "No pude consultar la batería: " + (exception.message ?: "error del sistema") + ".")
        }
    }
}
