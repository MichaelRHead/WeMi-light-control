# WeMi Light Control — Agent Guide (`AGENTS.md`)

**WeMi Light Control** (`org.suppressingfire.wemi` / `com.aistudio.wemiswitch.kxpqzr`, live version in [`app/build.gradle.kts`](app/build.gradle.kts)) is an Android, Android TV, and Home Screen widget local-LAN controller for Belkin's discontinued smart switch platform (`F7C030` 1st Gen Switch, `WLS040`/`WLS0403` 2nd Gen 3-Way Switch with `Semaphore(3)` protection, `F7C059`/`WDS060` Dimmer with Night Mode, and `F7C063`/`WSP080` Mini Plug). It pairs a tactile Ocean Teal (`#0891B2`), Electric Cyan (`#06B6D4`), and Deep Sapphire (`#0F4C81`) 3-state hardware UI with zero-third-party-HTTP UPnP/SSDP/SOAP/GENA networking, zero-cloud `10.22.22.1` provisioning, live on-device `rules.db` management (Long Press, Auto-Off Delay, Sunrise/Sunset Schedules, clock sync, solar location & backup restore), and Room v7 persistence (`MIGRATION_5_6`, `MIGRATION_6_7`).

> **Keep `AGENTS.md` Concise (`< 12 KB`)**: This file is auto-injected on every conversation launch and truncates above `~22 KB`. Put detailed per-file/test catalogs in [`ARCHITECTURE.md`](ARCHITECTURE.md), not here.

---

## 1. Mandatory Pre-Push Build, Hygiene & Test Gate

> **CRITICAL RULE**: **Only push to `origin/main` after verifying the full build, lint, hygiene checks, and all automated tests pass with zero errors.**

```bash
# Run all Kotlin unit, protocol, rules, sync, security, widget, telemetry, governance, ChromeOS & Compose E2E tests + Lint + Debug APK
./gradlew testDebugUnitTest --rerun lintDebug assembleDebug

# Run Python automation/hygiene unit tests, Play asset validation, and repo hygiene (<500L Kotlin budget, Markdown links, bash -n, 100755 modes)
PYTHONDONTWRITEBYTECODE=1 python3 -W default -m unittest discover -s scripts -p "test_*.py" -v
PYTHONDONTWRITEBYTECODE=1 python3 -W default scripts/sync_play_assets.py validate-local
PYTHONDONTWRITEBYTECODE=1 python3 -W default scripts/check_repo_hygiene.py
```

