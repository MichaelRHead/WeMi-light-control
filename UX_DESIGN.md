# WeMi Light Control — Android UX Design Guidelines (`UX_DESIGN.md`)

> **EXCLUSIVE AGENT OWNERSHIP NOTICE (READ-ONLY FOR EXTERNAL AGENTS)**
>
> **This document (`UX_DESIGN.md`), `UX_DESIGN_AND_EXPERIENCE.md`, and the companion skill (`.agents/skills/wemi-ux-design-and-experience/SKILL.md`) are maintained EXCLUSIVELY by the Antigravity UX & CUJ Agent (`ux_and_cuj`).**
>
> - **Antigravity UX & CUJ Agent (`ux_and_cuj`)**: Sole owner and maintainer of this specification. Responsible for evolving the Android & Android TV user experience, navigation architecture, accessibility standards, human-factors modeling, and Critical User Journeys (CUJs).
> - **All Other Agents (CLI, GitHub, CI/CD, or Peer Specialist Agents)**: **DO NOT MODIFY, OVERWRITE, RENAME, OR DELETE THIS FILE.** You **must** read, understand, and strictly follow these UX guidelines when implementing features, refactoring code, or writing tests, but treat this document as **strictly read-only**.

Related documentation:
- [`UX_DESIGN_AND_EXPERIENCE.md`](UX_DESIGN_AND_EXPERIENCE.md) — Android & Android TV UX Design, Behavioral Model & Critical User Journeys *(Owned Exclusively by the Antigravity UX & CUJ Agent)*
- [`DEBUGGING_AND_SUPPORT.md`](DEBUGGING_AND_SUPPORT.md) — On-Device Telemetry, `10.22.22.1` Provisioning Diagnostics & Support Architecture *(Owned Exclusively by the Antigravity Debugging & Support Agent — read-only for the Antigravity UX & CUJ Agent)*
- [`DISCOVERY_AND_ROOM_GROUPING.md`](DISCOVERY_AND_ROOM_GROUPING.md) — Internal Device Discovery Logic, Self-Healing Identity Resolution & Automatic Room Grouping Architecture *(Owned Exclusively by the Antigravity Device Discovery & Room Grouping Agent — read-only for the Antigravity UX & CUJ Agent)*
- [`SECURITY_AND_PRIVACY.md`](SECURITY_AND_PRIVACY.md) — Security Threat Model, Privacy Lifecycle Invariants & Stage 4 Hardening Backlog *(Owned Exclusively by the Antigravity Security & Privacy Agent — read-only for the Antigravity UX & CUJ Agent)*
- [`LICENSE_GOVERNANCE.md`](LICENSE_GOVERNANCE.md) — Open-Source MIT License Parity, Permissive Dependency Policy & Brand/Trademark Governance *(Owned Exclusively by the Antigravity License & Brand Governance Agent — read-only for the Antigravity UX & CUJ Agent)*
- [`AGENTS.md`](AGENTS.md) — Architecture & Agent Guide
- [`USER_GUIDE.md`](USER_GUIDE.md) — Modular User Guide Index & Feature Guides ([`docs/user-guide/`](docs/user-guide/))

---

## 1. Executive Summary & UX Philosophy

**WeMi Light Control** (`org.suppressingfire.wemi` / `com.aistudio.wemiswitch.kxpqzr`, `v44.0`) reimagines the tactile, unmistakable physical affordances of a dedicated smart-home switch interface (Ocean Teal `#0891B2`, Electric Cyan `#06B6D4`, and Deep Sapphire `#0F4C81` header gradient, native `Theme.WeMiLightControl` theming, unified lossless `ic_launcher_wemi_artwork.png` & anti-aliased `mipmap-*/ic_launcher*.png` icons across API 24–36, crisp white device rows, glowing cyan power rings, and skeuomorphic appliance illustrations) for Belkin's discontinued smart switch platform while pairing them with modern Android 15/16 (Jetpack Compose BOM `2026.06.01`, Material 3 `1.4.0`) & ChromeOS (ARCVM) responsiveness, Home Screen Light & Room Toggle Widgets, zero-cloud local LAN privacy, and WCAG-grade accessibility.

Smart-home control apps fail when they treat physical wall switches like generic cloud database rows. Our UX design is anchored on four core principles:
1. **Sub-Frame Tactile Responsiveness (`<16ms`)**: Tapping a light switch in the app must feel as instantaneous as flipping a physical paddle on the wall, backed by optimistic state projection and `1200ms` UPnP GENA echo suppression.
2. **Honest 3-State Hardware Telemetry + Calm Initial `Scanning...` Phase**: Never conflate a switch currently being probed during initial startup, home switching, post-Household-Sync import, or reconnection (**`Scanning...`** in calm sky-blue `#0284C7`) with a verified offline switch (**`Disconnected`** / **`Not Detected`** in coral-red `#EF4444`), and never conflate a reachable **`OFF`** switch (`Accessible Standby`) with an unreachable one. Every state is communicated simultaneously via color, iconography, border geometry, and text labels.
3. **Zero-Truncation Spatial Clarity**: Device names are the primary anchor of human recognition (`"Kids Bedroom Bedside Lamp"`, `"Front Porch String Lights"`). Every row guarantees a dedicated, full-width auto-resizing title line (`AutoResizingDeviceNameText` / `AutoShrinkSwitchName`) that never collides with status badges or truncates into ambiguity.
4. **Native Hardware Form-Factor Ergonomics**: Phone/tablet touchscreens, Android Home Screen Widgets, and 10-foot Android TV devices (`Configuration.UI_MODE_TYPE_TELEVISION`) have fundamentally different interaction models. Each surface renders its dedicated native layout—touch-first `Scaffold` on handhelds/tablets, zero-launch `RemoteViews` toggle tiles on the Android launcher, and D-Pad-first `TvDashboardScreen` on Android TV—without cross-mode layout toggle buttons.

---

## 2. Navigation Patterns & Information Architecture

### 2.1 Primary Phone & Tablet Navigation (`HeaderAndNav.kt` & `BottomNavBar.kt`)

