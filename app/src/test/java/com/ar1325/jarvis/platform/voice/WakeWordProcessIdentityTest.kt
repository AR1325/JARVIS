package com.ar1325.jarvis.platform.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeWordProcessIdentityTest {
    private val packageName = "com.ar1325.jarvis"

    @Test
    fun classifiesTheMainApplicationProcess() {
        assertEquals(
            WakeWordProcessRole.MAIN_APP,
            WakeWordProcessIdentity.classify(packageName, packageName)
        )
    }

    @Test
    fun classifiesTheIsolatedWakeWordServiceProcess() {
        assertEquals(
            WakeWordProcessRole.WAKE_WORD_SERVICE,
            WakeWordProcessIdentity.classify(packageName, "$packageName:wakeword")
        )
    }

    @Test
    fun doesNotAttributeUnrelatedProcessesToWakeWordActivation() {
        assertEquals(
            WakeWordProcessRole.OTHER,
            WakeWordProcessIdentity.classify(packageName, "$packageName:other")
        )
        assertEquals(
            WakeWordProcessRole.OTHER,
            WakeWordProcessIdentity.classify(" ", packageName)
        )
        assertEquals(
            WakeWordProcessRole.OTHER,
            WakeWordProcessIdentity.classify(packageName, "")
        )
        assertFalse(
            WakeWordProcessIdentity.isWakeWordRelated(packageName, "$packageName:other")
        )
    }

    @Test
    fun bothJarvisProcessesAreIncludedInWakeWordDiagnostics() {
        assertTrue(WakeWordProcessIdentity.isWakeWordRelated(packageName, packageName))
        assertTrue(
            WakeWordProcessIdentity.isWakeWordRelated(packageName, "$packageName:wakeword")
        )
    }
}
