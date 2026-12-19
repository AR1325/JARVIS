package com.ar1325.jarvis.platform.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeWordCycleStateTest {
    @Test
    fun onlyOneSpottingCycleCanStartAtATime() {
        val cycle = WakeWordCycleState()

        assertTrue(cycle.beginSpotting())
        assertFalse(cycle.beginSpotting())
        assertEquals(WakeWordPhase.SPOTTING, cycle.phase)
    }

    @Test
    fun wakeWordMovesCycleFromSpottingToRecognitionOnlyOnce() {
        val cycle = WakeWordCycleState()
        assertTrue(cycle.beginSpotting())

        assertTrue(cycle.markWakeWordDetected())
        assertFalse(cycle.markWakeWordDetected())
        assertFalse(cycle.isSpotting)
        assertTrue(cycle.isRecognizing)
    }

    @Test
    fun microphoneCannotRestartUntilResponseCompletes() {
        val cycle = WakeWordCycleState()
        assertTrue(cycle.beginSpotting())
        assertTrue(cycle.markWakeWordDetected())

        val response = cycle.beginResponse()
        assertNotNull(response)
        assertEquals(WakeWordPhase.RESPONDING, cycle.phase)
        assertFalse(cycle.beginSpotting())

        assertTrue(cycle.completeResponse(response!!))
        assertEquals(WakeWordPhase.IDLE, cycle.phase)
        assertTrue(cycle.beginSpotting())
    }

    @Test
    fun staleResponseCallbackCannotCompleteANewerCycle() {
        val cycle = WakeWordCycleState()

        assertTrue(cycle.beginSpotting())
        assertTrue(cycle.markWakeWordDetected())
        val firstResponse = cycle.beginResponse()!!
        assertTrue(cycle.completeResponse(firstResponse))

        assertTrue(cycle.beginSpotting())
        assertTrue(cycle.markWakeWordDetected())
        val secondResponse = cycle.beginResponse()!!

        assertFalse(cycle.completeResponse(firstResponse))
        assertEquals(WakeWordPhase.RESPONDING, cycle.phase)
        assertTrue(cycle.completeResponse(secondResponse))
    }

    @Test
    fun responseCannotBeginBeforeWakeWordRecognition() {
        val cycle = WakeWordCycleState()

        assertNull(cycle.beginResponse())
        assertTrue(cycle.beginSpotting())
        assertNull(cycle.beginResponse())
    }

    @Test
    fun stoppedAndFailedCyclesCannotRestart() {
        val stopped = WakeWordCycleState()
        stopped.stop()
        assertFalse(stopped.beginSpotting())
        assertEquals(WakeWordPhase.STOPPED, stopped.phase)

        val failed = WakeWordCycleState()
        failed.fail()
        assertFalse(failed.beginSpotting())
        assertEquals(WakeWordPhase.FAILED, failed.phase)
    }
}
