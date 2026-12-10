package com.cubeye.ui

import java.util.concurrent.atomic.AtomicInteger

/**
 * Guards a long-running result against being applied after the request was
 * cancelled or restarted. Call [next] when starting work, [invalidate] when
 * resetting, and only apply the result when [isCurrent] returns true.
 */
internal class RequestToken {
    private val current = AtomicInteger(0)

    fun next(): Int = current.incrementAndGet()

    fun isCurrent(token: Int): Boolean = token == current.get()

    fun invalidate() {
        current.incrementAndGet()
    }
}
