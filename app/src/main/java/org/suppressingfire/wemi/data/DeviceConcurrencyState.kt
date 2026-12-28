package org.suppressingfire.wemi.data

import android.content.Context
import java.util.WeakHashMap
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore

/**
 * Shared RTOS-safe concurrency state (`Semaphore(3)`, per-device `Mutex`, and echo-suppression
 * timestamps) scoped per `Application` context so the foreground UI repository and headless
 * Home Screen widget taps coordinate through one connection cap and lock table while keeping
 * Robolectric test runs isolated per `Application`.
 *
 * Uses stable Room primary key `"id:${device.id}"` when persisted (`id > 0`) so learning a
 * real serial number or hopping DHCP IP/port never splits locks across two mutex entries.
 */
internal class DeviceConcurrencyState {
    val lanSemaphore: Semaphore = Semaphore(3)
    val deviceMutexes: ConcurrentHashMap<String, Mutex> = ConcurrentHashMap()
    val lastSetStateTimestampMs: ConcurrentHashMap<Int, Long> = ConcurrentHashMap()

    fun lockKeyFor(device: DeviceEntity): String =
        if (device.id > 0) "id:${device.id}" else device.concurrencyKey()

    fun mutexFor(device: DeviceEntity): Mutex =
        deviceMutexes.getOrPut(lockKeyFor(device)) { Mutex() }

    fun evictDevice(device: DeviceEntity) {
        if (device.id > 0) {
            deviceMutexes.remove("id:${device.id}")
            lastSetStateTimestampMs.remove(device.id)
        }
        deviceMutexes.remove(device.concurrencyKey())
    }

    fun clearRuntimeState() {
        lastSetStateTimestampMs.clear()
        deviceMutexes.clear()
    }

    companion object {
        private val instancesByAppContext = WeakHashMap<Context, DeviceConcurrencyState>()

        fun forContext(context: Context?): DeviceConcurrencyState {
            val appCtx = context?.applicationContext ?: return DeviceConcurrencyState()
            return synchronized(instancesByAppContext) {
                instancesByAppContext.getOrPut(appCtx) { DeviceConcurrencyState() }
            }
        }
    }
}
