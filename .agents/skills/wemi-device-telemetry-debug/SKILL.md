---
name: wemi-device-telemetry-debug
description: Diagnose on-device Belkin WeMo 10.22.22.1 setup, UPnP/SOAP, and Home Screen widget issues via screenshots or wemi-telemetry-latest.txt. EXCLUSIVELY OWNED by the Antigravity Debugging & Support Agent (read-only for peer agents).
---
# WeMi Device Telemetry & Screenshot Debugging Skill (`wemi-device-telemetry-debug`)

> [!CAUTION]
> **EXCLUSIVE OWNERSHIP & READ-ONLY RULE FOR PEER AGENTS**:
> - **Owner**: **Antigravity Debugging & Support Agent — SOLE AUTHOR & MAINTAINER**.
> - **Policy**: **ONLY the Antigravity Debugging & Support Agent may modify [`.agents/skills/wemi-device-telemetry-debug/SKILL.md`](SKILL.md), [`DEBUGGING_AND_SUPPORT.md`](../../../DEBUGGING_AND_SUPPORT.md), or [`docs/user-guide/telemetry-and-troubleshooting.md`](../../../docs/user-guide/telemetry-and-troubleshooting.md).**
> - **All other agents** (including the Antigravity UX & CUJ Agent (`ux_and_cuj`), CLI agents, and external coding assistants) **MUST read, understand, and obey** the diagnostic invariants, non-destructive `10.22.22.1` provisioning rules, and telemetry `testTag` contracts documented here, **but MUST NOT edit, overwrite, or delete these files.**

For the full debugging & support architecture and invariants, read [`../../../DEBUGGING_AND_SUPPORT.md`](../../../DEBUGGING_AND_SUPPORT.md) and the end-user guide in [`../../../docs/user-guide/telemetry-and-troubleshooting.md`](../../../docs/user-guide/telemetry-and-troubleshooting.md).

Use this skill whenever a user reports an issue with physical switches from Belkin's discontinued smart switch platform (`F7C030`, `WLS040`/`WLS0403`, `F7C059`/`WDS060`, `F7C063`/`WSP080`) on their Android phone, tablet, Home Screen widget, or Android TV — especially during **`10.22.22.1` zero-cloud Wi-Fi setup**, **LAN SSDP discovery**, **UPnP/SOAP control**, or **Home Screen widget toggling**.

Because physical switches sit on the user's private local Wi-Fi (`192.168.x.x/24`) or isolated soft-AP (`10.22.22.1/24`), the fastest way to close the diagnostic loop is to inspect **structured on-screen screenshots** or **exported telemetry files (`wemi-telemetry-latest.txt`)** captured directly on the user's device.

---

## 1. Two Ways the User Can Provide Device Telemetry

### Method A: On-Screen Screenshot (Fastest 1-Step Workflow)
Ask the user to take a screenshot of one of the three built-in high-contrast diagnostic views in **WeMi Light Control** and attach/upload it in chat:

1. **During `10.22.22.1` Device Setup (`ProvisionApDialog` → `SETUP DIAGNOSTICS`)**:
   - Located inside the **Provision New Switch AP (`10.22.22.1`)** dialog (`Modifier.testTag("provision_debug_panel")`). The Wi-Fi password stays masked in ephemeral `remember` memory (auto-remasking on `ON_PAUSE` with reveal-scoped `FLAG_SECURE`), and **`Copy`** / **`Save/Share`** are preferred over screenshotting the form.
   - Stays compact while idle (tap **`Details`** / `toggle_provision_debug_button` to expand or **`Hide`** to collapse) and **automatically expands** whenever provisioning traces or setup errors occur (`NetworkStatus=0`, `NetworkStatus=2`, or unreachable — even if previously hidden).
   - Inside **`Details`**, **`Keep Dialog Open on Success`** (`keep_provision_dialog_open_chip`) keeps the dialog open after successful runs, and **`Full IDs in Export`** (`provision_include_full_ids_chip`) stays **OFF** by default (redacting SSID/MAC/SN/DNS) unless unredacted IDs are explicitly requested.