WeMi Light Control uses a flat, predictable 3-tab bottom `NavigationBar` (`BottomNavigationBar` in `BottomNavBar.kt`) paired with a compact single-row top header (`TopHeader` in `HeaderAndNav.kt`):

1. **Compact Single-Row Top Header (`TopHeader`)**:
   - **Brand Wordmark & Low-Contrast Version Pill**: Displays the static `wemi` wordmark (`brand_wordmark_text`) on the left alongside a small, low-contrast app version button (`app_version_button`, e.g. `v44.0`) confined strictly to the unused leftover space (`BoxWithConstraints(Modifier.weight(1f))`)—sitting beside `wemi`'s baseline on standard phones/tablets/Chromebooks (`maxWidth >= 116.dp`) or tucked beneath `wemi`'s descenderless baseline on compact narrow screens—without ever altering header height or shifting any right-hand action button. Tapping `app_version_button` opens `ReleaseHistoryDialog` (`release_history_dialog`, preserved across rotation via `rememberSaveable`) displaying user-friendly release summaries with version numbers and release dates (`v44.0` → `v1.0`).
   - **Inline Action Cluster (Right, `>= 48.dp × 48.dp` Accessible Touch Targets)**:
     - **All Off Button (`all_off_devices_button` / `header_all_off_button`)**: Positioned immediately next to the Refresh button (`[All Off] [Refresh] [Edit] [+]`), providing one-tap concurrent (`Semaphore(3)`) master power-off for all reachable controllable switches on the active Wi-Fi Home.
     - **Refresh / SSDP Scan Button (`refresh_devices_button` / `refresh_button`)**: Launches the live `SsdpScannerModal` and triggers background `GetBinaryState` verification across all saved switches.
     - **Edit / Done Toggle (`edit_devices_button`)**: Switches the device list between normal operation and management mode (exposing inline reorder, `Edit`, and `Delete` actions).
     - **Add Button (`add_device_button`)**: Context-aware—opens `AddOrEditDeviceDialog` on the `Devices`/`More` tabs (`"Add Device"`), or opens `HardwareRuleEditorDialog` on the `Rules` tab (`"Add On-Device Rule"`) when a reachable compatible switch exists (and shows a helpful guidance toast when none are available).

2. **Wi-Fi Home Context Bar (`WifiHomeBar.kt`)**:
   - Situated immediately below the top header on the `Devices` tab, providing persistent awareness of the active Wi-Fi home profile (`"My Home"` vs. `"Main Home"` in Demo Showroom Mode), live online/offline/scanning switch counts (showing `"Scanning N switches..."` or `"X/N Active • Scanning M..."` instead of alarming `"0/N Active • N Offline"` counts during initial startup or reconnect), a one-tap **`Reconnect`** button (showing `"Scanning..."` while reconnecting), and a horizontally scrollable chip strip (`Home` chips and `Add Home`). On ChromeOS (ARCVM), virtual CGNAT (`100.64.0.0/10`) subnets are filtered out of subtitles and `AddWifiHomeNetworkDialog` pre-fills so saved homes only reflect real physical LAN subnets.
   - **Multi-Home Switching**: Tapping a saved Wi-Fi Home chip (`HomeNetworkEntity`) switches `/24` home profiles immediately; destructive reset controls live safely behind a confirmation dialog on the **`More`** tab (`more_reset_lan_homes_switches_button`).

3. **Room Filter Strip (`RoomFilterBar`) & Collapsible Room Cards (`RoomGroupCard.kt`)**:
   - Horizontal filter chips (`All Rooms`, `Living Room`, `Bedroom`, `Kitchen`, etc.) with live active/total badges (`e.g., 2/3 ON`) allow instant single-room focus, paired with a **`Grouped` / `Flat List`** toggle chip (`toggle_group_by_room_chip`).
   - In **Grouped by Room** mode, rooms render as collapsible cards:
     - **Uniform Collapsed Card Height**: All collapsed room headers share a locked single-line title (`AutoResizingDeviceNameText(..., singleLineOnly = true)`) and single-line status pills (`"2/3 ON"`, `"0/1 ON"`, or a sky-blue `"Scanning..."` pill + `"Checking N switches"` subtitle while all switches in the room are scanning) so vertical scanning is rhythmically consistent across short, long, and scanning room headers.
     - **Room Master Power Button (`room_power_toggle_<Room>`)**: Toggles every reachable switch and dimmer in that room concurrently (`Semaphore(3)`) via idempotent `setDevicePowerExplicit(dev, targetOn)` without expanding the card.
     - **Room Master Dimmer Bar (`room_dimmer_button_<Room>` / `room_dimmer_slider_<Room>`)**: Surfaces inside rooms that contain at least one `LIGHTBULB_DIMMER`, offering a room-wide master brightness slider and quick presets (`10%`, `25%`, `50%`, `75%`, `100%`) while preserving binary switches in the same room.
     - **One-Tap Pin Room Widget (`room_pin_widget_button_<Room>`)**: Dedicated `Icons.AutoMirrored.Filled.AddToHomeScreen` button in the room header requests Android launcher pinning (`AppWidgetManager.requestPinAppWidget` on API 26+) with a live preview of that room's toggle tile.

