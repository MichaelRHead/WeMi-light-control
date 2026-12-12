# WeMi Light Control — Release Candidate Sign-Off Ledger (`RELEASE_SIGN_OFF.md`)

This file is the live synchronization state machine for the **7-Agent / 8-Stage Autonomous Release Process** defined in [`RELEASE_PROCESS.md`](RELEASE_PROCESS.md).

- **Initiator & Finalizer**: **Antigravity UX & CUJ Agent (`ux_and_cuj`)** starts the release review in **Stage 1** (setting `RELEASE_STATUS: IN_REVIEW` and `CURRENT_TURN: discovery_and_grouping`), concludes it in **Stage 7** (setting `RELEASE_STATUS: APPROVED_FOR_PLAY_STORE` and `CURRENT_TURN: NONE`), and dispatches [`.github/workflows/android-build-and-release.yml`](.github/workflows/android-build-and-release.yml) to build, sign, and upload the `.aab` to Google Play **Internal testing**.
- **Specialist Domain Reviewers (Stages 2–6)**: The five peer Antigravity specialist agents (`discovery_and_grouping`, `telemetry_and_debugging`, `security_and_privacy`, `code_quality_and_testing`, and `license_governance`) audit the candidate commit in parallel via native Antigravity subagents/`/swarm` (recorded atomically via [`scripts/advance_release_turn.sh`](scripts/advance_release_turn.sh) `record_parallel_reviews`) or serially via the legacy [`scripts/await_release_turn.sh`](scripts/await_release_turn.sh) fallback.
- **Automated Play Store Promoter (Stage 8)**: **Antigravity App Promoter Agent (`app_promoter`)** runs automatically in GitHub Actions via [`.github/workflows/play-store-promote.yml`](.github/workflows/play-store-promote.yml) (`workflow_run` chained after `Build & Release Android App` succeeds on `main`), promoting the Play `internal` binary to Closed testing (`alpha`), updating this ledger to `RELEASE_STATUS: PROMOTED_TO_CLOSED_TESTING`, tagging & publishing the GitHub Release (with R8 `mapping.txt.gz`), and running CI-native `post-rollout-sync` once Google Play publishes the track.

---

## 1. Live Release State Machine Header (Machine & Human Readable)

<!-- RELEASE_STATE_BEGIN -->
RELEASE_VERSION: v44.0
VERSION_CODE: 45
ROUND_NUMBER: 1
RELEASE_STATUS: PROMOTED_TO_CLOSED_TESTING
CURRENT_TURN: NONE
CANDIDATE_BASE_SHA: fde957b
SIGN_OFF_UX_AND_CUJ: SIGNED_OFF (fde957b @ 2026-12-12 08:28 PST)
SIGN_OFF_DISCOVERY_AND_GROUPING: SIGNED_OFF (d434fea @ 2026-12-12 08:34 PST)
SIGN_OFF_TELEMETRY_AND_DEBUGGING: SIGNED_OFF (d434fea @ 2026-12-12 08:34 PST)
SIGN_OFF_SECURITY_AND_PRIVACY: SIGNED_OFF (d434fea @ 2026-12-12 08:34 PST)
SIGN_OFF_CODE_QUALITY_AND_TESTING: SIGNED_OFF (d434fea @ 2026-12-12 08:34 PST)
SIGN_OFF_LICENSE_GOVERNANCE: SIGNED_OFF (d434fea @ 2026-12-12 08:34 PST)
SIGN_OFF_APP_PROMOTER: PROMOTED (vc=45 internal -> alpha @ 2026-12-12 08:42 PST)
FINAL_RELEASE_SHA: 70fb9d8
CONCLUDED_AT: 2026-12-12 08:34 PST
PROMOTED_VERSION_CODE: 45
PROMOTED_TRACK: alpha
PROMOTED_AT: 2026-12-12 08:42 PST
<!-- RELEASE_STATE_END -->

---

## 2. Current Release Candidate Sign-Off Status (`v44.0` / `versionCode = 45`)