- **Cloud VM Environment Setup ([`.agents/environment.json`](.agents/environment.json) & [`scripts/setup_dev_env.sh`](scripts/setup_dev_env.sh))**: Fresh VMs automatically run `bash scripts/setup_dev_env.sh`, which reuses preinstalled JDK 21 and writable `/opt/android-sdk` (guaranteeing accepted SDK licenses and deferring missing `platforms;android-36.1` / `build-tools;36.0.0` deltas to AGP's on-demand auto-download in `~0.2s`), restores optional persistent `~/.gemini/caches/wemi-android-v1/` archives when present, prepends fast proxy/TLS truststore hooks safely at the top of `~/.bashrc`, configures Maven Central GCS mirror hooks in `~/.gradle/init.d/`, and idempotently installs `.git/hooks/commit-msg`. Pass `--install-sdk` to eagerly pre-install SDK packages or `--save-caches` after dependency upgrades.

---

## 2. Exclusive Ownership Boundaries (STRICT READ-ONLY FOR NON-OWNERS)

Other agents **must read and follow** these specifications when touching related code, but **must never modify, overwrite, rename, or delete** files owned by another specialist agent:

| Owner | Exclusively Owned Files (Read-Only for All Other Agents) |
| :--- | :--- |
| **Antigravity UX & CUJ Agent (`ux_and_cuj`)** | [`UX_DESIGN.md`](UX_DESIGN.md), [`UX_DESIGN_AND_EXPERIENCE.md`](UX_DESIGN_AND_EXPERIENCE.md), [`.agents/skills/wemi-ux-design-and-experience/SKILL.md`](.agents/skills/wemi-ux-design-and-experience/SKILL.md) |
| **Antigravity Debugging & Support Agent (`telemetry_and_debugging`)** | [`DEBUGGING_AND_SUPPORT.md`](DEBUGGING_AND_SUPPORT.md), [`.agents/skills/wemi-device-telemetry-debug/SKILL.md`](.agents/skills/wemi-device-telemetry-debug/SKILL.md), [`docs/user-guide/telemetry-and-troubleshooting.md`](docs/user-guide/telemetry-and-troubleshooting.md) |
| **Antigravity Device Discovery & Room Grouping Agent (`discovery_and_grouping`)** | [`DISCOVERY_AND_ROOM_GROUPING.md`](DISCOVERY_AND_ROOM_GROUPING.md), [`.agents/skills/wemi-discovery-and-room-grouping/SKILL.md`](.agents/skills/wemi-discovery-and-room-grouping/SKILL.md) |
| **Antigravity Security & Privacy Agent (`security_and_privacy`)** | [`SECURITY_AND_PRIVACY.md`](SECURITY_AND_PRIVACY.md), [`.agents/skills/wemi-security-and-privacy/SKILL.md`](.agents/skills/wemi-security-and-privacy/SKILL.md) |
| **Antigravity License & Brand Governance Agent (`license_governance`)** | [`LICENSE_GOVERNANCE.md`](LICENSE_GOVERNANCE.md), [`.agents/skills/wemi-license-governance/SKILL.md`](.agents/skills/wemi-license-governance/SKILL.md), [`LicenseAndBrandGovernanceTest.kt`](app/src/test/java/org/suppressingfire/wemi/LicenseAndBrandGovernanceTest.kt) |

---

## 3. Core Engineering & Multi-Agent Rules

- **Multi-Agent Git Sync ([`multi-agent-git-sync`](.agents/skills/multi-agent-git-sync/SKILL.md))**: Before starting work or pushing, run `git fetch --all`, inspect incoming commits (`git log -p HEAD..origin/main`), verify none of your prior work was stomped, and rebase additively (`git pull --rebase origin main`). Keep all `ALL_CAPS.md` docs (including `*_ARCHIVE.md` snapshots) exclusively at repository root `/` and human user guides in `docs/user-guide/`.
- **Human-Readable Commits & Agent Attribution ([`agent-commit-attribution`](.agents/skills/agent-commit-attribution/SKILL.md))**: Every commit must use `./.agents/skills/agent-commit-attribution/scripts/commit_as_agent.sh` (validated automatically locally and in CI): plain-English `<= 72`-char Conventional Commits subject (no `[...Agent]` tags), concise plain-text reflowable bullets explaining *what* and *why* (`<= 260` chars/bullet, `<= 1,000` chars body, no symbol dumps or Markdown formatting), brief `Verified:` trailer (`<= 120` chars), and mandatory `Agent: <Canonical Agent Name> (<role_id>)` trailer.
- **Single-Source Versioning, Change Log & User Guide ([`wemi-changelog-and-docs`](.agents/skills/wemi-changelog-and-docs/SKILL.md), [`wemi-doc-audit-and-review`](.agents/skills/wemi-doc-audit-and-review/SKILL.md))**:
  - [`app/build.gradle.kts`](app/build.gradle.kts) (plus [`ReleaseHistoryCatalog.kt`](app/src/main/java/org/suppressingfire/wemi/ui/components/ReleaseHistoryCatalog.kt) and release notes) is the sole source of truth for `versionName`/`versionCode`. Do **not** edit specialist specs or skills solely to bump version/test-count stamps when their domain behavior did not change.
  - Prepend **actual features, bug fixes, and engineering/process changes** newest-first to [`IMPLEMENTED.md`](IMPLEMENTED.md) (do not duplicate routine zero-findings release audits already recorded in [`RELEASE_SIGN_OFF.md`](RELEASE_SIGN_OFF.md)); pre-`v40.0` history lives in [`IMPLEMENTED_ARCHIVE.md`](IMPLEMENTED_ARCHIVE.md) and [`RELEASE_SIGN_OFF_ARCHIVE.md`](RELEASE_SIGN_OFF_ARCHIVE.md). Remove finished items from [`UPCOMING_FEATURES.md`](UPCOMING_FEATURES.md) and update [`USER_GUIDE.md`](USER_GUIDE.md) / [`docs/user-guide/`](docs/user-guide/) for user-visible changes.
- **Modularity, Executable Scripts & Permissive Footprint ([`android-code-modularization`](.agents/skills/android-code-modularization/SKILL.md), [`LICENSE_GOVERNANCE.md`](LICENSE_GOVERNANCE.md))**: Keep every `.kt` file `< 500` lines and standard executable (`100755`) git modes on `gradlew` and tracked `.sh`/`.py` scripts (both enforced automatically by `ExampleUnitTest.kt`, [`scripts/check_repo_hygiene.py`](scripts/check_repo_hygiene.py), and [`.github/workflows/android-ci.yml`](.github/workflows/android-ci.yml)); preserve MIT [`LICENSE`](LICENSE) parity with `MoreScreen.kt`, zero third-party HTTP/font/native `.so` bloat, and `org.suppressingfire.wemi` package hygiene.
- **Proactive Deprecation Hygiene**: During reviews and releases, check GitHub Actions job annotations, Kotlin/Compose compiler warnings, `lintDebug`, Python `-W default`, and Android/Play API deprecation notices within your domain, and proactively migrate deprecated actions, runtimes, or APIs (keeping [`LICENSE_GOVERNANCE.md`](LICENSE_GOVERNANCE.md) allowlists and [`DEPENDENCY_UPGRADE_PLAN.md`](DEPENDENCY_UPGRADE_PLAN.md) wave boundaries intact).
- **7-Agent / 8-Stage Release Pipeline ([`wemi-release-coordinator`](.agents/skills/wemi-release-coordinator/SKILL.md), [`RELEASE_PROCESS.md`](RELEASE_PROCESS.md), [`RELEASE_SIGN_OFF.md`](RELEASE_SIGN_OFF.md))**:
  - **Preferred (Native Antigravity Parallel Orchestration)**: Stage 1 (`ux_and_cuj`) initiates, then fans out Stages 2–6 read-only domain audits (`discovery_and_grouping`, `telemetry_and_debugging`, `security_and_privacy`, `code_quality_and_testing`, `license_governance`) **in parallel** via `/swarm` or `invoke_subagent` on the same candidate commit (`./scripts/advance_release_turn.sh record_parallel_reviews --reviews-file -`), serializing only if a specialist lands a fix.
  - **Automated Stage 7 → Stage 8 Handoff & Release Email (Zero Polling)**: Stage 7 (`ux_and_cuj`) concludes (`./scripts/advance_release_turn.sh conclude`) and triggers [`.github/workflows/android-build-and-release.yml`](.github/workflows/android-build-and-release.yml) (`action=upload-to-play`). Upon success, `workflow_run` automatically chains [`.github/workflows/play-store-promote.yml`](.github/workflows/play-store-promote.yml) to promote `internal` → `alpha`, update `RELEASE_SIGN_OFF.md`, create the `v<X.0>` Git tag & GitHub Release (attaching R8 `mapping.txt`), and run `post-rollout-sync` completely inside GitHub Actions with zero Antigravity polling. Once `play-store-promote.yml` finishes, send the mandatory `[Antigravity Agent]` release email to `suppressingfire@gmail.com` via `gmail mutate send --md` (format in `wemi-app-promoter/SKILL.md`).
  - **Legacy Serial Fallback**: Only if running separate specialist conversations, arm `./scripts/await_release_turn.sh <role_id> 15 510` exclusively while `RELEASE_STATUS: IN_REVIEW` and `PENDING`; honor `[QUOTA GUARD] DO NOT RE-ARM` and rotate sessions around `~400` steps.

---

## 4. Reference Docs & Skills Index (Read On Demand)

- **Codebase & Protocol**: [`ARCHITECTURE.md`](ARCHITECTURE.md), [`.agents/skills/wemi-light-control/SKILL.md`](.agents/skills/wemi-light-control/SKILL.md), [`.agents/skills/wemi-light-control/references/wemo-upnp-protocol.md`](.agents/skills/wemi-light-control/references/wemo-upnp-protocol.md)
- **Security, Testing & Modularity**: [`SECURITY_AND_PRIVACY.md`](SECURITY_AND_PRIVACY.md), [`.agents/skills/wemi-security-and-privacy/SKILL.md`](.agents/skills/wemi-security-and-privacy/SKILL.md), [`.agents/skills/security-and-privacy/SKILL.md`](.agents/skills/security-and-privacy/SKILL.md), [`.agents/skills/android-e2e-testing/SKILL.md`](.agents/skills/android-e2e-testing/SKILL.md), [`.agents/skills/android-code-modularization/SKILL.md`](.agents/skills/android-code-modularization/SKILL.md)
- **Releases & Play Store**: [`RELEASE_PROCESS.md`](RELEASE_PROCESS.md), [`RELEASE_SIGN_OFF.md`](RELEASE_SIGN_OFF.md), [`RELEASE_SIGN_OFF_ARCHIVE.md`](RELEASE_SIGN_OFF_ARCHIVE.md), [`.agents/skills/wemi-release-coordinator/SKILL.md`](.agents/skills/wemi-release-coordinator/SKILL.md), [`.agents/skills/wemi-doc-audit-and-review/SKILL.md`](.agents/skills/wemi-doc-audit-and-review/SKILL.md), [`.agents/skills/wemi-app-promoter/SKILL.md`](.agents/skills/wemi-app-promoter/SKILL.md)
- **Docs, History & License**: [`IMPLEMENTED.md`](IMPLEMENTED.md), [`IMPLEMENTED_ARCHIVE.md`](IMPLEMENTED_ARCHIVE.md), [`UPCOMING_FEATURES.md`](UPCOMING_FEATURES.md), [`DEPENDENCY_UPGRADE_PLAN.md`](DEPENDENCY_UPGRADE_PLAN.md) *(Waves 1–3 Complete; Wave 4 Planned)*, [`CHROMEOS_ARCVM_DISCOVERY_DESIGN.md`](CHROMEOS_ARCVM_DISCOVERY_DESIGN.md), [`USER_GUIDE.md`](USER_GUIDE.md), [`docs/user-guide/release-notes.md`](docs/user-guide/release-notes.md), [`LICENSE`](LICENSE)
