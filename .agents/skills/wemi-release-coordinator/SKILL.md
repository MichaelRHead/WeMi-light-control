---
name: wemi-release-coordinator
description: 7-agent / 8-stage release review and Play Store promotion coordinator via RELEASE_SIGN_OFF.md, parallel native Antigravity audits, and workflow_run CI chaining.
---

# WeMi 7-Agent / 8-Stage Autonomous Release Coordinator (`wemi-release-coordinator`)

Use this skill whenever preparing, reviewing, advancing, monitoring, or promoting a Google Play Store release in `MichaelRHead/WeMi-light-control`.

---

## 1. Execution Model: Parallel Native Antigravity (Default) + Automated CI Stage 8

Every Play Store release candidate passes 6 specialist reviews recorded in [`RELEASE_SIGN_OFF.md`](../../../RELEASE_SIGN_OFF.md) (pre-`v40.0` history archived in [`RELEASE_SIGN_OFF_ARCHIVE.md`](../../../RELEASE_SIGN_OFF_ARCHIVE.md)), followed by single-command Stage 7 upload and automatic `workflow_run` Stage 8 promotion + tagging + post-rollout asset sync:

1. **Stage 1 (Initiate) — `ux_and_cuj`**:
   - Run `./scripts/prepare_release.py status` (and `./scripts/prepare_release.py bump` to increment `versionCode`/`versionName` in `app/build.gradle.kts`, keeping `namespace = "org.suppressingfire.wemi"` intact), prepend the matching top entry in `ReleaseHistoryCatalog.kt`, perform the Stage 1 Obsolete UI & UX Cleanup Audit against `UX_DESIGN.md` & `UX_DESIGN_AND_EXPERIENCE.md`, update `docs/user-guide/release-notes.md`, `play_store_assets/RELEASE_NOTES.txt` (`<= 500` chars), and `play_store_assets/STORE_LISTING.md`, regenerate Play screenshots via `java scripts/GeneratePlayStoreAssets.java` when visuals changed, verify `./gradlew testDebugUnitTest --rerun lintDebug assembleDebug`, `PYTHONDONTWRITEBYTECODE=1 python3 -W default scripts/sync_play_assets.py validate-local`, and `PYTHONDONTWRITEBYTECODE=1 python3 -W default scripts/check_repo_hygiene.py`, and run `./scripts/advance_release_turn.sh initiate "<summary>"`.
