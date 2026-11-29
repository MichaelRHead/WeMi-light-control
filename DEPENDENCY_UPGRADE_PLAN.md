# WeMi Light Control — Dependency & Toolchain Upgrade Plan (`DEPENDENCY_UPGRADE_PLAN.md`)

**Status**: `WAVE_1_COMPLETE_AI_STUDIO_RETIRED_WAVE_2_AND_3_UNBLOCKED`  
**Prepared By**: Antigravity App Promoter Agent (`app_promoter`) — `2026-11-22 PST`  
**Original Wave 1 Gate**: Retired Google AI Studio Agent (`ai_studio_ux_cuj`) — `2026-11-22 PST`  
**Wave 1 Executed By**: Antigravity Code Quality & E2E Testing Agent (`code_quality_and_testing`) — `2026-11-22 PST`  
**Toolchain Ceiling Lifted**: `2026-11-29 PST` — Google AI Studio retired after end-to-end GitHub Actions release signing, Play `internal` upload (`android-build-and-release.yml`), and Closed testing promotion (`play-store-promote.yml`) verified live on `v38.1` (`versionCode = 39`).  
**Current Baseline**: `v38.1` (`versionCode = 39`, `org.suppressingfire.wemi`, `compileSdk = 36.1`, `targetSdk = 36`, `minSdk = 24`)  
**Scope**: Existing Gradle wrapper, Android Gradle Plugin (AGP), Kotlin/Compose/KSP plugins, AndroidX/Room/Coroutines libraries, and Robolectric/AndroidX test dependencies in [`gradle/wrapper/gradle-wrapper.properties`](gradle/wrapper/gradle-wrapper.properties) and [`gradle/libs.versions.toml`](gradle/libs.versions.toml). Zero new dependency groups, zero new permissions, and zero license-tier changes.

---

## Retirement Update & Current Gate (`2026-11-29`)

> **AI STUDIO RETIRED — TOOLCHAIN CEILING LIFTED (`2026-11-29`):**  
> Google AI Studio has been retired from this repository following live verification of our self-hosted GitHub Actions build/sign/upload pipeline (`.github/workflows/android-build-and-release.yml`, run `46275829888`) and Closed testing promotion (`.github/workflows/play-store-promote.yml`, run `46282424962`) on `v38.1` (`versionCode = 39`).
>
> **Current Wave Status:**
> - **Wave 1 (`AndroidX / Room / Coroutines / Test`):** **Complete** (`3378648`, landed `2026-11-22`).
> - **Wave 2 (`Compose BOM + activity-compose + lifecycle 2.10.0`):** **Ready (next isolated step)** — co-reviewed by **Antigravity UX & CUJ Agent (`ux_and_cuj`)** against [`UX_DESIGN.md`](UX_DESIGN.md) & [`UX_DESIGN_AND_EXPERIENCE.md`](UX_DESIGN_AND_EXPERIENCE.md), and verified via full local + GitHub Actions `android-build-and-release.yml` (`build-and-verify`).
> - **Wave 3 (`Gradle / AGP / Kotlin / KSP`):** **Unblocked (isolated follow-up after Wave 2)** — the former `Gradle 9.3.1` / `AGP 9.1.1` / `Kotlin 2.2.10` hard container ceiling no longer applies because all builds, tests, and signed `.aab` bundles now run on Gradle Wrapper (`sh gradlew`) in Antigravity VMs and GitHub Actions. Update `distributionSha256Sum` in `gradle-wrapper.properties` whenever bumping Gradle.

---

## 1. Current Audit Baseline (Post-Wave 1)

Verified on `2026-11-22` via `sh gradlew testDebugUnitTest --rerun-tasks` (`127/127` Kotlin tests across `25` suites at Wave 1; grown to `161/161` Kotlin tests across `31` suites + `41/41` Python script tests by `v38.1`), `sh gradlew lintDebug assembleDebug` (`0` lint errors, `0` `.so`/`.ttf`/`.otf` files in `app-debug.apk`), and GitHub Actions signed `.aab` verification (`android-build-and-release.yml`):

- **CI & Play Store Automation (`app_promoter` & `antigravity_general` — Complete):**
  - [`.github/workflows/play-store-promote.yml`](.github/workflows/play-store-promote.yml) and [`.github/workflows/android-build-and-release.yml`](.github/workflows/android-build-and-release.yml) run 40-char SHA-pinned Node 24 actions (`actions/checkout@v7`, `actions/setup-python@v7`, `actions/setup-java@v5`, `actions/cache@v5`, `actions/upload-artifact@v7`) with `0` deprecation warnings.
