package com.ar1325.jarvis.platform.shizuku

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku

enum class ShizukuState {
    NOT_RUNNING,
    PERMISSION_REQUIRED,
    READY,
    UNSUPPORTED,
    ERROR
}

/**
 * Optional Shizuku adapter. It only checks binder/permission state and requests consent.
 * Privileged commands will be added as explicit allowlisted skills.
 */
object ShizukuGateway {
    const val PERMISSION_REQUEST_CODE = 7142

    fun state(): ShizukuState {
        return try {
            when {
                !Shizuku.pingBinder() -> ShizukuState.NOT_RUNNING
                Shizuku.isPreV11() -> ShizukuState.UNSUPPORTED
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED ->
                    ShizukuState.READY
                else -> ShizukuState.PERMISSION_REQUIRED
            }
        } catch (_: IllegalStateException) {
            ShizukuState.NOT_RUNNING
        } catch (_: SecurityException) {
            ShizukuState.ERROR
        } catch (_: RuntimeException) {
            ShizukuState.ERROR
        }
    }

    fun requestPermission(): String = when (state()) {
        ShizukuState.NOT_RUNNING ->
            "Shizuku no está iniciado. Ábrelo e inicia el servicio mediante depuración inalámbrica."
        ShizukuState.UNSUPPORTED ->
            "La versión de Shizuku es demasiado antigua. Actualízala para continuar."
        ShizukuState.READY ->
            "Shizuku ya está conectado y autorizado."
        ShizukuState.ERROR ->
            "No pude consultar Shizuku. Comprueba que esté instalado y activo."
        ShizukuState.PERMISSION_REQUIRED -> try {
            Shizuku.requestPermission(PERMISSION_REQUEST_CODE)
            "Solicitud de permiso enviada a Shizuku."
        } catch (exception: RuntimeException) {
            "No pude solicitar el permiso: ${exception.message ?: "error"}."
        }
    }
}