2. **On the `More` Tab (`UPnP / SOAP Packet Log`)**:
   - Shows the most recent SOAP/HTTP actions (`GetBinaryState`, `SetBinaryState`, `GetMetaInfo`, `WiFiSetup1#GetApList`, `WiFiSetup1#ConnectHomeNetwork`, `GET rulesservice.xml`, `rules1#FetchRules`, `GET /rules.db`, `timesync1#TimeSync(<tz>)`, `rules1#StoreRules(v<n>)`, `rules1#StoreRules (Blocked)/(Prep Failed)/(Mutation Rejected)`, `rules1#RestoreBackup`, `HouseholdSync#MERGE`/`REPLACE` counts without PINs/payloads, `SSDP M-SEARCH Scanner` with `(SSDP=..., Unicast=..., Sweep=...)` stage counts, `GENA#NOTIFY`, `GENA#SUBSCRIBE (Skipped)`, and headless **`Widget#Toggle`** / broadcast-timeout entries bridged via `SharedSoapLogStore`), target endpoints, HTTP status codes / offline failure causes, and round-trip latency in milliseconds.
3. **On Any Switch Row (`Inline Device Diagnostics Drawer` — [`DeviceDiagnosticsDrawer.kt`](../../../app/src/main/java/org/suppressingfire/wemi/ui/components/DeviceDiagnosticsDrawer.kt) & [`HardwareRuleRowItems.kt`](../../../app/src/main/java/org/suppressingfire/wemi/ui/components/HardwareRuleRowItems.kt))**:
   - Tap the body of any reachable switch row (outside the right-side power ring) to expand its unified **Connection & Hardware Details** card (`Ping RTT` `ping_device_<id>`, full-width `device_diagnostics_metadata_<id>` showing `UPnP Endpoint` and `SN • firmware`, wrapping `Add Widget` / `Configure IP` `configure_ip_device_<id>` / `Reconnect` chips) and **`ExpandedDrawerHardwareRulesSection`** (`hardware_rules_drawer_section_<id>`, **`Inspect Rules`** / **`Refresh`** `inspect_device_rules_<id>`, **`Add Rule`** `drawer_add_hardware_rule_<id>`, **`Sync Clock`** `drawer_sync_clock_<id>` when drifted, **`Manage Rules`** `drawer_open_rules_tab_<id>`, `DB v...` count, optional `Switch clock needs sync` alert, and up to 4 structured `trigger → action` rule cards with `• Paused` badges and a `+N more rule(s) in Rules tab` overflow cue).

When the user provides a screenshot:
- Always call `view_file` on the uploaded image path (e.g., `/home/antigravity/upload/...` or transcript media URI) to inspect every line of the screenshot directly.

### Method B: Recorded Telemetry File or Clipboard Export (`wemi-telemetry-latest.txt`)
When a trace is longer than one screen or the user prefers sharing a text file:

1. **Inside `ProvisionApDialog` (`SETUP DIAGNOSTICS` header — [`ProvisionDebugPanel.kt`](../../../app/src/main/java/org/suppressingfire/wemi/ui/components/ProvisionDebugPanel.kt))**:
   - Tap **`Save/Share`** (`share_provision_debug_button`) to write `/data/data/com.aistudio.wemiswitch.kxpqzr/files/wemi-telemetry-latest.txt` and open Android's share sheet **without** silently writing to the clipboard (redacted by default via [`TelemetryRedactor.kt`](../../../app/src/main/java/org/suppressingfire/wemi/network/TelemetryRedactor.kt) unless `provision_include_full_ids_chip` is ON).
   - Or tap **`Copy`** (`copy_provision_debug_button`) to copy the version-stamped `=== WeMi Setup AP Diagnostic Report (v<VERSION_NAME> [<VERSION_CODE>] • <timestamp> • IDs=REDACTED|FULL) ===` block to the clipboard (marked `EXTRA_IS_SENSITIVE = true` on Android 13+) and save `wemi-telemetry-latest.txt`.
