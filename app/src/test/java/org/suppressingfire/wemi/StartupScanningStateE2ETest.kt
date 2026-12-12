package org.suppressingfire.wemi

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.suppressingfire.wemi.data.DeviceEntity
import org.suppressingfire.wemi.data.DeviceType
import org.suppressingfire.wemi.data.HomeNetworkEntity
import org.suppressingfire.wemi.data.ScanningDeviceTracker
import org.suppressingfire.wemi.data.SwitchDatabase
import org.suppressingfire.wemi.data.SwitchRepository
import org.suppressingfire.wemi.network.NetworkClient
import org.suppressingfire.wemi.ui.HomeAndRulesUiController
import org.suppressingfire.wemi.ui.components.DeviceRow
import org.suppressingfire.wemi.ui.components.RoomGroupHeaderCard
import org.suppressingfire.wemi.ui.components.TvDashboardScreen
import org.suppressingfire.wemi.ui.components.WifiHomeBar
import org.suppressingfire.wemi.ui.theme.WeMiTheme
import java.net.InetAddress
import java.net.ServerSocket

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StartupScanningStateE2ETest {

    @get:Rule
    val composeTestRule = createComposeRule(effectContext = StandardTestDispatcher())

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
    fun `ScanningDeviceTracker supports overlapping scopes, per-device release, and stale-generation clear guard`() {
        val tracker = ScanningDeviceTracker()
        assertEquals(emptySet<Int>(), tracker.scanningDeviceIds.value)

        val scopeA = tracker.acquire(listOf(0, -1, 10, 20))
        val scopeB = tracker.acquire(listOf(20, 30))
        assertEquals(setOf(10, 20, 30), tracker.scanningDeviceIds.value)

        scopeA.markComplete(20)
        assertEquals("Device 20 must stay scanning while scopeB holds it", setOf(10, 20, 30), tracker.scanningDeviceIds.value)

        scopeA.releaseAllRemaining()
        assertEquals(setOf(20, 30), tracker.scanningDeviceIds.value)

        // Reset invalidates scopeB so stale finally release cannot drop newly acquired IDs
        tracker.clear()
        assertEquals(emptySet<Int>(), tracker.scanningDeviceIds.value)

        val scopeC = tracker.acquire(listOf(20))
        assertEquals(setOf(20), tracker.scanningDeviceIds.value)
        scopeB.releaseAllRemaining()
        assertEquals("Stale scopeB release must not clear post-reset scopeC", setOf(20), tracker.scanningDeviceIds.value)

        scopeC.markComplete(20)
        assertEquals(emptySet<Int>(), tracker.scanningDeviceIds.value)
    }

    @Test
    fun `Real LAN initial reconnect marks switches scanning without gap and clears progressively on completion`() =
        runBlocking {
            val closedPort = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { it.localPort }
            FakeUpnpServer(
                initialFriendlyName = "Porch Light",
                modelName = "LightSwitch",
                serialNumber = "SNSCAN01",
                udn = "uuid:Lightswitch-1_0-SNSCAN01",
                initialRelayOn = true
            ).use { liveSwitch ->
                val dao = database.switchDao()
                val homeKey = "wifi_scan_home"
                dao.insertHomeNetwork(
                    HomeNetworkEntity(homeKey, "Scan Home", "HomeWiFi", "127.0.0", "127.0.0.1")
                )
                val liveId = dao.insertDevice(
                    DeviceEntity(
                        name = "Porch Light", roomName = "Outdoor", networkKey = homeKey,
                        ipAddress = "127.0.0.1", port = liveSwitch.port,
                        isReachable = false, isOn = false,
                        serialNumber = "SNSCAN01", udn = "uuid:Lightswitch-1_0-SNSCAN01"
                    )
                ).toInt()
                val offlineId = dao.insertDevice(
                    DeviceEntity(
                        name = "Garage Lamp", roomName = "Garage", networkKey = homeKey,
                        ipAddress = "127.0.0.1", port = closedPort,
                        isReachable = false, isOn = false,
                        serialNumber = "SNSCAN02", udn = "uuid:Lightswitch-1_0-SNSCAN02"
                    )
                ).toInt()

                val repo = SwitchRepository(
                    dao = dao,
                    networkClient = NetworkClient(extraCandidatePorts = listOf(liveSwitch.port)),
                    initialDemoModeOverride = false
                )
                val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
                try {
                    val controller = HomeAndRulesUiController(
                        scope = scope,
                        repository = repo,
                        onClearRoomFilterAndSelection = {},
                        onShowTransientStatus = {},
                        initialReconnecting = true
                    )
                    // Frame 0 in Real LAN mode starts preparing reconnect before Room/network finishes
                    assertTrue(controller.isReconnectingHome.value)
                    assertTrue(controller.isPreparingReconnect.value)

                    var observedDuringCallback: Set<Int> = emptySet()
                    val summary = repo.reconnectAndRediscoverHome(
                        networkKey = homeKey,
                        markAllDevicesScanning = true,
                        onDevicesMarkedScanning = { observedDuringCallback = repo.scanningDeviceIds.value }
                    )
                    assertEquals(
                        "Both remembered switches must already be marked scanning before preparing flag clears",
                        setOf(liveId, offlineId),
                        observedDuringCallback
                    )
                    assertEquals(emptySet<Int>(), repo.scanningDeviceIds.value)
                    assertEquals(1, summary.reconnectedCount)
                    assertTrue(dao.getDeviceById(liveId)!!.isReachable)
                    assertTrue(dao.getDeviceById(liveId)!!.isOn)
                    assertFalse(dao.getDeviceById(offlineId)!!.isReachable)

                    // Subsequent incremental reconnect only marks currently offline switches as scanning
                    var incrementalObserved: Set<Int> = emptySet()
                    repo.reconnectAndRediscoverHome(
                        networkKey = homeKey,
                        markAllDevicesScanning = false,
                        onDevicesMarkedScanning = { incrementalObserved = repo.scanningDeviceIds.value }
                    )
                    assertEquals(setOf(offlineId), incrementalObserved)
                    assertEquals(emptySet<Int>(), repo.scanningDeviceIds.value)

                    // Controller lifecycle settles cleanly with both flags false
                    controller.setActiveNetworkKey(homeKey)
                    controller.reconnectCurrentHomeNetwork()
                    withTimeout(8000L) { while (controller.isReconnectingHome.value) delay(25L) }
                    assertFalse(controller.isReconnectingHome.value)
                    assertFalse(controller.isPreparingReconnect.value)
                    assertEquals(emptySet<Int>(), repo.scanningDeviceIds.value)
                } finally {
                    scope.cancel()
                    repo.close()
                }
            }
        }

    @Test
    fun `Phone components show calm Scanning state instead of Not Detected and preserve uniform room header height`() {
        val home = HomeNetworkEntity("wifi_home", "My Home", "HomeWiFi", "192.168.86", "192.168.86.1")
        val sw1 = DeviceEntity(
            id = 1, name = "Front Porch Switch", roomName = "Living Room", networkKey = home.networkKey,
            ipAddress = "192.168.86.40", isReachable = false, isOn = false, lastCheckedTime = "Synced • Scanning..."
        )
        val sw2 = DeviceEntity(
            id = 2, name = "Hallway Dimmer", roomName = "Living Room", networkKey = home.networkKey,
            deviceType = DeviceType.LIGHTBULB_DIMMER.name, ipAddress = "192.168.86.41",
            isReachable = true, isOn = true, brightness = 75
        )
        val settledRoomDevice = DeviceEntity(
            id = 3, name = "Kitchen Light", roomName = "Kitchen", networkKey = home.networkKey,
            ipAddress = "192.168.86.42", isReachable = true, isOn = true
        )

        var scanningIds by mutableStateOf(setOf(1, 2))
        var isReconnecting by mutableStateOf(true)
        var expanded1 by mutableStateOf(true)

        composeTestRule.setContent {
            WeMiTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    WifiHomeBar(
                        homeNetworks = listOf(home),
                        activeNetworkKey = home.networkKey,
                        allDevices = listOf(sw1, sw2, settledRoomDevice),
                        isReconnectingHome = isReconnecting,
                        onSelectHomeNetwork = {},
                        onReconnectCurrentHome = {},
                        onOpenAddHomeDialog = {},
                        scanningDeviceIds = scanningIds
                    )
                    RoomGroupHeaderCard(
                        roomName = "Living Room",
                        roomDevices = listOf(sw1, sw2),
                        isCollapsed = true,
                        isRoomToggling = false,
                        onToggleRoomPower = {},
                        onToggleCollapse = {},
                        onRoomBrightnessChange = {},
                        scanningDeviceIds = scanningIds
                    )
                    RoomGroupHeaderCard(
                        roomName = "Kitchen",
                        roomDevices = listOf(settledRoomDevice),
                        isCollapsed = true,
                        isRoomToggling = false,
                        onToggleRoomPower = {},
                        onToggleCollapse = {},
                        onRoomBrightnessChange = {},
                        scanningDeviceIds = scanningIds
                    )
                    DeviceRow(
                        device = sw1,
                        isExpanded = expanded1,
                        isEditMode = false,
                        isToggling = false,
                        onTogglePower = {},
                        onToggleExpand = { expanded1 = !expanded1 },
                        onBrightnessChange = {},
                        onTriggerMotion = {},
                        onReconnect = {},
                        onEditDevice = {},
                        onDeleteDevice = {},
                        onMoveUp = {},
                        onMoveDown = {},
                        isScanning = sw1.id in scanningIds
                    )
                    DeviceRow(
                        device = sw2,
                        isExpanded = false,
                        isEditMode = false,
                        isToggling = false,
                        onTogglePower = {},
                        onToggleExpand = {},
                        onBrightnessChange = {},
                        onTriggerMotion = {},
                        onReconnect = {},
                        onEditDevice = {},
                        onDeleteDevice = {},
                        onMoveUp = {},
                        onMoveDown = {},
                        isScanning = sw2.id in scanningIds
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // While scanning: calm Scanning pill & ring appear, red Not Detected & Reconnect ring do NOT
        composeTestRule.onNodeWithTag("wifi_home_status_subtitle")
            .assertTextContains("Scanning 2...", substring = true)
        composeTestRule.onNodeWithTag("reconnect_home_wifi_button")
            .assertTextContains("Scanning...", substring = true)

        // Layout Invariant 2: scanning room header keeps the exact same collapsed height as a settled room header
        val scanningBounds = composeTestRule.onNodeWithTag("room_header_Living Room").getUnclippedBoundsInRoot()
        val settledBounds = composeTestRule.onNodeWithTag("room_header_Kitchen").getUnclippedBoundsInRoot()
        val heightDelta = abs((scanningBounds.bottom - scanningBounds.top).value - (settledBounds.bottom - settledBounds.top).value)
        assertTrue("Scanning room header height must match settled room header (delta=${heightDelta}dp)", heightDelta <= 2f)

        composeTestRule.onNodeWithTag("scanning_state_badge_1", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("scanning_button_1").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("offline_state_badge_1", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("reconnect_button_1").assertDoesNotExist()
        composeTestRule.onNodeWithText("Connection: Scanning local network...").performScrollTo().assertIsDisplayed()

        // Once scan completes: unreachable sw1 transitions to Not Detected; reachable sw2 shows ON power ring
        composeTestRule.runOnUiThread {
            scanningIds = emptySet()
            isReconnecting = false
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("scanning_state_badge_1", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("offline_state_badge_1", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("reconnect_button_1").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("power_state_badge_2", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("power_button_2").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("wifi_home_status_subtitle").performScrollTo()
            .assertTextContains("2/3 Active • 1 Offline", substring = true)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun `Android TV shows Scanning state on cards, room headers, and top bar instead of Disconnected during reconnect`() {
        val dimmer = DeviceEntity(
            id = 10, name = "Theater Dimmer", roomName = "Media Room",
            deviceType = DeviceType.LIGHTBULB_DIMMER.name, ipAddress = "192.168.86.50",
            isReachable = true, isOn = true, brightness = 75
        )
        val offlineSwitch = DeviceEntity(
            id = 11, name = "Back Porch", roomName = "Media Room",
            ipAddress = "192.168.86.51", isReachable = false, isOn = false
        )
        var scanningIds by mutableStateOf(setOf(10, 11))
        var isReconnecting by mutableStateOf(true)
        var reconnectClicks = 0

        composeTestRule.setContent {
            WeMiTheme {
                TvDashboardScreen(
                    devices = listOf(dimmer, offlineSwitch),
                    rooms = listOf("Media Room"),
                    selectedRoomFilter = null,
                    isRefreshing = false,
                    togglingDeviceIds = emptySet(),
                    togglingRooms = emptySet(),
                    latestSoapLog = null,
                    onSelectRoomFilter = {},
                    onToggleDevicePower = {},
                    onStepDeviceBrightness = { _, _ -> },
                    onTriggerMotion = {},
                    onReconnectDevice = { reconnectClicks++ },
                    onToggleRoomPower = {},
                    onApplyTvScene = {},
                    onScanSsdpClick = {},
                    isReconnectingHome = isReconnecting,
                    scanningDeviceIds = scanningIds
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("tv_scanning_state_10", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("tv_scanning_state_11", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Disconnected • Press OK to Retry").assertDoesNotExist()
        composeTestRule.onNodeWithTag("tv_remote_dpad_ok")
            .assertTextContains("Theater Dimmer", substring = true)
            .assertTextContains("• Scanning...", substring = true)
        composeTestRule.onNodeWithTag("tv_dimmer_mode_toggle").assertDoesNotExist()
        composeTestRule.onNodeWithTag("tv_room_header_Media Room")
            .assertTextContains("Scanning...", substring = true)
        composeTestRule.onNodeWithTag("tv_scan_button")
            .assertTextContains("Scanning...", substring = true)

        // Clicking a scanning card must not fire redundant reconnects
        composeTestRule.onNodeWithTag("tv_device_card_11").performClick()
        composeTestRule.waitForIdle()
        assertEquals(0, reconnectClicks)

        // After scanning finishes: reachable dimmer enables dimmer chip; unreachable switch shows Disconnected & triggers reconnect
        composeTestRule.runOnUiThread {
            scanningIds = emptySet()
            isReconnecting = false
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("tv_scanning_state_10", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("Disconnected • Press OK to Retry").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tv_device_card_11").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, reconnectClicks)
    }
}
