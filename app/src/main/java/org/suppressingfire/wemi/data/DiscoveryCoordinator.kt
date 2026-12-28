package org.suppressingfire.wemi.data

import kotlin.math.roundToInt
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import org.suppressingfire.wemi.network.LanRuntimeUtils
import org.suppressingfire.wemi.network.NetworkClient
import org.suppressingfire.wemi.network.SsdpScanReport
import org.suppressingfire.wemi.network.XmlAndSkuParser

/**
 * Coordinates startup state probing, 2-stage self-healing reconnects, SSDP discovery scans,
 * device adoption, and zero-permission subnet/SSID home synchronization.
 *
 * Shares the repository's single [lanSemaphore] (`Semaphore(3)`), [deviceMutexes], and
 * [lastSetStateTimestampMs] map so concurrent startup probes, background polls, and manual
 * toggles never exceed 3 simultaneous TCP connections against 2nd-Gen RTOS switches.
 */
internal class DiscoveryCoordinator(
    private val dao: SwitchDao,
    private val networkClient: NetworkClient,
    private val concurrency: DeviceConcurrencyState,
    private val isDemoShowroomMode: () -> Boolean,
    private val onSsdpReport: (SsdpScanReport) -> Unit,
    private val appendLog: (SoapLogEntry) -> Unit,
    private val nowFormatted: () -> String
) {
    private val lanSemaphore get() = concurrency.lanSemaphore
    private val lastSetStateTimestampMs get() = concurrency.lastSetStateTimestampMs
    private val scanningTracker = ScanningDeviceTracker()
    val scanningDeviceIds: StateFlow<Set<Int>> = scanningTracker.scanningDeviceIds
    fun clearScanningState() = scanningTracker.clear()

    private fun mutexFor(device: DeviceEntity): Mutex = concurrency.mutexFor(device)

    private val homeSanitizer = HomeProfileSanitizer(
        dao = dao,
        isDemoShowroomMode = isDemoShowroomMode,
        nowFormatted = nowFormatted,
        concurrency = concurrency
    )

    internal fun matchesDiscoveredDevice(
        existing: DeviceEntity,
        discovered: SsdpDiscoveredDevice,
        requireSamePortWhenBlankSerial: Boolean = true
    ): Boolean = existing.matchesDiscovered(
        discovered = discovered,
        requireSamePortWhenBlankSerial = requireSamePortWhenBlankSerial
    )

    internal fun findMatchingExistingDevice(
        existingDevices: List<DeviceEntity>,
        discovered: SsdpDiscoveredDevice,
        activeNetworkKey: String
    ): DeviceEntity? = homeSanitizer.findMatchingExistingDevice(existingDevices, discovered, activeNetworkKey)

    internal fun findMatchingDiscoveredDevice(
        existing: DeviceEntity,
        discoveredDevices: List<SsdpDiscoveredDevice>,
        homeDevices: List<DeviceEntity> = emptyList(),
        requireSamePortWhenBlankSerial: Boolean = true
    ): SsdpDiscoveredDevice? = homeSanitizer.findMatchingDiscoveredDevice(
        existing = existing,
        discoveredDevices = discoveredDevices,
        homeDevices = homeDevices,
        requireSamePortWhenBlankSerial = requireSamePortWhenBlankSerial
    )

    /**
     * Two-stage self-healing reconnect for a device whose primary SOAP call failed:
     * - Stage 1: Re-probe all 9 UPnP ports on the device's current IP address (verifying serialNumber/UDN).
     * - Stage 2: If Stage 1 returns null (device moved to a new DHCP IP), run a fast SSDP scan and match by serialNumber/UDN.
     */
    suspend fun attemptTwoStageReconnect(device: DeviceEntity): DeviceEntity? {
        val newPort = lanSemaphore.withPermit {
            networkClient.probeWemoPort(
                ipAddress = device.ipAddress,
                preferredPort = device.port,
                expectedSerialOrUdn = LanRuntimeUtils.expectedHardwareIdentity(device.serialNumber, device.udn)
            )
        }
        if (newPort != null) {
            return device.copy(port = newPort, isReachable = true)
        }

        val scanReport = networkClient.performSsdpDiscoveryScan(
            searchTarget = XmlAndSkuParser.URN_BASIC_EVENT,
            knownLocalDevices = emptyList(),
            includeDemoFallbacks = false,
            allowUnicastSubnetFallback = false,
            lightweightDescriptorEnrichment = true
        )
        onSsdpReport(scanReport)
        val peerDevices = dao.getAllDevices().first().filter { it.networkKey == device.networkKey }
        val match = findMatchingDiscoveredDevice(
            existing = device,
            discoveredDevices = scanReport.discoveredDevices,
            homeDevices = peerDevices,
            requireSamePortWhenBlankSerial = false
        )
        return if (match != null) {
            device.copy(
                ipAddress = match.ipAddress,
                port = match.port,
                isReachable = true,
                serialNumber = match.serialNumber.takeIf { !LanRuntimeUtils.isPlaceholderSerial(it) } ?: device.serialNumber,
                firmwareVersion = match.firmwareVersion.ifBlank { device.firmwareVersion },
                hardwareModel = match.hardwareSku.ifBlank { device.hardwareModel },
                macAddress = match.macAddress.ifBlank { device.macAddress },
                udn = LanRuntimeUtils.canonicalHardwareUdn(match.usn).ifBlank { LanRuntimeUtils.canonicalHardwareUdn(device.udn) }
            )
        } else {
            null
        }
    }

    /**
     * Immediately probes all remembered switches on [networkKey] in parallel (bounded by [lanSemaphore])
     * via SOAP `GetBinaryState` on app startup or home network switch.
     */
    suspend fun detectStartupDeviceStates(networkKey: String): List<DeviceEntity> = coroutineScope {
        val demoMode = isDemoShowroomMode()
        val allDevs = dao.getAllDevices().first().let {
            if (it.isEmpty() && demoMode) DemoFixtures.defaultClassicDevices() else it
        }
        val homeDevices = allDevs.filter { it.networkKey == networkKey }
        if (homeDevices.isEmpty()) return@coroutineScope emptyList()

        val checkedAt = nowFormatted()
        val scanScope = scanningTracker.acquire(if (demoMode) emptyList() else homeDevices.map { it.id })
        try {
            homeDevices.map { device ->
                async {
                    try {
                        mutexFor(device).withLock {
                            val current = if (device.id != 0) dao.getDeviceById(device.id) ?: return@withLock device else device
                            val probe = lanSemaphore.withPermit { networkClient.getBinaryState(current) }
                            appendLog(probe.logEntry)
                            val latest = if (current.id != 0) dao.getDeviceById(current.id) ?: current else current
                            val recentSetMs = lastSetStateTimestampMs[latest.id] ?: 0L
                            val allowStateOverwrite = (System.currentTimeMillis() - recentSetMs) > 1500L
                            val updated = when {
                                probe.reachableOnLan -> latest.copy(
                                    isReachable = true, port = probe.resolvedPort,
                                    isOn = if (allowStateOverwrite) (probe.binaryStateOn ?: latest.isOn) else latest.isOn,
                                    brightness = if (allowStateOverwrite) (probe.brightness ?: latest.brightness) else latest.brightness,
                                    latencyMs = probe.latencyMs.coerceAtLeast(1), lastCheckedTime = checkedAt
                                )
                                demoMode -> latest
                                else -> latest.copy(isReachable = false, latencyMs = 0, lastCheckedTime = "Offline • Timeout")
                            }
                            dao.updateDevice(updated)
                            updated
                        }
                    } finally {
                        scanScope.markComplete(device.id)
                    }
                }
            }.awaitAll()
        } finally {
            scanScope.releaseAllRemaining()
        }
    }

    /**
     * Reconnects a single device by probing `GetBinaryState` (with 2-stage self-healing fallback)
     * and enriching hardware metadata (`GetMetaInfo` + `GetSignalStrength`) inside [lanSemaphore].
     */
    suspend fun reconnectDevice(device: DeviceEntity): DeviceEntity {
        val scanScope = scanningTracker.acquire(if (isDemoShowroomMode()) emptyList() else listOf(device.id))
        return try {
            mutexFor(device).withLock {
                var activeDevice = if (device.id != 0) dao.getDeviceById(device.id) ?: device else device
                var probe = lanSemaphore.withPermit { networkClient.getBinaryState(activeDevice) }
                if (!probe.reachableOnLan && !isDemoShowroomMode()) {
                    val healed = attemptTwoStageReconnect(activeDevice)
                    if (healed != null) {
                        activeDevice = healed
                        probe = lanSemaphore.withPermit { networkClient.getBinaryState(activeDevice) }
                    }
                }
                appendLog(probe.logEntry)

                val latest = if (activeDevice.id != 0) dao.getDeviceById(activeDevice.id) ?: activeDevice else activeDevice
                val mergedBase = latest.copy(
                    ipAddress = activeDevice.ipAddress,
                    port = activeDevice.port,
                    serialNumber = activeDevice.serialNumber.ifBlank { latest.serialNumber },
                    firmwareVersion = activeDevice.firmwareVersion.ifBlank { latest.firmwareVersion },
                    hardwareModel = activeDevice.hardwareModel.ifBlank { latest.hardwareModel },
                    macAddress = activeDevice.macAddress.ifBlank { latest.macAddress },
                    udn = activeDevice.udn.ifBlank { latest.udn }
                )
                val updated = when {
                    probe.reachableOnLan -> {
                        val (meta, rssi) = lanSemaphore.withPermit {
                            networkClient.getMetaInfo(mergedBase.ipAddress, probe.resolvedPort) to
                                networkClient.getSignalStrength(mergedBase.ipAddress, probe.resolvedPort)
                        }
                        val reportedRouterSsid = meta?.accessPointSsid?.trim()
                            ?.takeIf { it.isNotEmpty() && !isWemoDeviceSetupSsid(it) }
                        if (reportedRouterSsid != null) {
                            homeSanitizer.syncHomeSsidFromDeviceSsid(mergedBase.networkKey, reportedRouterSsid)
                        }
                        mergedBase.copy(
                            isReachable = true, port = probe.resolvedPort,
                            latencyMs = probe.latencyMs.coerceAtLeast(1), lastCheckedTime = nowFormatted(),
                            isOn = probe.binaryStateOn ?: mergedBase.isOn,
                            brightness = probe.brightness ?: mergedBase.brightness,
                            firmwareVersion = meta?.firmwareVersion?.takeIf { it.isNotBlank() } ?: mergedBase.firmwareVersion,
                            macAddress = meta?.macAddress?.takeIf { it.isNotBlank() } ?: mergedBase.macAddress,
                            wifiSsid = reportedRouterSsid
                                ?: mergedBase.wifiSsid.takeUnless { isWemoDeviceSetupSsid(it) } ?: "Local LAN",
                            signalStrengthPercent = rssi ?: mergedBase.signalStrengthPercent
                        )
                    }
                    isDemoShowroomMode() -> mergedBase.copy(
                        isReachable = true, port = probe.resolvedPort,
                        latencyMs = mergedBase.latencyMs.takeIf { it > 0 } ?: 11,
                        lastCheckedTime = nowFormatted(),
                        isOn = probe.binaryStateOn ?: mergedBase.isOn
                    )
                    else -> mergedBase.copy(isReachable = false, latencyMs = 0, lastCheckedTime = "Offline • Timeout")
                }
                dao.updateDevice(updated)
                updated
            }
        } finally {
            scanScope.releaseAllRemaining()
        }
    }

    /**
     * Reconnects and rediscovers all remembered switches belonging to [networkKey]:
     * marks switches as scanning (all switches during initial/home-switch reconnect, or offline
     * switches during subsequent re-checks), runs SSDP discovery, then probes in parallel
     * (`Semaphore(3)`) releasing each from [scanningDeviceIds] as soon as its live status commits.
     */
    suspend fun reconnectAndRediscoverHome(
        networkKey: String,
        markAllDevicesScanning: Boolean = true,
        onDevicesMarkedScanning: () -> Unit = {}
    ): HomeReconnectSummary {
        val demoMode = isDemoShowroomMode()
        val networks = dao.getAllHomeNetworks().first().let {
            if (it.isEmpty() && demoMode) DemoFixtures.defaultHomeNetworks() else it
        }
        val homeNetwork = networks.find { it.networkKey == networkKey }
            ?: networks.firstOrNull()
            ?: HomeNetworkEntity(networkKey, "Home Wi-Fi", "Local Wi-Fi", "192.168.1")

        val allDevs = dao.getAllDevices().first().let {
            if (it.isEmpty() && demoMode) DemoFixtures.defaultClassicDevices() else it
        }
        val rememberedForHome = allDevs.filter { it.networkKey == networkKey }
        val checkedAt = nowFormatted()
        val trackedIds = when {
            demoMode -> emptyList()
            markAllDevicesScanning -> rememberedForHome.map { it.id }
            else -> rememberedForHome.filter { !it.isReachable }.map { it.id }
        }
        val scanScope = scanningTracker.acquire(trackedIds)

        return try {
            onDevicesMarkedScanning()
            val homeNeedsSsid = homeNetwork.ssidLabel.startsWith("Local LAN", ignoreCase = true) ||
                homeNetwork.ssidLabel.startsWith("LAN ", ignoreCase = true) ||
                homeNetwork.ssidLabel.startsWith("Local Wi-Fi", ignoreCase = true) ||
                isWemoDeviceSetupSsid(homeNetwork.ssidLabel)
            val anyKnownMissingMetadata = rememberedForHome.any {
                LanRuntimeUtils.isPlaceholderSerial(it.serialNumber) ||
                    it.macAddress.isBlank() || it.firmwareVersion.isBlank()
            }
            val lightweightEnrichment = !demoMode && rememberedForHome.isNotEmpty() && !homeNeedsSsid && !anyKnownMissingMetadata

            val report = networkClient.performSsdpDiscoveryScan(
                searchTarget = XmlAndSkuParser.URN_BASIC_EVENT,
                knownLocalDevices = rememberedForHome,
                includeDemoFallbacks = demoMode,
                onlySweepWhenKnownMissing = rememberedForHome.isNotEmpty(),
                activeHomeSubnetPrefix = homeNetwork.subnetPrefix.takeIf { it.isNotBlank() },
                lightweightDescriptorEnrichment = lightweightEnrichment
            )
            onSsdpReport(report)
            appendLog(report.logEntry)

            if (rememberedForHome.isEmpty() && report.discoveredDevices.isNotEmpty()) {
                val adoptedCount = adoptDiscoveredDevices(report.discoveredDevices, networkKey, homeNetwork.ssidLabel)
                homeSanitizer.syncHomeSubnetFromDiscoveredDevices(networkKey, report.discoveredDevices)
                homeSanitizer.syncFirstRouterSsid(networkKey, report.discoveredDevices)
                val freshHome = dao.getAllHomeNetworks().first().find { it.networkKey == networkKey } ?: homeNetwork
                dao.updateHomeNetwork(freshHome.copy(lastConnectedTime = "Reconnected at $checkedAt"))
                val avgRtt = report.discoveredDevices.map { it.responseTimeMs }.average()
                    .takeIf { !it.isNaN() }?.roundToInt() ?: 0
                return HomeReconnectSummary(
                    freshHome.networkKey, freshHome.homeName, freshHome.ssidLabel,
                    adoptedCount, adoptedCount, avgRtt
                )
            }

            val updatedLatencies = coroutineScope {
                rememberedForHome.mapIndexed { idx, device ->
                    async {
                        try {
                            mutexFor(device).withLock {
                                val latest = if (device.id != 0) dao.getDeviceById(device.id) ?: return@withLock null else device
                                val ssdpMatch = findMatchingDiscoveredDevice(
                                    latest, report.discoveredDevices, rememberedForHome, requireSamePortWhenBlankSerial = false
                                )
                                val candidateDevice = if (ssdpMatch != null) {
                                    latest.copy(ipAddress = ssdpMatch.ipAddress, port = ssdpMatch.port)
                                } else {
                                    latest
                                }
                                val probe = lanSemaphore.withPermit { networkClient.getBinaryState(candidateDevice) }
                                appendLog(probe.logEntry)

                                val current = if (latest.id != 0) dao.getDeviceById(latest.id) ?: latest else latest
                                val isOnline = probe.reachableOnLan || ssdpMatch != null || demoMode
                                if (isOnline) {
                                    val resolvedLatency = when {
                                        probe.reachableOnLan && probe.latencyMs > 0 -> probe.latencyMs
                                        ssdpMatch != null && ssdpMatch.responseTimeMs > 0 -> ssdpMatch.responseTimeMs.toInt()
                                        demoMode -> 11 + idx * 3
                                        else -> 12
                                    }
                                    val recentSetMs = lastSetStateTimestampMs[current.id] ?: 0L
                                    val allowStateOverwrite = (System.currentTimeMillis() - recentSetMs) > 1500L
                                    dao.updateDevice(
                                        homeSanitizer.mergeDiscoveredMetadata(
                                            base = current, discovered = ssdpMatch,
                                            ipAddress = candidateDevice.ipAddress,
                                            port = if (probe.reachableOnLan) probe.resolvedPort else candidateDevice.port,
                                            isOn = if (allowStateOverwrite && probe.binaryStateOn != null) probe.binaryStateOn else current.isOn,
                                            brightness = if (allowStateOverwrite && probe.brightness != null) probe.brightness else current.brightness,
                                            latencyMs = resolvedLatency, checkedAt = checkedAt, demoMode = demoMode
                                        )
                                    )
                                    resolvedLatency
                                } else {
                                    dao.updateDevice(
                                        current.copy(isReachable = false, latencyMs = 0, lastCheckedTime = "Offline • Timeout")
                                    )
                                    null
                                }
                            }
                        } finally {
                            scanScope.markComplete(device.id)
                        }
                    }
                }.awaitAll()
            }.filterNotNull()

            homeSanitizer.syncHomeSubnetFromDiscoveredDevices(networkKey, report.discoveredDevices)
            homeSanitizer.syncFirstRouterSsid(networkKey, report.discoveredDevices)
            val freshHome = dao.getAllHomeNetworks().first().find { it.networkKey == networkKey } ?: homeNetwork
            dao.updateHomeNetwork(freshHome.copy(lastConnectedTime = "Reconnected at $checkedAt"))
            val avgRtt = if (updatedLatencies.isNotEmpty()) updatedLatencies.average().roundToInt() else 0

            HomeReconnectSummary(
                freshHome.networkKey, freshHome.homeName, freshHome.ssidLabel,
                updatedLatencies.size, rememberedForHome.size, avgRtt
            )
        } finally {
            scanScope.releaseAllRemaining()
        }
    }

    suspend fun executeSsdpScan(
        searchTarget: String = XmlAndSkuParser.URN_BASIC_EVENT,
        autoAdoptNew: Boolean = false,
        activeNetworkKey: String = DEFAULT_MAIN_HOME_KEY,
        activeWifiSsid: String = "WeMi-Home-5G",
        manualSubnetOverride: String? = null
    ): SsdpScanReport {
        val demoMode = isDemoShowroomMode()
        val allDevs = dao.getAllDevices().first().let {
            if (it.isEmpty() && demoMode) DemoFixtures.defaultClassicDevices() else it
        }
        val activeHome = dao.getAllHomeNetworks().first().find { it.networkKey == activeNetworkKey }
        val currentDevicesForHome = allDevs.filter { it.networkKey == activeNetworkKey }
        val scanScope = scanningTracker.acquire(
            if (demoMode) emptyList() else currentDevicesForHome.filter { !it.isReachable }.map { it.id }
        )
        return try {
            val report = networkClient.performSsdpDiscoveryScan(
                searchTarget = searchTarget,
                knownLocalDevices = currentDevicesForHome,
                includeDemoFallbacks = demoMode,
                activeHomeSubnetPrefix = activeHome?.subnetPrefix?.takeIf { it.isNotBlank() },
                manualSubnetOverride = manualSubnetOverride
            )
            appendLog(report.logEntry)

            val checkedAt = nowFormatted()
            val alreadyMatchedDiscovered = mutableListOf<SsdpDiscoveredDevice>()
            currentDevicesForHome.forEach { existing ->
                try {
                    mutexFor(existing).withLock {
                        val latest = if (existing.id != 0) dao.getDeviceById(existing.id) ?: return@withLock else existing
                        val match = findMatchingDiscoveredDevice(
                            latest, report.discoveredDevices, currentDevicesForHome, requireSamePortWhenBlankSerial = true
                        ) ?: return@withLock
                        alreadyMatchedDiscovered.add(match)

                        val recentSetMs = lastSetStateTimestampMs[latest.id] ?: 0L
                        val allowStateOverwrite = (System.currentTimeMillis() - recentSetMs) > 1500L
                        dao.updateDevice(
                            homeSanitizer.mergeDiscoveredMetadata(
                                base = latest, discovered = match,
                                ipAddress = match.ipAddress, port = match.port,
                                isOn = if (allowStateOverwrite) match.isOn else latest.isOn,
                                brightness = if (allowStateOverwrite) match.brightness else latest.brightness,
                                latencyMs = match.responseTimeMs.toInt().coerceAtLeast(1),
                                checkedAt = checkedAt, demoMode = demoMode
                            )
                        )
                    }
                } finally {
                    scanScope.markComplete(existing.id)
                }
            }

            homeSanitizer.syncHomeSubnetFromDiscoveredDevices(activeNetworkKey, report.discoveredDevices)
            homeSanitizer.syncFirstRouterSsid(activeNetworkKey, report.discoveredDevices)
            if (autoAdoptNew || currentDevicesForHome.isEmpty()) {
                val unmatched = report.discoveredDevices.filterNot { candidate ->
                    alreadyMatchedDiscovered.any { it === candidate }
                }
                if (unmatched.isNotEmpty()) {
                    adoptDiscoveredDevices(unmatched, activeNetworkKey, activeWifiSsid)
                }
            }
            onSsdpReport(report)
            report
        } finally {
            scanScope.releaseAllRemaining()
        }
    }

    suspend fun adoptDiscoveredDevice(
        discovered: SsdpDiscoveredDevice,
        activeNetworkKey: String = DEFAULT_MAIN_HOME_KEY,
        activeWifiSsid: String = "WeMi-Home-5G"
    ): DeviceEntity = homeSanitizer.adoptDiscoveredDevice(discovered, activeNetworkKey, activeWifiSsid)

    suspend fun adoptDiscoveredDevices(
        discoveredList: List<SsdpDiscoveredDevice>,
        activeNetworkKey: String = DEFAULT_MAIN_HOME_KEY,
        activeWifiSsid: String = "WeMi-Home-5G"
    ): Int = homeSanitizer.adoptDiscoveredDevices(discoveredList, activeNetworkKey, activeWifiSsid)

    suspend fun sanitizeAndResolveInitialLanHome(localIp: String): String =
        homeSanitizer.sanitizeAndResolveInitialLanHome(localIp)

    suspend fun resolveOrCreateHomeForSubnet(
        subnetPrefix: String,
        gatewayIp: String = "$subnetPrefix.1"
    ): HomeNetworkEntity? = homeSanitizer.resolveOrCreateHomeForSubnet(subnetPrefix, gatewayIp)

    companion object {
        fun isWemoDeviceSetupSsid(ssid: String): Boolean =
            XmlAndSkuParser.isWemoDeviceSetupSsid(ssid)
    }
}