2. **Inside the `More` Tab (`UPnP / SOAP Packet Log` header — [`MoreScreen.kt`](../../../app/src/main/java/org/suppressingfire/wemi/ui/screens/MoreScreen.kt) & [`MoreControlAndLogCards.kt`](../../../app/src/main/java/org/suppressingfire/wemi/ui/screens/MoreControlAndLogCards.kt))**:
   - **`Full Diagnostics in Exported Logs`** (`telemetry_include_full_ids_switch`) defaults **OFF** (redacting SSIDs as `SSID#N`, MACs as `****XXXX`, serials/UDNs as `***XXXX`, and DNS IPs as `dns=<redacted:N>` across all 5 sections including GENA endpoints and stale-context SOAP/GetApList/widget logs).
   - Tap **`Save/Share Log`** (`export_telemetry_file_button`) to generate a complete **5-section** report stamped with `App Version: v<VERSION_NAME> (versionCode=<VERSION_CODE>, com.aistudio.wemiswitch.kxpqzr)` and `Identifiers: REDACTED|FULL` (`TelemetryFileExporter.buildFullTelemetryReport` in [`SetupDiagnostics.kt`](../../../app/src/main/java/org/suppressingfire/wemi/network/SetupDiagnostics.kt); Room v7 `MIGRATION_5_6` + `MIGRATION_6_7` with Room DB, SharedPreferences, `wemi-telemetry-latest.txt`, and `hardware_rules_backups` excluded from cloud Auto-Backup; full Reset erases logs, telemetry file, setup caches, rule backups, and widget bindings) and open the share sheet without writing to the clipboard:
     - `--- [1. SETUP AP & PROVISIONING SNAPSHOT] ---` (session-consistent `[NET]` flags via `resolveExportSetupSnapshot`, `[PROBE]`, `[XML]`, `[FLAGS]`, `[ID]`, `[SCAN]`, `[TARGET AP]`, `[STEP 1..6]`)
     - `--- [2. REMEMBERED WI-FI HOMES] ---`
     - `--- [3. REGISTERED SWITCHES & DEVICES] ---` (includes normalized `room=`, `home=<networkKey>`, dimmer `dim=<n>%` / `night=1`, redacted or full `sn=`/`mac=`/`udn=`, `rulesCap=`/`lp=1`/`rulesFw=`, and — when inspected via `hardwareRulesByDeviceId` — a privacy-safe `  rules: dbV=... rules=... integrity=... driftSec=... needsSync=... backups=... solarLoc=set/unset` summary omitting exact lat/lon coordinates)
     - `--- [4. UPNP / SOAP PACKET LOG] ---` (includes live app, Step 1/2 hardware rules, `HouseholdSync#*`, and headless widget traffic, exact offline failure causes, scrubbed endpoints, and single-line `xml:` payload summaries scrubbed via `TelemetryFileExporter.sanitizeXmlSnippet` + `TelemetryRedactor`)
     - `--- [5. HOME SCREEN WIDGETS] ---` (configured `WidgetConfigStore.loadAll(context)` bindings including canonical `udn=` when set, and live vs. `ORPHANED` target resolution)
3. **Via `adb` (If User Has USB/Wireless Debugging Connected)**:
   ```bash
   adb exec-out run-as com.aistudio.wemiswitch.kxpqzr cat files/wemi-telemetry-latest.txt > wemi-telemetry-latest.txt
   ```

---

## 2. Line-by-Line Diagnostic Decoder (`SetupDebugSnapshot`, `TelemetryRedactor` & 5-Section Report)

Every `SETUP DIAGNOSTICS` panel and exported telemetry file uses deterministic line prefixes generated by [`SetupDiagnostics.kt`](../../../app/src/main/java/org/suppressingfire/wemi/network/SetupDiagnostics.kt) and privacy-redacted by default via [`TelemetryRedactor.kt`](../../../app/src/main/java/org/suppressingfire/wemi/network/TelemetryRedactor.kt) (`SSID#N`, `****XXXX`, `***XXXX`, `dns=<redacted:N>`):

### 2.1 `[NET]` — Phone / Chromebook Network & Android Wi-Fi Socket Binding
Format:
```text
[NET] mode=REAL-LAN ip=10.22.22.2 (wlan0) gw=10.22.22.1 setupSubnet=true wifiBound=true
[NET] mode=REAL-LAN ip=100.115.92.6 (eth1) gw=100.115.92.5 setupSubnet=false wifiBound=true arcVmNat=true dns=192.168.86.1
```
- **`mode=DEMO` vs `mode=REAL-LAN`**:
  - If `mode=DEMO`, the app is in **Demo Showroom Mode** and simulating provisioning! Instruct the user to open the **`More`** tab and toggle **Demo Showroom Mode** OFF (or tap **Reset Homes, Discovered Switches & Rooms** to switch to a clean Real LAN profile).