- **Wave 1 Empirical Compatibility Findings (`code_quality_and_testing` — Complete):**
  - `androidx.core:core-ktx:1.19.0+` and `androidx.lifecycle:*:2.11.0+` require `compileSdk >= 37` (`checkDebugAarMetadata` fails against `compileSdk = 36.1`).
  - `androidx.lifecycle:lifecycle-runtime-compose:2.9.3..2.10.0` transitively pulls `androidx.compose.runtime`/`foundation-layout:1.9.0` onto the runtime classpath while `compose-bom:2024.09.00` compiles against `foundation-layout:1.7.0`, causing a runtime `NoSuchMethodError` in `FlowLayoutKt.FlowRow`. Pinning Wave 1 `lifecycle` to **`2.9.2`** (`Compose 1.7.x` ABI) kept all tests green and queued `lifecycle 2.9.2` → `2.10.0` cleanly into **Wave 2** alongside the Compose BOM upgrade.

---

## 2. Full Version Delta Matrix

All upgrades stay strictly inside the existing permissive Apache-2.0 / MIT dependency groups and Gradle plugin IDs enforced by [`LICENSE_GOVERNANCE.md`](LICENSE_GOVERNANCE.md) and [`LicenseAndBrandGovernanceTest.kt`](app/src/test/java/org/suppressingfire/wemi/LicenseAndBrandGovernanceTest.kt).

| Wave | Component / Artifact | File | Previous | Current / Target | Status | Key Compatibility Notes |
| :---: | :--- | :--- | :---: | :---: | :---: | :--- |
| **1** | `androidx.core:core-ktx` | `libs.versions.toml` | `1.18.0` | **`1.18.0`** *(capped)* | **Capped (`SDK 36.1`)** | `1.19.0`/`1.19.1` require `compileSdk >= 37` (`checkDebugAarMetadata`). Stay on `1.18.0` until `compileSdk >= 37`. |
| **1** | `androidx.lifecycle:lifecycle-{runtime-ktx,viewmodel-compose,runtime-compose}` | `libs.versions.toml` | `2.8.7` | **`2.9.2`** *(Wave 2 → `2.10.0`)* | **Landed (Wave 1)** | `2.11.x` requires `compileSdk >= 37`; `2.9.3–2.10.0` pull Compose `1.9.0` (conflicts with `compose-bom:2024.09.00` `FlowRow` `1.7.0` ABI). Bump `2.9.2` → `2.10.0` in Wave 2 with Compose BOM. |
| **1** | `androidx.room:room-{runtime,ktx,compiler}` | `libs.versions.toml` | `2.7.0` | **`2.8.5`** | **Landed (Wave 1)** | Verified on Room v6 (`MIGRATION_5_6`) and Room v7 (`MIGRATION_6_7`), KSP `2.3.5` codegen, and Robolectric in-memory DB teardown. |
| **1** | `org.jetbrains.kotlinx:kotlinx-coroutines-{android,core,test}` | `libs.versions.toml` | `1.10.2` | **`1.11.0`** | **Landed (Wave 1)** | Verified `Semaphore(3)` concurrency, `Dispatchers.IO` offloading, and `runTest` dispatchers across all suites. |
| **1** | `androidx.test:core` & `androidx.test:runner` | `libs.versions.toml` | `1.6.1` / `1.6.2` | **`1.7.0` / `1.7.0`** | **Landed (Wave 1)** | Verified Robolectric & Compose test runner stability. |
| **1** | `org.robolectric:robolectric` | `libs.versions.toml` | `4.16.1` | **`4.18.1`** | **Landed (Wave 1)** | Verified single-SDK `@Config(sdk = [36])` isolation and GCS Maven mirror fetch (`robolectric.dependency.repo.url`). |
| **2** | `androidx.compose:compose-bom` | `libs.versions.toml` | `2024.09.00` | *Highest `SDK 36.1` BOM compatible with current Kotlin (or newer post-Wave 3)* | **Ready (Wave 2)** | Co-reviewed by `ux_and_cuj` against `UX_DESIGN*.md` (5 layout invariants, compact `320dp` header, `ModalBottomSheet`, `Slider`, TV D-Pad focus, `libandroidx.graphics.path.so`). |
| **2** | `androidx.activity:activity-compose` | `libs.versions.toml` | `1.10.1` | *Highest `SDK 36.1` (`1.12.4` or `1.13.0`)* | **Ready (Wave 2)** | Check `compileSdk = 36.1` & Kotlin metadata compatibility; verify `enableEdgeToEdge()`, `BackHandler`, and TV/Phone/ChromeOS routing. |
| **2** | `androidx.lifecycle:*` (follow-up) | `libs.versions.toml` | `2.9.2` | **`2.10.0`** | **Ready (Wave 2)** | Pairs cleanly once Wave 2 upgrades Compose BOM to `1.9+` (`2.11.x` still requires `compileSdk >= 37`). |
| **3** | `com.google.devtools.ksp` (`googleDevtoolsKsp`) | `libs.versions.toml` | `2.3.5` | *Latest compatible with Wave 3 Kotlin/AGP* | **Unblocked (Wave 3)** | Upgrade alongside Wave 3 AGP/Kotlin bump; verify Room v7 KSP codegen. |
| **3** | `org.jetbrains.kotlin.plugin.compose` (`kotlin`) | `libs.versions.toml` | `2.2.10` | *Matched to Wave 3 AGP built-in Kotlin* | **Unblocked (Wave 3)** | Former AI Studio ceiling lifted; align with AGP's bundled Kotlin version. |
| **3** | `com.android.application` (`agp`) | `libs.versions.toml` | `9.1.1` | *Latest stable AGP 9.x* | **Unblocked (Wave 3)** | Former AI Studio ceiling lifted; verify R8 release bundle & `android-build-and-release.yml`. |
| **3** | Gradle Wrapper (`distributionUrl` + `distributionSha256Sum`) | `gradle-wrapper.properties` | `9.3.1` | *Latest stable Gradle 9.x matching AGP* | **Unblocked (Wave 3)** | Former AI Studio ceiling lifted; update `distributionSha256Sum` alongside `distributionUrl`. |

