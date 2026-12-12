# WeMi Light Control — 7-Agent / 8-Stage Autonomous Release Process (`RELEASE_PROCESS.md`)

This document defines the **7-Agent / 8-Stage Autonomous Release Review & Play Store Promotion Process** for **WeMi Light Control** (`org.suppressingfire.wemi` / `com.aistudio.wemiswitch.kxpqzr`).

All seven specialized Antigravity roles coordinate cleanly via [`RELEASE_SIGN_OFF.md`](RELEASE_SIGN_OFF.md) (archived pre-`v40.0` history in [`RELEASE_SIGN_OFF_ARCHIVE.md`](RELEASE_SIGN_OFF_ARCHIVE.md)) and the three 40-char SHA-pinned GitHub Actions workflows:
- [`.github/workflows/android-ci.yml`](.github/workflows/android-ci.yml) — fast repo hygiene, Python tests, Play asset validation, Markdown link & commit-message checks on all pushes/PRs, plus cached Kotlin tests, `lintDebug`, and debug APK build on code/workflow changes.
- [`.github/workflows/android-build-and-release.yml`](.github/workflows/android-build-and-release.yml) — builds, signs, verifies, and uploads the pure-Kotlin `.aab` to Google Play **Internal testing** (`contents: read` least privilege; 90-day R8 `mapping.txt` artifact retention).
- [`.github/workflows/play-store-promote.yml`](.github/workflows/play-store-promote.yml) — triggered automatically via `workflow_run` when `Build & Release Android App` succeeds: promotes `internal` → **Closed testing (`alpha`)**, records `RELEASE_SIGN_OFF.md`, tags `v<X.0>` and publishes a GitHub Release (attaching R8 `mapping.txt`), and waits in GitHub Actions (`post-rollout-sync`) until Google Play publishes the release before syncing `play_store_assets/` at zero Antigravity LLM quota cost.

---

## 1. Execution Modes: Parallel Native Antigravity (Default) vs. Serial Fallback

Now that all 7 roles run natively on Antigravity:

- **Default Mode (Recommended) — Single-Coordinator Parallel Fan-Out (`/swarm` or `invoke_subagent`)**:
  1. Stage 1 (`ux_and_cuj`) bumps `versionCode`/`versionName`, updates UX/release notes/Play screenshots, verifies the build & hygiene gate, and runs `./scripts/advance_release_turn.sh initiate "<summary>"`.
  2. The coordinator spawns **Stages 2–6 specialist audits in parallel** (`discovery_and_grouping`, `telemetry_and_debugging`, `security_and_privacy`, `code_quality_and_testing`, `license_governance`) against the same candidate commit SHA.
     - **If all 5 audits pass with zero code fixes**: Record all 5 sign-offs atomically in a single clean commit via `./scripts/advance_release_turn.sh record_parallel_reviews --reviews-file - --verified "<checks>"` (automatically advancing to `AWAITING_FINAL_CONCLUSION` / `ux_and_cuj`).
     - **If a specialist finds a domain bug or doc drift**: Land that scoped fix commit cleanly, re-run the affected verification gate, and then record the final sign-offs.
  3. **Single-Source Version Policy (Zero Stamp Churn)**: [`app/build.gradle.kts`](app/build.gradle.kts) (plus [`ReleaseHistoryCatalog.kt`](app/src/main/java/org/suppressingfire/wemi/ui/components/ReleaseHistoryCatalog.kt) and release notes) is the sole source of truth for `versionName`/`versionCode`. Specialists only commit doc/skill updates when their domain's behavior, architecture, or invariants actually change — **not** solely to bump version/test-count stamps or append redundant "zero-findings" rows to [`IMPLEMENTED.md`](IMPLEMENTED.md) (which records actual changes only; audit sign-offs belong in [`RELEASE_SIGN_OFF.md`](RELEASE_SIGN_OFF.md)).
  4. Stage 7 (`ux_and_cuj`) concludes (`./scripts/advance_release_turn.sh conclude`) and dispatches **one** command: `gh workflow run android-build-and-release.yml --ref main -f action=upload-to-play -f track=internal`. GitHub Actions automatically chains Stage 8 (`workflow_run` → `play-store-promote.yml`) through promotion, Git tagging/Release, Play publish wait, and decoupled `sync-assets`. Once `play-store-promote.yml` completes, send the mandatory `[Antigravity Agent]` release completion email to `suppressingfire@gmail.com` via `gmail mutate send --md` (format in [`wemi-app-promoter/SKILL.md`](.agents/skills/wemi-app-promoter/SKILL.md)).

