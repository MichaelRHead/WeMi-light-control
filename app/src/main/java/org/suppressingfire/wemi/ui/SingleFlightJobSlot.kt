package org.suppressingfire.wemi.ui

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Race-free single-flight coroutine slot for ViewModel UI controllers.
 *
 * Uses [CoroutineStart.LAZY] inside a monitor lock so a newly launched coroutine cannot finish
 * and run its cleanup block before [activeJob] is assigned, and verifies identity (`activeJob === self`)
 * before clearing [activeJob] or running [onFinallyIfCurrent].
 */
internal class SingleFlightJobSlot {
    private val lock = Any()
    private var activeJob: Job? = null

    val isActive: Boolean
        get() = synchronized(lock) { activeJob?.isActive == true }

    fun launch(
        scope: CoroutineScope,
        onFinallyIfCurrent: () -> Unit = {},
        block: suspend CoroutineScope.() -> Unit
    ): Job {
        lateinit var self: Job
        synchronized(lock) {
            activeJob?.cancel()
            self = scope.launch(start = CoroutineStart.LAZY) {
                try {
                    block()
                } finally {
                    val isCurrent = synchronized(lock) {
                        if (activeJob === self) {
                            activeJob = null
                            true
                        } else {
                            false
                        }
                    }
                    if (isCurrent) onFinallyIfCurrent()
                }
            }
            activeJob = self
        }
        self.start()
        return self
    }

    fun cancel() {
        val jobToCancel = synchronized(lock) {
            val current = activeJob
            activeJob = null
            current
        }
        jobToCancel?.cancel()
    }
}
