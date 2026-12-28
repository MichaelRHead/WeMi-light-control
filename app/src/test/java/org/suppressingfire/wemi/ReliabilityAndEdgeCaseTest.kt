package org.suppressingfire.wemi

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import java.io.EOFException
import java.net.InetAddress
import java.net.ServerSocket
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.suppressingfire.wemi.data.DEFAULT_MAIN_HOME_KEY
import org.suppressingfire.wemi.data.DeviceConcurrencyState
import org.suppressingfire.wemi.data.DeviceEntity
import org.suppressingfire.wemi.data.DeviceType
import org.suppressingfire.wemi.data.HardwareRulesCoordinator
import org.suppressingfire.wemi.data.HomeNetworkEntity
import org.suppressingfire.wemi.data.HomeProfileSanitizer
import org.suppressingfire.wemi.data.SsdpDiscoveredDevice
import org.suppressingfire.wemi.data.SwitchDatabase
import org.suppressingfire.wemi.data.SwitchRepository
import org.suppressingfire.wemi.network.GenaSubscriptionManager
import org.suppressingfire.wemi.network.HardwareRulesBackupStore
import org.suppressingfire.wemi.network.HardwareRulesCapability
import org.suppressingfire.wemi.network.HardwareRulesClient
import org.suppressingfire.wemi.network.HouseholdSyncCodec
import org.suppressingfire.wemi.network.LanHttpClient
import org.suppressingfire.wemi.network.NetworkClient
import org.suppressingfire.wemi.network.SetupApProber
import org.suppressingfire.wemi.network.StrictJsonCodec
import org.suppressingfire.wemi.widget.WidgetConfigStore
import org.suppressingfire.wemi.widget.WidgetTargetConfig
import org.suppressingfire.wemi.widget.WidgetTargetType