4. **Bottom Navigation Bar (`BottomNavigationBar` in `BottomNavBar.kt`)**:
   - **`Devices` Tab (`BottomTab.DEVICES`)**: Real-time switch & dimmer control, room groups, SSDP discovery, and hardware diagnostics.
   - **`Rules` Tab (`BottomTab.RULES` — `RulesScreen.kt`, `HardwareRulesSection.kt`, `HardwareRuleRowItems.kt`, `HardwareRuleEditorDialog.kt`, `HardwareRuleEditorFields.kt` & `HardwareRulesAuxDialogs.kt`)**: Dedicated exclusively to live **On-Device Switch Rules** (labeled **`On-Switch`** — stored inside compatible switch flash `rules.db`, running even when the phone is off; legacy phone-only `App-Run` rules were retired in Room v7):
     - Header card with **`New Rule`** (`add_hardware_rule_button`, `>= 48.dp`) and **`Read Rules` / `Refresh All`** (`scan_hardware_rules_button`, `>= 48.dp`), plus a **`Go to Devices`** action button (`rules_empty_go_to_devices_button`) when the home has zero switches.
     - Priority-sorted switch cards (switches with stored rules first, then ready, unknown, unsupported, and `Offline`), honest **`No On-Device Rules`** disclosures on RTOS firmware (noting Dimmer Night Mode stays on-device), clear uninspected/offline 1-line guidance, and quick action chips for **`Add Rule`**, **`Sync Clock`** (amber warning when drifted), **`Solar Location`** (offline city presets + signed manual coordinates), and **`Backups (N)`** (one-tap reversible raw-ZIP backup restore).
     - Interactive per-rule cards with ellipsizing type/paused badges (compact-width safe), **`Edit`**, **`Delete`** (behind `DeleteHardwareRuleConfirmDialog`), and live enable/disable **`Switch`** toggles (`>= 48.dp` targets). Pre-existing single-switch firmware rules such as `Away Mode` or sensor rules render a **`View only`** badge (preserving pause/delete while hiding `Edit`), whereas multi-switch **`Shared rule`** entries and non-owner **`Target`** copies stay strictly read-only with `Edit` hidden and `Delete`/`Switch` disabled to prevent cross-switch corruption.
   - **`More` Tab (`BottomTab.MORE` — `MoreScreen.kt`, `MoreControlAndLogCards.kt` & `HouseholdSyncCard.kt`)**: `Master Switch Control`, `Offline Local UPnP / SOAP Engine` (`Provision New Switch AP`, `Demo Showroom Mode` toggle, `Reset Homes, Discovered Switches & Rooms` wiping homes/switches/rooms/logs/widget bindings behind confirmation), **`Household Config Sync`** (`more_household_sync_card`: `Send to TV`, `Receive`, `Export JSON`, and `Import JSON` with `>= 48.dp` single-line ellipsized buttons), `UPnP / SOAP Packet Log` inspector (with redacted-by-default `Full Diagnostics in Exported Logs` opt-in toggle `telemetry_include_full_ids_switch`), and `Open Source License` & third-party notices card (`open_source_licenses_card`).

### 2.2 Progressive Disclosure: Inline Drawers vs. Modal Dialogs

To avoid overwhelming the primary control canvas, secondary controls and diagnostics follow a strict two-tier progressive disclosure model:

- **Tier 1 — Inline Expandable Drawer (`ExpandedDrawer` inside `DeviceDiagnosticsDrawer.kt`)**:
  - Triggered by tapping anywhere on a device row body (outside the right-hand power ring button) or tapping the `ⓘ` details button (`info_button_<id>`).
  - **Dimmer Controls First**: For reachable settled `LIGHTBULB_DIMMER` devices (`F7C059`, `WDS060`), the continuous `1%–100%` `Slider` (`brightness_slider_<id>`), quick-preset chips (`1%`, `21%`, `25%`, `50%`, `75%`, `100%`), and **Night Mode (`20%` hardware cap)** toggle appear **at the very top of the expanded drawer** before any network telemetry.
  - **Connection Card, Full-Width Telemetry, Actions & On-Device Rules Below**: A unified **Connection & Hardware Details** card renders the live status (showing calm sky-blue **`Connection: Scanning local network...`** while scanning, hiding redundant dimmer/reconnect controls until settled) + `Ping RTT` row above a full-width hardware metadata block (`device_diagnostics_metadata_<id>`: `UPnP Endpoint`, `Serial Number`, `Firmware`—never squeezed horizontally beside action buttons) and a full-width `FlowRow` of quick-action chips (`Reconnect` / `Refresh Motion`, **`Add Widget`** `pin_device_widget_<id>`, and `Configure IP` `configure_ip_device_<id>`), followed by a compact **On-Device Rules** card (`hardware_rules_drawer_section_<id>`) showing capability status, `Inspect Rules` / `Refresh`, **`Add Rule`** (`drawer_add_hardware_rule_<id>`), **`Sync Clock`** when drifted (`drawer_sync_clock_<id>`), **`Manage Rules`** (`drawer_open_rules_tab_<id>`), up to 4 `trigger → action` rule rows (with Paused indicators), and a clickable `"+N more rule(s) in Rules tab"` overflow link.

- **Tier 2 — Focused Modal Dialogs (`WeMiModalDialogs.kt`)**:
  - **`SsdpScannerModal` (`SsdpScannerModal.kt` & `SsdpDiscoveryBanner.kt`)**: Live radar progress bar, subnet sweep status, and discovered device cards with `Adopt` / `Synced` badges. On the `Devices` tab, `SsdpDiscoveryBanner` displays automatically when a Wi-Fi Home is empty or actively refreshing and hides once switches are present (leaving top-bar `Refresh`, pull-to-refresh, and `More -> Scan LAN (SSDP)` available anytime). When running inside ChromeOS (ARCVM `100.115.92.x`) and automatic discovery finds zero switches, `ArcVmManualSubnetFallbackCard` (`arcvm_manual_subnet_card`, `>= 48.dp` `Scan Subnet` button) surfaces conditionally inside the scanner sheet so the user can enter their physical router `/24` prefix (e.g., `192.168.1`).
  - **`ProvisionApDialog` (`ProvisionApDialog.kt` & `ProvisionApFormSections.kt`)**: Step-by-step `10.22.22.1` factory-reset switch setup wizard with inline RFC 1918 Setup AP IP validation (`provision_ap_ip_validation_error`), 2.4 GHz AP scanning, encryption method selection, ephemeral (`remember`-only) masked Wi-Fi password input with `ON_PAUSE` auto-remasking, reveal-scoped `FLAG_SECURE`, and a `48.dp` visibility toggle (`toggle_provision_password_visibility`), honest `"Unassigned"` default room assignment, and collapsible `SETUP DIAGNOSTICS` telemetry (`ProvisionDebugPanel`, collapsed while idle with a `Details`/`Hide` toggle, auto-expanded on trace activity or errors, and redacted by default with an opt-in `Full IDs in Export` chip `provision_include_full_ids_chip`).
  - **`AddOrEditDeviceDialog` (`DeviceEditDialog.kt`)**: Structured form dialog for manual IP probing, device renaming, inline RFC 1918 IPv4 / TCP port (`1..65535`) validation (`device_endpoint_validation_error`), and category/room overrides (automatic live LAN reachability probing without a manual reachability toggle).
  - **On-Device Rules Dialogs (`HardwareRuleEditorDialog.kt`, `HardwareRuleEditorFields.kt` & `HardwareRulesAuxDialogs.kt`)**: Structured create/edit dialog (`rememberSaveable` draft preservation across rotation, pinned `LiveRegionMode.Polite` validation banner) for **Long Press** (multi-target switches), **Auto-Off Delay** (`1–1440` min), **Schedule** (Fixed Time with `-1h/+1h/-15m/+15m/-5m/+5m/-1m/+1m` wrapping steppers or Sunrise/Sunset with `-60m..+60m` offsets and identical start/end validation), and **Timed Action**; plus `HardwareLocationDialog` (city presets + signed ASCII coordinate inputs), `HardwareRulesBackupDialog` (up to 5 untouched pre-write ZIP backups stored in `noBackupFilesDir`), and `DeleteHardwareRuleConfirmDialog`.
  - **Household Config Sync Dialogs (`HouseholdSyncDialogs.kt` & `HouseholdSyncReceiveDialogs.kt`)**: Scrollable, `>= 48.dp`-accessible modals for SPAKE2 + `AES-256-GCM` local Wi-Fi transfer (`HouseholdSyncSendDialog` with `Nearby Receivers` discovery, TalkBack peer semantics, inline RFC 1918 IPv4 / TCP port `1..65535` validation, and volatile `remember`-only 6-digit PIN entry; `HouseholdSyncReceiveDialog` with `120s` countdown, reveal-scoped `FLAG_SECURE` while the pairing code is visible, `ON_STOP` listener pause, IP:port display, ChromeOS ARCVM receive guidance, and `New Code` recovery; and `HouseholdImportConfirmDialog` with wrapping `FlowRow` `Merge` / `Replace All` / `Cancel` actions).

