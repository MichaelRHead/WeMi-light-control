# WeMi Light Control — Dependency & Toolchain Upgrade Plan (`DEPENDENCY_UPGRADE_PLAN.md`)

**Status**: `WAVES_1_THROUGH_3_5_COMPLETE`  
**Prepared By**: Antigravity App Promoter Agent (`app_promoter`) — `2026-11-22 PST`  
**Original Wave 1 Gate**: Retired Google AI Studio Agent (`ai_studio_ux_cuj`) — `2026-11-22 PST`  
**Wave 1 Executed By**: Antigravity Code Quality & E2E Testing Agent (`code_quality_and_testing`) — `2026-11-22 PST`  
**Wave 2 Executed & Co-Reviewed By**: `code_quality_and_testing` + `ux_and_cuj` (`UX_CO_REVIEW_APPROVED`) — `2026-11-29 PST`  
**Wave 3 Executed By**: Antigravity Code Quality & E2E Testing Agent (`code_quality_and_testing`) — `2026-11-29 PST`  
**Wave 3.5 Executed By**: Antigravity Code Quality & E2E Testing Agent (`code_quality_and_testing`) — `2026-12-28 PST`  
**Toolchain Ceiling Lifted**: `2026-11-29 PST` — Google AI Studio retired after end-to-end GitHub Actions release signing, Play `internal` upload (`android-build-and-release.yml`), and Closed testing promotion (`play-store-promote.yml`) verified live on `v38.1` (`versionCode = 39`) and full 7-agent swarm release `v39.0` (`versionCode = 40`).  
**Current Baseline**: `compileSdk = 36.1`, `targetSdk = 36`, `minSdk = 24` (`org.suppressingfire.wemi`; live version in [`app/build.gradle.kts`](app/build.gradle.kts))  
**Scope**: Existing Gradle wrapper, Android Gradle Plugin (AGP), Kotlin/Compose/KSP plugins, AndroidX/Room/Coroutines libraries, CI Actions/PyPI lockfiles, and Robolectric/AndroidX test dependencies in [`gradle/wrapper/gradle-wrapper.properties`](gradle/wrapper/gradle-wrapper.properties), [`gradle/libs.versions.toml`](gradle/libs.versions.toml), and [`scripts/requirements-play.txt`](scripts/requirements-play.txt). Strictly GA/stable releases only; zero new dependency groups, zero new permissions, and zero license-tier changes.

---

## Completion Summary (`2026-12-28`)

> **ALL `compileSdk = 36.1` GA WAVES (1, 2, 3 & 3.5) COMPLETE (`2026-12-28`):**  
> - **Wave 1 (`AndroidX / Room / Coroutines / Test`):** **Complete** (`3378648`, landed `2026-11-22`).
> - **Wave 2 (`Compose BOM 2026.06.01 + activity-compose 1.13.0 + lifecycle 2.10.0`):** **Complete** (`871c0b1`, landed `2026-11-29`, `UX_CO_REVIEW_APPROVED` by `ux_and_cuj`).
> - **Wave 3 (`Gradle Wrapper 9.9.3 + AGP 9.5.3 + KSP 2.3.14`):** **Complete** (`f7a2a08`, landed `2026-11-29`).
> - **Wave 3.5 (`Gradle 9.9.4 + KSP 2.3.16 + activity-compose 1.13.1 + CI Actions v6 + Play PyPI lockfile + Maven Central fallback`):** **Complete** (`2026-12-28`) — strictly GA patch updates under `compileSdk = 36.1`, grouped coupled version keys (`lifecycle`, `room`, `kotlinxCoroutines`) in `libs.versions.toml`, probed GCS Maven mirror reachability in `scripts/setup_dev_env.sh` with standard Maven Central fallback, pinned `actions/setup-java@v6.3.0` and `actions/cache@v6.1.0`, and refreshed `scripts/requirements-play.txt` SHA-256 hashes (`cryptography 51.0.1`, `google-auth 2.63.7`, `idna 3.22`, `urllib3 2.8.1`).
> - **Future Wave 4 (`compileSdk = 37` / Android 17 + `core-ktx 1.20+` / `lifecycle 2.11+` / `compose-bom 2026.12+`):** Queued as a dedicated future migration once Robolectric adds GA SDK 37 support and `scripts/setup_dev_env.sh` + GitHub Actions CI validate `platforms;android-37.0` / `build-tools;37.0.0`.

---

## 1. Current Audit Baseline (Post-Wave 3.5)

