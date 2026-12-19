package com.ar1325.jarvis.platform.voice

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeWordFailureClassifierTest {
    @Test
    fun recognizesEveryServiceFailureFamily() {
        val failures = listOf(
            "Detector detenido al procesar el audio: error.",
            "No se pudo cargar la librería nativa.",
            "No pude iniciar el micrófono.",
            "No pude preparar el servicio de escucha.",
            "No pude preparar los componentes de respuesta.",
            "Android rechazó el acceso al micrófono.",
            "Falta uno o más archivos del detector.",
            "No hay reconocimiento de voz local disponible."
        )

        failures.forEach {
            assertTrue("No se clasificó: $it", WakeWordFailureClassifier.isExplicitFailure(it))
        }
    }

    @Test
    fun doesNotClassifyNormalOrTransientStatusesAsFailures() {
        val normalStatuses = listOf(
            "La escucha de activación está apagada.",
            "Preparando detector local…",
            "Escuchando «Jarvis» sin conexión.",
            "Te escuché. Dime qué necesitas.",
            "Escucha de activación detenida."
        )

        normalStatuses.forEach {
            assertFalse("Se marcó como error: $it", WakeWordFailureClassifier.isExplicitFailure(it))
        }
        assertFalse(WakeWordFailureClassifier.isExplicitFailure(null))
        assertFalse(WakeWordFailureClassifier.isExplicitFailure(""))
    }
}