### 2.3 Deterministic Back-Stack Priority (`MainActivity.kt`)

Because WeMi Light Control uses reactive state-driven navigation (`selectedTab`, `selectedRoomFilter`, and modal flags) for instantaneous transitions without fragment overhead, `BackHandler` interceptors enforce a strict, predictable priority order when the system Back gesture or hardware Back button is pressed:

1. **Active Modal Dialogs** (`showReleaseHistoryDialog`, Household Config Sync dialogs `householdSyncState.hasAnyDialogOpen`, on-device rule dialogs `HardwareRuleEditorDialog` / `HardwareLocationDialog` / `HardwareRulesBackupDialog` / `DeleteHardwareRuleConfirmDialog`, `showSsdpScannerSheet`, `showAddHomeDialog`, `showProvisionApDialog`) -> Dismisses the active modal and returns focus to the underlying screen.
2. **Device List Edit Mode (`isEditMode == true`)** -> Exits inline Edit mode back to normal switch operation.
3. **Active Room Filter (`selectedRoomFilter != null`)** -> Clears the single-room filter back to `All Rooms`.
4. **Secondary Bottom Tabs (`selectedTab != BottomTab.DEVICES`)** -> Navigates from `Rules` or `More` back to the primary `Devices` tab before allowing the activity to finish.

### 2.4 Native 10-Foot Android TV & D-Pad Navigation (`TvScreen.kt`, `TvFocusModel.kt`, `TvDimmerControls.kt`, `TvRoomSectionHeader.kt`, `TvHeadersAndScenes.kt`, `TvCardsAndScenes.kt` & `TvHouseholdSyncDialog.kt`)

When running on an Android TV (`Configuration.UI_MODE_TYPE_TELEVISION`), the app launches directly into a dedicated 10-foot dark slate theater interface (`TvDashboardScreen`, `#0A192F` -> `#060E1A`) tailored exclusively for TV remote D-Pad interaction (without a phone-mode switch button or touch-only popup modals):

- **Single Compact Top Bar & Full-Height 3-Column Room-Grouped Grid**:
  - A single compact top bar (`tv_top_header_bar`: `wemi TV`, active switch count — or calm `"Scanning..."` badge during initial reconnect — focused card status pill `tv_remote_dpad_ok`, dimmer mode chip `tv_dimmer_mode_toggle`, scene chips `Movie 20%`, conditional `Holiday ON` — shown only when the active home contains a holiday/festive switch matching `isHolidayLightDevice` such as Christmas tree, holiday, Diwali/Dewali, Hanukkah, Halloween, or fairy/string lights, with a stale-frame guard hiding `Holiday ON` in `resolveTvFocusedBannerTarget` if `hasHolidayDevices == false` — `All OFF`, `Rescan`, and **`Sync`** `tv_sync_button`) dedicates over 90% of vertical screen height to the 3-column (`GridCells.Fixed(3)`) switch grid. On wide TV viewports (`BoxWithConstraints` `>= 720.dp`), the right-side scene, `Rescan`, and `Sync` chips are measured first at full width while the left badge group absorbs the remaining width (`weight(1f)`) with an ellipsizing focused item name (switch, Room Master bar, or top-bar action) beside a context-aware suffix (`• Scanning...`, `• OK Toggle`, `• OK Reconnect`, `• OK Toggle Room`, `• OK Toggle Room • ◄/► Dim`, `• ◄/► N%`, or top-action hint; hiding `tv_dimmer_mode_toggle` when a switch is scanning or when a room bar or top action is focused) and `maxLines = 1, softWrap = false` across every chip, preventing vertical wrapping or right-edge clipping when stepping onto a dimmer slider (with a `FlowRow` fallback for `< 720.dp` narrow windows). Tapping `Sync` opens the D-Pad-native **`Pair from Phone`** overlay (`TvHouseholdSyncOverlay`, `tv_household_sync_overlay`) displaying the temporary 6-digit pairing code (protected by `FLAG_SECURE` while visible and paused on `ON_STOP`), `LAN IP:port`, `120s` countdown, and `>= 48.dp` `Merge & Apply` / `Replace All` / `Cancel` remote buttons with Up/Down D-Pad focus containment and `BackHandler` dismissal.
  - Switches are grouped by room under full-width focusable **Room Section Headers** (`TvRoomSectionHeader` in `TvRoomSectionHeader.kt`, `span = { GridItemSpan(maxLineSpan) }`, `tv_room_header_<RoomName>`, with `"Unassigned"` sorted last). While all switches in a room are scanning, the Room Bar renders a calm sky-blue `"Scanning..."` status indicator (`tv_focused_status_pill` shows `<Room> • Scanning...`) and each scanning switch card renders a calm deep-blue card (`#0D213B`), sky-blue border, `"Scanning local network..."` (`tv_scanning_state_<id>`), compact spinner circle, and `"SCANNING"` focus badge instead of red `"Disconnected • Press OK to Retry"`. Navigating **Up** or **Down** through a Room Bar from **any** column (including Column 1 / the leftmost switch widget) deterministically selects the Room Bar next, pressing `OK / Select` toggles all switches in that room concurrently (`Semaphore(3)`), and when the room has reachable dimmers, pressing `D-Pad Left / Right` on the focused Room Bar steps all room dimmers by `-10%` / `+10%` (`FOCUSED • OK TOGGLE • L/R DIM`). Canonical room header focus is preserved across refreshes and recovers deterministically when a room vanishes, while pointer/touch clicks synchronize hardware `requestFocus()` alongside visual focus to prevent split dual-focus states and stale detached `focusRequesters` are pruned automatically.