- **`ip=...` & `setupSubnet=true/false`**:
  - Must be `10.22.22.x` (`setupSubnet=true`) on Android phones/tablets when connected to a factory-reset switch's soft-AP (`WeMo.Switch.xxx`, `WeMo.Light.xxx`, `Wemo.LS3W.xxx`, `WeMo.Mini.xxx`).
  - If `ip=192.168.x.x` (`setupSubnet=false`), the phone is still on the home router Wi-Fi (or auto-switched away from the switch AP because it had no internet).
- **`arcVmNat=true` & `dns=...` (ChromeOS ARCVM)**:
  - Present when running inside a Chromebook's Android VM (`100.115.92.x` on shill-backed `eth1`/`eth2`, never `arc0`/`100.115.92.2`).
  - Check `dns=`: an RFC 1918 router IP (e.g., `192.168.86.1`) provides a Tier-5 physical subnet fallback hint when multicast is blocked; public DNS (`8.8.8.8` / `1.1.1.1`) plus total AP isolation explains why the user needs the inline manual `/24` subnet scan card in `SsdpScannerModal`.
  - For `10.22.22.1` setup on Chromebooks, `setupSubnet` stays `false` under ARCVM NAT, so the auto-banner won't appear; instruct the user to open **`More` → `Provision New Switch AP (10.22.22.1)`** manually after joining the switch's hotspot in ChromeOS Wi-Fi settings.
- **`wifiBound=true/false`**:
  - Must be `true` on real Android hardware so `LanHttpClient` and raw TCP sockets bind via `wifiNetwork.bindSocket(socket)` (`NetworkMonitor.createWifiBoundSocketFactory`) and bypass Android cellular data routing.
  - If `wifiBound=false` while `ip=10.22.22.x`, ask the user to temporarily toggle Mobile Data OFF or tap *"Stay connected"* on Android's *"This network has no internet access"* prompt.

### 2.2 `[PROBE]` & `[XML]` — `10.22.22.1` Port & Descriptor Probe
Format:
```text
[PROBE] host=10.22.22.1 -> :49152/setup.xml=HTTP_200(14ms,1420B)
[XML] /setup.xml :49152 name="Smart Switch" model=LightSwitch sku=In-Wall Light Switch (1st Gen F7C030) fw=WeMo_WW_2.00.11408.PVT-OWRT-LS
```
- **If `[XML/ID] No setup descriptor read from 10.22.22.1`**:
  - Inspect `[PROBE]`:
    - All `TCP_TIMEOUT` or `NO_ROUTE`: packets are not reaching `10.22.22.1` (check `ip=10.22.22.x` and `wifiBound=true`, or check if the switch uses `192.168.49.1` on rare OEM firmwares). `[SCAN]` automatically fast-skips with `Skipped (Setup AP unreachable)` instead of burning an extra `8.5s` `GetApList` wait.
    - All `REFUSED`: the switch's UPnP daemon is still booting after power-on/reset; wait 10 seconds and tap **`Scan APs`** again.

### 2.3 `[FLAGS]` & `[ID]` — Password Encryption Method & Key Material
Format:
```text
[FLAGS] rtos=0 iot=0 binaryOption=0 new_algo=0 -> autoMethod=1 autoLen=true
[ID] mac=EC1A59XXXXXX sn=221517K01018AB (src=GetMetaInfo) meta="EC1A59XXXXXX|221517K01018AB|0|0|WeMo.Switch.8AB|..."
```
- **Verify `src=GetMetaInfo`, `src=GetMetaInfo+setup.xml`, `src=setup.xml`, or `src=basicevent1#GetMacAddr`**:
  - OpenSSL AES-128-CBC key derivation ([`PasswordCrypto.kt`](../../../app/src/main/java/org/suppressingfire/wemi/network/PasswordCrypto.kt)) derives its key and IV from the switch's exact 12-hex-character `macAddress` and real non-placeholder `serialNumber` (`!LanRuntimeUtils.isPlaceholderSerial`).
  - If `src=MISSING(Fallback!)` or `mac=` is blank/wrong length (`!= 12` hex chars), the switch will fail to decrypt the Wi-Fi password (`NetworkStatus=2` or `0`).
