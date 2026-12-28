package org.suppressingfire.wemi.data

import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import org.suppressingfire.wemi.network.GenaEventNotification
import org.suppressingfire.wemi.network.GenaSubscriptionManager
import org.suppressingfire.wemi.network.LanRuntimeUtils
import org.suppressingfire.wemi.network.NetworkClient

/**
 * Coordinates UPnP GENA `<100ms` push event notifications (`1200ms` echo suppression),
 * concurrent `Semaphore(3)` GENA subscription renewals, and concurrent `Semaphore(3)` 30-second
 * health polling (`2000ms` pre/post-probe echo guard) on behalf of [SwitchRepository].
 */
internal class GenaAndHealthPollingCoordinator(
    private val dao: SwitchDao,
    private val networkClient: NetworkClient,
    private val genaManager: GenaSubscriptionManager,
    private val concurrency: DeviceConcurrencyState,
    private val isDemoShowroomMode: () -> Boolean,
    private val appendLog: (SoapLogEntry) -> Unit,
    private val nowFormatted: () -> String
) {
    private val lanSemaphore get() = concurrency.lanSemaphore
    private val lastSetStateTimestampMs get() = concurrency.lastSetStateTimestampMs
    private val lastLoggedCgnatGenaSkipIp = AtomicReference<String?>(null)

    private fun mutexFor(device: DeviceEntity): Mutex = concurrency.mutexFor(device)

    /**
     * Handles incoming UPnP GENA `<e:propertyset>` push events from physical wall switches
     * and 3-way traveler rockers, resolving target identity in strict 3-tier priority across
     * all switches (`serialNumber` -> `"dev_${id}"` -> blank-key `sourceIp`) so multiple switches
     * sharing an IP (loopback or NAT bridge) never cross-route, and serializing the Room update
     * inside [mutexFor].
     */
    suspend fun handleGenaNotification(event: GenaEventNotification) {
        appendLog(event.logEntry)
        val devices = dao.getAllDevices().first()
        val matched = when {
            event.deviceKey.isNotBlank() -> {
                devices.find {
                    !LanRuntimeUtils.isPlaceholderSerial(it.serialNumber) &&
                        it.serialNumber.equals(event.deviceKey, ignoreCase = true)
                } ?: devices.find { event.deviceKey == "dev_${it.id}" }
            }
            event.sourceIp.isNotBlank() -> {
                devices.singleOrNull { it.ipAddress == event.sourceIp }
                    ?: devices.find { it.ipAddress == event.sourceIp }
            }
            else -> null
        } ?: return

        mutexFor(matched).withLock {
            val recentSetMs = lastSetStateTimestampMs[matched.id] ?: 0L
            if ((System.currentTimeMillis() - recentSetMs) < 1200L) {
                return@withLock
            }

            val latest = dao.getDeviceById(matched.id) ?: return@withLock
            val updated = latest.copy(
                isOn = event.binaryStateOn ?: latest.isOn,
                brightness = event.brightness?.coerceIn(1, 100) ?: latest.brightness,
                isReachable = true,
                lastCheckedTime = "GENA Push • ${nowFormatted()}"
            )
            dao.updateDevice(updated)
        }
    }

    /**
     * Subscribes or renews UPnP GENA (`Second-300`) callbacks across all reachable switches on
     * [networkKey] concurrently (bounded by [lanSemaphore] `Semaphore(3)`).
     */
    suspend fun refreshGenaSubscriptionsForHome(networkKey: String): Int = coroutineScope {
        if (isDemoShowroomMode()) return@coroutineScope 0
        val devices = dao.getAllDevices().first().filter {
            it.networkKey == networkKey && it.isReachable && it.parsedType != DeviceType.MOTION_SENSOR
        }
        if (devices.isEmpty()) return@coroutineScope 0
        val localIp = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            networkClient.resolveLocalIpv4Address()
        }
        if (devices.any { it.ipAddress != "127.0.0.1" } && LanRuntimeUtils.isCarrierGradeNatIpv4(localIp)) {
            if (lastLoggedCgnatGenaSkipIp.getAndSet(localIp) != localIp) {
                appendLog(
                    SoapLogEntry(
                        timestamp = nowFormatted(),
                        deviceName = "GENA Push Listener",
                        endpoint = "http://$localIp/gena (ChromeOS VM)",
                        soapAction = "GENA#SUBSCRIBE (Skipped)",
                        statusText = "Skipped in ChromeOS VM (NAT guest IP $localIp); using 15s SOAP state polling",
                        xmlSnippet = "",
                        isLiveLanSuccess = true
                    )
                )
            }
        } else if (!LanRuntimeUtils.isCarrierGradeNatIpv4(localIp)) {
            lastLoggedCgnatGenaSkipIp.set(null)
        }
        devices.map { dev ->
            async {
                lanSemaphore.withPermit {
                    genaManager.subscribeOrRenew(dev, timeoutSeconds = 300) != null
                }
            }
        }.awaitAll().count { it }
    }

    /**
     * Polls `GetBinaryState` across all remembered switches on [networkKey] concurrently
     * (bounded by [lanSemaphore] `Semaphore(3)` and serialized per device via [mutexFor]),
     * skipping any switch mutated within the `2000ms` pre/post-probe echo guard window.
     */
    suspend fun pollActiveHomeStates(networkKey: String): Int = coroutineScope {
        if (isDemoShowroomMode()) return@coroutineScope 0
        val devices = dao.getAllDevices().first().filter { it.networkKey == networkKey }
        if (devices.isEmpty()) return@coroutineScope 0
        val checkedAt = nowFormatted()
        devices.map { dev ->
            async {
                mutexFor(dev).withLock {
                    val recentSetMs = lastSetStateTimestampMs[dev.id] ?: 0L
                    if ((System.currentTimeMillis() - recentSetMs) < 2000L) return@withLock false

                    val latest = dao.getDeviceById(dev.id) ?: return@withLock false
                    val probe = lanSemaphore.withPermit {
                        networkClient.getBinaryState(latest)
                    }

                    val postProbeSetMs = lastSetStateTimestampMs[dev.id] ?: 0L
                    if ((System.currentTimeMillis() - postProbeSetMs) < 2000L) return@withLock false

                    val current = dao.getDeviceById(dev.id) ?: latest
                    if (probe.reachableOnLan) {
                        val recovered = !current.isReachable
                        dao.updateDevice(
                            current.copy(
                                port = probe.resolvedPort,
                                isReachable = true,
                                isOn = probe.binaryStateOn ?: current.isOn,
                                brightness = probe.brightness ?: current.brightness,
                                latencyMs = probe.latencyMs.coerceAtLeast(1),
                                lastCheckedTime = checkedAt
                            )
                        )
                        recovered
                    } else {
                        dao.updateDevice(
                            current.copy(
                                isReachable = false,
                                latencyMs = 0,
                                lastCheckedTime = "Offline • Timeout"
                            )
                        )
                        false
                    }
                }
            }
        }.awaitAll().count { it }
    }
}