- **Unmistakable 10-Foot Cursor Focus & Empty-Home Rescan Focus**:
  - Initial hardware focus (`FocusRequester`) is requested automatically on the first switch card at launch—or automatically on **`Rescan` (`tv_scan_button`)** when the active Wi-Fi Home has `0` switches (`devices.isEmpty()`), so a TV user can discover switches with a single `OK` press.
  - Focused cards render a high-contrast `3.5.dp` Electric Cyan border (`#22D3EE`), bright illuminated surface (`#133B66`), `1.022f` scale lift, `12.dp` shadow elevation, and an explicit top-right **`FOCUSED • OK`** badge (or **`SCANNING`** while being probed).
- **Google TV Remote-Friendly Focusable Dimmer Slider, System Back & 3-Column Navigation (`TvDimmerControls.kt`)**:
  - **On/Off Toggle Focus (`tv_device_card_<id>`)**: Navigating down into any switch or dimmer card focuses its **On/Off Toggle**. Pressing `D-Pad Left / Right` moves across the 3 columns of switch cards to the left and right, and pressing `OK / Select / Enter` immediately toggles power `ON` / `OFF` (or triggers a 9-port reconnect if offline).
  - **Focusable Dimmer Slider (`tv_card_dim_mode_<id>`)**: Because Google TV remotes do not have a dedicated Play or Menu button, navigating **Down once more** from a dimmer card's On/Off Toggle focuses the **Dimmer Slider** directly below it (highlighted with a glowing Gold `#FBBF24` border and **`◄ -10% • +10% ►`** badge). While the dimmer slider is focused, pressing **`Left` / `Right`** lowers (`-10%`) or raises (`+10%`) the dimmer brightness immediately (and surfaces `tv_dimmer_hud_overlay`), pressing **`Up`** or **system `Back`** (`BackHandler`) returns focus to the dimmer's On/Off Toggle (`tv_device_card_<id>`), and pressing **`Down`** moves to the Room Bar or switch widget in the same column below. If a focused dimmer goes offline, starts scanning, or loses dimmer capability while its slider is focused, focus demotes synchronously back to `DeviceToggle` without stranding the top-bar hint.
- **Zero Blocking Popup Modals on TV**: Clicking `Rescan` (`tv_scan_button`) runs a non-blocking background SSDP + state refresh with a bottom toast, and touch-only modal sheets are guarded by `if (!isTvMode)` so popups never trap TV remote focus.

### 2.5 Home Screen Light & Room Widgets (`widget/` Package)

WeMi Light Control ships zero-dependency, zero-permission Android AppWidgets (`WeMiSwitchWidgetProvider`, `SwitchWidgetConfigureActivity`, `WidgetRemoteViewsBuilder`, `WidgetActionExecutor`, `WidgetConfigStore`) so users can toggle individual lights/switches or entire rooms straight from their launcher without opening `MainActivity`:

- **Two Placement Paths**:
  1. **One-Tap In-App Pinning**: Room headers expose `room_pin_widget_button_<Room>` and switch drawers expose `pin_device_widget_<id>` (`Add Widget`), invoking API 26+ `AppWidgetManager.requestPinAppWidget` with a live `EXTRA_APPWIDGET_PREVIEW` and returning a transient confirmation banner.
  2. **Launcher Widget Drawer (`SwitchWidgetConfigureActivity`)**: Adding **WeMi Light & Room Toggle** (`wemi_switch_widget_info.xml`, resizable `2×1` default) opens an edge-to-edge Jetpack Compose picker with **Rooms** (`widget_config_tab_rooms`) and **Lights** (`widget_config_tab_lights`) tabs, Wi-Fi Home filter chips, honest 3-state (`ON` / `OFF` / `Offline`) tile previews, and `>= 48.dp` touch targets.
- **3-State Tactile Tile & Headless Local-LAN Toggle**: Each widget mirrors WeMi's 3-state visual language—Ocean Teal (`widget_bg_on`), dark charcoal standby (`widget_bg_off`), and red dashed (`widget_bg_offline`)—showing dimmer brightness (`ON • 75%`) or active room counts (`2/3 ON`). Tapping anywhere on the tile executes `WidgetActionExecutor.toggleWidget` via `goAsync()` over local-LAN UPnP SOAP (with 9-port self-healing reconnect) and updates all placed widgets without launching the app.

---

## 3. Accessibility Standards for Smart Home Controls

Smart-home interfaces control physical electrical loads (heaters, fans, holiday trees, room lighting) and are frequently used in dark rooms, by users with visual impairments, or with assistive technologies (TalkBack, Switch Access, Voice Access). All UI components must adhere to the following standards:

### 3.1 Touch Target Sizing & Motor Accessibility