Verified on `2026-12-28` via `./gradlew testDebugUnitTest --rerun lintDebug assembleDebug` (`171/171` Kotlin tests across `33` suites — `0` failures/errors/skipped, `0` production and `0` test compiler warnings, `0` `lintDebug` errors, `0` `.so`/`.ttf`/`.otf` files in `app-debug.apk`), `python3 -W default -m unittest discover -s scripts` (`55/55` Python tests, `0` warnings), `pip install --dry-run --ignore-installed --require-hashes -r scripts/requirements-play.txt`, and `scripts/check_repo_hygiene.py`:

- **CI & Play Store Automation:**
  - [`.github/workflows/android-ci.yml`](.github/workflows/android-ci.yml), [`.github/workflows/play-store-promote.yml`](.github/workflows/play-store-promote.yml), and [`.github/workflows/android-build-and-release.yml`](.github/workflows/android-build-and-release.yml) run 40-char SHA-pinned actions (`actions/checkout@v7`, `actions/setup-python@v7`, `actions/setup-java@v6.3.0`, `actions/cache@v6.1.0`, `actions/upload-artifact@v7`) with `0` deprecation warnings.
- **Empirical `compileSdk = 36.1` Compatibility Boundaries (Waves 1–3.5 Complete):**
  - `androidx.core:core-ktx:1.19.0+`, `androidx.lifecycle:*:2.11.0+`, and `androidx.compose:compose-bom:2026.08.00+` (`ui-android:1.12.0+`) require `compileSdk >= 37` (`checkDebugAarMetadata` fails against `compileSdk = 36.1`). Further bumps to those three libraries belong in **Wave 4 (`compileSdk = 37` / Android 17)** once Robolectric ships GA SDK 37 support.
  - `AGP 9.5.3` bundles `org.jetbrains.kotlin:kotlin-gradle-plugin:2.2.10` directly, so `org.jetbrains.kotlin.plugin.compose` remains pinned at `2.2.10` to stay ABI-matched with AGP's built-in Kotlin compiler.

---

## 2. Full Version Delta Matrix

All upgrades stay strictly inside the existing permissive Apache-2.0 / MIT dependency groups and Gradle plugin IDs enforced by [`LICENSE_GOVERNANCE.md`](LICENSE_GOVERNANCE.md) and [`LicenseAndBrandGovernanceTest.kt`](app/src/test/java/org/suppressingfire/wemi/LicenseAndBrandGovernanceTest.kt).