/**
 * Targeted regression tests for Phase 2 reliability, concurrency, protocol edge cases,
 * cancellation rollback, and backup/widget safety invariants.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReliabilityAndEdgeCaseTest {

    private lateinit var context: Context
    private lateinit var db: SwitchDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, SwitchDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        WidgetConfigStore.clearAll(context)
    }

    @After
    fun tearDown() {
        WidgetConfigStore.clearAll(context)
        db.close()
    }

    @Test
    fun strictJsonCodecRejectsSignedUnicodeEscapes() {
        val signedPlus = runCatching { StrictJsonCodec.parseJsonObject("{\"k\":\"\\u+041\"}") }
        assertTrue("StrictJsonCodec must reject \\u+041", signedPlus.isFailure)

        val signedMinus = runCatching { StrictJsonCodec.parseJsonObject("{\"k\":\"\\u-001\"}") }
        assertTrue("StrictJsonCodec must reject \\u-001", signedMinus.isFailure)

        val valid = StrictJsonCodec.parseJsonObject("{\"k\":\"\\u0041\"}")
        assertEquals("A", valid["k"])
    }

    @Test
    fun hardwareRulesBackupStoreRejectsDotTraversalKeys() {
        assertEquals("unknown_switch", HardwareRulesBackupStore.sanitizeBackupDeviceKey("."))
        assertEquals("unknown_switch", HardwareRulesBackupStore.sanitizeBackupDeviceKey(".."))
        assertEquals("unknown_switch", HardwareRulesBackupStore.sanitizeBackupDeviceKey("   "))
        assertEquals("221904K0100999", HardwareRulesBackupStore.sanitizeBackupDeviceKey("221904K0100999"))
    }

    @Test
    fun householdSyncCodecDetectsMixedCaseCgnatLanLabel() {
        assertTrue(HouseholdSyncCodec.isCgnatLabel("LAN 100.115.92.2"))
        assertTrue(HouseholdSyncCodec.isCgnatLabel("Lan 100.115.92.2"))
        assertTrue(HouseholdSyncCodec.isCgnatLabel("100.115.92.2"))
        assertFalse(HouseholdSyncCodec.isCgnatLabel("Lan 192.168.1.50"))
    }

    @Test
    fun lanHttpClientThrowsEofOnTruncatedChunkedResponse() {
        ServerSocket(0, 4, InetAddress.getByName("127.0.0.1")).use { server ->
            val acceptThread = Thread {
                runCatching {
                    server.accept().use { client ->
                        client.getInputStream().read(ByteArray(512))
                        val partial = "HTTP/1.1 200 OK\r\nTransfer-Encoding: chunked\r\nConnection: close\r\n\r\n5\r\nhello\r\n"
                        client.getOutputStream().write(partial.toByteArray(Charsets.US_ASCII))
                        client.getOutputStream().flush()
                    }
                }
            }.apply { isDaemon = true; start() }

            val http = LanHttpClient(allowLoopbackForTests = true)
            val result = runCatching {
                http.get("http://127.0.0.1:${server.localPort}/setup.xml")
            }
            acceptThread.join(1000)
            assertTrue("Truncated chunked stream must fail", result.isFailure)
            assertTrue(
                "Expected EOFException but got ${result.exceptionOrNull()}",
                result.exceptionOrNull() is EOFException
            )
        }
    }

    @Test
    fun setupApProberUsesEffectiveHostForPaddedAndLocalhostInputs() = runBlocking {
        val prober = SetupApProber(
            wifiSocketFactory = javax.net.SocketFactory.getDefault(),
            httpClient = LanHttpClient(allowLoopbackForTests = true)
        )
        val localhostResult = runCatching { prober.probeSetupDevice("  localhost  ", 49152) }
        assertTrue(
            "Whitespace-padded localhost must resolve cleanly without raw-host failure",
            localhostResult.isSuccess
        )
    }

    @Test
    fun genaSubscriptionManagerRefusesRestartAfterClose() {
        val manager = GenaSubscriptionManager(
            localIpProvider = { "127.0.0.1" },
            onNotification = {}
        )
        manager.close()
        assertEquals(-1, manager.startServer())
    }

    @Test
    fun widgetConfigStoreRemapIdsUpdatesAtomically() {
        val dev1 = DeviceEntity(id = 1, name = "Lamp", ipAddress = "192.168.1.10", roomName = "Den")
        val dev2 = DeviceEntity(id = 2, name = "Porch", ipAddress = "192.168.1.11", roomName = "Porch")
        WidgetConfigStore.save(context, WidgetTargetConfig.forDevice(10, dev1))
        WidgetConfigStore.save(context, WidgetTargetConfig.forDevice(20, dev2))

        WidgetConfigStore.remapIds(context, intArrayOf(10, 20), intArrayOf(20, 30))

        assertNull(WidgetConfigStore.load(context, 10))
        val movedTo20 = WidgetConfigStore.load(context, 20)
        val movedTo30 = WidgetConfigStore.load(context, 30)
        assertNotNull(movedTo20)
        assertNotNull(movedTo30)
        assertEquals(WidgetTargetType.DEVICE, movedTo20!!.targetType)
        assertEquals("Lamp", movedTo20.displayName)
        assertEquals("Porch", movedTo30!!.displayName)
    }

    @Test
    fun homeProfileSanitizerPreservesCustomNameAndHonorsEchoGuardOnAdoption() = runBlocking {
        val dao = db.switchDao()
        dao.insertHomeNetwork(
            HomeNetworkEntity(
                networkKey = DEFAULT_MAIN_HOME_KEY,
                homeName = "Main Home",
                ssidLabel = "HomeWiFi",
                subnetPrefix = "192.168.1"
            )
        )
        val insertedId = dao.insertDevice(
            DeviceEntity(
                name = "My Custom Reading Lamp",
                roomName = "Library",
                ipAddress = "192.168.1.40",
                port = 49153,
                serialNumber = "221904K0100777",
                udn = "uuid:Socket-1_0-221904K0100777",
                isOn = true,
                isReachable = true,
                networkKey = DEFAULT_MAIN_HOME_KEY
            )
        ).toInt()
        val concurrency = DeviceConcurrencyState()
        concurrency.lastSetStateTimestampMs[insertedId] = System.currentTimeMillis()
        val sanitizer = HomeProfileSanitizer(
            dao = dao,
            isDemoShowroomMode = { false },
            nowFormatted = { "12:00:00 PM" },
            concurrency = concurrency
        )
        val discovered = SsdpDiscoveredDevice(
            name = "WeMo Socket",
            ipAddress = "192.168.1.41",
            port = 49154,
            deviceType = DeviceType.SWITCH_PLUG,
            modelName = "Socket",
            serialNumber = "221904K0100777",
            firmwareVersion = "WeMo_WW_2.00.11452",
            usn = "uuid:Socket-1_0-221904K0100777",
            searchTarget = "urn:Belkin:service:basicevent:1",
            locationUrl = "http://192.168.1.41:49154/setup.xml",
            responseTimeMs = 12L,
            isOn = false,
            rulesCapabilityHint = HardwareRulesCapability.LIKELY_SUPPORTED
        )

        val adopted = sanitizer.adoptDiscoveredDevice(discovered, DEFAULT_MAIN_HOME_KEY, "HomeWiFi")
        assertEquals("My Custom Reading Lamp", adopted.name)
        assertEquals("192.168.1.41", adopted.ipAddress)
        assertEquals(49154, adopted.port)
        assertTrue("Echo guard must preserve optimistic isOn=true within 1500ms", adopted.isOn)
    }

    @Test
    fun optimisticCommandRollsBackRoomStateOnCoroutineCancellation() = runBlocking {
        ServerSocket(0, 4, InetAddress.getByName("127.0.0.1")).use { silentServer ->
            val acceptThread = Thread {
                runCatching {
                    silentServer.accept().use { Thread.sleep(2500) }
                }
            }.apply { isDaemon = true; start() }

            val dao = db.switchDao()
            val id = dao.insertDevice(
                DeviceEntity(
                    name = "Slow Lamp",
                    roomName = "Den",
                    ipAddress = "127.0.0.1",
                    port = silentServer.localPort,
                    isOn = false,
                    isReachable = true
                )
            ).toInt()
            val initial = dao.getDeviceById(id)!!
            val repo = SwitchRepository(
                dao = dao,
                context = null,
                networkClient = NetworkClient(appContext = null),
                initialDemoModeOverride = false
            )
            try {
                val job = async(Dispatchers.IO) { repo.toggleDevicePower(initial) }
                delay(120)
                job.cancel(CancellationException("user cancelled"))
                runCatching { job.await() }
                val persisted = dao.getDeviceById(id)!!
                assertFalse("Room state must roll back to isOn=false after cancellation", persisted.isOn)
            } finally {
                repo.close()
                acceptThread.interrupt()
            }
        }
    }

    @Test
    fun hardwareRulesCoordinatorClearRuntimeStateSuppressesStaleInFlightInspection() = runBlocking {
        val dao = db.switchDao()
        val id = dao.insertDevice(
            DeviceEntity(
                name = "Porch Switch",
                roomName = "Porch",
                ipAddress = "192.168.1.90",
                port = 49153,
                isReachable = true
            )
        ).toInt()
        val device = dao.getDeviceById(id)!!
        val coordinator = HardwareRulesCoordinator(
            dao = dao,
            hardwareRulesClient = HardwareRulesClient(appContext = context),
            concurrency = DeviceConcurrencyState(),
            isDemoShowroomMode = { true },
            appendLog = {},
            nowFormatted = { "12:00:00 PM" }
        )
        coordinator.inspectDeviceHardwareRules(device, forceRecheck = false)
        assertTrue(coordinator.hardwareRulesByDeviceId.value.containsKey(id))
        coordinator.clearRuntimeState()
        assertTrue(coordinator.hardwareRulesByDeviceId.value.isEmpty())
        assertFalse(coordinator.isScanningAll.value)
    }
}