- **Minimum `48.dp × 48.dp` Interactive Bounds**: Every interactive control—including header buttons, room filter chips, dimmer preset pills (`1%`–`100%`), and drawer action buttons—enforces at least `48.dp × 48.dp` touch bounds via `Modifier.minimumInteractiveComponentSize()` or explicit sizing.
- **Oversized `64.dp × 64.dp` Primary Power Ring (`PowerRingButton`, `ScanningRingButton` & `DisconnectedRingButton`)**:
  - The right-hand control well on every device row is a `64.dp × 64.dp` recessed metallic well with a `52.dp` inner tactile ring and `8.dp` minimum separation from adjacent row boundaries.
  - This allows effortless thumb activation without accidentally expanding the device details drawer.
- **Isolated Sub-Actions**: The Room Master Power button is isolated from the room header's expand/collapse click area so users can toggle a whole room without collapsing the card.

### 3.2 Multi-Cue Visual Redundancy (Never Rely on Color Alone)

Users with protanopia/deuteranopia (red-green color blindness) cannot distinguish a green `ON` ring from a red `Offline` ring, sky-blue `Scanning...` ring, or gray `OFF` ring by hue alone. WeMi Light Control enforces **triple redundancy** (Color + Iconography + Text/Border Geometry) across all settled hardware states and the transient initial scanning state:

| Hardware State | Ring / Badge Color | Center Iconography (`Canvas`) | Border Geometry & Status Pill Text |
| :--- | :--- | :--- | :--- |
| **0. `Scanning...` (Transient Startup / Reconnect)** | Calm Sky-Blue (`#0284C7` accent on `#F0F9FF` soft sky well) | **Radar Wave Symbol** (`drawScanningSymbol` — concentric signal dot + curved radar arcs) + orbiting sky-blue progress arc | Smooth rotating sky-blue ring (`ScanningRingButton`) + sky-blue **`Scanning...`** pill (`ScanningStatePill`, compact spinner) |
| **1. `ON` (Active Load)** | Glowing Cyan-Teal / Emerald (`#00838F` / `#4CD964` / `#73D41B`) + radial bloom | IEC 60417-5009 Power Symbol (`"I/O"` circle + top vertical bar) + animated appliance illustration (rotating fan blades, twinkling tree LEDs, warm bulb rays) | Solid emerald/cyan ring + solid cyan-teal **`ON`** pill (or **`ON • 75%`** for dimmers) |
| **2. `OFF` (Accessible Standby)** | Very Dark Charcoal (`#23272F` ring on `#F8FAFC` well) | IEC 60417-5009 Power Symbol (`"I/O"`) in high-contrast dark slate (`#181B20`) | Solid `#23272F` ring + neutral dark-bordered **`OFF`** pill (or **`OFF • 35%`** for dimmers) |
| **3. `Disconnected` (Unreachable)** | Muted Coral-Red (`#EF4444` accent on `#FEF2F2` pale rose well) | **Broken-Link / Diagonal Slash** (`drawDisconnectedSymbol` — circle with full diagonal disconnect slash and gap, distinct from `"I/O"`) | **Dashed `2.dp` circular ring** (`PathEffect.dashPathEffect`) + red **`Not Detected`** pill (`OfflineStatePill`) + **`Tap to Retry`** affordance |

### 3.3 Screen Reader (`TalkBack`) Semantics & State Announcements

Every custom `Canvas` or composite control exposes explicit `androidx.compose.ui.semantics` properties:
- **`PowerRingButton` (`HardwareIllustrations.kt`)**:
  - Declares `role = Role.Switch`.
  - Announces context-aware `contentDescription`: `"Toggle power for <Device Friendly Name>, currently On"` or `"Toggle power for <Device Friendly Name>, currently Off"`.
- **`ScanningRingButton` (`DeviceStatusBadges.kt`)**:
  - Declares `contentDescription = "Scanning <Device Friendly Name> on local network"`, communicating clearly that WeMi is actively probing the switch without triggering duplicate reconnect commands on tap.
- **`DisconnectedRingButton`**:
  - Declares `role = Role.Button`.
  - Announces `contentDescription = "Reconnect <Device Friendly Name>"`, informing TalkBack users that tapping the button triggers a live 2-stage LAN probe rather than a local toggle.
- **Custom Appliance Illustrations (`SwitchAndPlugIllustration`, `FanIllustration`, `ChristmasTreeIllustration`, `LightAndSensorIllustrations`)**:
  - Purely decorative `Canvas` layers are merged with their parent row semantics so TalkBack reads a single cohesive device summary rather than stepping through unlabelled graphics.
- **Deterministic `testTag` Instrumentation**:
  - Every interactive element carries a unique, stable `Modifier.testTag(...)` in `snake_case` (e.g., `device_row_<id>`, `power_button_<id>`, `scanning_state_badge_<id>`, `scanning_button_<id>`, `tv_scanning_state_<id>`, `brightness_slider_<id>`, `room_power_toggle_<Room>`, `refresh_devices_button`, `more_reset_lan_homes_switches_button`) enabling both automated UI accessibility audits and Robolectric E2E verification.

### 3.4 Dynamic Typography & Anti-Truncation Guarantees (`AutoResizingDeviceNameText` / `AutoShrinkSwitchName`)

- **Full-Width Dedicated Name Line**: Inside `DeviceRow.kt`, the device's `<friendlyName>` occupies its own dedicated top horizontal row across the full card width—never sharing horizontal width with `Switch`/`Light`/`Tree Lights` category badges.
- **Reactive Font Scaling (`AutoResizingDeviceNameText` / `AutoShrinkSwitchName`)**:
  - Starts at `17.5.sp` (`FontWeight.SemiBold`) and uses `onTextLayout { layoutResult -> if (layoutResult.didOverflowWidth) ... }` to step down smoothly to `11.sp` before ever allowing `TextOverflow.Ellipsis`.
  - Respects system font scaling (`sp` units throughout) while preventing multi-word room/appliance names from clipping on compact phones.

---

## 4. User Interaction Flows & Critical User Journeys (CUJs)

### Flow 1: App Launch, Warm Resume & Real-Time Hardware State Synchronization