2. **Stages 2–6 (Parallel Specialist Fan-Out — Preferred)**:
   - Launch **read-only** audits for all 5 specialists **in parallel** via `/swarm` or `invoke_subagent` against the same candidate commit (scoping diffs via `git diff v<prev>..HEAD` and inspecting Stage 1's verified JUnit XMLs, lint SARIF, merged manifest, and APK without concurrent `./gradlew` writes):
     - **Stage 2 (`discovery_and_grouping`)**: SSDP/unicast discovery, mesh reconnect, 3-tier identity, room grouping, soft-AP shielding, Household Sync dedup/pairing, and Step 2 hardware rules safety/schema guards + Stage 2 test suites.
     - **Stage 3 (`telemetry_and_debugging`)**: `10.22.22.1` diagnostics, 5-section default redaction, zero Wi-Fi password leakage, backup exclusions, reset erasure, and [`wemi-doc-audit-and-review`](../wemi-doc-audit-and-review/SKILL.md) behavioral/copy accuracy + Stage 3 tests.
     - **Stage 4 (`security_and_privacy`)**: Manifest permissions, non-exported widget IPC, LAN/SPAKE2 bounds, untrusted SQLite `rules.db` guards, credential lifecycle, Privacy Policy/Data Safety parity, and SHA-pinned CI supply chain + Stage 4 Kotlin & Python tests.
     - **Stage 5 (`code_quality_and_testing`)**: Modularity (`< 500L` enforced by `ExampleUnitTest.kt` & `scripts/check_repo_hygiene.py`), Wi-Fi socket binding, lifecycle cleanup, zero production & test warnings, `100755` executable scripts, and full `./gradlew testDebugUnitTest --rerun lintDebug assembleDebug`.
     - **Stage 6 (`license_governance`)**: MIT `LICENSE` ↔ `MoreScreen.kt` parity, permissive dependency allowlists (`gradle/libs.versions.toml`, `scripts/requirements-play.txt`), `org.suppressingfire.wemi` hygiene, and `"WeMo"` trademark boundaries + `LicenseAndBrandGovernanceTest`.
   - **Single-Source Version Policy**: Do **not** commit boilerplate version/test-count stamp updates to specialist specs/skills or append zero-findings audit entries to `IMPLEMENTED.md` when a domain had no behavioral changes.
   - **Atomic Ledger Recording**: Once all 5 parallel audits pass, record all 5 sign-offs in one commit:
     ```bash
     ./scripts/advance_release_turn.sh record_parallel_reviews --reviews-file - --verified "166/166 Kotlin, Python, lint & hygiene clean" <<'EOF'
     {
       "discovery_and_grouping": "<concise Stage 2 summary>",
       "telemetry_and_debugging": "<concise Stage 3 summary>",
       "security_and_privacy": "<concise Stage 4 summary>",
       "code_quality_and_testing": "<concise Stage 5 summary>",
       "license_governance": "<concise Stage 6 summary>"
     }
     EOF
     ```
     *(If any specialist finds a bug, land the fix commit first, re-run verification, then record sign-offs.)*
3. **Stage 7 (Conclude & Single-Command Upload) — `ux_and_cuj`**:
   - Confirm all 6 stages are `SIGNED_OFF`, run final `./gradlew testDebugUnitTest --rerun lintDebug assembleDebug` if code changed during Stages 2–6, run `./scripts/advance_release_turn.sh conclude "<summary>"`, and dispatch **one** GitHub Actions upload:
     ```bash
     gh workflow run android-build-and-release.yml --ref main -f action=upload-to-play -f track=internal
     ```
4. **Stage 8 (Automated CI Promotion + Mandatory Release Email) — `app_promoter` ([`wemi-app-promoter`](../wemi-app-promoter/SKILL.md))**:
   - Triggered automatically when `Build & Release Android App` succeeds (`workflow_run` in `.github/workflows/play-store-promote.yml`) with zero Antigravity polling:
     1. `play-store`: promotes `internal` → `alpha` (Closed testing).
     2. `record-sign-off`: updates `RELEASE_SIGN_OFF.md` (`PROMOTED_TO_CLOSED_TESTING`), pushes Git tag `v<X.0>`, and publishes a GitHub Release attaching R8 `mapping.txt`.
     3. `post-rollout-sync`: waits inside GitHub Actions for `RELEASE_LIFECYCLE_STATE_PUBLISHED`, runs idempotent `sync-assets`, verifies `diff-assets`, and confirms post-sync publish status.
     4. **Mandatory Release Email (`gmail mutate send --md`)**: Once `play-store-promote.yml` completes (checked via follow-up or `/schedule`, never a shell polling loop), send the `[Antigravity Agent] WeMi Light Control v<X.0> (build <vc>) Published on Google Play Closed Testing` notification email to `suppressingfire@gmail.com` using the exact format in [`wemi-app-promoter`](../wemi-app-promoter/SKILL.md).

---

## 2. Legacy Serial Multi-Conversation Fallback & Quota Guard

Only use [`scripts/await_release_turn.sh`](../../../scripts/await_release_turn.sh) if manually running separate specialist conversations sequentially:
1. Arm `./scripts/await_release_turn.sh <your_role> 15 510` (`WaitMsBeforeAsync: 5000`) **only** when `RELEASE_STATUS: IN_REVIEW` and your stage is `PENDING` — never between releases, never after `SIGNED_OFF`, and never for `app_promoter`.
2. `./scripts/advance_release_turn.sh sign_off <your_role> "<summary>"` enforces `RELEASE_STATUS == IN_REVIEW`, `CURRENT_TURN == <your_role>` (unless `--parallel`), and a clean working tree (unless `--allow-dirty`).
3. Honor `[QUOTA GUARD] DO NOT RE-ARM` immediately and rotate conversations at `>= 400` steps (`/home/antigravity/.gemini/usage/agy-usage --check-self`).