<!-- SIGN_OFF_TABLE_BEGIN -->
| Stage | Role ID | Agent | Status | Verified Commit SHA | Timestamp (PST) | Verification Summary |
| :---: | :--- | :--- | :---: | :---: | :---: | :--- |
| **1 (Initiate)** | `ux_and_cuj` | **Antigravity UX & CUJ Agent (UX & CUJs)** | `SIGNED_OFF` | `fde957b` | `2026-12-12 08:28 PST` | Calm sky-blue Scanning startup and reconnect state across phone, tablet, Chromebook, and Android TV; 171/171 tests, 0 lint errors, Play assets valid. |
| **2 (Review 1)** | `discovery_and_grouping` | **Antigravity Discovery & Room Grouping Agent** | `SIGNED_OFF` | `d434fea` | `2026-12-12 08:34 PST` | Verified Room v7, 3-tier identity, room grouping, CGNAT/soft-AP/Demo isolation, ScanningDeviceTracker ref-count/generation safety, rules safety, and 171/171 tests (21 Stage 2 suites, 110 tests) at d434fea. |
| **3 (Review 2)** | `telemetry_and_debugging` | **Antigravity Telemetry & Debugging Agent** | `SIGNED_OFF` | `d434fea` | `2026-12-12 08:34 PST` | Verified v44.0 scanning diagnostics in DeviceDiagnosticsDrawer, reset erasure, backup exclusions, telemetry redaction invariants, Stage 3 JUnit XMLs (171/171 across 33 suites), and v44.0 docs with 0 broken links. |
| **4 (Review 3)** | `security_and_privacy` | **Antigravity Security & Privacy Agent** | `SIGNED_OFF` | `d434fea` | `2026-12-12 08:34 PST` | Verified v44.0 (vc 45) scanning state, manifest (4 LAN perms, non-exported widget receiver), unchanged LAN/SPAKE2/SQLite/backup controls, SHA-pinned env-bound CI, 0 prod logs, and 171/171 tests. |
| **5 (Review 4)** | `code_quality_and_testing` | **Antigravity Code Quality & E2E Testing Agent** | `SIGNED_OFF` | `d434fea` | `2026-12-12 08:34 PST` | Audited v44.0 scanning concurrency, Compose animation hygiene, 143 Kotlin files <500L (max 497L), 0 lint errors, pure-Kotlin APK, 17/17 100755 scripts, 171/171 Kotlin tests (33 suites), and 55/55 Python tests. |
| **6 (Review 5)** | `license_governance` | **Antigravity License & Brand Governance Agent** | `SIGNED_OFF` | `d434fea` | `2026-12-12 08:34 PST` | Verified MIT LICENSE/MoreScreen parity, unchanged allowlists, pure Kotlin APK, 143 org.suppressingfire.wemi files, 4-permission manifest/backup exclusions, zero WeMo leaks, 3/3 governance tests, and Play assets. |
| **7 (Conclude)** | `ux_and_cuj` | **Antigravity UX & CUJ Agent (Final Conclusion)** | `SIGNED_OFF` | `70fb9d8` | `2026-12-12 08:34 PST` | All 6 stages signed off cleanly for v44.0 (versionCode 45) with zero blocking findings; dispatching GitHub Actions signed AAB upload to Google Play internal (auto-chaining Stage 8 Closed testing promotion, v44.0 GitHub Release, and Play asset sync). |
| **8 (Promote)** | `app_promoter` | **Antigravity App Promoter Agent (Closed Testing)** | `PROMOTED` | `6543ea4` | `2026-12-12 08:42 PST` | Promoted Play build 45 release 44.0 from internal to alpha via GitHub Actions run 48999177474. |
<!-- SIGN_OFF_TABLE_END -->

---

## 3. Round-Robin Audit Trail (`v40.0+`, Newest Events at Bottom)

_Historical audit rows (`v20.0`–`v39.0`) are preserved in [`RELEASE_SIGN_OFF_ARCHIVE.md`](RELEASE_SIGN_OFF_ARCHIVE.md)._

