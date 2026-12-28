package org.suppressingfire.wemi.network

import android.content.Context
import android.net.wifi.WifiManager
import org.suppressingfire.wemi.data.DemoFixtures
import org.suppressingfire.wemi.data.DeviceEntity
import org.suppressingfire.wemi.data.SoapLogEntry
import org.suppressingfire.wemi.data.SsdpDiscoveredDevice
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.ConnectException
import java.net.DatagramPacket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.NetworkInterface
import java.net.SocketTimeoutException
import java.util.concurrent.CopyOnWriteArraySet
import javax.net.SocketFactory

internal typealias DescriptorFetcher = suspend (
    locationUrl: String,
    usnHeader: String,
    stHeader: String,
    responseTimeMs: Long,
    isLiveUdp: Boolean
) -> SsdpDiscoveredDevice?

/**
 * Executes UPnP SSDP multicast discovery (`239.255.255.250:1900`, `MulticastLock` + staggered
 * bursts), unicast known-device verification, `/24` unicast subnet sweeps when multicast is
 * blocked or incomplete, and optional Demo Showroom fallback synthesis.
 */
internal class SsdpDiscoveryEngine(
    private val appContext: Context?,
    private val wifiSocketFactory: SocketFactory = SocketFactory.getDefault(),
    private val resolveLocalIpv4Address: () -> String,
    private val probeWemoPort: suspend (ipAddress: String, preferredPort: Int, expectedSerialOrUdn: String?) -> Int?,
    private val fetchLiveDeviceDescriptor: DescriptorFetcher,
    private val nowTime: () -> String,
    private val fetchLightweightDeviceDescriptor: DescriptorFetcher? = null
) {
    private fun descriptorFetcherFor(lightweight: Boolean): DescriptorFetcher =
        if (lightweight && fetchLightweightDeviceDescriptor != null) fetchLightweightDeviceDescriptor
        else fetchLiveDeviceDescriptor

    /**
     * Sweeps a `/24` IPv4 subnet via unicast TCP port probing on the primary Belkin WeMo ports
     * (`49153`, `49152`, `49154`, `49151`) when UDP multicast is dropped or incomplete.
     */
    suspend fun scanSubnetUnicast(
        subnetPrefix: String,
        searchTarget: String = XmlAndSkuParser.URN_BASIC_EVENT,
        skipIps: Set<String> = emptySet(),
        probeSemaphore: Semaphore = Semaphore(3),
        lightweightDescriptorEnrichment: Boolean = false,
        stopWhenAllFound: List<DeviceEntity> = emptyList()
    ): List<SsdpDiscoveredDevice> = coroutineScope {
        val cleanPrefix = LanRuntimeUtils.normalizeSubnetPrefixOrNull(subnetPrefix)
            ?.takeIf { LanRuntimeUtils.isPrivateRfc1918Ipv4(it) }
            ?: return@coroutineScope emptyList()
        val descriptorFetcher = descriptorFetcherFor(lightweightDescriptorEnrichment)
        val remainingTargets = java.util.concurrent.CopyOnWriteArrayList(stopWhenAllFound)
        val hasEarlyStop = stopWhenAllFound.isNotEmpty()
        val sweepSemaphore = Semaphore(32)
        val fastPorts = listOf(49153, 49152, 49154, 49151)
        (1..254).mapNotNull { hostOctet ->
            val ip = "$cleanPrefix.$hostOctet"
            if (ip in skipIps) return@mapNotNull null
            async(Dispatchers.IO) {
                if (hasEarlyStop && remainingTargets.isEmpty()) return@async null
                sweepSemaphore.withPermit {
                    if (hasEarlyStop && remainingTargets.isEmpty()) return@withPermit null
                    for (port in fastPorts) {
                        ensureActive()
                        if (hasEarlyStop && remainingTargets.isEmpty()) return@withPermit null
                        val start = System.currentTimeMillis()
                        try {
                            wifiSocketFactory.createSocket().use { s ->
                                s.connect(InetSocketAddress(ip, port), 500)
                            }
                            val rtt = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                            val desc = probeSemaphore.withPermit {
                                var matched: SsdpDiscoveredDevice? = null
                                for (path in listOf("/setup.xml", "/Lightsetup.xml")) {
                                    val candidate = descriptorFetcher("http://$ip:$port$path", "", searchTarget, rtt, false)
                                    if (candidate != null) {
                                        matched = candidate
                                        break
                                    }
                                }
                                matched
                            }
                            if (desc != null) {
                                if (hasEarlyStop) {
                                    remainingTargets.removeIf { known ->
                                        known.matchesDiscovered(desc, requireSamePortWhenBlankSerial = false)
                                    }
                                }
                                return@withPermit desc
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: ConnectException) {
                            continue
                        } catch (_: Exception) {
                            break
                        }
                    }
                    null
                }
            }
        }.awaitAll().filterNotNull()
    }

    /**
     * Executes UPnP SSDP multicast (`239.255.255.250:1900`, `MulticastLock` + staggered bursts),
     * Stage B known-device unicast probing, and Stage C `/24` unicast subnet fallback when
     * multicast is blocked or remembered switches remain missing.
     */
    suspend fun performSsdpDiscoveryScan(
        searchTarget: String = XmlAndSkuParser.URN_BASIC_EVENT,
        knownLocalDevices: List<DeviceEntity> = emptyList(),
        includeDemoFallbacks: Boolean = false,
        allowUnicastSubnetFallback: Boolean = true,
        onlySweepWhenKnownMissing: Boolean = false,
        activeHomeSubnetPrefix: String? = null,
        manualSubnetOverride: String? = null,
        lightweightDescriptorEnrichment: Boolean = false
    ): SsdpScanReport = withContext(Dispatchers.IO) {
        val scanStartMs = System.currentTimeMillis()
        val isRobolectric = LanRuntimeUtils.isRunningInRobolectric()
        val loopbackPorts = loopbackSsdpUdpPorts.toList()
        val hasLoopbackTargets = loopbackPorts.isNotEmpty()
        val fastMode = hasLoopbackTargets || isRobolectric
        val descriptorFetcher = descriptorFetcherFor(lightweightDescriptorEnrichment)
        val activeBinding = NetworkMonitor.activeLanBindingOverrideForTests?.invoke()
            ?: if (fastMode) null else NetworkMonitor.resolveActiveLanBinding(appContext)
        val localIp = activeBinding?.localIpv4 ?: resolveLocalIpv4Address()
        val isArcVm = LanRuntimeUtils.isArcVmRuntime(appContext, localIp)
        val liveDiscovered = mutableListOf<SsdpDiscoveredDevice>()
        val observedSsdpPeerIps = LinkedHashSet<String>()
        val primaryMSearch = XmlAndSkuParser.buildSsdpMSearchPacket(searchTarget)
        val searchTargets = listOf(searchTarget, XmlAndSkuParser.URN_BASIC_EVENT, "upnp:rootdevice").distinct()

        val wifiManager = appContext?.applicationContext?.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val multicastLock = wifiManager?.createMulticastLock("wemi_ssdp_multicast_lock")?.apply {
            setReferenceCounted(false)
            runCatching { acquire() }
        }
        val receiveTimeoutMs = when {
            hasLoopbackTargets -> 250
            fastMode -> 90
            isArcVm -> 700
            else -> 600
        }
        val retransmitScheduleMs = when {
            fastMode -> listOf(receiveTimeoutMs.toLong())
            isArcVm -> listOf(700L, 1500L)
            else -> listOf(650L, 1350L)
        }
        val receiveWindowMs = when {
            hasLoopbackTargets -> 1000L
            fastMode -> 220L
            isArcVm -> 2800L
            else -> 2400L
        }
        val probeSemaphore = Semaphore(3)

        try {
            if (!fastMode && isArcVm && multicastLock != null) {
                delay(100L) // Allow ChromeOS patchpanel Mojo IPC to enable bidirectional Wi-Fi multicast
            }
            MulticastSocket(null).use { socket ->
                socket.reuseAddress = true
                runCatching { socket.receiveBufferSize = 256 * 1024 }
                runCatching { socket.timeToLive = 4 }
                val bindAddr = runCatching {
                    if (!fastMode && !isArcVm && localIp != "192.168.1.50" && !localIp.startsWith("127.")) {
                        InetSocketAddress(InetAddress.getByName(localIp), 0)
                    } else {
                        InetSocketAddress(0)
                    }
                }.getOrElse { InetSocketAddress(0) }
                runCatching { socket.bind(bindAddr) }.onFailure { socket.bind(InetSocketAddress(0)) }
                if (!fastMode) {
                    activeBinding?.network?.let { net -> runCatching { net.bindSocket(socket) } }
                    val targetIf = activeBinding?.interfaceName
                        ?.let { name -> runCatching { NetworkInterface.getByName(name) }.getOrNull() }
                        ?: runCatching { NetworkInterface.getByInetAddress(InetAddress.getByName(localIp)) }.getOrNull()
                    if (targetIf != null) runCatching { socket.networkInterface = targetIf }
                }
                socket.soTimeout = receiveTimeoutMs

                val multicastGroup = InetAddress.getByName("239.255.255.250")
                val loopbackAddr = InetAddress.getByName("127.0.0.1")
                suspend fun sendBurst() {
                    for ((idx, st) in searchTargets.withIndex()) {
                        if (!fastMode && idx > 0) delay(35L)
                        val payloadBytes = XmlAndSkuParser.buildSsdpMSearchPacket(st).toByteArray(Charsets.UTF_8)
                        runCatching { socket.send(DatagramPacket(payloadBytes, payloadBytes.size, multicastGroup, 1900)) }
                        for (udpPort in loopbackPorts) {
                            runCatching { socket.send(DatagramPacket(payloadBytes, payloadBytes.size, loopbackAddr, udpPort)) }
                        }
                    }
                }

                sendBurst()
                val burstStartMs = System.currentTimeMillis()
                var nextRetransmitIdx = 0
                var lastBurstSentMs = burstStartMs
                val receiveBuffer = ByteArray(4096)
                val seenLocations = mutableMapOf<String, Triple<Map<String, String>, Long, Int>>()
                val deadline = burstStartMs + receiveWindowMs

                while (System.currentTimeMillis() < deadline) {
                    ensureActive()
                    val now = System.currentTimeMillis()
                    if (nextRetransmitIdx < retransmitScheduleMs.size &&
                        now - burstStartMs >= retransmitScheduleMs[nextRetransmitIdx]
                    ) {
                        sendBurst()
                        lastBurstSentMs = System.currentTimeMillis()
                        nextRetransmitIdx++
                    }
                    val nextWakeDeadline = if (nextRetransmitIdx < retransmitScheduleMs.size) {
                        minOf(deadline, burstStartMs + retransmitScheduleMs[nextRetransmitIdx])
                    } else {
                        deadline
                    }
                    val remainingWait = (nextWakeDeadline - System.currentTimeMillis()).toInt().coerceAtLeast(1)
                    socket.soTimeout = minOf(receiveTimeoutMs, remainingWait)
                    try {
                        val respPacket = DatagramPacket(receiveBuffer, receiveBuffer.size)
                        socket.receive(respPacket)
                        val elapsed = (System.currentTimeMillis() - burstStartMs).coerceAtLeast(1L)
                        val rawText = String(respPacket.data, 0, respPacket.length, Charsets.UTF_8)
                        val headers = XmlAndSkuParser.parseSsdpHeaders(rawText)
                        if (headers["NTS"].equals("ssdp:byebye", ignoreCase = true)) continue
                        val loc = headers["LOCATION"]
                        val allowLoopback = hasLoopbackTargets || isRobolectric
                        if (!loc.isNullOrEmpty() && LanEndpointPolicy.isAllowedLanUrl(loc, allowLoopback = allowLoopback)) {
                            LanSubnetHintResolver.extractRfc1918HostIp(loc)?.let { observedSsdpPeerIps.add(it) }
                            if (LanSubnetHintResolver.isLikelyBelkinSsdpCandidate(loc, headers, allowLoopback = allowLoopback) &&
                                !seenLocations.containsKey(loc) && seenLocations.size < 64
                            ) {
                                seenLocations[loc] = Triple(headers, elapsed, respPacket.port)
                                if (hasLoopbackTargets && seenLocations.size >= loopbackPorts.size) break
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: SocketTimeoutException) {
                        val allSent = nextRetransmitIdx >= retransmitScheduleMs.size
                        val quietDone = if (fastMode) allSent else (allSent && System.currentTimeMillis() - lastBurstSentMs >= 1050L)
                        if (quietDone && (!hasLoopbackTargets || seenLocations.isNotEmpty())) break
                    } catch (_: Exception) {
                        break
                    }
                }

                val orderedSeen = if (loopbackPorts.isNotEmpty()) {
                    seenLocations.entries.sortedBy { (_, triple) ->
                        val portIdx = loopbackPorts.indexOf(triple.third)
                        if (portIdx >= 0) portIdx else Int.MAX_VALUE
                    }
                } else {
                    seenLocations.entries.toList()
                }

                val stageADescriptors = coroutineScope {
                    orderedSeen.map { (locUrl, triple) ->
                        async(Dispatchers.IO) {
                            probeSemaphore.withPermit {
                                val (headers, latencyMs, _) = triple
                                descriptorFetcher(
                                    locUrl,
                                    headers["USN"].orEmpty(),
                                    headers["ST"].orEmpty().ifEmpty { headers["NT"].orEmpty() },
                                    latencyMs,
                                    true
                                )
                            }
                        }
                    }.awaitAll()
                }
                for (desc in stageADescriptors) {
                    if (desc != null && liveDiscovered.none { it.matchesEndpointOrSerial(desc) }) {
                        liveDiscovered.add(desc)
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Multicast socket restricted in container/emulator environment
        } finally {
            runCatching { if (multicastLock?.isHeld == true) multicastLock.release() }
        }
        val stageACount = liveDiscovered.size

        val unseenKnown = knownLocalDevices.filter { known ->
            val knownSerial = known.serialNumber.takeUnless { LanRuntimeUtils.isPlaceholderSerial(it) }.orEmpty()
            val knownUdn = LanRuntimeUtils.canonicalHardwareUdn(known.udn)
            known.ipAddress.isNotBlank() &&
                !LanRuntimeUtils.isCarrierGradeNatIpv4(known.ipAddress) &&
                liveDiscovered.none { disc ->
                    val discSerial = disc.serialNumber.takeUnless { LanRuntimeUtils.isPlaceholderSerial(it) }.orEmpty()
                    val discUdn = LanRuntimeUtils.canonicalHardwareUdn(disc.usn)
                    when {
                        knownSerial.isNotEmpty() && discSerial.isNotEmpty() -> discSerial.equals(knownSerial, ignoreCase = true)
                        knownUdn.isNotEmpty() && discUdn.isNotEmpty() -> discUdn.equals(knownUdn, ignoreCase = true)
                        else -> disc.ipAddress == known.ipAddress && disc.port == known.port
                    }
                }
        }
        val stageBDescriptors = coroutineScope {
            unseenKnown.map { known ->
                async(Dispatchers.IO) {
                    probeSemaphore.withPermit {
                        val startProbe = System.currentTimeMillis()
                        val expectedIdentity = LanRuntimeUtils.expectedHardwareIdentity(known.serialNumber, known.udn)
                        val verifiedPort = probeWemoPort(known.ipAddress, known.port, expectedIdentity)
                            ?: return@withPermit null
                        val rtt = (System.currentTimeMillis() - startProbe).coerceAtLeast(1L)
                        for (path in listOf("/setup.xml", "/Lightsetup.xml")) {
                            val desc = descriptorFetcher("http://${known.ipAddress}:$verifiedPort$path", known.udn, searchTarget, rtt, false)
                            if (desc != null) return@withPermit desc
                        }
                        null
                    }
                }
            }.awaitAll()
        }
        for (desc in stageBDescriptors) {
            if (desc != null && liveDiscovered.none { it.matchesEndpointOrSerial(desc) }) {
                liveDiscovered.add(desc)
            }
        }
        val stageBCount = liveDiscovered.size - stageACount

        val scannedSubnets = mutableListOf<String>()
        val normalizedManualOverride = LanRuntimeUtils.normalizeSubnetPrefixOrNull(manualSubnetOverride)
            ?.takeIf { LanRuntimeUtils.isPrivateRfc1918Ipv4(it) }
        val hasManualOverride = normalizedManualOverride != null
        if (shouldRunUnicastSubnetFallback(
                liveDiscovered = liveDiscovered,
                knownLocalDevices = knownLocalDevices,
                allowUnicastSubnetFallback = allowUnicastSubnetFallback,
                fastMode = if (allowUnicastFallbackInRobolectricForTests) false else fastMode,
                includeDemoFallbacks = includeDemoFallbacks,
                onlyWhenKnownMissing = onlySweepWhenKnownMissing,
                hasManualSubnetOverride = hasManualOverride
            )
        ) {
            val missingKnownForSweep = if (onlySweepWhenKnownMissing && !hasManualOverride) {
                knownLocalDevices.filter { known ->
                    liveDiscovered.none { d -> known.matchesDiscovered(d, requireSamePortWhenBlankSerial = false) }
                }
            } else {
                emptyList()
            }
            val candidateSubnets = LanSubnetHintResolver.resolveCandidateSubnets(
                localIp = localIp,
                isArcVm = isArcVm,
                manualSubnetOverride = normalizedManualOverride,
                activeHomeSubnetPrefix = activeHomeSubnetPrefix,
                rememberedDeviceIps = knownLocalDevices.map { it.ipAddress },
                observedSsdpPeerIps = observedSsdpPeerIps,
                dnsServerIps = activeBinding?.dnsServersIpv4.orEmpty(),
                maxCandidates = if (hasManualOverride) 1 else 2
            )
            for (prefix in candidateSubnets) {
                scannedSubnets.add(prefix)
                val skipIps = buildSet {
                    add(localIp)
                    liveDiscovered.forEach { add(it.ipAddress) }
                }
                val swept = scanSubnetUnicast(
                    subnetPrefix = prefix,
                    searchTarget = searchTarget,
                    skipIps = skipIps,
                    probeSemaphore = probeSemaphore,
                    lightweightDescriptorEnrichment = lightweightDescriptorEnrichment,
                    stopWhenAllFound = missingKnownForSweep
                )
                for (desc in swept) {
                    if (liveDiscovered.none { it.matchesEndpointOrSerial(desc) }) {
                        liveDiscovered.add(desc)
                    }
                }
                if (swept.isNotEmpty()) break
            }
        }
        val stageCCount = liveDiscovered.size - stageACount - stageBCount

        val combinedList = mutableListOf<SsdpDiscoveredDevice>()
        combinedList.addAll(liveDiscovered)
        if (includeDemoFallbacks) {
            DemoFixtures.appendSsdpDemoFallbacks(
                combinedList = combinedList,
                knownLocalDevices = knownLocalDevices,
                localIp = localIp,
                searchTarget = searchTarget,
                isCgnatSubnet = LanRuntimeUtils.isCarrierGradeNatIpv4(localIp)
            )
        }

        val totalMs = (System.currentTimeMillis() - scanStartMs).coerceAtLeast(1L)
        val endpointLabel = buildString {
            append("udp://239.255.255.250:1900 (")
            if (isArcVm) append("ChromeOS VM • ")
            append("Local IP: $localIp")
            if (scannedSubnets.isNotEmpty()) append(" • Swept: ${scannedSubnets.joinToString(",") { "$it.0/24" }}")
            append(")")
        }
        val log = SoapLogEntry(
            timestamp = nowTime(),
            deviceName = "SSDP M-SEARCH Scanner",
            endpoint = endpointLabel,
            soapAction = "M-SEARCH ST: $searchTarget",
            statusText = "Discovered ${combinedList.size} UPnP smart switch device(s) in ${totalMs}ms (SSDP=$stageACount, Unicast=$stageBCount, Sweep=$stageCCount)",
            xmlSnippet = primaryMSearch.trim(),
            isLiveLanSuccess = liveDiscovered.isNotEmpty() || includeDemoFallbacks
        )

        SsdpScanReport(
            localInterfaceIp = localIp,
            searchTargetUsed = searchTarget,
            mSearchRequestRaw = primaryMSearch.trim(),
            discoveredDevices = combinedList,
            rawSocketHitCount = liveDiscovered.size,
            scanDurationMs = totalMs,
            logEntry = log,
            isArcVmEnvironment = isArcVm,
            scannedSubnets = scannedSubnets.toList()
        )
    }

    companion object {
        private val loopbackSsdpUdpPorts = CopyOnWriteArraySet<Int>()

        @Volatile
        internal var allowUnicastFallbackInRobolectricForTests: Boolean = false

        fun registerLoopbackSsdpPort(udpPort: Int) { loopbackSsdpUdpPorts.add(udpPort) }

        fun unregisterLoopbackSsdpPort(udpPort: Int) { loopbackSsdpUdpPorts.remove(udpPort) }

        /**
         * Determines whether Stage C (`/24` unicast sweep) should run after Stages A & B:
         * - Skipped when disabled, in fast/loopback/Robolectric mode, or in Demo Showroom mode.
         * - Always runs when [hasManualSubnetOverride] is true (explicit user subnet scan).
         * - During home reconnects ([onlyWhenKnownMissing] with remembered devices), runs whenever
         *   at least one remembered switch is still missing after Stages A & B — even if peer
         *   switches replied to UDP multicast (recovering DHCP IP changes & partial mesh loss).
         * - During explicit LAN scans ([onlyWhenKnownMissing] == false), skips when UDP multicast
         *   already received a live response and sweeps when multicast returned zero replies.
         */
        internal fun shouldRunUnicastSubnetFallback(
            liveDiscovered: List<SsdpDiscoveredDevice>,
            knownLocalDevices: List<DeviceEntity>,
            allowUnicastSubnetFallback: Boolean,
            fastMode: Boolean,
            includeDemoFallbacks: Boolean,
            onlyWhenKnownMissing: Boolean,
            hasManualSubnetOverride: Boolean = false
        ): Boolean {
            if (!allowUnicastSubnetFallback || fastMode || includeDemoFallbacks) return false
            if (hasManualSubnetOverride) return true
            if (onlyWhenKnownMissing && knownLocalDevices.isNotEmpty()) {
                return knownLocalDevices.any { known ->
                    liveDiscovered.none { discovered ->
                        known.matchesDiscovered(discovered, requireSamePortWhenBlankSerial = false)
                    }
                }
            }
            if (liveDiscovered.any { it.isLiveUdpResponse }) return false
            return true
        }
    }
}