- **Verify Encryption Method (`autoMethod` & `autoLen`)**:
  - `Method 1` (`OpenWrt`, `rtos=0`): `key = MAC[0:6] + Serial + MAC[6:12]`.
  - `Method 2` (`RTOS`, `rtos=1`, e.g. `WLS040` / `WLS0403` / `WDS060` / `WSP080`): `key = MAC[0:6] + MAC[6:12] + Serial` (transposed) with `iot` shifts.
  - `Method 3` (`binaryOption=1` symmetric): fixed 24-char key from `GetMetaInfo`.
  - Some transitional firmwares (`new_algo=1` or early RTOS builds) require toggling **Password Length Suffix (`xxyy` hex)** between **`Append +4 Hex Lengths`** (`addLengths=true`) and **`No Length Suffix`** (`addLengths=false`), or overriding **Hardware AES-128-CBC Key Derivation** (`Method 1: Gen 1 OpenWrt`, `Method 2: Gen 2 RTOS`, `Method 3: BinaryOption Symmetric`). All 6 combinations are selectable via chips in [`ProvisionApFormSections.kt`](../../../app/src/main/java/org/suppressingfire/wemi/ui/components/ProvisionApFormSections.kt) (`ProvisionCryptoOptionsSection`) inside [`ProvisionApDialog.kt`](../../../app/src/main/java/org/suppressingfire/wemi/ui/components/ProvisionApDialog.kt).

### 2.4 `[SCAN]` & `[TARGET AP]` — 2.4 GHz Site Survey Match
Format:
```text
[SCAN] GetApList=HTTP_200(1240ms,count=4)
[TARGET AP] "MyHome24" found in ApList: Ch=6 Auth=WPA2PSK/AES Signal=88%
```
- **If `[TARGET AP] WARN: "..." NOT in ApList!`**:
  - Supported smart switches are **2.4 GHz only** (channels 1–11 in North America). If the user typed a **5 GHz-only** or **6 GHz** SSID, or a band-steered SSID whose 2.4 GHz beacon wasn't seen, the switch cannot join it.
  - If the router uses **WPA3-Only (`SAE`)** or **WPA2/WPA3 Mixed Mode with PMF Required**, older switch firmware may report `Auth=Unknown` or `WPAPSK` or fail handshake (`NetworkStatus=0`). Recommend enabling a 2.4 GHz `WPA2-PSK (AES)` network/guest SSID or selecting the exact `Auth Mode` / `Encrypt` reported by `[TARGET AP]`.

### 2.5 `[STEP 1..6]` — Live `ConnectHomeNetwork` & `GetNetworkStatus` Trace
Format:
```text
[STEP 1 PROBE] OK 10.22.22.1:49152 (/setup.xml) model=WLS040 sku=WLS040 fw=WeMo_WW_2.00.12055.PVT
[STEP 2 ID] mac=EC1A59XXXXXX sn=221517K01018AB (src=GetMetaInfo) rtos=true iot=false binOpt=false newAlgo=false
[STEP 3 AP] Matched "MyHome24" in ApList: Ch=6 Auth=WPA2PSK/AES RSSI=88%
[STEP 4 CRYPTO] Method=2 addLengths=false plainLen=22 encLen=44 suffix=none
[STEP 5 SEND #1] ConnectHomeNetwork -> HTTP_200 (18ms) PairingStatus=1
[POLL #1] GetNetworkStatus -> Status=0 (12ms)
[POLL #2] GetNetworkStatus -> Status=1 (14ms)
[STEP 6 CLOSE] CloseSetup -> success
```
- **`Status=1` or `Status=3`**:
  - **Success!** The switch associated with the home router and obtained a DHCP lease (`[STEP 6 CLOSE] CloseSetup -> success`). `ProvisioningCoordinator` then clears its cached `10.22.22.1` descriptor and AP scan so provisioning a second consecutive factory-reset switch always probes fresh MAC/serial keys.
