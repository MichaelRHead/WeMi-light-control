package org.suppressingfire.wemi.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.suppressingfire.wemi.network.NetworkClient
import org.suppressingfire.wemi.network.SoapCallResult

/**
 * Coordinates optimistic local-LAN SOAP mutations (`SetBinaryState` power/brightness and Dimmer
 * `ConfigureNightMode`) with per-device [DeviceConcurrencyState.mutexFor] serialization,
 * RTOS-safe `Semaphore(3)` concurrency bounds, 2-stage port/IP self-healing, and cancellation-safe
 * [NonCancellable] Room rollback so timed-out widget/UI calls never wedge rows in `"Sending..."`.
 */
internal class DeviceCommandCoordinator(
    private val dao: SwitchDao,
    private val networkClient: NetworkClient,
    private val concurrency: DeviceConcurrencyState,
    private val isDemoShowroomMode: () -> Boolean,
    private val awaitDemoSeedIfPending: suspend () -> Unit,
    private val attemptTwoStageReconnect: suspend (DeviceEntity) -> DeviceEntity?,
    private val appendLog: (SoapLogEntry) -> Unit,
    private val nowFormatted: () -> String
) {
    private val lanSemaphore get() = concurrency.lanSemaphore
    private val lastSetStateTimestampMs get() = concurrency.lastSetStateTimestampMs

    private fun shouldRestoreFullDimmer(base: DeviceEntity, nextOn: Boolean): Boolean =
        base.parsedType == DeviceType.LIGHTBULB_DIMMER && nextOn && base.brightness == 0

    private suspend fun executeWithSelfHealing(
        initialDevice: DeviceEntity,
        call: suspend (DeviceEntity) -> SoapCallResult
    ): Pair<DeviceEntity, SoapCallResult> {
        var activeDevice = initialDevice
        var result = lanSemaphore.withPermit { call(activeDevice) }
        if (!result.reachableOnLan && !isDemoShowroomMode()) {
            attemptTwoStageReconnect(activeDevice)?.let { healed ->
                activeDevice = healed
                result = lanSemaphore.withPermit { call(activeDevice) }
            }
        }
        return activeDevice to result
    }

    private suspend fun executeOptimisticBinaryState(
        device: DeviceEntity,
        computeTargetOn: (DeviceEntity) -> Boolean,
        computeOptimisticBrightness: (DeviceEntity, Boolean) -> Int,
        computeSoapBrightnessArg: (DeviceEntity, Boolean) -> Int?,
        optimisticStatusLabel: String? = null
    ): DeviceEntity {
        awaitDemoSeedIfPending()
        return concurrency.mutexFor(device).withLock {
            val baseDevice = if (device.id != 0) dao.getDeviceById(device.id) ?: device else device
            val priorOn = baseDevice.isOn
            val priorBrightness = baseDevice.brightness
            val targetOn = computeTargetOn(baseDevice)
            val optimisticBrightness = computeOptimisticBrightness(baseDevice, targetOn)
            val soapBrightnessArg = computeSoapBrightnessArg(baseDevice, targetOn)

            dao.updateDevice(
                baseDevice.copy(
                    isOn = targetOn,
                    brightness = optimisticBrightness,
                    lastCheckedTime = optimisticStatusLabel ?: baseDevice.lastCheckedTime
                )
            )
            lastSetStateTimestampMs[baseDevice.id] = System.currentTimeMillis()

            val (activeDevice, result) = try {
                executeWithSelfHealing(baseDevice) { target ->
                    networkClient.setBinaryState(target, targetOn, soapBrightnessArg)
                }
            } catch (ce: CancellationException) {
                withContext(NonCancellable) {
                    lastSetStateTimestampMs.remove(baseDevice.id)
                    val latest = if (baseDevice.id != 0) dao.getDeviceById(baseDevice.id) ?: baseDevice else baseDevice
                    dao.updateDevice(
                        latest.copy(
                            isOn = priorOn,
                            brightness = priorBrightness,
                            lastCheckedTime = baseDevice.lastCheckedTime
                        )
                    )
                }
                throw ce
            }

            appendLog(result.logEntry)
            val demoMode = isDemoShowroomMode()
            if (result.reachableOnLan || demoMode) {
                lastSetStateTimestampMs[baseDevice.id] = System.currentTimeMillis()
            } else {
                lastSetStateTimestampMs.remove(baseDevice.id)
            }

            val finalEntity = when {
                result.reachableOnLan -> activeDevice.copy(
                    isOn = result.binaryStateOn ?: targetOn,
                    isReachable = true,
                    port = result.resolvedPort,
                    latencyMs = result.latencyMs.coerceAtLeast(1),
                    lastCheckedTime = nowFormatted(),
                    brightness = result.brightness ?: optimisticBrightness
                )
                demoMode -> activeDevice.copy(
                    isOn = targetOn,
                    isReachable = true,
                    port = result.resolvedPort,
                    latencyMs = baseDevice.latencyMs.takeIf { it > 0 } ?: 14,
                    lastCheckedTime = nowFormatted(),
                    brightness = optimisticBrightness
                )
                else -> activeDevice.copy(
                    isOn = priorOn,
                    brightness = priorBrightness,
                    isReachable = false,
                    latencyMs = 0,
                    lastCheckedTime = "Offline • Timeout"
                )
            }
            dao.updateDevice(finalEntity)
            finalEntity
        }
    }

    suspend fun toggleDevicePower(device: DeviceEntity): DeviceEntity = executeOptimisticBinaryState(
        device = device,
        computeTargetOn = { !it.isOn },
        computeOptimisticBrightness = { base, nextOn -> if (shouldRestoreFullDimmer(base, nextOn)) 100 else base.brightness },
        computeSoapBrightnessArg = { base, nextOn -> if (shouldRestoreFullDimmer(base, nextOn)) 100 else null },
        optimisticStatusLabel = "Sending..."
    )

    suspend fun setDevicePowerExplicit(device: DeviceEntity, targetOn: Boolean): DeviceEntity =
        executeOptimisticBinaryState(
            device = device,
            computeTargetOn = { targetOn },
            computeOptimisticBrightness = { base, nextOn -> if (shouldRestoreFullDimmer(base, nextOn)) 100 else base.brightness },
            computeSoapBrightnessArg = { base, nextOn -> if (shouldRestoreFullDimmer(base, nextOn)) 100 else null }
        )

    suspend fun updateDeviceBrightness(device: DeviceEntity, newBrightness: Int): DeviceEntity {
        val clamped = newBrightness.coerceIn(1, 100)
        return executeOptimisticBinaryState(device, { true }, { _, _ -> clamped }, { _, _ -> clamped })
    }

    suspend fun stepDeviceBrightness(device: DeviceEntity, deltaPercent: Int): DeviceEntity =
        executeOptimisticBinaryState(
            device = device,
            computeTargetOn = { true },
            computeOptimisticBrightness = { base, _ -> (base.brightness + deltaPercent).coerceIn(10, 100) },
            computeSoapBrightnessArg = { base, _ -> (base.brightness + deltaPercent).coerceIn(10, 100) }
        )

    suspend fun toggleDimmerNightMode(device: DeviceEntity): DeviceEntity {
        awaitDemoSeedIfPending()
        return concurrency.mutexFor(device).withLock {
            val baseDevice = if (device.id != 0) dao.getDeviceById(device.id) ?: device else device
            val priorNightMode = baseDevice.nightModeEnabled
            val priorBrightness = baseDevice.brightness
            val targetNightMode = !priorNightMode
            val nextBrightness = if (targetNightMode && priorBrightness > 20) 20 else priorBrightness

            val (activeDevice, result) = executeWithSelfHealing(baseDevice) { target ->
                networkClient.configureNightMode(
                    device = target,
                    enabled = targetNightMode,
                    nightBrightness = 20
                )
            }

            appendLog(result.logEntry)
            val demoMode = isDemoShowroomMode()
            val updated = when {
                result.reachableOnLan -> {
                    lastSetStateTimestampMs[baseDevice.id] = System.currentTimeMillis()
                    activeDevice.copy(
                        nightModeEnabled = targetNightMode,
                        brightness = nextBrightness,
                        isReachable = true,
                        port = result.resolvedPort,
                        latencyMs = result.latencyMs.coerceAtLeast(1),
                        lastCheckedTime = nowFormatted()
                    )
                }
                demoMode -> {
                    lastSetStateTimestampMs[baseDevice.id] = System.currentTimeMillis()
                    activeDevice.copy(
                        nightModeEnabled = targetNightMode,
                        brightness = nextBrightness,
                        isReachable = true,
                        port = result.resolvedPort,
                        latencyMs = baseDevice.latencyMs.takeIf { it > 0 } ?: 14,
                        lastCheckedTime = nowFormatted()
                    )
                }
                else -> {
                    lastSetStateTimestampMs.remove(baseDevice.id)
                    activeDevice.copy(
                        nightModeEnabled = priorNightMode,
                        brightness = priorBrightness,
                        isReachable = false,
                        latencyMs = 0,
                        lastCheckedTime = "Offline • Timeout"
                    )
                }
            }
            dao.updateDevice(updated)
            updated
        }
    }
}