- **Legacy Serial Fallback (`scripts/await_release_turn.sh`)**:
  - Still supported if running separate specialist conversations sequentially. `./scripts/advance_release_turn.sh sign_off <role>` enforces `RELEASE_STATUS == IN_REVIEW`, `CURRENT_TURN == <role>` (unless `--parallel`), and a clean working tree (unless `--allow-dirty` / `--no-push`).
  - Never arm `await_release_turn.sh` between releases (`APPROVED_FOR_PLAY_STORE`, `PROMOTED_TO_*`, `CURRENT_TURN: NONE`), after signing off, or for `app_promoter`.

---

## 2. Participating Agents & 8-Stage Release Pipeline

```
  ┌──────────────────────────────────────────────────────────────────────────────────────────────────────────┐
  │                                          GITHUB (origin/main)                                            │
  │            Synchronized via RELEASE_SIGN_OFF.md + SHA-Pinned GitHub Actions (workflow_run)               │
  └──────────────────────────────────────────────────────────────────────────────────────────────────────────┘
                                                      │
                            STAGE 1: ux_and_cuj (Initiate & Stage 1 UX Audit)
                                                      │
               ┌──────────────────┬───────────────────┼───────────────────┬──────────────────┐
               ▼                  ▼                   ▼                   ▼                  ▼
        ┌────────────┐     ┌────────────┐      ┌────────────┐      ┌────────────┐     ┌────────────┐
        │  STAGE 2   │     │  STAGE 3   │      │  STAGE 4   │      │  STAGE 5   │     │  STAGE 6   │
        │ Discovery  │     │ Telemetry  │      │ Security & │      │  Quality   │     │ License &  │
        │ & Grouping │     │ & DocAudit │      │  Privacy   │      │ & E2E Test │     │ Brand Gov. │
        └─────┬──────┘     └─────┬──────┘      └─────┬──────┘      └─────┬──────┘     └─────┬──────┘
              └──────────────────┴───────────────────┼───────────────────┴──────────────────┘
                                                     ▼  (Parallel fan-in or serial ring)
                                      STAGE 7: ux_and_cuj Concludes
                                         (APPROVED_FOR_PLAY_STORE)
                                                     │
             gh workflow run android-build-and-release.yml -f action=upload-to-play -f track=internal
                                                     ▼ (automatic workflow_run chain)
                       ┌──────────────────────────────────────────────────────────┐
                       │                 STAGE 8 (GitHub Actions)                 │
                       │  1. play-store: auto-promote internal -> alpha           │
                       │  2. record-sign-off: RELEASE_SIGN_OFF + vX.0 tag/Release │
                       │  3. post-rollout-sync: wait PUBLISHED -> sync/diff PNGs  │
                       │  4. Release email: gmail mutate send -> suppressingfire  │
                       └──────────────────────────────────────────────────────────┘
```