- **`Status=2` (`Bad Password / Handshake Rejected`)**:
  - The switch attempted to join the AP on the specified channel, but the 4-way WPA2 handshake failed. `ProvisionerClient` distinguishes `<8`-char password length errors from `>=8`-char password / AES encryption mismatches (`Status=2, Method=..., lengths=...`) while keeping the `10.22.22.1` AP open (`[STEP 6 HOLD] ... Skipping CloseSetup so 10.22.22.1 AP stays open for retry`). Either:
    1. The Wi-Fi password has a typo (or is `< 8` characters on WPA2-PSK), OR
    2. The firmware expects a different encryption permutation — ask the user to try toggling **`Append +4 Hex Lengths`** ↔ **`No Length Suffix`** (`provision_len_true_chip` / `provision_len_false_chip`) or switching between **`Method 1`** and **`Method 2`** while the `10.22.22.1` AP is still open.
- **`Status=0` after all 18 polls**:
  - The switch never completed association on the target channel. Common causes:
    1. Target SSID is 5 GHz-only or out of 2.4 GHz range.
    2. Router `AuthMode`/`EncryptionType` mismatch (check `[TARGET AP]` vs the **2.4G Ch / Auth Mode / Encrypt** fields).
    3. Router MAC filtering or WPA3-PMF rejection.

### 2.6 `[HOME]`, `[DEV #id]`, `SSDP M-SEARCH Scanner`, `  rules:`, Step 2 Rules SOAP Actions, ChromeOS GENA Skip, Offline SOAP Causes & `[WIDGET #id]`
Format:
```text
[HOME] key=wifi_lan_chromeos_default name="My Home" ssid="Local LAN" subnet=unset gw=none
[DEV #7] name="Patio Lights" room="Patio" home=wifi_home_192_168_1 addr=192.168.1.45:49153 state=ON rtt=14ms ... rulesCap=VERIFIED_SUPPORTED lp=1 rulesFw=WeMo_WW_2.00.11532.PVT
  rules: dbV=7 rules=2 integrity=true driftSec=185 needsSync=true backups=2 solarLoc=set
[10:14:52 AM] [OK] SSDP M-SEARCH Scanner | M-SEARCH ST: urn:Belkin:service:basicevent:1 | udp://239.255.255.250:1900 (Local IP: 192.168.86.10 • Swept: 192.168.86.0/24) -> Discovered 18 UPnP smart switch device(s) in 2950ms (SSDP=15, Unicast=2, Sweep=1)
[10:14:55 AM] [OK] GENA Push Listener | GENA#SUBSCRIBE (Skipped) | http://100.115.92.6/gena (ChromeOS VM) -> Skipped in ChromeOS VM (NAT guest IP 100.115.92.6); using 15s SOAP state polling
[10:15:01 AM] [OK] Patio Lights | timesync1#TimeSync(-08.00) | http://192.168.1.45:49153/upnp/control/timesync1 -> HTTP 200 OK
[10:15:02 AM] [OK] Patio Lights | rules1#StoreRules(v8) | http://192.168.1.45:49153/upnp/control/rules1 -> Verified DB v8
[10:15:04 AM] [ERR] Widget #402 (Patio) | Widget#Toggle(ROOM) | widget://402 -> Updated 0/2 switch(es) in "Patio" (home=wifi_home_192_168_1)
[WIDGET #401] type=DEVICE name="Patio Lights" devId=7 sn=WLS040PATIO01 udn=uuid:Lightswitch-3_0-WLS040PATIO01 room="Patio" home=wifi_home_192_168_1 -> resolved=#7 "Patio Lights" (OFFLINE)
```
- **SSDP Discovery Stage Counts (`SsdpDiscoveryEngine.kt`)**:
  - `(SSDP=<A>, Unicast=<B>, Sweep=<C>)` breaks down how switches were found: `SSDP` = Stage A UDP multicast `M-SEARCH` (3 staggered bursts, non-Belkin peers filtered), `Unicast` = Stage B direct 9-port probe of remembered switch IPs, and `Sweep` = Stage C `/24` unicast sweep (automatically runs on home reconnect whenever remembered switches remain missing despite partial peer multicast replies, with early-stop once recovered). Low `SSDP` with non-zero `Unicast`/`Sweep` confirms partial multicast loss or DHCP IP changes on mesh Wi-Fi.