```
[App Launch / Warm Resume (ON_RESUME after >= 15s backgrounded)]
       │
       ├──► 1. Room DB Snapshot Emitted Immediately (<16ms cached UI render)
       │       └── Frame 0 in Real LAN Mode starts in calm sky-blue `Scanning...` (`isPreparingReconnect`)
       │           so cached offline rows never flash alarming red `Not Detected` before probes run
       │
       ├──► 2. Startup Sanitization (`SwitchRepository.ensureSeeded`)
       │       ├── Scrubs any persisted Belkin soft-AP SSID (`WeMo.*` / `Wemo.LS3W.*`)
       │       └── Re-infers rooms for legacy `"Living Room"` defaults (`inferRoomFromName`)
       │
       ├──► 3. Parallel Startup & Mesh-Safe Reconnect (`DiscoveryCoordinator.reconnectAndRediscoverHome`)
       │       └── Tracked per switch via `ScanningDeviceTracker` & bounded by `Semaphore(3)` RTOS protection ->
       │           ARP/SYN-safe SOAP `GetBinaryState`, 3-burst SSDP with non-Belkin filtering, lightweight
       │           `/setup.xml` fetches, and early-stopping `/24` subnet sweep if any switch misses multicast;
       │           each switch resolves individually from `Scanning...` into `ON` / `OFF` / `Not Detected`
       │
       └──► 4. UPnP GENA Push Subscription (`GenaSubscriptionManager`)
               └── `SUBSCRIBE /upnp/event/basicevent1` (`TIMEOUT: Second-300`, refreshed immediately on poll recovery)
                   Physical wall paddle press -> `<100ms` HTTP `NOTIFY` -> Live UI update
```

### Flow 2: Sub-Frame Optimistic Toggle, Dimmer Scaling & Self-Healing Reconnect

When the user taps a switch's power ring or adjusts a dimmer slider/preset (`SwitchRepository.executeOptimisticDeviceCommand`):

1. **Immediate Optimistic UI Projection (`<16ms`)**:
   - The target `isOn` or `brightness` (`1–100%`) state is written to Room immediately, illuminating the power ring and updating the status pill (`ON • 75%`) on the very next frame.
   - A `1200ms` per-device GENA echo-suppression window (`lastSetStateTimestampMs`) is armed so transitional UPnP `NOTIFY` packets from the dimmer firmware cannot cause slider jitter.
2. **Direct SOAP Command Dispatch**:
   - Sends `SetBinaryState` to the device's saved `ipAddress:port` (guarded by per-device `Mutex` and global `Semaphore(3)`).
   - Automatically handles the Belkin firmware quirk where `<BinaryState>Error</BinaryState>` is returned even though the physical relay clicked by immediately verifying state via `GetBinaryState`.
3. **2-Stage Self-Healing Reconnect (On Port Shift or DHCP Reassignment)**:
   - **Stage 1 (9-Port Sweep)**: If the saved port fails, probes all 9 UPnP ports (`49153, 49152, 49154, 49151, 49155..49159`) on the same IP, verifies `<serialNumber>` / `<UDN>`, updates Room, and retries the command (including retrying on `discoveredPort == device.port` when a transient first-attempt timeout recovers).
   - **Stage 2 (SSDP + `/24` Subnet Sweep)**: If the IP changed via DHCP, triggers a 3-burst SSDP `M-SEARCH` and `/24` unicast sweep to relocate the hardware by `<serialNumber>` / `<UDN>`, heals the stored `ipAddress:port`, and completes the command.
4. **Honest Offline Rollback**:
   - Only if both stages fail does the repository revert the optimistic `isOn` state and mark `isReachable = false`, transitioning the row to the dashed red `Disconnected` ring (`Not Detected • Tap to Retry`) and surfacing a clear snackbar diagnostic.

### Flow 3: First-Time Real LAN Onboarding, SSDP Discovery & One-Tap Reset

1. **Exiting Demo Showroom or Resetting Stale Switches**:
   - Users can switch from `Showcase Demo Showroom` to `Real Home LAN (UPnP)` via the top banner or `More` tab, or tap **`Reset Homes, Discovered Switches & Rooms`** (`more_reset_lan_homes_switches_button`) on the `More` tab -> **`Reset & Rescan LAN`** / **`Reset Empty`**.
   - `resetLanHomesSwitchesAndRooms()` purges all non-demo switches, rules, and stale home profiles in a single Room transaction, collapses the Wi-Fi Home Bar, and lands on the clean `EmptyDevicesState`.
2. **Live SSDP Discovery & Auto-Adoption (`SsdpScannerModal`)**:
   - Tapping **`Scan Local Network (SSDP)`** opens the live discovery modal, transmitting UDP `M-SEARCH` packets (`239.255.255.250:1900`) alongside a bounded `/24` unicast sweep.
   - Newly discovered switches and dimmers on the active LAN are **automatically adopted** into Room with inferred room assignments (`inferRoomFromName`) and semantic appliance categories (`classifyDeviceCategory`), while also displaying individual `Adopt` / `Synced` badges in the modal.

### Flow 4: Zero-Cloud `10.22.22.1` Factory-Reset Switch Provisioning

1. **Automatic Soft-AP Detection (`NetworkMonitor`)**:
   - When the user connects their phone's Wi-Fi to a factory-reset smart switch (`WeMo.Light.xxx`, `Wemo.Mini.xxx`, `Wemo.LS3W.xxx` on subnet `10.22.22.x`), the app automatically surfaces a prominent top banner (`Smart Switch Setup AP Detected (10.22.22.1)`) without requiring Android Location permissions.
   - `XmlAndSkuParser.isWemoDeviceSetupSsid` guarantees that temporary `10.22.22.x` soft-AP SSIDs are **never** saved as a permanent Home Network profile.