---

## 3. Phased Execution & Rollback Strategy

Execute each wave as an isolated commit so any regression can be pinpointed and rolled back cleanly without reverting unrelated upgrades:

### Wave 1 — Low-Risk AndroidX, Room, Coroutines & Test Harness *(Complete — `3378648`)*
1. Updated `lifecycle*` (`2.8.7` → `2.9.2`), `room*` (`2.7.0` → `2.8.5`), `kotlinxCoroutines*` (`1.10.2` → `1.11.0`), `androidx.test` (`1.6.1`/`1.6.2` → `1.7.0`), and `robolectric` (`4.16.1` → `4.18.1`) in [`gradle/libs.versions.toml`](gradle/libs.versions.toml), keeping `coreKtx = "1.18.0"` (`compileSdk 36.1` max) and `googleDevtoolsKsp = "2.3.5"`.
2. Verified `sh gradlew testDebugUnitTest --rerun-tasks` (`127/127` passing across `25` suites at landing), `sh gradlew lintDebug assembleDebug` (`0` errors, `0` code/API deprecation warnings), `0` `.so`/`.ttf`/`.otf` binaries in `app-debug.apk`, and `23/23` Python tests (`-W default`).

### Wave 2 — Jetpack Compose BOM, `activity-compose` & `lifecycle 2.10.0` *(Ready — Isolated Commit with `ux_and_cuj` Co-Review)*
1. Update `composeBom`, `activityCompose`, and `lifecycle*` (`2.9.2` → `2.10.0`) in [`gradle/libs.versions.toml`](gradle/libs.versions.toml) up to the highest versions compatible with the active Kotlin/AGP version and `compileSdk = 36.1`.
2. Fix any Material 3 / Compose API deprecations (e.g., deprecated icons, `clickable`/indication overloads, `Slider`, `ModalBottomSheet`, `FlowRow`, or TV focus APIs) without altering UX invariants in [`UX_DESIGN.md`](UX_DESIGN.md) or [`UX_DESIGN_AND_EXPERIENCE.md`](UX_DESIGN_AND_EXPERIENCE.md).
3. Run the full `161+`-test (`31+`-suite) Compose, Android TV, Hardware-Rules, Household-Sync, Security, Widget, and ChromeOS ARCVM E2E suite (`sh gradlew testDebugUnitTest --rerun-tasks lintDebug assembleDebug`), plus `41/41` Python Play tests, `ux_and_cuj` UX/CUJ co-review, and GitHub Actions `android-build-and-release.yml` (`action=build-and-verify`) signed `.aab` validation.

### Wave 3 — Gradle Wrapper, AGP, Kotlin & KSP Toolchain *(Unblocked — Isolated Follow-Up After Wave 2)*
1. Update [`gradle/wrapper/gradle-wrapper.properties`](gradle/wrapper/gradle-wrapper.properties) (both `distributionUrl` and verified `distributionSha256Sum`) and plugin versions (`agp`, `kotlin`, `googleDevtoolsKsp`) in [`gradle/libs.versions.toml`](gradle/libs.versions.toml).
2. Verify:
   - `sh gradlew testDebugUnitTest --rerun-tasks lintDebug assembleDebug`
   - Release R8/ProGuard build compatibility (`isMinifyEnabled = true`, `isShrinkResources = true`, `proguard-rules.pro`, `libandroidx.graphics.path.so` still excluded, `includeInApk = false`).
   - Non-executable (`100644`) git modes preserved on `gradlew` and scripts.
   - GitHub Actions `android-build-and-release.yml` (`action=build-and-verify`) builds, signs, and validates the pure-Kotlin `.aab` cleanly.