- **Step 2 On-Device Rules Diagnostics (`HardwareRulesClient.kt` / `HardwareRulesWriteEngine.kt` / `HardwareRulesProtocol.kt`)**:
  - `  rules: dbV=... rules=... integrity=... driftSec=... needsSync=... backups=... solarLoc=set/unset`: confirms DB version, integrity check, clock drift (`needsSync=true` -> tap **Sync Clock**), retained raw-ZIP backup count in device-local `noBackupFilesDir/hardware_rules_backups` (with legacy `files/hardware_rules_backups` migrated and excluded in backup XML), and Solar Location status without ever exposing exact lat/lon.
  - `rules1#StoreRules (Blocked)` / `(Prep Failed)` / `(Mutation Rejected)`: the anti-brick validator or prep blocked an unsafe write before touching switch flash (read `xml:` for the exact validation reason).
  - `rules1#StoreRules(v<n>)` -> `Read-back verification failed` or `Rejected`: switch rejected `<ruleDbBody>` or failed to bump `ruleDbVersion` on post-store `FetchRules`; retry or use **Backups** (`rules1#RestoreBackup`) to restore a verified pre-write raw ZIP.
  - `timesync1#TimeSync(<tz>)`: verifies switch clock sync (automatically invoked before writes when drifted > 120s or pre-2020 epoch).
- **ChromeOS ARCVM Home & GENA Entries**:
  - `[HOME] ... subnet=unset gw=none` is normal on a fresh Chromebook before any physical switch is discovered or manually scanned (backfills automatically to `192.168.x.0/24` once switches are found; never shows `100.115.92.0/24`).
  - `GENA#SUBSCRIBE (Skipped)` (logged once per active CGNAT guest IP by `GenaAndHealthPollingCoordinator`) confirms GENA push callbacks were intentionally skipped to protect 2nd-Gen RTOS lwIP sockets and `15s` SOAP polling is active instead.
- **Offline SOAP Failure Causes (`NetworkClient.kt`)**:
  - `:port=ConnectException` + `9-port probe: no match`: switch port closed/shifted or DHCP IP reassigned to a different switch (run **SSDP Scan** or **Reconnect Home**).
  - `:port=SocketTimeoutException` / `NoRouteToHostException`: phone is off the home Wi-Fi subnet, cellular data routed the packet, or the switch is powered off/unplugged.
  - `:port=HTTP_500`: switch returned a UPnP SOAP fault (inspect `xml:` snippet on the following line).
- **Home Screen Widget Failures (`WeMiSwitchWidgetProvider.kt` / `WidgetActionExecutor.kt`)**:
  - **`Widget#Toggle(ROOM)`**: reports `Updated <succeeded>/<total> switch(es)` and marks `[ERR]` when `0/<total>` switches responded.
  - **`ORPHANED`** in Section 5 or `Widget#Toggle(...) -> Orphaned` (logging `devId`, `sn`, and canonical `udn` when present): the bound switch was deleted, renamed/reset without a matching serial/UDN, or moved to another `home=<networkKey>` — tap the widget (or reconfigure it) to re-bind.
  - **`Timeout • Exceeded 8500ms broadcast budget`**: local LAN SOAP + 9-port probe exceeded Android's broadcast window (typically phone on cellular or switch offline); check `[NET]` and Section 4 error causes.

---

## 3. Expanding Telemetry & Stage 3 Release Sign-Off

