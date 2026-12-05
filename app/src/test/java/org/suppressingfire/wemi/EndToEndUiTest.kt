package org.suppressingfire.wemi

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * End-to-End (E2E) Jetpack Compose + Loopback UPnP/SOAP Hardware UI Tests.
 *
 * Exercises full-stack user flows from Compose UI gestures -> SwitchViewModel -> SwitchRepository ->
 * NetworkClient / FakeUpnpServer -> Room v7 Database -> Compose UI state updates.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EndToEndUiTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    private fun awaitLoopbackIo(timeoutMs: Long = 5_000L, condition: () -> Boolean) =
        composeTestRule.awaitLoopbackIo(timeoutMs, condition)

    @Test
    fun `verify E2E loopback hardware addition, FriendlyName SOAP sync, and live power toggle via Compose UI`() {
        composeTestRule.waitForIdle()

        FakeUpnpServer(
            initialFriendlyName = "Factory Switch",
            modelName = "WSP080",
            serialNumber = "WSP080E2E001",
            udn = "uuid:Socket-1_0-WSP080E2E001",
            macAddress = "EC1A59DD7788",
            initialRelayOn = false
        ).use { server ->
            // 1. Open AddOrEditDeviceDialog via add_device_button
            composeTestRule.onNodeWithTag("add_device_button").performClick()
            composeTestRule.waitForIdle()

            // 2. Enter custom name, loopback IP (127.0.0.1), and server port
            composeTestRule.onNodeWithTag("device_name_input")
                .performScrollTo()
                .performTextReplacement("Living Room Exhaust Fan")
            composeTestRule.onNodeWithTag("device_ip_input")
                .performScrollTo()
                .performTextReplacement("127.0.0.1")
            composeTestRule.onNodeWithTag("device_port_input")
                .performScrollTo()
                .performTextReplacement(server.port.toString())
            composeTestRule.waitForIdle()

            // Verify live auto-classified icon preview in dialog shows Fan
            composeTestRule.onNodeWithText("Auto-Classified Icon: Fan")
                .performScrollTo()
                .assertIsDisplayed()

            // 3. Save device -> probes 127.0.0.1:server.port (/setup.xml, GetBinaryState=0) and sends ChangeFriendlyName on Dispatchers.IO
            composeTestRule.onNodeWithTag("save_device_button").performClick()
            awaitLoopbackIo {
                server.friendlyName.get() == "Living Room Exhaust Fan"
            }

            assertEquals("Living Room Exhaust Fan", server.friendlyName.get())
            assertTrue(server.receivedSoapActions.any { it.contains("ChangeFriendlyName") })

            // 4. Scroll to the newly added switch in the Compose list and verify it starts in Accessible OFF Standby
            awaitLoopbackIo {
                runCatching {
                    composeTestRule.onNodeWithTag("devices_list")
                        .performScrollToNode(hasText("Living Room Exhaust Fan"))
                    true
                }.getOrDefault(false)
            }
            composeTestRule.onNodeWithText("Living Room Exhaust Fan").assertIsDisplayed()
            composeTestRule.onNodeWithContentDescription(
                "Toggle power for Living Room Exhaust Fan, currently Off"
            ).assertIsDisplayed()

            // 5. Tap the power ring button in Compose UI -> sends real SOAP SetBinaryState(1) to FakeWeMoUpnpServer
            composeTestRule.onNodeWithContentDescription(
                "Toggle power for Living Room Exhaust Fan, currently Off"
            ).performClick()
            awaitLoopbackIo {
                server.relayStateOn.get()
            }

            assertTrue(server.relayStateOn.get())
            assertTrue(server.receivedSoapActions.any { it.contains("SetBinaryState") })
            awaitLoopbackIo {
                runCatching {
                    composeTestRule.onNodeWithContentDescription(
                        "Toggle power for Living Room Exhaust Fan, currently On"
                    ).assertIsDisplayed()
                    true
                }.getOrDefault(false)
            }
        }
    }

    @Test
    fun `verify E2E inline device diagnostics drawer, Ping RTT action, Edit Mode controls, and device rename`() {
        composeTestRule.waitForIdle()

        // 1. Scroll to Christmas Tree Living (id=1), tap the row to expand DeviceDiagnosticsDrawer, and scroll Ping RTT into view
        composeTestRule.onNodeWithTag("devices_list")
            .performScrollToNode(hasTestTag("device_row_1"))
        composeTestRule.onNodeWithText("Christmas Tree Living").performClick()
        composeTestRule.waitForIdle()

        // 2. Verify Ping RTT chip, full-width hardware metadata above action chips, and trigger Ping RTT
        composeTestRule.onNodeWithTag("ping_device_1").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("device_diagnostics_metadata_1").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("configure_ip_device_1").performScrollTo().assertIsDisplayed()
        val metaBounds = composeTestRule.onNodeWithTag("device_diagnostics_metadata_1", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val configureIpBounds = composeTestRule.onNodeWithTag("configure_ip_device_1", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val widgetBtnBounds = composeTestRule.onNodeWithTag("pin_device_widget_1", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected UPnP/SN metadata to span full drawer width above action chips (meta=$metaBounds, widget=$widgetBtnBounds, config=$configureIpBounds)",
            metaBounds.width >= 200f &&
                metaBounds.bottom <= widgetBtnBounds.top + 4f &&
                metaBounds.bottom <= configureIpBounds.top + 4f
        )
        composeTestRule.onNodeWithTag("ping_device_1").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        // 3. Enter Edit Mode via edit_devices_button and open AddOrEditDeviceDialog for device 1
        composeTestRule.onNodeWithTag("edit_devices_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("devices_list")
            .performScrollToNode(hasTestTag("device_row_1"))
        composeTestRule.onNodeWithTag("edit_device_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("edit_device_1").performClick()
        composeTestRule.waitForIdle()

        // 4. Rename device 1 to "Living Room Holiday Spruce" and save
        composeTestRule.onNodeWithTag("device_name_input")
            .performScrollTo()
            .performTextReplacement("Living Room Holiday Spruce")
        composeTestRule.onNodeWithTag("save_device_button").performClick()
        composeTestRule.waitForIdle()

        // Exit Edit Mode and verify updated name is rendered on its own full-width line above the status/category badges
        composeTestRule.onNodeWithTag("edit_devices_button").performClick()
        awaitLoopbackIo {
            runCatching {
                composeTestRule.onNodeWithTag("devices_list")
                    .performScrollToNode(hasText("Living Room Holiday Spruce"))
                true
            }.getOrDefault(false)
        }
        composeTestRule.onNodeWithText("Living Room Holiday Spruce").assertIsDisplayed()
        composeTestRule.onNodeWithTag("connection_status_badge_1", useUnmergedTree = true).assertDoesNotExist()
        val nameBounds = composeTestRule.onNodeWithTag("device_name_1", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val powerBadgeBounds = composeTestRule.onNodeWithTag("power_state_badge_1", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val catBadgeBounds = composeTestRule.onNodeWithTag("category_badge_1", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected switch name on line above power badge (nameBounds=$nameBounds, powerBadgeBounds=$powerBadgeBounds)",
            nameBounds.bottom <= powerBadgeBounds.top + 4f
        )
        assertTrue(
            "Expected switch name on line above category badge (nameBounds=$nameBounds, catBadgeBounds=$catBadgeBounds)",
            nameBounds.bottom <= catBadgeBounds.top + 4f
        )

        // 5. Verify 'Living Room' and 'Hallway & Landing' room cards have the exact same rendered height
        composeTestRule.onNodeWithTag("devices_list")
            .performScrollToNode(hasTestTag("room_header_Living Room"))
        val livingRoomHeight = composeTestRule.onNodeWithTag("room_header_Living Room")
            .fetchSemanticsNode().boundsInRoot.height
        composeTestRule.onNodeWithTag("devices_list")
            .performScrollToNode(hasTestTag("room_header_Hallway & Landing"))
        val hallwayHeight = composeTestRule.onNodeWithTag("room_header_Hallway & Landing")
            .fetchSemanticsNode().boundsInRoot.height
        assertTrue(
            "Expected 'Hallway & Landing' room card height ($hallwayHeight) to match 'Living Room' ($livingRoomHeight)",
            kotlin.math.abs(hallwayHeight - livingRoomHeight) <= 2f
        )
    }

    @Test
    fun `verify E2E ProvisionApDialog validation and Rules tab creation, execution, and toggle`() {
        composeTestRule.waitForIdle()

        // 1. Open ProvisionApDialog and verify short-password error banner + screenshot debug panel
        composeTestRule.onNodeWithTag("add_device_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("open_provision_ap_wizard_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("provision_len_auto_chip")
            .performScrollTo()
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag("provision_password_input")
            .performScrollTo()
            .performTextReplacement("short")
        composeTestRule.onNodeWithTag("confirm_provision_ap_button")
            .performClick()
        composeTestRule.waitForIdle()

        // Dialog remains open and status box + auto-expanded debug panel display validation error & diagnostics
        composeTestRule.onNodeWithTag("provision_ap_status_box")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("provision_debug_panel")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("toggle_provision_debug_button")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("copy_provision_debug_button")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("share_provision_debug_button")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("keep_provision_dialog_open_chip")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("provision_debug_text", useUnmergedTree = true)
            .assertExists()
        composeTestRule.onNodeWithText("Cancel").performClick()
        composeTestRule.waitForIdle()

        // 2. Navigate to Rules tab, read demo on-device rules, create a new on-device Auto-Off Delay rule, and toggle it
        composeTestRule.onNodeWithTag("nav_tab_rules").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("scan_hardware_rules_button").performClick()
        awaitLoopbackIo {
            runCatching {
                composeTestRule.onNodeWithTag("rules_list")
                    .performScrollToNode(hasText("Goodnight Long Press"))
                true
            }.getOrDefault(false)
        }
        composeTestRule.onNodeWithTag("rules_list")
            .performScrollToNode(hasTestTag("add_hardware_rule_button"))
        composeTestRule.onNodeWithTag("add_hardware_rule_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("hardware_rule_name_input")
            .performScrollTo()
            .performTextReplacement("Late Night Tree Auto-Off")
        composeTestRule.onNodeWithTag("hardware_rule_type_countdown")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag("save_hardware_rule_button").performClick()
        awaitLoopbackIo {
            runCatching {
                composeTestRule.onNodeWithTag("rules_list")
                    .performScrollToNode(hasText("Late Night Tree Auto-Off"))
                true
            }.getOrDefault(false)
        }
        composeTestRule.onNodeWithText("Late Night Tree Auto-Off").assertIsDisplayed()

        // Toggle an existing demo on-device rule (Christmas Tree Living id=1, ruleId=11)
        composeTestRule.onNodeWithTag("rules_list")
            .performScrollToNode(hasTestTag("toggle_hardware_rule_1_11"))
        composeTestRule.onNodeWithTag("toggle_hardware_rule_1_11").performClick()
        composeTestRule.waitForIdle()
    }

    @Test
    fun `verify E2E Reset Homes Switches and Rooms dialog, More tab reset button, Disconnected ring button, and long switch name auto-resizing`() {
        composeTestRule.waitForIdle()

        // 1. Verify Disconnected ring button ("Reconnect Hall Lightbulb") on unreachable device 5
        composeTestRule.onNodeWithTag("devices_list")
            .performScrollToNode(hasTestTag("device_row_5"))
        composeTestRule.onNodeWithTag("reconnect_button_5").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Reconnect Hall Lightbulb").assertIsDisplayed()

        // 2. Enter Edit Mode, rename device 1 to a 58-character name, and verify AutoResizingDeviceNameText layout
        val longName = "Upstairs Master Bedroom Recessed Ceiling Chandelier Switch"
        composeTestRule.onNodeWithTag("edit_devices_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("devices_list")
            .performScrollToNode(hasTestTag("device_row_1"))
        composeTestRule.onNodeWithTag("edit_device_1").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("device_name_input")
            .performScrollTo()
            .performTextReplacement(longName)
        composeTestRule.onNodeWithTag("save_device_button").performClick()
        composeTestRule.waitForIdle()

        // Exit Edit Mode and verify the long name is visible on its own line above the status and category badges
        composeTestRule.onNodeWithTag("edit_devices_button").performClick()
        awaitLoopbackIo {
            runCatching {
                composeTestRule.onNodeWithTag("devices_list")
                    .performScrollToNode(hasText(longName))
                true
            }.getOrDefault(false)
        }
        composeTestRule.onNodeWithText(longName).assertIsDisplayed()
        composeTestRule.onNodeWithTag("connection_status_badge_1", useUnmergedTree = true).assertDoesNotExist()
        val longNameBounds = composeTestRule.onNodeWithTag("device_name_1", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val powerBounds = composeTestRule.onNodeWithTag("power_state_badge_1", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected long auto-resized name above power badge (longNameBounds=$longNameBounds, powerBounds=$powerBounds)",
            longNameBounds.bottom <= powerBounds.top + 4f
        )

        // 3. Verify redundant Reset chip is removed from WifiHomeBar; navigate to More tab for destructive reset
        composeTestRule.onNodeWithTag("devices_list")
            .performScrollToNode(hasTestTag("wifi_home_selector_bar"))
        composeTestRule.onNodeWithTag("reset_lan_data_chip").assertDoesNotExist()

        composeTestRule.onNodeWithTag("nav_tab_more").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Google Play Store Assets Ready").assertDoesNotExist()
        composeTestRule.onNodeWithTag("more_reset_lan_homes_switches_button")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Reset Homes, Switches & Rooms?").assertIsDisplayed()
        composeTestRule.onNodeWithTag("confirm_reset_and_rescan_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("confirm_reset_empty_button").assertIsDisplayed()

        // 4. Confirm 'Reset Empty' -> Real LAN Mode hides Reset Preset; Devices tab shows 'My Home (0)' + EmptyDevicesState
        composeTestRule.onNodeWithTag("confirm_reset_empty_button").performClick()
        awaitLoopbackIo {
            composeTestRule.onAllNodes(hasTestTag("restore_screenshot_preset_button"))
                .fetchSemanticsNodes().isEmpty()
        }
        composeTestRule.onNodeWithTag("restore_screenshot_preset_button").assertDoesNotExist()

        composeTestRule.onNodeWithTag("nav_tab_devices").performClick()
        awaitLoopbackIo {
            runCatching {
                composeTestRule.onNodeWithTag("devices_list")
                    .performScrollToNode(hasTestTag("empty_devices_state_card"))
                true
            }.getOrDefault(false)
        }
        composeTestRule.onNodeWithTag("empty_devices_state_card").assertIsDisplayed()

        composeTestRule.onNodeWithTag("devices_list")
            .performScrollToNode(hasTestTag("ssdp_discovery_banner"))
        composeTestRule.onNodeWithTag("ssdp_discovery_banner").assertIsDisplayed()

        composeTestRule.onNodeWithTag("devices_list")
            .performScrollToNode(hasTestTag("wifi_home_selector_bar"))
        composeTestRule.onNodeWithText("My Home (0)")
            .performScrollTo()
            .assertIsDisplayed()

        // 5. Re-enable Demo Showroom Mode on More tab -> Reset Preset reappears and restores preset
        composeTestRule.onNodeWithTag("nav_tab_more").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("demo_showroom_mode_switch")
            .performScrollTo()
            .performClick()
        awaitLoopbackIo {
            composeTestRule.onAllNodes(hasTestTag("restore_screenshot_preset_button"))
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("restore_screenshot_preset_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()
    }

    @Test
    fun `verify E2E grouped-by-room Move Up reordering preserves room isolation`() {
        val vm = androidx.lifecycle.ViewModelProvider(composeTestRule.activity)[org.suppressingfire.wemi.ui.SwitchViewModel::class.java]
        awaitLoopbackIo { vm.devices.value.any { it.id == 14 } }

        // Enter Edit Mode in Grouped-by-Room view and click Move Up on 'Bedroom Ceiling Fan' (id = 14) so it moves above 'Lightbulb Bedroom' (id = 8)
        composeTestRule.onNodeWithTag("edit_devices_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("devices_list")
            .performScrollToNode(hasTestTag("device_row_14"))
        composeTestRule.onNodeWithTag("move_up_14").performClick()
        awaitLoopbackIo {
            val bedroomOrdered = vm.devices.value
                .filter { it.networkKey == vm.activeNetworkKey.value && it.roomName == "Bedroom" }
                .map { it.id }
            bedroomOrdered == listOf(3, 14, 8)
        }
        assertEquals(
            "Grouped Move Up must reorder within Main Home Bedroom without displacing Ensuite (id = 7) or Lake Cabin (id = 11)",
            listOf(3, 14, 8),
            vm.devices.value
                .filter { it.networkKey == vm.activeNetworkKey.value && it.roomName == "Bedroom" }
                .map { it.id }
        )

        // Filter to Bedroom so compact Robolectric LazyColumn viewport composes both rows simultaneously
        vm.selectRoomFilter("Bedroom")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("devices_list")
            .performScrollToNode(hasTestTag("device_row_14"))
        val fanTop = composeTestRule.onNodeWithTag("device_row_14").fetchSemanticsNode().boundsInRoot.top
        val bulbTop = composeTestRule.onNodeWithTag("device_row_8").fetchSemanticsNode().boundsInRoot.top
        assertTrue(
            "Expected Bedroom Ceiling Fan (top=$fanTop) to render above Lightbulb Bedroom (top=$bulbTop) in Bedroom",
            fanTop < bulbTop
        )
    }

    @Test
    fun `verify manual IP AddOrEditDeviceDialog with blank name adopts hardware friendlyName without overwriting NVRAM`() {
        val vm = androidx.lifecycle.ViewModelProvider(composeTestRule.activity)[org.suppressingfire.wemi.ui.SwitchViewModel::class.java]
        awaitLoopbackIo { vm.devices.value.isNotEmpty() }

        FakeUpnpServer(
            initialFriendlyName = "Master Bath Vanity",
            deviceTypeUrn = "urn:Belkin:device:dimmer:1",
            modelName = "WDS060",
            serialNumber = "WDS060BATH777",
            udn = "uuid:Dimmer-2_0-WDS060BATH777",
            isRtos = true,
            initialRelayOn = true,
            initialBrightness = 65
        ).use { bathServer ->
            composeTestRule.onNodeWithTag("add_device_button").performClick()
            composeTestRule.waitForIdle()

            // Leave device_name_input blank while Sync Name to Switch Hardware stays enabled by default
            composeTestRule.onNodeWithTag("device_ip_input")
                .performScrollTo()
                .performTextReplacement("127.0.0.1")
            composeTestRule.onNodeWithTag("device_port_input")
                .performScrollTo()
                .performTextReplacement(bathServer.port.toString())
            composeTestRule.onNodeWithTag("save_device_button").performClick()

            awaitLoopbackIo {
                vm.devices.value.any { it.serialNumber == "WDS060BATH777" }
            }
            val adopted = vm.devices.value.first { it.serialNumber == "WDS060BATH777" }
            assertEquals("Master Bath Vanity", adopted.name)
            assertEquals("Ensuite", adopted.roomName)
            assertEquals(org.suppressingfire.wemi.data.DeviceType.LIGHTBULB_DIMMER, adopted.parsedType)
            assertEquals(65, adopted.brightness)
            assertEquals("Master Bath Vanity", bathServer.friendlyName.get())
            assertTrue(
                "Blank manual-IP Name must not fire ChangeFriendlyName overwriting hardware NVRAM",
                bathServer.receivedSoapActions.none { it.contains("ChangeFriendlyName") }
            )
        }
    }
}


