package com.ar1325.jarvis.platform.shizuku

import android.os.Build
import android.os.Process
import androidx.annotation.Keep
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Narrow, typed Shizuku bridge. Every operation maps to a fixed system command.
 * No user-provided string is ever passed to a shell.
 */
@Keep
class JarvisUserService : IJarvisUserService.Stub() {

    override fun getRuntimeInfo(): String {
        val identity = when (Process.myUid()) {
            0 -> "root"
            2000 -> "shell"
            else -> "uid:" + Process.myUid()
        }
        return "UserService conectado · identidad $identity · Android API " +
            Build.VERSION.SDK_INT + " · " + Build.MODEL
    }

    override fun setWifiEnabled(enabled: Boolean): String {
        requirePrivilegedIdentity()?.let { return it }
        val target = if (enabled) "enabled" else "disabled"
        val action = if (enabled) "activar" else "desactivar"
        val failure = runFixedCommand("/system/bin/cmd", "wifi", "set-wifi-enabled", target)
        if (failure != null) return "Android no pudo $action el Wi-Fi: $failure"
        val warning = if (enabled) "" else
            " Si Shizuku depende de depuración inalámbrica, puede desconectarse."
        return "Android aceptó la solicitud para $action el Wi-Fi. Comprueba el estado en los ajustes.$warning"
    }

    override fun setScreenBrightness(percent: Int): String {
        requirePrivilegedIdentity()?.let { return it }
        if (percent !in 1..100) return "El brillo debe estar entre 1 y 100 por ciento."
        val value = ((percent / 100.0) * 255.0).toInt().coerceIn(1, 255)
        val modeFailure = runFixedCommand(
            "/system/bin/settings", "put", "system", "screen_brightness_mode", "0"
        )
        if (modeFailure != null) return "No pude cambiar el brillo a modo manual: $modeFailure"
        val failure = runFixedCommand(
            "/system/bin/settings", "put", "system", "screen_brightness", value.toString()
        )
        if (failure != null) return "Android rechazó el nivel de brillo solicitado: $failure"
        return "Solicité un brillo del $percent por ciento. El brillo automático quedó desactivado."
    }

    override fun adjustScreenBrightness(deltaPercent: Int): String {
        requirePrivilegedIdentity()?.let { return it }
        if (deltaPercent !in -50..50 || deltaPercent == 0) {
            return "El ajuste relativo del brillo debe estar entre 1 y 50 puntos."
        }

        val current = readIntegerSetting("system", "screen_brightness")
            ?: return "No pude leer el brillo actual; no cambié el valor."
        val delta = ((deltaPercent / 100.0) * 255.0).toInt()
        val target = (current + delta).coerceIn(1, 255)
        val modeFailure = runFixedCommand(
            "/system/bin/settings", "put", "system", "screen_brightness_mode", "0"
        )
        if (modeFailure != null) return "No pude cambiar el brillo a modo manual: $modeFailure"

        val failure = runFixedCommand(
            "/system/bin/settings", "put", "system", "screen_brightness", target.toString()
        )
        if (failure != null) return "No pude ajustar el brillo: $failure"

        val approximatePercent = (target * 100 / 255).coerceIn(1, 100)
        return "Brillo ajustado aproximadamente al $approximatePercent por ciento."
    }

    private fun readIntegerSetting(namespace: String, key: String): Int? {
        var process: java.lang.Process? = null
        return try {
            process = ProcessBuilder(
                "/system/bin/settings", "get", namespace, key
            ).redirectErrorStream(true).start()

            // Wait before reading the pipe. Reading first could block forever and
            // make the timeout ineffective if the system command hangs.
            if (!process.waitFor(8, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                process.waitFor(1, TimeUnit.SECONDS)
                return null
            }
            if (process.exitValue() != 0) return null

            process.inputStream.bufferedReader().use { it.readText().trim().toIntOrNull() }
        } catch (exception: InterruptedException) {
            process?.destroyForcibly()
            Thread.currentThread().interrupt()
            null
        } catch (exception: Exception) {
            process?.destroyForcibly()
            null
        }
    }

    override fun setAutoBrightnessEnabled(enabled: Boolean): String {
        requirePrivilegedIdentity()?.let { return it }
        val mode = if (enabled) "1" else "0"
        val failure = runFixedCommand(
            "/system/bin/settings", "put", "system", "screen_brightness_mode", mode
        )
        if (failure != null) return "No pude cambiar el brillo automático: $failure"
        return if (enabled) "Brillo automático activado." else "Brillo automático desactivado."
    }

    override fun setBatterySaverEnabled(enabled: Boolean): String {
        requirePrivilegedIdentity()?.let { return it }
        val mode = if (enabled) "1" else "0"
        val failure = runFixedCommand("/system/bin/cmd", "power", "set-mode", mode)
        if (failure != null) return "No pude cambiar el ahorro de batería: $failure"
        val settingFailure = runFixedCommand(
            "/system/bin/settings", "put", "global", "low_power", mode
        )
        if (settingFailure != null) {
            return "El sistema recibió la orden de ahorro de batería, pero no pude actualizar su preferencia: $settingFailure"
        }
        if (!enabled) {
            runFixedCommand("/system/bin/settings", "put", "global", "low_power_sticky", "0")
        }
        return if (enabled) {
            "Solicitud enviada para activar el ahorro de batería."
        } else {
            "Solicitud enviada para desactivar el ahorro de batería."
        }
    }

    override fun setAutoRotateEnabled(enabled: Boolean): String {
        requirePrivilegedIdentity()?.let { return it }
        val value = if (enabled) "1" else "0"
        val failure = runFixedCommand(
            "/system/bin/settings", "put", "system", "accelerometer_rotation", value
        )
        if (failure != null) return "No pude cambiar la rotación automática: $failure"
        return if (enabled) {
            "Rotación automática activada."
        } else {
            "Rotación automática desactivada. La orientación actual se conservará."
        }
    }

    private fun requirePrivilegedIdentity(): String? {
        val uid = Process.myUid()
        return if (uid == 0 || uid == 2000) null else {
            "Operación bloqueada: el UserService no tiene identidad shell/root."
        }
    }

    /** Fixed executables and argument vectors only; no shell interpolation is used. */
    private fun runFixedCommand(vararg arguments: String): String? {
        return try {
            val process = ProcessBuilder(*arguments)
                .redirectOutput(File("/dev/null"))
                .redirectError(File("/dev/null"))
                .start()
            if (!process.waitFor(8, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                return "Android agotó el tiempo de espera."
            }
            if (process.exitValue() == 0) null
            else "el comando del sistema terminó con código " + process.exitValue() + "."
        } catch (exception: InterruptedException) {
            Thread.currentThread().interrupt()
            "La operación fue interrumpida."
        } catch (exception: Exception) {
            "No se pudo ejecutar la operación: " + (exception.message ?: exception.javaClass.simpleName) + "."
        }
    }

    override fun exit() {
        destroy()
    }

    override fun destroy() {
        kotlin.system.exitProcess(0)
    }
}