| Stage | Role ID | Agent Name | Release Review / Promotion Mandate & Verification Gate | Exclusively Owned Files |
| :---: | :--- | :--- | :--- | :--- |
| **Stage 1 (Initiate)** | `ux_and_cuj` | **Antigravity UX & CUJ Agent** *(Initiator & Finalizer)* | 1. Verifies `applicationId = "com.aistudio.wemiswitch.kxpqzr"`, `namespace = "org.suppressingfire.wemi"`, incremented `versionCode`/`versionName` in [`app/build.gradle.kts`](app/build.gradle.kts), and matching top entry in [`ReleaseHistoryCatalog.kt`](app/src/main/java/org/suppressingfire/wemi/ui/components/ReleaseHistoryCatalog.kt).<br>2. **Obsolete UI & UX Cleanup Audit** across phone, tablet, dialog, drawer, widget, and Android TV screens plus all 5 Compose Layout Invariants, 48dp+ touch targets, TalkBack, and Back navigation against [`UX_DESIGN.md`](UX_DESIGN.md) & [`UX_DESIGN_AND_EXPERIENCE.md`](UX_DESIGN_AND_EXPERIENCE.md).<br>3. Finalizes user-facing release notes in [`docs/user-guide/release-notes.md`](docs/user-guide/release-notes.md), [`play_store_assets/RELEASE_NOTES.txt`](play_store_assets/RELEASE_NOTES.txt) (`<= 500` chars), and [`play_store_assets/STORE_LISTING.md`](play_store_assets/STORE_LISTING.md); regenerates Play graphics via `java scripts/GeneratePlayStoreAssets.java` when visuals changed.<br>4. Runs `./gradlew testDebugUnitTest --rerun lintDebug assembleDebug`, `PYTHONDONTWRITEBYTECODE=1 python3 -W default scripts/sync_play_assets.py validate-local`, and `PYTHONDONTWRITEBYTECODE=1 python3 -W default scripts/check_repo_hygiene.py`.<br>5. Runs `./scripts/advance_release_turn.sh initiate "<summary>"`. | [`UX_DESIGN.md`](UX_DESIGN.md), [`UX_DESIGN_AND_EXPERIENCE.md`](UX_DESIGN_AND_EXPERIENCE.md), [`.agents/skills/wemi-ux-design-and-experience/SKILL.md`](.agents/skills/wemi-ux-design-and-experience/SKILL.md) |
| **Stage 2 (Review 1)** | `discovery_and_grouping` | **Antigravity Device Discovery & Room Grouping Agent** | 1. Audits changes since the previous release tag (`git diff v<prev>..HEAD`) across SSDP/unicast discovery, mesh reconnect, 3-tier identity matching, room inference & migration, soft-AP SSID shielding, Household Config Sync dedup/LAN pairing, and Step 2 on-device hardware rules safety/schema guards against [`DISCOVERY_AND_ROOM_GROUPING.md`](DISCOVERY_AND_ROOM_GROUPING.md).<br>2. Runs discovery, room-grouping, startup-reconnect, ChromeOS, hardware-rules & household-sync suites (`./gradlew testDebugUnitTest --tests org.suppressingfire.wemi.ExampleUnitTest --tests org.suppressingfire.wemi.SkuAndCryptoTest --tests org.suppressingfire.wemi.SoapAndSelfHealingTest --tests org.suppressingfire.wemi.RepositorySelfHealingTest --tests org.suppressingfire.wemi.DiscoveryAndGroupingIntegrationTest --tests org.suppressingfire.wemi.StartupReconnectResilienceTest --tests org.suppressingfire.wemi.ChromeOsArcVmDiscoveryTest --tests org.suppressingfire.wemi.HardwareRulesTest --tests org.suppressingfire.wemi.HardwareRulesMutationTest --tests org.suppressingfire.wemi.HardwareRulesE2ETest --tests org.suppressingfire.wemi.HouseholdSyncTest --tests org.suppressingfire.wemi.HouseholdSyncE2ETest`). | [`DISCOVERY_AND_ROOM_GROUPING.md`](DISCOVERY_AND_ROOM_GROUPING.md), [`.agents/skills/wemi-discovery-and-room-grouping/SKILL.md`](.agents/skills/wemi-discovery-and-room-grouping/SKILL.md) |
| **Stage 3 (Review 2)** | `telemetry_and_debugging` | **Antigravity Telemetry & Debugging Agent** | 1. Audits `10.22.22.1` provisioning diagnostics, default 5-section redaction (`TelemetryRedactor`), zero Wi-Fi password leakage, non-clipboard Save/Share & `EXTRA_IS_SENSITIVE` Copy, cloud-backup exclusions, reset erasure, and inline diagnostics drawer against [`DEBUGGING_AND_SUPPORT.md`](DEBUGGING_AND_SUPPORT.md).<br>2. Executes [`wemi-doc-audit-and-review`](.agents/skills/wemi-doc-audit-and-review/SKILL.md) for behavioral/copy accuracy in user guides & Play policy docs (link integrity is also enforced automatically by `scripts/check_repo_hygiene.py`).<br>3. Runs `./gradlew testDebugUnitTest --tests org.suppressingfire.wemi.GenaProvisioningAndRulesTest --tests org.suppressingfire.wemi.ProvisioningAndGenaCujE2ETest --tests org.suppressingfire.wemi.TelemetryDiagnosticsTest --tests org.suppressingfire.wemi.SecurityAndPrivacyHardeningTest --tests org.suppressingfire.wemi.LicenseAndBrandGovernanceTest` and `PYTHONDONTWRITEBYTECODE=1 python3 -W default scripts/sync_play_assets.py validate-local`. | [`DEBUGGING_AND_SUPPORT.md`](DEBUGGING_AND_SUPPORT.md), [`docs/user-guide/telemetry-and-troubleshooting.md`](docs/user-guide/telemetry-and-troubleshooting.md), [`.agents/skills/wemi-device-telemetry-debug/SKILL.md`](.agents/skills/wemi-device-telemetry-debug/SKILL.md), [`.agents/skills/wemi-doc-audit-and-review/SKILL.md`](.agents/skills/wemi-doc-audit-and-review/SKILL.md) |
| **Stage 4 (Review 3)** | `security_and_privacy` | **Antigravity Security & Privacy Agent** | 1. Audits manifest permissions, non-exported widget IPC, local-LAN SSRF/CRLF/DoS/GENA spoofing & Household Sync SPAKE2/AES-GCM bounds, untrusted XML/ZIP/JSON/SQLite `rules.db` parsing, Wi-Fi credential lifecycle, zero production `android.util.Log`, backup/Data-Safety/Privacy-Policy parity, and SHA-pinned CI/CD supply-chain hygiene against [`SECURITY_AND_PRIVACY.md`](SECURITY_AND_PRIVACY.md).<br>2. Runs Stage 4 Kotlin security/crypto/transport/rules/widget/telemetry/governance suites and `PYTHONDONTWRITEBYTECODE=1 python3 -W default -m unittest discover -s scripts -p "test_*.py" -v`. | [`SECURITY_AND_PRIVACY.md`](SECURITY_AND_PRIVACY.md), [`.agents/skills/wemi-security-and-privacy/SKILL.md`](.agents/skills/wemi-security-and-privacy/SKILL.md) |
| **Stage 5 (Review 4)** | `code_quality_and_testing` | **Antigravity Code Quality & End-to-End Testing Agent** | 1. Audits human readability, single-responsibility modularity (`< 500` lines enforced automatically by `ExampleUnitTest.kt` & `scripts/check_repo_hygiene.py`), Wi-Fi socket binding, coroutine/GENA/SQLite lifecycle cleanup, zero production & test compiler warnings, and `100755` executable script modes.<br>2. Executes the full mandatory gate: `./gradlew testDebugUnitTest --rerun lintDebug assembleDebug` and `PYTHONDONTWRITEBYTECODE=1 python3 -W default scripts/check_repo_hygiene.py`. | [`.agents/skills/android-code-modularization/SKILL.md`](.agents/skills/android-code-modularization/SKILL.md), [`.agents/skills/android-e2e-testing/SKILL.md`](.agents/skills/android-e2e-testing/SKILL.md) |
| **Stage 6 (Review 5)** | `license_governance` | **Antigravity License & Brand Governance Agent** | 1. Audits root [`LICENSE`](LICENSE) (MIT) parity with `MoreScreen.kt`, permissive-only dependency allowlists (`gradle/libs.versions.toml`, `app/build.gradle.kts`, `scripts/requirements-play.txt`), `org.suppressingfire.wemi` package hygiene, and `"WeMo"` trademark boundaries against [`LICENSE_GOVERNANCE.md`](LICENSE_GOVERNANCE.md).<br>2. Runs `./gradlew testDebugUnitTest --tests org.suppressingfire.wemi.LicenseAndBrandGovernanceTest`. | [`LICENSE_GOVERNANCE.md`](LICENSE_GOVERNANCE.md), [`.agents/skills/wemi-license-governance/SKILL.md`](.agents/skills/wemi-license-governance/SKILL.md), [`LicenseAndBrandGovernanceTest.kt`](app/src/test/java/org/suppressingfire/wemi/LicenseAndBrandGovernanceTest.kt) |
| **Stage 7 (Conclude)** | `ux_and_cuj` | **Antigravity UX & CUJ Agent** *(Finalizer)* | 1. Confirms all 6 review stages are `SIGNED_OFF` in [`RELEASE_SIGN_OFF.md`](RELEASE_SIGN_OFF.md) and release notes include any fixes landed during Stages 2–6.<br>2. Runs final `./gradlew testDebugUnitTest --rerun lintDebug assembleDebug` and `./scripts/advance_release_turn.sh conclude "<summary>"` (`RELEASE_STATUS: APPROVED_FOR_PLAY_STORE`, `CURRENT_TURN: NONE`).<br>3. Dispatches **one** GitHub Actions command: `gh workflow run android-build-and-release.yml --ref main -f action=upload-to-play -f track=internal`. Once that succeeds, Stage 8 runs automatically via `workflow_run`. | Final Release Conclusion & Single-Command Upload Dispatch |
| **Stage 8 (Promote, Asset Sync & Release Email)** | `app_promoter` | **Antigravity App Promoter Agent** *(GitHub Actions + Gmail)* | Runs automatically via `workflow_run` in [`.github/workflows/play-store-promote.yml`](.github/workflows/play-store-promote.yml) right after `Build & Release Android App` succeeds (zero Antigravity LLM quota cost):<br>1. **`play-store` job (`contents: read`)**: Validates `RELEASE_STATUS == APPROVED_FOR_PLAY_STORE` and promotes Play `internal` → Closed testing (`alpha`) with `RELEASE_NOTES.txt` fallback.<br>2. **`record-sign-off` job (`contents: write, actions: read`, zero Play secrets)**: Updates [`RELEASE_SIGN_OFF.md`](RELEASE_SIGN_OFF.md) (`PROMOTED_TO_CLOSED_TESTING`), creates & pushes Git tag `v<X.0>` on `FINAL_RELEASE_SHA`, and publishes a GitHub Release with release notes + R8 `mapping.txt`.<br>3. **`post-rollout-sync` job (`contents: read`, `timeout-minutes: 75`)**: Polls Google Play `release-status` inside GitHub Actions until `alpha` reaches `RELEASE_LIFECYCLE_STATE_PUBLISHED`, then idempotently runs `sync_play_assets.py sync-assets` → verifies `diff-assets` (`IN SYNC`) and post-sync publish status automatically.<br>4. **Mandatory Release Email (`gmail mutate send --md`)**: Once `play-store-promote.yml` finishes, sends the canonical `[Antigravity Agent]` completion email to `suppressingfire@gmail.com` per [`wemi-app-promoter/SKILL.md`](.agents/skills/wemi-app-promoter/SKILL.md). | [`.agents/skills/wemi-app-promoter/SKILL.md`](.agents/skills/wemi-app-promoter/SKILL.md), [`.github/workflows/play-store-promote.yml`](.github/workflows/play-store-promote.yml), [`.github/workflows/android-build-and-release.yml`](.github/workflows/android-build-and-release.yml), [`scripts/promote_play_release.py`](scripts/promote_play_release.py), [`scripts/upload_play_bundle.py`](scripts/upload_play_bundle.py), [`scripts/sync_play_assets.py`](scripts/sync_play_assets.py) |

