package com.ar1325.jarvis.platform.voice

/**
 * Centralizes service failure recognition so a process-exit report does not
 * overwrite a useful startup/runtime error with a generic Android exit reason.
 */
object WakeWordFailureClassifier {
    private val failurePrefixes = listOf(
        "Detector detenido",
        "No se pudo cargar",
        "No pude iniciar",
        "No pude preparar",
        "Android rechazó",
        "Falta uno o más archivos",
        "No hay reconocimiento"
    )

    fun isExplicitFailure(status: String?): Boolean =
        status != null && status.isNotBlank() && failurePrefixes.any { status.startsWith(it) }
}
