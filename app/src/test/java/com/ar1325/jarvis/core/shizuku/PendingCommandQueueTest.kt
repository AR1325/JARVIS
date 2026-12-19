package com.ar1325.jarvis.core.shizuku

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PendingCommandQueueTest {
    @Test
    fun commandsAreRemovedInFifoOrder() {
        val queue = PendingCommandQueue<String>(capacity = 3)
        assertTrue(queue.enqueue("brightness"))
        assertTrue(queue.enqueue("wifi"))
        assertTrue(queue.enqueue("volume"))

        assertEquals("brightness", queue.removeNext())
        assertEquals("wifi", queue.removeNext())
        assertEquals("volume", queue.removeNext())
        assertNull(queue.removeNext())
        assertTrue(queue.isEmpty)
    }

    @Test
    fun fullQueueRejectsNewItemsWithoutReplacingEarlierCommands() {
        val queue = PendingCommandQueue<Int>(capacity = 2)
        assertTrue(queue.enqueue(1))
        assertTrue(queue.enqueue(2))
        assertFalse(queue.enqueue(3))

        assertEquals(1, queue.removeNext())
        assertEquals(2, queue.removeNext())
        assertNull(queue.removeNext())
    }

    @Test
    fun clearReturnsNumberOfDiscardedCommands() {
        val queue = PendingCommandQueue<String>(capacity = 4)
        queue.enqueue("one")
        queue.enqueue("two")
        queue.enqueue("three")

        assertEquals(3, queue.clear())
        assertEquals(0, queue.size)
        assertTrue(queue.isEmpty)
        assertNull(queue.removeNext())
        assertEquals(0, queue.clear())
    }

    @Test(expected = IllegalArgumentException::class)
    fun zeroCapacityIsRejected() {
        PendingCommandQueue<String>(capacity = 0)
    }
}
