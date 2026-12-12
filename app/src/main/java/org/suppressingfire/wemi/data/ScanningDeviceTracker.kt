package org.suppressingfire.wemi.data

import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Thread-safe, reference-counted tracker of switches currently undergoing initial startup,
 * home reconnect, SSDP refresh, or single-device reconnect probing.
 *
 * Uses per-device reference counts and generation tagging so overlapping probes never clear
 * each other prematurely, resets invalidate stale scopes cleanly, and [ScanningScope] guarantees
 * cancellation-safe cleanup in `finally`.
 */
internal class ScanningDeviceTracker {
    private val lock = Any()
    private val refCounts = HashMap<Int, Int>()
    private var generation: Long = 0L
    private val _scanningDeviceIds = MutableStateFlow<Set<Int>>(emptySet())
    val scanningDeviceIds: StateFlow<Set<Int>> = _scanningDeviceIds.asStateFlow()

    inner class ScanningScope internal constructor(
        ids: Set<Int>,
        private val scopeGeneration: Long
    ) {
        private val remaining = ConcurrentHashMap.newKeySet<Int>().apply { addAll(ids) }

        fun markComplete(deviceId: Int) {
            if (deviceId > 0 && remaining.remove(deviceId)) {
                releaseIds(listOf(deviceId), scopeGeneration)
            }
        }

        fun releaseAllRemaining() {
            val leftovers = ArrayList<Int>()
            val it = remaining.iterator()
            while (it.hasNext()) {
                val id = it.next()
                if (remaining.remove(id)) leftovers.add(id)
            }
            if (leftovers.isNotEmpty()) {
                releaseIds(leftovers, scopeGeneration)
            }
        }
    }

    fun acquire(deviceIds: Collection<Int>): ScanningScope {
        val uniquePositive = deviceIds.filterTo(LinkedHashSet()) { it > 0 }
        val currentGen = synchronized(lock) {
            if (uniquePositive.isNotEmpty()) {
                for (id in uniquePositive) {
                    refCounts[id] = (refCounts[id] ?: 0) + 1
                }
                _scanningDeviceIds.value = refCounts.keys.toSet()
            }
            generation
        }
        return ScanningScope(uniquePositive, currentGen)
    }

    private fun releaseIds(deviceIds: Collection<Int>, scopeGeneration: Long) {
        synchronized(lock) {
            if (scopeGeneration != generation) return
            var changed = false
            for (id in deviceIds) {
                val next = (refCounts[id] ?: 0) - 1
                if (next <= 0) {
                    if (refCounts.remove(id) != null) changed = true
                } else {
                    refCounts[id] = next
                }
            }
            if (changed) {
                _scanningDeviceIds.value = refCounts.keys.toSet()
            }
        }
    }

    fun clear() {
        synchronized(lock) {
            generation++
            if (refCounts.isNotEmpty() || _scanningDeviceIds.value.isNotEmpty()) {
                refCounts.clear()
                _scanningDeviceIds.value = emptySet()
            }
        }
    }
}