---

## 3. State Header & Re-Review Rules (`RELEASE_SIGN_OFF.md`)

Valid values for `RELEASE_STATUS` in [`RELEASE_SIGN_OFF.md`](RELEASE_SIGN_OFF.md):
- `AWAITING_UX_INITIATION` — Waiting for `ux_and_cuj` to start Stage 1.
- `IN_REVIEW` — Stages 2–6 are actively under review (parallel fan-out or serial ring).
- `AWAITING_FINAL_CONCLUSION` — All 6 review roles have `SIGNED_OFF`; waiting for `ux_and_cuj` to conclude Stage 7.
- `APPROVED_FOR_PLAY_STORE` — Stage 7 concluded; ready for `android-build-and-release.yml` (`upload-to-play`) → automatic `workflow_run` Stage 8 promotion.
- `PROMOTED_TO_CLOSED_TESTING` — Stage 8 promoted `internal` → `alpha`, tagged `v<X.0>`, and closed the cycle.

### Handling Fixes & Re-Reviews
- **Scoped Domain Fixes**: Commit via `./.agents/skills/agent-commit-attribution/scripts/commit_as_agent.sh <role> ...`, re-run relevant tests (and Stage 5 full gate if code changed), and record the sign-off.
- **Cross-Cutting Re-Review (`request_rereview`, up to `MAX_ROUNDS = 3`)**: Run `./scripts/advance_release_turn.sh request_rereview <my_role> <target_role> "<reason>"` to increment `ROUND_NUMBER` and reset affected downstream sign-offs to `PENDING`.

