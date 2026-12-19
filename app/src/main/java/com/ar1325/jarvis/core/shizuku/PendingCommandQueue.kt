package com.ar1325.jarvis.core.shizuku

import java.util.ArrayDeque

/**
 * Small bounded FIFO for Shizuku operations waiting for the privileged Binder.
 *
 * Commands are never silently replaced. Callers decide how to report a full queue
 * and must clear pending work when the Binder session is invalidated.
 */
class PendingCommandQueue<T>(private val capacity: Int) {
    private val items = ArrayDeque<T>()

    init {
        require(capacity > 0) { "La capacidad de la cola debe ser mayor que cero." }
    }

    val size: Int
        get() = items.size

    val isEmpty: Boolean
        get() = items.isEmpty()

    fun enqueue(item: T): Boolean {
        if (items.size >= capacity) return false
        items.addLast(item)
        return true
    }

    fun removeNext(): T? =
        if (items.isEmpty()) null else items.removeFirst()

    fun clear(): Int {
        val removed = items.size
        items.clear()
        return removed
    }
}