| Wave | Component / Artifact | File | Previous | Current / Target | Status | Key Compatibility Notes |
| :---: | :--- | :--- | :---: | :---: | :---: | :--- |
| **1** | `androidx.core:core-ktx` | `libs.versions.toml` | `1.18.0` | **`1.18.0`** *(capped)* | **Capped (`SDK 36.1`)** | `1.19.0+` require `compileSdk >= 37` (`checkDebugAarMetadata`). Queued for Wave 4 (`compileSdk = 37`). |
| **1** | `androidx.room:room-{runtime,ktx,compiler}` | `libs.versions.toml` | `2.7.0` | **`2.8.5`** | **Landed (Wave 1)** | Grouped under `room`; verified on Room v6 (`MIGRATION_5_6`) and Room v7 (`MIGRATION_6_7`). |
| **1** | `org.jetbrains.kotlinx:kotlinx-coroutines-{android,core,test}` | `libs.versions.toml` | `1.10.2` | **`1.11.0`** | **Landed (Wave 1)** | Grouped under `kotlinxCoroutines`; verified `Semaphore(3)` concurrency, `Dispatchers.IO`, and `runTest`. |
| **1** | `androidx.test:core` & `androidx.test:runner` | `libs.versions.toml` | `1.6.1` / `1.6.2` | **`1.7.0` / `1.7.0`** | **Landed (Wave 1)** | Verified Robolectric & Compose test runner stability. |
| **1** | `org.robolectric:robolectric` | `libs.versions.toml` | `4.16.1` | **`4.18.1`** | **Landed (Wave 1)** | Latest GA release (`4.19` still pre-release); verified `@Config(sdk = [36])` with standard Maven Central default and optional GCS mirror probe. |
| **2** | `androidx.compose:compose-bom` | `libs.versions.toml` | `2024.09.00` | **`2026.06.01`** *(UI `1.11.4`, M3 `1.4.0`)* | **Landed (Wave 2)** | Highest `compileSdk = 36.1` BOM (`2026.08.00+` requires `minCompileSdk = 37`). `UX_CO_REVIEW_APPROVED` by `ux_and_cuj`. |
| **3.5** | `androidx.activity:activity-compose` | `libs.versions.toml` | `1.13.0` | **`1.13.1`** | **Landed (Wave 3.5)** | Highest GA `compileSdk = 36.1` release (`minCompileSdk = 36`); verified `enableEdgeToEdge()`, `BackHandler`, and Phone/TV/ChromeOS routing. |
| **2** | `androidx.lifecycle:lifecycle-{runtime-ktx,viewmodel-compose,runtime-compose}` | `libs.versions.toml` | `2.8.7` → `2.9.2` | **`2.10.0`** | **Landed (Wave 2)** | Grouped under `lifecycle`; paired cleanly with Compose BOM `2026.06.01` (`2.11.x` requires `compileSdk >= 37`). |
| **3.5** | `com.google.devtools.ksp` (`googleDevtoolsKsp`) | `libs.versions.toml` | `2.3.14` | **`2.3.16`** | **Landed (Wave 3.5)** | Latest GA KSP2 patch compatible with Kotlin `2.2.10`; clean Room v7 KSP2 codegen. |
| **3** | `org.jetbrains.kotlin.plugin.compose` (`kotlin`) | `libs.versions.toml` | `2.2.10` | **`2.2.10`** *(AGP-matched)* | **Matched (Wave 3)** | Aligned with AGP `9.5.3`'s built-in `org.jetbrains.kotlin:kotlin-gradle-plugin:2.2.10`. |
| **3** | `com.android.application` (`agp`) | `libs.versions.toml` | `9.1.1` | **`9.5.3`** | **Landed (Wave 3)** | Latest GA AGP (`9.6.0` still pre-release); verified pure Kotlin/DEX bundle and R8 release `.aab`. |
| **3.5** | Gradle Wrapper (`distributionUrl` + `distributionSha256Sum`) | `gradle-wrapper.properties` | `9.9.3` | **`9.9.4`** | **Landed (Wave 3.5)** | Verified SHA-256 `b2e9488498a2495d12f499d55c9a16fc48b1961ef051d384e13276e333de9f9b`; `SecurityAndPrivacyHardeningTest` passing. |
| **3.5** | GitHub Actions (`setup-java`, `cache`) & `requirements-play.txt` | `.github/workflows/*.yml`, `scripts/requirements-play.txt` | `v5` / `cryptography 50.0.2` | **`v6.3.0` / `v6.1.0`** & **`cryptography 51.0.1`**, **`google-auth 2.63.7`**, **`idna 3.22`**, **`urllib3 2.8.1`** | **Landed (Wave 3.5)** | 40-char SHA-pinned workflow updates + `--require-hashes` verified PyPI lockfile refresh (11 allowlisted packages intact). |

---

## 3. Phased Execution & Rollback Strategy

Each wave landed as an isolated commit so any regression can be pinpointed and rolled back cleanly without reverting unrelated upgrades:

### Wave 1 — Low-Risk AndroidX, Room, Coroutines & Test Harness *(Complete — `3378648`)*
1. Updated `lifecycle*` (`2.8.7` → `2.9.2`), `room*` (`2.7.0` → `2.8.5`), `kotlinxCoroutines*` (`1.10.2` → `1.11.0`), `androidx.test` (`1.6.1`/`1.6.2` → `1.7.0`), and `robolectric` (`4.16.1` → `4.18.1`) in [`gradle/libs.versions.toml`](gradle/libs.versions.toml), keeping `coreKtx = "1.18.0"` (`compileSdk 36.1` max) and `googleDevtoolsKsp = "2.3.5"`.
2. Verified `sh gradlew testDebugUnitTest --rerun-tasks` (`127/127` passing across `25` suites at landing), `sh gradlew lintDebug assembleDebug` (`0` errors, `0` code/API deprecation warnings), `0` `.so`/`.ttf`/`.otf` binaries in `app-debug.apk`, and `23/23` Python tests (`-W default`).

