package org.suppressingfire.wemi

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.suppressingfire.wemi.data.DeviceEntity
import org.suppressingfire.wemi.data.DeviceType
import org.suppressingfire.wemi.data.HomeNetworkEntity
import org.suppressingfire.wemi.data.SsdpDiscoveredDevice
import org.suppressingfire.wemi.data.SwitchDatabase
import org.suppressingfire.wemi.data.SwitchRepository
import org.suppressingfire.wemi.network.LanSubnetHintResolver
import org.suppressingfire.wemi.network.NetworkClient
import org.suppressingfire.wemi.network.SsdpDiscoveryEngine
import org.suppressingfire.wemi.network.XmlAndSkuParser
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StartupReconnectResilienceTest {

    private lateinit var database: SwitchDatabase

    @Before
    fun setup() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            SwitchDatabase::class.java
        ).allowMainThreadQueries().build()
    }

    @After
    fun teardown() {
        database.close()
    }

    @Test
    fun `partial multicast loss during home reconnect still triggers Stage C sweep and filters non-Belkin peers`() {
        val knownA = DeviceEntity(
            name = "Girls Light", roomName = "Bedroom", ipAddress = "192.168.86.40", port = 49153,
            serialNumber = "221517K0101493", udn = "uuid:Lightswitch-1_0-221517K0101493"
        )
        val knownB = DeviceEntity(
            name = "Mike Bed Light", roomName = "Bedroom", ipAddress = "192.168.86.41", port = 49153,
            serialNumber = "221517K0100315", udn = "uuid:Lightswitch-1_0-221517K0100315"
        )
        val multicastHitA = SsdpDiscoveredDevice(
            name = "Girls Light", roomName = "Bedroom", ipAddress = "192.168.86.40", port = 49153,
            deviceType = DeviceType.SWITCH_PLUG, modelName = "LightSwitch",
            serialNumber = "221517K0101493", firmwareVersion = "WeMo_WW_2.00.11851.PVT-OWRT-LS",
            usn = "uuid:Lightswitch-1_0-221517K0101493::urn:Belkin:service:basicevent:1",
            searchTarget = XmlAndSkuParser.URN_BASIC_EVENT,
            locationUrl = "http://192.168.86.40:49153/setup.xml",
            responseTimeMs = 45L, isLiveUdpResponse = true
        )
        val multicastHitB = multicastHitA.copy(
            name = "Mike Bed Light", ipAddress = "192.168.86.41",
            serialNumber = "221517K0100315",
            usn = "uuid:Lightswitch-1_0-221517K0100315::urn:Belkin:service:basicevent:1",
            locationUrl = "http://192.168.86.41:49153/setup.xml"
        )

        // Partial multicast: 1 of 2 remembered switches replied, 1 still missing -> Stage C MUST run
        assertTrue(
            SsdpDiscoveryEngine.shouldRunUnicastSubnetFallback(
                liveDiscovered = listOf(multicastHitA),
                knownLocalDevices = listOf(knownA, knownB),
                allowUnicastSubnetFallback = true,
                fastMode = false,
                includeDemoFallbacks = false,
                onlyWhenKnownMissing = true
            )
        )
        // All remembered switches matched -> Stage C MUST NOT run
        assertFalse(
            SsdpDiscoveryEngine.shouldRunUnicastSubnetFallback(
                liveDiscovered = listOf(multicastHitA, multicastHitB),
                knownLocalDevices = listOf(knownA, knownB),
                allowUnicastSubnetFallback = true,
                fastMode = false,
                includeDemoFallbacks = false,
                onlyWhenKnownMissing = true
            )
        )

        // Real-LAN Belkin candidate filter skips Chromecast/Sonos/Router rootDesc while keeping WeMo endpoints
        assertTrue(
            LanSubnetHintResolver.isLikelyBelkinSsdpCandidate(
                locationUrl = "http://192.168.86.40:49153/setup.xml",
                headers = mapOf("ST" to "upnp:rootdevice"),
                allowLoopback = false
            )
        )
        assertTrue(
            LanSubnetHintResolver.isLikelyBelkinSsdpCandidate(
                locationUrl = "http://192.168.86.40:8080/custom.xml",
                headers = mapOf("USN" to "uuid:Lightswitch-1_0-221517K0101493::upnp:rootdevice"),
                allowLoopback = false
            )
        )
        assertFalse(
            LanSubnetHintResolver.isLikelyBelkinSsdpCandidate(
                locationUrl = "http://192.168.86.1:5000/rootDesc.xml",
                headers = mapOf("ST" to "upnp:rootdevice", "USN" to "uuid:google-wifi-igd"),
                allowLoopback = false
            )
        )
        assertFalse(
            LanSubnetHintResolver.isLikelyBelkinSsdpCandidate(
                locationUrl = "http://192.168.86.88:8008/ssdp/device-desc.xml",
                headers = mapOf("ST" to "urn:dial-multiscreen-org:service:dial:1", "USN" to "uuid:chromecast-1"),
                allowLoopback = false
            )
        )
        assertTrue(
            LanSubnetHintResolver.isLikelyBelkinSsdpCandidate(
                locationUrl = "http://127.0.0.1:5000/rootDesc.xml",
                headers = mapOf("NT" to "upnp:rootdevice", "USN" to "uuid:generic-router"),
                allowLoopback = true
            )
        )

        // Real-LAN TCP connect/probe budgets clear Linux's 1000ms initial ARP/SYN retransmit timer
        assertTrue(NetworkClient.resolveHttpConnectTimeoutMs(isRobolectric = false) > 1000)
        assertTrue(NetworkClient.resolveHttpReadTimeoutMs(isRobolectric = false) >= 2000)
        assertTrue(NetworkClient.resolveProbeConnectTimeoutMs(isRobolectric = false, portIndex = 0) > 1000)
        assertTrue(NetworkClient.resolveProbeConnectTimeoutMs(isRobolectric = false, portIndex = 1) in 500..800)
    }

    @Test
    fun `executeWithPortHealing retries verified same port and live-UDP setup fetch retries transient drop`() =
        runBlocking {
            val setupRequests = AtomicInteger(0)
            val getBinaryRequests = AtomicInteger(0)
            ServerSocket(0, 8, InetAddress.getByName("127.0.0.1")).use { server ->
                val running = java.util.concurrent.atomic.AtomicBoolean(true)
                val worker = thread(isDaemon = true) {
                    while (running.get() && !server.isClosed) {
                        val sock = runCatching { server.accept() }.getOrNull() ?: break
                        runCatching {
                            sock.use { s ->
                                s.soTimeout = 1500
                                val input = BufferedInputStream(s.getInputStream())
                                val reqBuf = ByteArrayOutputStream()
                                var prev4 = 0
                                while (true) {
                                    val b = input.read()
                                    if (b == -1) break
                                    reqBuf.write(b)
                                    prev4 = ((prev4 shl 8) or (b and 0xFF))
                                    if (prev4 == 0x0D0A0D0A) break
                                }
                                val head = reqBuf.toString(Charsets.ISO_8859_1.name())
                                val firstLine = head.lineSequence().firstOrNull().orEmpty()
                                when {
                                    firstLine.startsWith("GET /setup.xml") -> {
                                        val count = setupRequests.incrementAndGet()
                                        if (count == 1) {
                                            // Drop the very first live-UDP /setup.xml attempt to verify retry
                                            return@use
                                        }
                                        val xml = """
                                            <root><device>
                                              <friendlyName>Mike Bed Light</friendlyName>
                                              <modelName>LightSwitch</modelName>
                                              <serialNumber>SNRETRY0315</serialNumber>
                                              <UDN>uuid:Lightswitch-1_0-SNRETRY0315</UDN>
                                              <firmwareVersion>WeMo_WW_2.00.11851.PVT-OWRT-LS</firmwareVersion>
                                            </device></root>
                                        """.trimIndent().toByteArray(Charsets.UTF_8)
                                        s.getOutputStream().write(
                                            ("HTTP/1.1 200 OK\r\nContent-Length: ${xml.size}\r\nConnection: close\r\n\r\n").toByteArray() + xml
                                        )
                                    }
                                    firstLine.startsWith("POST /upnp/control/basicevent1") -> {
                                        val count = getBinaryRequests.incrementAndGet()
                                        if (count == 1) {
                                            // Drop the first GetBinaryState attempt on device.port
                                            return@use
                                        }
                                        val xml = """
                                            <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/">
                                              <s:Body><u:GetBinaryStateResponse xmlns:u="urn:Belkin:service:basicevent:1">
                                                <BinaryState>1</BinaryState>
                                              </u:GetBinaryStateResponse></s:Body>
                                            </s:Envelope>
                                        """.trimIndent().toByteArray(Charsets.UTF_8)
                                        s.getOutputStream().write(
                                            ("HTTP/1.1 200 OK\r\nContent-Length: ${xml.size}\r\nConnection: close\r\n\r\n").toByteArray() + xml
                                        )
                                    }
                                    else -> {
                                        s.getOutputStream().write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
                                    }
                                }
                            }
                        }
                    }
                }
                try {
                    val client = NetworkClient(extraCandidatePorts = listOf(server.localPort))

                    // 1. Live-UDP /setup.xml retry recovers from transient drop and skips extra SOAP in lightweight mode
                    val desc = client.fetchLiveDeviceDescriptor(
                        locationUrl = "http://127.0.0.1:${server.localPort}/setup.xml",
                        usnHeader = "uuid:Lightswitch-1_0-SNRETRY0315::urn:Belkin:service:basicevent:1",
                        stHeader = XmlAndSkuParser.URN_BASIC_EVENT,
                        responseTimeMs = 30L,
                        isLiveUdp = true,
                        includeExtraTelemetry = false
                    )
                    assertNotNull("Live-UDP /setup.xml retry must recover after first dropped attempt", desc)
                    assertEquals("SNRETRY0315", desc!!.serialNumber)
                    assertEquals(2, setupRequests.get())
                    assertEquals("Lightweight descriptor mode must skip redundant GetBinaryState", 0, getBinaryRequests.get())

                    // 2. executeWithPortHealing retries verified SAME port when initial GetBinaryState drops
                    val dev = DeviceEntity(
                        name = "Mike Bed Light",
                        ipAddress = "127.0.0.1",
                        port = server.localPort,
                        serialNumber = "SNRETRY0315",
                        udn = "uuid:Lightswitch-1_0-SNRETRY0315"
                    )
                    val healed = client.getBinaryState(dev)
                    assertTrue("Verified same-port retry must heal transient first-attempt drop", healed.reachableOnLan)
                    assertEquals(true, healed.binaryStateOn)
                    assertEquals(server.localPort, healed.resolvedPort)
                    assertEquals(2, getBinaryRequests.get())
                } finally {
                    running.set(false)
                    runCatching { server.close() }
                    worker.join(1000)
                }
            }
        }

    @Test
    fun `startup reconnect uses lightweight SSDP on metadata-complete home, heals partial-multicast DHCP move via Stage C, and tracks poll recovery`() =
        runBlocking {
            FakeChromeOsPatchpanelBridge(
                guestInterfaceName = "wlan0",
                guestIpv4 = "192.168.86.204",
                dnsServersIpv4 = listOf("192.168.86.1")
            ).use { bridge ->
                bridge.install()
                FakeUpnpServer(
                    initialFriendlyName = "Girls Light",
                    modelName = "LightSwitch",
                    serialNumber = "SN1493",
                    udn = "uuid:Lightswitch-1_0-SN1493",
                    macAddress = "EC1A59009968",
                    firmwareVersion = "WeMo_WW_2.00.11851.PVT-OWRT-LS",
                    wifiSsid = "HomeMesh24",
                    initialRelayOn = true
                ).use { switchA ->
                    FakeUpnpServer(
                        initialFriendlyName = "Mike Bed Light",
                        modelName = "LightSwitch",
                        serialNumber = "SN0315",
                        udn = "uuid:Lightswitch-1_0-SN0315",
                        macAddress = "EC1A59009088",
                        firmwareVersion = "WeMo_WW_2.00.11851.PVT-OWRT-LS",
                        wifiSsid = "HomeMesh24",
                        initialRelayOn = false
                    ).use { switchB ->
                        // Switch A stays at .40 and answers SSDP multicast; Switch B moved from .41 -> .88 and missed multicast
                        bridge.mapVirtualEndpoint("192.168.86.40", 49153, switchA.port)
                        bridge.registerVirtualSwitchSsdp(
                            physicalIp = "192.168.86.40",
                            physicalPort = 49153,
                            udn = "uuid:Lightswitch-1_0-SN1493"
                        )
                        bridge.mapVirtualEndpoint("192.168.86.88", 49154, switchB.port)

                        val dao = database.switchDao()
                        val homeKey = "wifi_lan_192_168_86"
                        dao.insertHomeNetwork(
                            HomeNetworkEntity(
                                networkKey = homeKey,
                                homeName = "My Home",
                                ssidLabel = "HomeMesh24",
                                subnetPrefix = "192.168.86",
                                gatewayIp = "192.168.86.1"
                            )
                        )
                        val idA = dao.insertDevice(
                            DeviceEntity(
                                name = "Girls Light", roomName = "Bedroom", networkKey = homeKey,
                                wifiSsid = "HomeMesh24", ipAddress = "192.168.86.40", port = 49153,
                                isReachable = false, serialNumber = "SN1493",
                                udn = "uuid:Lightswitch-1_0-SN1493", macAddress = "EC1A59009968",
                                firmwareVersion = "WeMo_WW_2.00.11851.PVT-OWRT-LS", sortOrder = 0
                            )
                        ).toInt()
                        val idB = dao.insertDevice(
                            DeviceEntity(
                                name = "Mike Bed Light", roomName = "Bedroom", networkKey = homeKey,
                                wifiSsid = "HomeMesh24", ipAddress = "192.168.86.41", port = 49153,
                                isReachable = false, serialNumber = "SN0315",
                                udn = "uuid:Lightswitch-1_0-SN0315", macAddress = "EC1A59009088",
                                firmwareVersion = "WeMo_WW_2.00.11851.PVT-OWRT-LS", sortOrder = 1
                            )
                        ).toInt()

                        val repo = SwitchRepository(
                            dao = dao,
                            networkClient = NetworkClient(),
                            initialDemoModeOverride = false
                        )
                        try {
                            val summary = repo.reconnectAndRediscoverHome(homeKey)
                            assertEquals(2, summary.reconnectedCount)
                            assertEquals(2, summary.totalRememberedCount)

                            val healedA = dao.getDeviceById(idA)!!
                            val healedB = dao.getDeviceById(idB)!!
                            assertTrue(healedA.isReachable && healedA.isOn)
                            assertTrue(healedB.isReachable && !healedB.isOn)
                            assertEquals("192.168.86.88", healedB.ipAddress)
                            assertEquals(49154, healedB.port)

                            // Lightweight mode avoided duplicate GetBinaryState + GetMetaInfo/GetSignalStrength storms
                            assertEquals(
                                1,
                                switchA.receivedSoapActions.count { it.contains("GetBinaryState", ignoreCase = true) }
                            )
                            assertEquals(
                                0,
                                switchA.receivedSoapActions.count { it.contains("GetMetaInfo", ignoreCase = true) }
                            )
                            assertEquals(
                                0,
                                switchA.receivedSoapActions.count { it.contains("GetSignalStrength", ignoreCase = true) }
                            )

                            val ssdpLog = repo.latestSsdpReport.value!!.logEntry
                            assertTrue(ssdpLog.endpoint.contains("Swept: 192.168.86.0/24"))
                            assertTrue(ssdpLog.statusText.contains("SSDP=1, Unicast=0, Sweep=1"))

                            // Verify pollActiveHomeStates reports recoveredCount when an offline switch returns
                            dao.updateDevice(healedB.copy(isReachable = false, latencyMs = 0))
                            val recovered = repo.pollActiveHomeStates(homeKey)
                            assertEquals(1, recovered)
                            assertTrue(dao.getDeviceById(idB)!!.isReachable)
                        } finally {
                            repo.close()
                        }
                    }
                }
            }
        }

    @Test
    fun `stage C early-stop sweep handles concurrent multi-switch discoveries without dropping switches`() =
        runBlocking {
            FakeChromeOsPatchpanelBridge(
                guestInterfaceName = "wlan0",
                guestIpv4 = "192.168.86.204",
                dnsServersIpv4 = listOf("192.168.86.1")
            ).use { bridge ->
                bridge.install()
                FakeUpnpServer(
                    initialFriendlyName = "Porch Light", modelName = "LightSwitch",
                    serialNumber = "SNCONC01", udn = "uuid:Lightswitch-1_0-SNCONC01",
                    firmwareVersion = "WeMo_WW_2.00.11851.PVT-OWRT-LS", initialRelayOn = true
                ).use { sw1 ->
                    FakeUpnpServer(
                        initialFriendlyName = "Garage Light", modelName = "LightSwitch",
                        serialNumber = "SNCONC02", udn = "uuid:Lightswitch-1_0-SNCONC02",
                        firmwareVersion = "WeMo_WW_2.00.11851.PVT-OWRT-LS", initialRelayOn = false
                    ).use { sw2 ->
                        FakeUpnpServer(
                            initialFriendlyName = "Patio Light", modelName = "LightSwitch",
                            serialNumber = "SNCONC03", udn = "uuid:Lightswitch-1_0-SNCONC03",
                            firmwareVersion = "WeMo_WW_2.00.11851.PVT-OWRT-LS", initialRelayOn = true
                        ).use { sw3 ->
                            bridge.mapVirtualEndpoint("192.168.86.12", 49153, sw1.port)
                            bridge.mapVirtualEndpoint("192.168.86.13", 49153, sw2.port)
                            bridge.mapVirtualEndpoint("192.168.86.14", 49153, sw3.port)
                            val client = NetworkClient()
                            val engine = SsdpDiscoveryEngine(
                                appContext = null,
                                wifiSocketFactory = org.suppressingfire.wemi.network.NetworkMonitor.createWifiBoundSocketFactory(null),
                                resolveLocalIpv4Address = { "192.168.86.204" },
                                probeWemoPort = { ip, port, id -> client.probeWemoPort(ip, port, id) },
                                fetchLiveDeviceDescriptor = { loc, usn, st, rtt, udp ->
                                    client.fetchLiveDeviceDescriptor(loc, usn, st, rtt, udp, includeExtraTelemetry = false)
                                },
                                nowTime = { "12:00:00 PM" }
                            )
                            val missingTargets = listOf(
                                DeviceEntity(name = "Porch Light", ipAddress = "192.168.86.91", serialNumber = "SNCONC01", udn = "uuid:Lightswitch-1_0-SNCONC01"),
                                DeviceEntity(name = "Garage Light", ipAddress = "192.168.86.92", serialNumber = "SNCONC02", udn = "uuid:Lightswitch-1_0-SNCONC02"),
                                DeviceEntity(name = "Patio Light", ipAddress = "192.168.86.93", serialNumber = "SNCONC03", udn = "uuid:Lightswitch-1_0-SNCONC03")
                            )
                            val found = engine.scanSubnetUnicast(
                                subnetPrefix = "192.168.86",
                                skipIps = setOf("192.168.86.204"),
                                stopWhenAllFound = missingTargets
                            )
                            assertEquals(setOf("SNCONC01", "SNCONC02", "SNCONC03"), found.map { it.serialNumber }.toSet())
                        }
                    }
                }
            }
        }

    @Test
    fun `warm resume reconnects after 15s on home LAN but skips short pauses and Setup AP provisioning`() {
        assertTrue(
            org.suppressingfire.wemi.ui.SwitchViewModel.shouldReconnectOnResume(
                awayAtMs = 10_000L, nowMs = 25_000L, isDemoMode = false, isRobolectric = false,
                isAlreadyReconnecting = false, isProvisioningDialogOpen = false, isSetupApSubnet = false
            )
        )
        assertFalse(
            org.suppressingfire.wemi.ui.SwitchViewModel.shouldReconnectOnResume(
                awayAtMs = 10_000L, nowMs = 24_999L, isDemoMode = false, isRobolectric = false,
                isAlreadyReconnecting = false, isProvisioningDialogOpen = false, isSetupApSubnet = false
            )
        )
        assertFalse(
            org.suppressingfire.wemi.ui.SwitchViewModel.shouldReconnectOnResume(
                awayAtMs = 10_000L, nowMs = 40_000L, isDemoMode = false, isRobolectric = false,
                isAlreadyReconnecting = false, isProvisioningDialogOpen = true, isSetupApSubnet = false
            )
        )
        assertFalse(
            org.suppressingfire.wemi.ui.SwitchViewModel.shouldReconnectOnResume(
                awayAtMs = 10_000L, nowMs = 40_000L, isDemoMode = false, isRobolectric = false,
                isAlreadyReconnecting = false, isProvisioningDialogOpen = false, isSetupApSubnet = true
            )
        )
        assertFalse(
            org.suppressingfire.wemi.ui.SwitchViewModel.shouldReconnectOnResume(
                awayAtMs = 10_000L, nowMs = 40_000L, isDemoMode = true, isRobolectric = false,
                isAlreadyReconnecting = false, isProvisioningDialogOpen = false, isSetupApSubnet = false
            )
        )
    }
}
