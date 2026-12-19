package com.ar1325.jarvis.platform.voice

/**
 * Synchronized state machine for one wake-word interaction cycle.
 *
 * Only one phase may own the microphone at a time. Recognition and response
 * callbacks must complete the phase they started; stale callbacks are ignored.
 */
enum class WakeWordPhase {
    IDLE,
    SPOTTING,
    RECOGNIZING,
    RESPONDING,
    STOPPED,
    FAILED
}

class WakeWordCycleState {
    private var currentPhase = WakeWordPhase.IDLE
    private var responseGeneration = 0L

    val phase: WakeWordPhase
        @Synchronized get() = currentPhase

    val isSpotting: Boolean
        @Synchronized get() = currentPhase == WakeWordPhase.SPOTTING

    val isRecognizing: Boolean
        @Synchronized get() = currentPhase == WakeWordPhase.RECOGNIZING

    @Synchronized
    fun beginSpotting(): Boolean {
        if (currentPhase != WakeWordPhase.IDLE) return false
        currentPhase = WakeWordPhase.SPOTTING
        return true
    }

    @Synchronized
    fun markWakeWordDetected(): Boolean {
        if (currentPhase != WakeWordPhase.SPOTTING) return false
        currentPhase = WakeWordPhase.RECOGNIZING
        return true
    }

    @Synchronized
    fun beginResponse(): Long? {
        if (currentPhase != WakeWordPhase.RECOGNIZING) return null
        currentPhase = WakeWordPhase.RESPONDING
        responseGeneration += 1L
        return responseGeneration
    }

    @Synchronized
    fun completeResponse(generation: Long): Boolean {
        if (currentPhase != WakeWordPhase.RESPONDING ||
            generation != responseGeneration
        ) return false

        currentPhase = WakeWordPhase.IDLE
        return true
    }

    @Synchronized
    fun fail() {
        currentPhase = WakeWordPhase.FAILED
        responseGeneration += 1L
    }

    @Synchronized
    fun stop() {
        currentPhase = WakeWordPhase.STOPPED
        responseGeneration += 1L
    }
}