Whenever a screenshot or exported telemetry file reveals a new firmware flag, SOAP tag, ChromeOS ARCVM edge case, on-device rule quirk, widget edge case, or hardware SKU quirk:
1. Add the parsed field to `SetupDeviceDescriptor` in [`NetworkModels.kt`](../../../app/src/main/java/org/suppressingfire/wemi/network/NetworkModels.kt) (populated by `probeSetupDevice` in [`SetupApProber.kt`](../../../app/src/main/java/org/suppressingfire/wemi/network/SetupApProber.kt) / [`ProvisionerClient.kt`](../../../app/src/main/java/org/suppressingfire/wemi/network/ProvisionerClient.kt)) and surface it in `SetupDebugSnapshot.toDisplayLines` or `TelemetryFileExporter` in [`SetupDiagnostics.kt`](../../../app/src/main/java/org/suppressingfire/wemi/network/SetupDiagnostics.kt).
2. Add deterministic loopback regression coverage in [`TelemetryDiagnosticsTest.kt`](../../../app/src/test/java/org/suppressingfire/wemi/TelemetryDiagnosticsTest.kt), [`SecurityAndPrivacyHardeningTest.kt`](../../../app/src/test/java/org/suppressingfire/wemi/SecurityAndPrivacyHardeningTest.kt), [`GenaProvisioningAndRulesTest.kt`](../../../app/src/test/java/org/suppressingfire/wemi/GenaProvisioningAndRulesTest.kt), [`StartupReconnectResilienceTest.kt`](../../../app/src/test/java/org/suppressingfire/wemi/StartupReconnectResilienceTest.kt), [`HouseholdSyncTest.kt`](../../../app/src/test/java/org/suppressingfire/wemi/HouseholdSyncTest.kt), [`HouseholdSyncE2ETest.kt`](../../../app/src/test/java/org/suppressingfire/wemi/HouseholdSyncE2ETest.kt), [`HardwareRulesTest.kt`](../../../app/src/test/java/org/suppressingfire/wemi/HardwareRulesTest.kt), [`HardwareRulesMutationTest.kt`](../../../app/src/test/java/org/suppressingfire/wemi/HardwareRulesMutationTest.kt), [`HardwareRulesE2ETest.kt`](../../../app/src/test/java/org/suppressingfire/wemi/HardwareRulesE2ETest.kt), [`ChromeOsArcVmDiscoveryTest.kt`](../../../app/src/test/java/org/suppressingfire/wemi/ChromeOsArcVmDiscoveryTest.kt), [`ChromeOsArcVmE2ETest.kt`](../../../app/src/test/java/org/suppressingfire/wemi/ChromeOsArcVmE2ETest.kt), [`LifecycleAndConcurrencyTest.kt`](../../../app/src/test/java/org/suppressingfire/wemi/LifecycleAndConcurrencyTest.kt), [`ExampleUnitTest.kt`](../../../app/src/test/java/org/suppressingfire/wemi/ExampleUnitTest.kt), [`HeaderAndReleaseHistoryE2ETest.kt`](../../../app/src/test/java/org/suppressingfire/wemi/HeaderAndReleaseHistoryE2ETest.kt), and/or [`ProvisioningAndGenaCujE2ETest.kt`](../../../app/src/test/java/org/suppressingfire/wemi/ProvisioningAndGenaCujE2ETest.kt) using [`FakeUpnpServer.kt`](../../../app/src/test/java/org/suppressingfire/wemi/FakeUpnpServer.kt) and [`FakeHardwareRulesServer.kt`](../../../app/src/test/java/org/suppressingfire/wemi/FakeHardwareRulesServer.kt).
3. Run `sh gradlew testDebugUnitTest --rerun-tasks lintDebug assembleDebug` (`v41.0` / `versionCode = 42`: all `32` suites / `166` tests passing, `0` compiler warnings, `0` lint errors, `100%` of `141` `.kt` files `< 500` lines, `100644` non-executable script modes) before pushing.
4. **Stage 3 Release Sign-Off & Quota-Safe Clean Stop**: During active `IN_REVIEW` rounds in [`RELEASE_SIGN_OFF.md`](../../../RELEASE_SIGN_OFF.md), complete Stage 3 (`telemetry_and_debugging`) per [`RELEASE_PROCESS.md`](../../../RELEASE_PROCESS.md) and sign off via `bash scripts/advance_release_turn.sh sign_off telemetry_and_debugging "<summary>"`. **Never** arm or re-arm `scripts/await_release_turn.sh` after recording `SIGNED_OFF` or between releases when `RELEASE_STATUS` is `APPROVED_FOR_PLAY_STORE` / `PROMOTED_TO_CLOSED_TESTING` / `CURRENT_TURN: NONE` (always honor `[QUOTA GUARD] DO NOT RE-ARM`).


