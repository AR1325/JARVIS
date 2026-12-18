package com.ar1325.jarvis.platform.shizuku

import android.os.Build
import android.os.Process
import androidx.annotation.Keep
import java.util.concurrent.TimeUnit

/**
 * Runs in Shizuku's UserService process (shell UID with wireless debugging,
 * or root only when the user explicitly uses a rooted Shizuku backend).
 *
 * This first method is read-only and is only a connectivity/identity smoke test.
 * Privileged automation will be introduced as separate allowlisted AIDL methods.
 */
@Keep
class JarvisUserService : IJarvisUserService.Stub() {

    override fun getRuntimeInfo(): String {
        val identity = when (Process.myUid()) {
            0 -> "root"
            2000 -> "shell"
            else -> "uid:${Process.myUid()}"
        }
        return "UserService conectado · identidad $identity · Android API ${Build.VERSION.SDK_INT} · ${Build.MODEL}"
    }

    /** Executes only the fixed Android Wi-Fi toggle; caller text is never executed. */
    override fun setWifiEnabled(enabled: Boolean): String {
        val uid = Process.myUid()
        if (uid != 0 && uid != 2000) {
            return "Operación bloqueada: el UserService no tiene identidad shell/root."
        }

        val target = if (enabled) "enabled" else "disabled"
        val actionLabel = if (enabled) "activar" else "desactivar"
        return try {
            val process = ProcessBuilder(
                "/system/bin/cmd",
                "wifi",
                "set-wifi-enabled",
                target
            ).redirectErrorStream(true).start()

            if (!process.waitFor(10, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                return "Android no respondió a tiempo al intentar $actionLabel el Wi-Fi."
            }

            val output = process.inputStream.bufferedReader().use { it.readText().trim() }
            if (process.exitValue() != 0) {
                val detail = output.take(220).ifBlank { "sin detalles del sistema" }
                "Android rechazó la solicitud para $actionLabel el Wi-Fi: $detail"
            } else {
                val detail = output.take(160)
                val wirelessDebugWarning = if (enabled) "" else
                    " Si Shizuku depende de depuración inalámbrica, puede desconectarse; quizá debas reactivar Wi-Fi manualmente."
                "Android aceptó la solicitud para $actionLabel el Wi-Fi." +
                    (if (detail.isNotBlank()) " Respuesta: $detail" else
                        " Comprueba el icono de Wi-Fi para confirmar el estado final.") +
                    wirelessDebugWarning
            }
        } catch (exception: InterruptedException) {
            Thread.currentThread().interrupt()
            "La operación de Wi-Fi fue interrumpida."
        } catch (exception: Exception) {
            "No pude enviar la orden de Wi-Fi: ${exception.message ?: "error del sistema"}."
        }
    }

    override fun exit() {
        destroy()
    }

    override fun destroy() {
        kotlin.system.exitProcess(0)
    }
}