### Wave 2 — Jetpack Compose BOM, `activity-compose` & `lifecycle 2.10.0` *(Complete — `871c0b1`, `UX_CO_REVIEW_APPROVED`)*
1. Updated `composeBom` (`2024.09.00` → **`2026.06.01`**, resolving Compose UI `1.11.4` and Material 3 `1.4.0`), `activityCompose` (`1.10.1` → **`1.13.0`**), and `lifecycle*` (`2.9.2` → **`2.10.0`**) in [`gradle/libs.versions.toml`](gradle/libs.versions.toml) — the highest versions compatible with `compileSdk = 36.1` (`compose-bom:2026.08.00+` requires `minCompileSdk = 37`).
2. Verified `0` production Kotlin/Compose compiler warnings across all `104` production `.kt` files, `161/161` Kotlin tests across `31` suites, `0` `lintDebug` errors, `0` `.so`/`.ttf`/`.otf` in `app-debug.apk`, `41/41` Python tests, **`UX_CO_REVIEW_APPROVED`** by `ux_and_cuj`, and GitHub Actions `android-build-and-release.yml` (`action=build-and-verify`, run `46301016346`) signed `.aab` validation.

### Wave 3 — Gradle Wrapper, AGP & KSP Toolchain *(Complete — `f7a2a08`)*
1. Updated [`gradle/wrapper/gradle-wrapper.properties`](gradle/wrapper/gradle-wrapper.properties) to **`Gradle 9.9.3`** (`distributionSha256Sum=4f2135b741f272acc88c168a52202a0a63fceee0cd61ee753da79694cd2b1e4b`) and [`gradle/libs.versions.toml`](gradle/libs.versions.toml) to **`AGP 9.5.3`** and **`KSP 2.3.14`** (keeping `kotlin = 2.2.10` matched to AGP `9.5.3`'s bundled `kotlin-gradle-plugin:2.2.10`).
2. Verified `161/161` Kotlin tests across `31` suites, `0` production compiler warnings, `0` KSP2 headless `AWT-EventQueue` NPEs, `0` `lintDebug` errors, `0` `.so`/`.ttf`/`.otf` in `app-debug.apk`, `41/41` Python tests, and GitHub Actions `android-build-and-release.yml` (`action=build-and-verify`) signed R8 `.aab` build.

### Wave 3.5 — GA Patch Upgrades, CI Action Pins & Maven Central Fallback *(Complete — `2026-12-28`)*
1. Updated [`gradle/wrapper/gradle-wrapper.properties`](gradle/wrapper/gradle-wrapper.properties) to **`Gradle 9.9.4`** (`distributionSha256Sum=b2e9488498a2495d12f499d55c9a16fc48b1961ef051d384e13276e333de9f9b`), [`gradle/libs.versions.toml`](gradle/libs.versions.toml) to **`KSP 2.3.16`** and **`activity-compose 1.13.1`** (consolidating `lifecycle`, `room`, and `kotlinxCoroutines` version keys), CI workflows to **`actions/setup-java@v6.3.0`** and **`actions/cache@v6.1.0`**, and [`scripts/requirements-play.txt`](scripts/requirements-play.txt) to `cryptography==51.0.1`, `google-auth==2.63.7`, `idna==3.22`, and `urllib3==2.8.1`.
2. Hardened [`scripts/setup_dev_env.sh`](scripts/setup_dev_env.sh) and [`app/build.gradle.kts`](app/build.gradle.kts) so GCS Maven Central mirroring is probed before enabling (`WEMI_USE_GCS_MAVEN_MIRROR=auto|0|1`), cleanly falling back to standard `repo.maven.apache.org` in egress-restricted cloud sandboxes.

### Wave 4 (Planned) — `compileSdk = 37` (Android 17) & Next AndroidX/Compose Bumps
1. `platforms;android-37.0`..`37.2` and `build-tools;37.0.0` are now published in the Android SDK repository; upgrading `compileSdk` to `37` unlocks `androidx.core:core-ktx:1.20+`, `androidx.lifecycle:*:2.11+`, and `androidx.compose:compose-bom:2026.12+`.
2. Execute Wave 4 as a dedicated isolated upgrade once Robolectric ships GA SDK 37 support (currently pre-release), updating `scripts/setup_dev_env.sh` SDK cache labels and co-reviewing with `ux_and_cuj` before raising `targetSdk = 37` when Google Play mandates API 37.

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
- **Release Signing Hygiene:** Keep `release` `signingConfigs` in [`app/build.gradle.kts`](app/build.gradle.kts) aligned with [`.github/workflows/android-build-and-release.yml`](.github/workflows/android-build-and-release.yml) and never commit `.jks` or `.keystore` files to Git.
- **Zero File Bloat:** Keep all `.kt` files `< 500` lines.

---

## 5. Historical Review & Decision Log

- **Historical AI Studio Review (`2026-11-22 01:08 PST`, retired `ai_studio_ux_cuj`):** Approved Wave 1 within the legacy AI Studio `Gradle 9.3.1` / `AGP 9.1.1` / `Kotlin 2.2.10` / `compileSdk = 36.1` ceiling (`restricted_check`: `13/13 allowed: true`) and flagged the container's hardcoded `Gradle 9.3.1` ceiling as the blocker for Wave 3.
- **Wave 1 Landed (`2026-11-22 07:26 PST`, `code_quality_and_testing`, `3378648`):** Upgraded `lifecycle` (`2.8.7` → `2.9.2`; `2.10.0` queued for Wave 2, `2.11.x` requires `compileSdk 37`), `room` (`2.7.0` → `2.8.5`), `kotlinx-coroutines` (`1.10.2` → `1.11.0`), `androidx.test:core`/`runner` (`1.6.1`/`1.6.2` → `1.7.0`), and `robolectric` (`4.16.1` → `4.18.1`), keeping `core-ktx = 1.18.0` and `ksp = 2.3.5`. Verified `127/127` Kotlin tests (`25` suites), `0` lint errors, and `0` `.so`/`.ttf`/`.otf` in `app-debug.apk`.
- **Wave 1 Historical AI Studio Verification (`2026-11-22 08:05 PST`, retired `ai_studio_ux_cuj`):** Verified `3378648` green in Google AI Studio prior to `v35.0`.
- **AI Studio Retirement & Ceiling Lifted (`2026-11-29 PST`, `antigravity_general`, `2689503`):** Google AI Studio retired from the project after GitHub Actions signed release build, Play `internal` upload (`android-build-and-release.yml`, run `46275829888`), and Closed testing promotion (`play-store-promote.yml`, run `46282424962`) were verified live end-to-end on `v38.1` (`versionCode = 39`), followed by the full 7-agent swarm release `v39.0` (`versionCode = 40`, upload run `46294967470`, promotion run `46296105500`).
- **Wave 2 Landed & Co-Reviewed (`2026-11-29 11:24 PST`, `code_quality_and_testing` + `ux_and_cuj`, `871c0b1`):** Upgraded `composeBom` (`2024.09.00` → `2026.06.01`, Compose UI `1.11.4` / Material 3 `1.4.0`), `activityCompose` (`1.10.1` → `1.13.0`), and `lifecycle*` (`2.9.2` → `2.10.0`) — highest versions compatible with `compileSdk = 36.1` (`2026.08.00+` requires `minCompileSdk = 37`). Verified `0` production compiler warnings, `161/161` Kotlin tests across `31` suites, `0` `lintDebug` errors, `0` `.so`/`.ttf`/`.otf` in `app-debug.apk`, `41/41` Python tests, **`UX_CO_REVIEW_APPROVED`** by `ux_and_cuj`, and green GitHub Actions signed `.aab` run `46301016346`.
- **Wave 3 Landed (`2026-11-29 11:42 PST`, `code_quality_and_testing`, `f7a2a08`):** Upgraded Gradle Wrapper (`9.3.1` → `9.9.3`, SHA-256 `4f2135b7...`), AGP (`9.1.1` → `9.5.3`, keeping `kotlin = 2.2.10` aligned with AGP's bundled `kotlin-gradle-plugin:2.2.10`), and KSP (`2.3.5` → `2.3.14`, resolving KSP2's headless `AWT-EventQueue` NPE). Verified `161/161` Kotlin tests across `31` suites, `0` production compiler warnings, `0` KSP2 headless AWT NPEs, `0` `lintDebug` errors, `0` `.so`/`.ttf`/`.otf` in `app-debug.apk`, `41/41` Python tests, and GitHub Actions signed `.aab` upload for `v40.0` (`versionCode = 41`).
- **Post-Wave 3 CI, Build Cleanup & `junit4.v2` Test Modernization (`2026-11-29 17:58 PST`, `code_quality_and_testing` + `license_governance`, `71f69e1` & `d38cf0d`):** Retired leftover AI Studio build/resource/script boilerplate, added read-only 40-char SHA-pinned [`.github/workflows/android-ci.yml`](.github/workflows/android-ci.yml) for code pushes and PRs, migrated all `15` Compose UI/E2E test suites to `androidx.compose.ui.test.junit4.v2.*` (`StandardTestDispatcher`) for `0` production and `0` test compiler warnings under Compose BOM `2026.06.01`, and outlined **Wave 4 (`compileSdk = 37`)** for `v41.0` (`versionCode = 42`).