| Timestamp (PST) | Round | Stage / Role ID | Action | Next Turn (`CURRENT_TURN`) | Commit SHA | Notes |
| :---: | :---: | :--- | :---: | :---: | :---: | :--- |
| 2026-11-29 12:45 PST | `1` | `ux_and_cuj` | `INITIATED_RELEASE` | `discovery_and_grouping` | `1d425c6` | Completed Stage 1 UX audit and layout invariant checks across phones, tablets, Chromebooks, widgets, and Android TV, bumped to v40.0 build 41, regenerated Play screenshots, and synced release notes and UX docs. |
| 2026-11-29 13:01 PST | `1` | `discovery_and_grouping` | `SIGNED_OFF` | `telemetry_and_debugging` | `57d9e5f` | Audited v40.0 mesh startup reconnect, 3-tier identity, room inference, Household Sync, and on-device rules safety; fixed concurrent subnet sweep early-stop and Setup AP resume guard, added 2 regression tests, and synced discovery specs to v40.0. |
| 2026-11-29 13:20 PST | `1` | `telemetry_and_debugging` | `SIGNED_OFF` | `security_and_privacy` | `adfaf3b` | Audited v40.0 build 41 telemetry, default 5-section redaction, CloseSetup hold, password privacy, backup exclusions, reset erasure, and SSDP stage-count logs; synced telemetry docs, user guides, and shared skills with 0 broken links and flagged read-only spec drift for Stages 4-7. |
| 2026-11-29 13:28 PST | `1` | `security_and_privacy` | `SIGNED_OFF` | `code_quality_and_testing` | `c2c951a` | Audited v40.0 build 41 Wave 2 and Wave 3 upgrades and mesh reconnect changes across all 7 security and privacy invariants with 0 findings, verified merged manifest permissions, RFC 1918 and Setup AP isolation, bounded discovery concurrency, privacy-safe telemetry, and SHA-pinned CI supply chain, and synced security docs and skill to v40.0. |
| 2026-11-29 13:36 PST | `1` | `code_quality_and_testing` | `SIGNED_OFF` | `license_governance` | `1c34b99` | Audited v40.0 build 41 modularity (141 Kotlin files under 500 lines), concurrency, lifecycle cleanup, pure-Kotlin APK packaging, and script modes with zero production warnings or lint errors, and synced quality and E2E skills. |
| 2026-11-29 13:43 PST | `1` | `license_governance` | `SIGNED_OFF` | `ux_and_cuj` | `a2edaa9` | Audited v40.0 build 41 MIT license parity, Wave 2 and Wave 3 permissive dependency allowlist, pure-Kotlin packaging, 141-file package hygiene, 4-permission manifest, backup exclusions, Play assets, and trademark boundaries with zero findings, and synced governance docs and skill. |
| 2026-11-29 13:48 PST | `1` | `ux_and_cuj` | `APPROVED_FOR_PLAY_STORE` | `NONE` | `38f19aa` | All six Round 1 domain reviews signed off cleanly for v40.0 build 41 with release notes, Play Store assets, pure-Kotlin build checks, and all 166 Kotlin and 41 Python tests verified for Play Store upload. |
| 2026-11-29 13:58 PST | `1` | `app_promoter` | `PROMOTED_TO_CLOSED_TESTING` | `NONE` | `2265bf4` | Promoted Play build 41 release 40.0 from internal to alpha via GitHub Actions run 46315072497. |
| 2026-11-29 18:11 PST | `1` | `ux_and_cuj` | `INITIATED_RELEASE` | `discovery_and_grouping` | `e281111` | Completed Stage 1 UX audit across phones, tablets, Chromebooks, widgets, and Android TV, verified native theme and lossless launcher icons, bumped to v41.0 build 42, regenerated Play screenshots, and synced release notes and UX docs. |
| 2026-11-29 18:15 PST | `1` | `discovery_and_grouping` | `SIGNED_OFF` | `telemetry_and_debugging` | `463778c` | Verified SSDP and unicast discovery, mesh startup and warm-resume reconnect, 3-tier hardware identity matching, soft-AP SSID shielding, specificity-ordered room inference, Household Config Sync pairing and merge, and Step 2 on-device hardware rules safety and schema guards for v41.0, and synced the discovery spec and skill. |
| 2026-11-29 18:25 PST | `1` | `telemetry_and_debugging` | `SIGNED_OFF` | `security_and_privacy` | `9b58799` | Verified v41.0 (build 42) 10.22.22.1 provisioning diagnostics, default 5-section telemetry redaction, non-clipboard Save/Share, cloud backup exclusions, zero password leakage, and full reset erasure; synced owned telemetry docs/skill and editable shared docs/skills to v41.0 with 0 broken links across 49 active docs (read-only follow-ups for Stages 4-6: sync v40.0 stamps and android-ci.yml refs in SECURITY_AND_PRIVACY.md, android-code-modularization, and LICENSE_GOVERNANCE.md). |
| 2026-11-29 18:31 PST | `1` | `security_and_privacy` | `SIGNED_OFF` | `code_quality_and_testing` | `9c66199` | Verified v41.0 build 42 across app permissions, non-exported widget IPC, read-only SHA-pinned CI and Play workflows, build and signing hygiene, local-LAN SSRF/CRLF/DoS bounds, SPAKE2 pairing, SQLite rules guards, credential lifecycle, cloud backup exclusions, and Privacy Policy parity with zero new findings; synced the security specification and companion skill to v41.0. |
| 2026-11-29 18:39 PST | `1` | `code_quality_and_testing` | `SIGNED_OFF` | `license_governance` | `5db26c3` | Verified v41.0 build 42 modularity across all 141 Kotlin files under 500 lines, clean junit4.v2 test migration with zero production and zero test compiler warnings, Wi-Fi socket binding, lifecycle cleanup, single-SDK Robolectric isolation, 100644 script modes, and a pure-Kotlin debug APK with zero native or font binaries; synced the modularization and testing skills to v41.0. |
| 2026-11-29 18:43 PST | `1` | `license_governance` | `SIGNED_OFF` | `ux_and_cuj` | `8b4fb8b` | Verified v41.0 build 42 MIT license parity, minimal permissive AndroidX and Kotlin dependency allowlists, SHA-pinned CI and hash-locked Play tooling, pure-Kotlin packaging, org.suppressingfire.wemi namespace hygiene, 4-permission manifest and backup exclusions, Play listing limits, and clean trademark boundaries across all resources and lossless launcher icons; synced the governance spec and skill to v41.0. |
| 2026-11-29 18:46 PST | `1` | `ux_and_cuj` | `APPROVED_FOR_PLAY_STORE` | `NONE` | `bb66623` | All six Round 1 domain reviews signed off cleanly for v41.0 build 42 with release notes, Play Store assets, pure-Kotlin build checks, and all 166 Kotlin and 41 Python tests verified for Play Store upload. |
| 2026-11-29 18:55 PST | `1` | `app_promoter` | `PROMOTED_TO_CLOSED_TESTING` | `NONE` | `9b4b796` | Promoted Play build 42 release 41.0 from internal to alpha via GitHub Actions run 46343788640. |
| 2026-12-05 09:26 PST | `1` | `ux_and_cuj` | `INITIATED_RELEASE` | `discovery_and_grouping` | `fd74c80` | Removed per-switch latency badges and room-header average latency clutter across phones, tablets, Chromebooks, and Android TV, added a shared offline Not Detected pill, bumped to v42.0 build 43, regenerated Play Store screenshots, and synced UX specs and release notes. |
| 2026-12-05 09:30 PST | `1` | `discovery_and_grouping` | `SIGNED_OFF` | `telemetry_and_debugging` | `baa2a22` | Audited v42.0 build 43 across SSDP and unicast discovery, mesh reconnect, 3-tier identity, soft-AP shielding, room grouping, Household Config Sync, and Step 2 hardware rules with zero regressions, and synced discovery specs and skill. |
| 2026-12-05 09:39 PST | `1` | `telemetry_and_debugging` | `SIGNED_OFF` | `security_and_privacy` | `96d4ff6` | Audited v42.0 build 43 setup diagnostics, default redaction, backup exclusions, reset erasure, and expanded-drawer Ping RTT diagnostics with zero regressions, and synced owned and shared docs and skills with zero broken links. |
| 2026-12-05 09:48 PST | `1` | `security_and_privacy` | `SIGNED_OFF` | `code_quality_and_testing` | `5326001` | Audited v42.0 build 43 across manifest permissions, widget IPC, LAN and SPAKE2 pairing bounds, SQLite rules guards, privacy and backup parity, and SHA-pinned CI workflows with zero findings, and synced security specs and skill. |
| 2026-12-05 09:58 PST | `1` | `code_quality_and_testing` | `SIGNED_OFF` | `license_governance` | `602f7a4` | Audited v42.0 build 43 across file modularity (141/141 files under 500 lines, max 497L), zero production and test compiler warnings, Wi-Fi socket binding, lifecycle cleanup, single-SDK Robolectric isolation, 100644 script modes, clean lint, pure-Kotlin debug APK, and full Kotlin and Python test suites with zero findings, and synced owned skills. |
| 2026-12-05 10:04 PST | `1` | `license_governance` | `SIGNED_OFF` | `ux_and_cuj` | `bddec1b` | Audited v42.0 build 43 across MIT license parity, permissive-only AndroidX and Kotlin dependencies, org.suppressingfire.wemi package hygiene, exact 4-permission manifest and 4-domain cloud backup exclusions, 100644 script modes, and Play Store trademark boundaries with zero findings, and synced owned governance spec and skill. |
| 2026-12-05 10:07 PST | `1` | `ux_and_cuj` | `APPROVED_FOR_PLAY_STORE` | `NONE` | `919b930` | All six Round 1 domain reviews signed off cleanly for v42.0 build 43 with updated release notes, Play Store screenshots, pure-Kotlin build checks, and all 166 Kotlin and 41 Python tests verified for Play Store upload. |
| 2026-12-05 10:18 PST | `1` | `app_promoter` | `PROMOTED_TO_CLOSED_TESTING` | `NONE` | `712959b` | Promoted Play build 43 release 42.0 from internal to alpha via GitHub Actions run 47552840626. |
| 2026-12-06 09:49 PST | `1` | `ux_and_cuj` | `INITIATED_RELEASE` | `discovery_and_grouping` | `2b0e291` | Prepared v43.0 build 44 for internal toolchain, CI caching, repo hygiene, and release automation improvements with synced release notes and store metadata. |
| 2026-12-06 09:54 PST | `1` | `discovery_and_grouping` | `SIGNED_OFF` | `telemetry_and_debugging` | `5192f3f` | Audited v43.0 build 44 with zero regressions across discovery, 3-tier identity, soft-AP shielding, room grouping, Household Sync, Room v7, and rules.db safety; all 12 Stage 2 suites (68/68 tests) passed. |
| 2026-12-06 09:54 PST | `1` | `telemetry_and_debugging` | `SIGNED_OFF` | `security_and_privacy` | `5192f3f` | Audited v43.0 diagnostics, redaction, backup exclusions, reset erasure, 24/24 Stage 3 tests, and 45 active docs (0 broken links, AGENTS.md 11.5 KB) with zero regressions. |
| 2026-12-06 09:54 PST | `1` | `security_and_privacy` | `SIGNED_OFF` | `code_quality_and_testing` | `5192f3f` | Audited v43.0 build 44 across manifest permissions, widget IPC, SHA-pinned CI and Play promotion workflows, secret cleanup, hygiene scripts, and Stage 4 security suites with zero blocking findings. |
| 2026-12-06 09:54 PST | `1` | `code_quality_and_testing` | `SIGNED_OFF` | `license_governance` | `5192f3f` | Verified 166/166 Kotlin tests across 32 suites, 48/48 Python tests, 0 lint errors, pure-Kotlin APK with 0 native or font binaries, 141/141 Kotlin files under 500 lines, and 15/15 executable scripts. |
| 2026-12-06 09:54 PST | `1` | `license_governance` | `SIGNED_OFF` | `ux_and_cuj` | `5192f3f` | Verified MIT LICENSE/MoreScreen parity, unchanged Apache-2.0/CI deps, zero APK .so/.ttf files, 4-permission/4-backup/19-asset parity, zero WeMo leaks, 3/3 governance tests, and Play asset validation. |
| 2026-12-06 09:54 PST | `1` | `ux_and_cuj` | `APPROVED_FOR_PLAY_STORE` | `NONE` | `f642cc2` | All six Round 1 domain reviews signed off cleanly for v43.0 build 44 (parallel Stages 2-6 audited in 4m10s) with 166/166 Kotlin tests, 48/48 Python tests, clean lint, pure-Kotlin APK, and validated Play assets. |
| 2026-12-06 10:01 PST | `1` | `app_promoter` | `PROMOTED_TO_CLOSED_TESTING` | `NONE` | `d80feba` | Promoted Play build 44 release 43.0 from internal to alpha via GitHub Actions run 47682604567. |
| 2026-12-12 08:28 PST | `1` | `ux_and_cuj` | `INITIATED_RELEASE` | `discovery_and_grouping` | `fde957b` | Calm sky-blue Scanning startup and reconnect state across phone, tablet, Chromebook, and Android TV; 171/171 tests, 0 lint errors, Play assets valid. |
| 2026-12-12 08:34 PST | `1` | `discovery_and_grouping` | `SIGNED_OFF` | `telemetry_and_debugging` | `d434fea` | Verified Room v7, 3-tier identity, room grouping, CGNAT/soft-AP/Demo isolation, ScanningDeviceTracker ref-count/generation safety, rules safety, and 171/171 tests (21 Stage 2 suites, 110 tests) at d434fea. |
| 2026-12-12 08:34 PST | `1` | `telemetry_and_debugging` | `SIGNED_OFF` | `security_and_privacy` | `d434fea` | Verified v44.0 scanning diagnostics in DeviceDiagnosticsDrawer, reset erasure, backup exclusions, telemetry redaction invariants, Stage 3 JUnit XMLs (171/171 across 33 suites), and v44.0 docs with 0 broken links. |
| 2026-12-12 08:34 PST | `1` | `security_and_privacy` | `SIGNED_OFF` | `code_quality_and_testing` | `d434fea` | Verified v44.0 (vc 45) scanning state, manifest (4 LAN perms, non-exported widget receiver), unchanged LAN/SPAKE2/SQLite/backup controls, SHA-pinned env-bound CI, 0 prod logs, and 171/171 tests. |
| 2026-12-12 08:34 PST | `1` | `code_quality_and_testing` | `SIGNED_OFF` | `license_governance` | `d434fea` | Audited v44.0 scanning concurrency, Compose animation hygiene, 143 Kotlin files <500L (max 497L), 0 lint errors, pure-Kotlin APK, 17/17 100755 scripts, 171/171 Kotlin tests (33 suites), and 55/55 Python tests. |
| 2026-12-12 08:34 PST | `1` | `license_governance` | `SIGNED_OFF` | `ux_and_cuj` | `d434fea` | Verified MIT LICENSE/MoreScreen parity, unchanged allowlists, pure Kotlin APK, 143 org.suppressingfire.wemi files, 4-permission manifest/backup exclusions, zero WeMo leaks, 3/3 governance tests, and Play assets. |
| 2026-12-12 08:34 PST | `1` | `ux_and_cuj` | `APPROVED_FOR_PLAY_STORE` | `NONE` | `70fb9d8` | All 6 stages signed off cleanly for v44.0 (versionCode 45) with zero blocking findings; dispatching GitHub Actions signed AAB upload to Google Play internal (auto-chaining Stage 8 Closed testing promotion, v44.0 GitHub Release, and Play asset sync). |
| 2026-12-12 08:42 PST | `1` | `app_promoter` | `PROMOTED_TO_CLOSED_TESTING` | `NONE` | `6543ea4` | Promoted Play build 45 release 44.0 from internal to alpha via GitHub Actions run 48999177474. |
<!-- AUDIT_LOG_END -->