2. **Guided 3-Step Provisioning Wizard (`ProvisionApDialog`)**:
   - **Step 1 (Probe)**: Reads `/setup.xml` and `GetMetaInfo` over a Wi-Fi-bound socket (`createWifiBoundSocketFactory`) to display the exact hardware model (`F7C030`, `WLS040`, `F7C059`, `WDS060`, `F7C063`, `WSP080`), MAC, and Serial Number.
   - **Step 2 (Scan 2.4 GHz APs)**: Executes `WiFiSetup1#GetApList` / `GetNetworkList` (`8500ms` site-survey timeout) so the user can tap their home 2.4 GHz SSID from a live signal-strength list.
   - **Step 3 (Encrypt & Connect)**: Encrypts the password via first-party OpenSSL `EVP_BytesToKey` AES-128-CBC (`PasswordCrypto`), sends `ConnectHomeNetwork` twice (bridging firmware `Status=2`), and polls `GetNetworkStatus` for up to 20 seconds.
   - **Non-Destructive Failure Handling & Setup Diagnostics (`ProvisionDebugPanel.kt`)**: If the password fails (`NetworkStatus=0` or `2`), `CloseSetup` is **withheld** so the switch's `10.22.22.1` AP stays open for an immediate retry, and a collapsible **`SETUP DIAGNOSTICS`** card (`ProvisionDebugPanel` / `SetupDebugSnapshot`, collapsed by default while idle and auto-expanded on traces or errors) renders full diagnostic telemetry on-screen with one-tap `Copy` and `Save/Share` (`wemi-telemetry-latest.txt`).

---

## 5. UX Verification Checklist for All Agents

Before committing any UI, ViewModel, or Repository change, verify that:
- [ ] **No Truncated Device Names**: `AutoResizingDeviceNameText` (`AutoShrinkSwitchName`) remains on its own full-width top line inside `DeviceRow.kt`.
- [ ] **Calm `Scanning...` Phase & 3-State Visual Redundancy**: Transient `Scanning...` (`#0284C7` radar ring/pill), `ON`, `OFF (Accessible Standby)`, and `Disconnected` remain visually distinct across color, center `Canvas` icon (radar vs. `"I/O"` vs. diagonal slash), border style (solid vs. orbiting vs. dashed), and status pill text, with zero red `Not Detected` flash on initial Real LAN startup or post-sync reconnect.
- [ ] **Dimmer Controls First**: Expanded reachable settled `LIGHTBULB_DIMMER` rows render the brightness slider, quick presets (`1%`–`100%`), and Night Mode toggle at the top of `ExpandedDrawer` before network metadata.
- [ ] **Native Hardware Form-Factor Routing**: Phone/tablet (`Scaffold`) and Android TV (`TvDashboardScreen` under `UI_MODE_TYPE_TELEVISION`) remain tailored to their hardware form factors without manual Phone/TV mode switch buttons.
- [ ] **Obsolete UI & UX Hygiene (Stage 1 Release Gate)**: Zero dead/no-op controls, zero internal dev/asset cards, clean `Theme.WeMiLightControl` theming & unified lossless launcher icons (`ic_launcher_wemi_artwork.png` + anti-aliased `mipmap-*/ic_launcher*.png` with zero unused drawables), demo presets strictly gated behind `Demo Showroom Mode`, destructive resets guarded behind confirmation on the `More` tab, technical diagnostics collapsed while idle, and conditional features (such as Android TV `Holiday ON`) shown only when matching hardware exists.
- [ ] **On-Device Rules Clarity & Safety**: The Rules tab is dedicated exclusively to `On-Switch` rules (zero legacy `App-Run` or `Read-Only` badges), filters rule creation to reachable compatible switches, validates identical schedule times, supports negative coordinates in `HardwareLocationDialog`, confirms rule deletion (`DeleteHardwareRuleConfirmDialog`), and bridges `ExpandedDrawer` to the Rules tab (`Manage Rules`).
- [ ] **Household Config Sync & Security UX Hygiene**: `HouseholdSyncCard`, `HouseholdSyncSendDialog`, `HouseholdSyncReceiveDialog`, `HouseholdImportConfirmDialog`, and `TvHouseholdSyncOverlay` enforce `>= 48.dp` touch/D-Pad targets, TV Up/Down D-Pad focus containment, compact-width wrapping/ellipsis, polite live-region announcements, volatile `remember`-only PINs/passwords, `FLAG_SECURE` while setup passwords or pairing PINs are revealed, `ON_PAUSE` password re-masking, `ON_STOP` receiver pause, inline RFC 1918 endpoint/port validation, and redacted-by-default diagnostics toggles.
- [ ] **48dp+ Touch Targets & Semantics**: All interactive controls meet `>= 48.dp` touch target minimums, include `Role` / `contentDescription` semantics, and carry deterministic `Modifier.testTag(...)` identifiers.
- [ ] **End-to-End Tests Pass**: `./gradlew testDebugUnitTest --rerun` passes all 171 unit, protocol, hardware-rules, household-sync, security, startup-reconnect, startup-scanning, widget, telemetry, governance, ChromeOS ARCVM, and Compose E2E UI tests across 33 suites (`ExampleUnitTest`, `ExampleRobolectricTest`, `EndToEndUiTest`, `HardwareCujEndToEndTest`, `ProvisioningAndGenaCujE2ETest`, `HeaderAndReleaseHistoryE2ETest`, `TvFocusModelTest`, `TvAndHeaderLayoutE2ETest`, `TvNavigationAndScenesE2ETest`, `HomeScreenWidgetTest`, `HomeScreenWidgetUiE2ETest`, `AppFlowsAndManagementE2ETest`, `TelemetryDiagnosticsTest`, `LicenseAndBrandGovernanceTest`, `SkuAndCryptoTest`, `RuleAndTransportTest`, `SoapAndSelfHealingTest`, `RepositorySelfHealingTest`, `BatchAndCrudIntegrationTest`, `DiscoveryAndGroupingIntegrationTest`, `LifecycleAndConcurrencyTest`, `GenaProvisioningAndRulesTest`, `ChromeOsArcVmDiscoveryTest`, `ChromeOsArcVmE2ETest`, `HardwareRulesTest`, `HardwareRulesMutationTest`, `HardwareRulesE2ETest`, `SecurityAndPrivacyHardeningTest`, `HouseholdSyncTest`, `HouseholdSyncSecurityTest`, `HouseholdSyncE2ETest`, `StartupReconnectResilienceTest`, and `StartupScanningStateE2ETest`).