---

## 4. Quick-Start Commands

### Coordinated Pure-Antigravity Release (Recommended)
```bash
# Stage 1 (ux_and_cuj): after UX audit, version bump, Play screenshots, and green build/hygiene gate
./scripts/advance_release_turn.sh initiate "<UX, accessibility, CUJ & release notes summary>"

# Stages 2-6 (parallel /swarm or invoke_subagent fan-out on the same SHA):
# Record all 5 passing domain audits atomically in one commit:
./scripts/advance_release_turn.sh record_parallel_reviews --reviews-file - --verified "166/166 Kotlin, 48/48 Python, lint & hygiene clean" <<'EOF'
{
  "discovery_and_grouping": "Audited discovery, reconnect, identity, room grouping, sync, and hardware rules with zero regressions.",
  "telemetry_and_debugging": "Audited diagnostics, default redaction, backup exclusions, reset erasure, and user guides with zero regressions.",
  "security_and_privacy": "Audited manifest permissions, widget IPC, LAN/SPAKE2 bounds, rules.db guards, and SHA-pinned CI with zero findings.",
  "code_quality_and_testing": "Audited modularity, lifecycle cleanup, executable scripts, zero warnings, lint, and full Kotlin/Python suites.",
  "license_governance": "Audited MIT license parity, permissive allowlists, package hygiene, and Play trademark boundaries with zero findings."
}
EOF

# Stage 7 (ux_and_cuj): conclude and dispatch signed internal upload (Stage 8 chains automatically via workflow_run!)
./scripts/advance_release_turn.sh conclude "<Final approval summary>"
gh workflow run android-build-and-release.yml --ref main -f action=upload-to-play -f track=internal

# Stage 8 completion (once play-store-promote.yml finishes — never via a shell polling loop):
# Send the mandatory [Antigravity Agent] completion email to suppressingfire@gmail.com via `gmail mutate send --md`
# (see .agents/skills/wemi-app-promoter/SKILL.md for the canonical subject and body template).
```