### Post-Upgrade Environment Cache & Release Gate
- Refresh persistent Antigravity VM caches after each wave lands:
  ```bash
  bash scripts/setup_dev_env.sh --save-caches
  ```
  *(Because [`scripts/setup_dev_env.sh`](scripts/setup_dev_env.sh) fingerprints `gradle-wrapper.properties`, `libs.versions.toml`, `settings.gradle.kts`, `build.gradle.kts`, and `app/build.gradle.kts`, saving caches keeps fresh VM startups fast.)*
- Run the full 7-agent / 8-stage release review ring ([`RELEASE_PROCESS.md`](RELEASE_PROCESS.md)) before shipping any upgraded release to Google Play.

---

## 4. Non-Negotiable Governance & Build Invariants

- **Strict Dependency Allowlist ([`LICENSE_GOVERNANCE.md`](LICENSE_GOVERNANCE.md)):** Only existing approved groups (`androidx.*`, `org.jetbrains.kotlinx`, `org.robolectric`, `junit`) and plugins (`com.android.application`, `org.jetbrains.kotlin.plugin.compose`, `com.google.devtools.ksp`, `org.gradle.toolchains.foojay-resolver-convention`). Zero third-party HTTP/image/DI/analytics libraries.
- **Pure Kotlin/DEX Release Bundle:** Keep `excludes += "**/libandroidx.graphics.path.so"`, `dependenciesInfo { includeInApk = false; includeInBundle = true }`, and `0` bundled `.ttf`/`.otf` fonts.
- **Release Signing Hygiene:** Keep `signingConfigs` in [`app/build.gradle.kts`](app/build.gradle.kts) aligned with [`.github/workflows/android-build-and-release.yml`](.github/workflows/android-build-and-release.yml) and never commit `.jks` or `.keystore` files to Git.
- **Zero File Bloat:** Keep all `.kt` files `< 500` lines.

---

## 5. Historical Review & Decision Log

<!-- AI_STUDIO_DEPENDENCY_PLAN_REVIEW_BEGIN -->
- **Historical AI Studio Review (`2026-11-22 01:08 PST`, retired `ai_studio_ux_cuj`):** Approved Wave 1 within the legacy AI Studio `Gradle 9.3.1` / `AGP 9.1.1` / `Kotlin 2.2.10` / `compileSdk = 36.1` ceiling (`restricted_check`: `13/13 allowed: true`) and flagged the container's hardcoded `Gradle 9.3.1` ceiling as the blocker for Wave 3.
- **Wave 1 Landed (`2026-11-22 07:26 PST`, `code_quality_and_testing`, `3378648`):** Upgraded `lifecycle` (`2.8.7` → `2.9.2`; `2.10.0` queued for Wave 2, `2.11.x` requires `compileSdk 37`), `room` (`2.7.0` → `2.8.5`), `kotlinx-coroutines` (`1.10.2` → `1.11.0`), `androidx.test:core`/`runner` (`1.6.1`/`1.6.2` → `1.7.0`), and `robolectric` (`4.16.1` → `4.18.1`), keeping `core-ktx = 1.18.0` and `ksp = 2.3.5`. Verified `127/127` Kotlin tests (`25` suites), `0` lint errors, and `0` `.so`/`.ttf`/`.otf` in `app-debug.apk`.
- **Wave 1 Historical AI Studio Verification (`2026-11-22 08:05 PST`, retired `ai_studio_ux_cuj`):** Verified `3378648` green in Google AI Studio prior to `v35.0`.
- **AI Studio Retirement & Ceiling Lifted (`2026-11-29 PST`, `antigravity_general`):** Google AI Studio retired from the project after GitHub Actions signed release build, Play `internal` upload (`android-build-and-release.yml`, run `46275829888`), and Closed testing promotion (`play-store-promote.yml`, run `46282424962`) were verified live end-to-end on `v38.1` (`versionCode = 39`). UX co-review ownership transferred to `ux_and_cuj`, and Wave 2 and Wave 3 are now unblocked as isolated follow-up steps (while preserving `gradle.properties` gVisor/VM-safe `kotlin.compiler.execution.strategy=in-process` and all `app/build.gradle.kts` R8/pure-DEX invariants).
<!-- AI_STUDIO_DEPENDENCY_PLAN_REVIEW_END -->