### Manual / On-Demand Play Store & Verification Workflows (`workflow_dispatch`)
- Validate Play assets & repo hygiene locally:
  ```bash
  PYTHONDONTWRITEBYTECODE=1 python3 -W default scripts/sync_play_assets.py validate-local
  PYTHONDONTWRITEBYTECODE=1 python3 -W default scripts/check_repo_hygiene.py
  ```
- Build & verify signed `.aab` without uploading: `gh workflow run android-build-and-release.yml --ref main -f action=build-and-verify`
- Inspect live Play tracks read-only: `gh workflow run play-store-promote.yml --ref main -f mode=list-tracks`
- Watch live Play rollout status inside GitHub Actions: `gh workflow run play-store-promote.yml --ref main -f mode=release-status -f to_track=alpha -f version_code=<vc> -f poll_attempts=10 -f poll_interval_sec=60`
- Compare repo `play_store_assets/` against Google Play read-only: `gh workflow run play-store-promote.yml --ref main -f mode=diff-assets`
- Wait for Play publish & sync assets automatically in CI: `gh workflow run play-store-promote.yml --ref main -f mode=wait-and-sync-assets -f to_track=alpha -f version_code=<vc>`
- Sync `play_store_assets/` immediately on demand: `gh workflow run play-store-promote.yml --ref main -f mode=sync-assets`
- Re-run guarded Stage 8 promotion manually: `gh workflow run play-store-promote.yml --ref main -f mode=auto-promote`
- Promote manually to any track (`alpha`, `beta`, `production`): `gh workflow run play-store-promote.yml --ref main -f mode=promote -f from_track=internal -f to_track=alpha`
