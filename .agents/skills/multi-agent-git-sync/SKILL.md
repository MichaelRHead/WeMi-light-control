---
name: multi-agent-git-sync
description: Multi-agent Git sync, anti-stomp audit, and additive rebase workflow. Use before starting work, before pushing, or on push rejection.
---

# Multi-Agent Git Sync & Conflict-Free Integration Skill (`multi-agent-git-sync`)

Use this skill whenever multiple specialist Antigravity agent conversations or automated workflows are actively committing to the same repository (including `MichaelRHead/WeMi-light-control`).

---

## 1. Core Principles for Multi-Agent Collaboration

1. **Never Stomp on Another Agent's Work**:
   - Never use `git push --force` or blindly accept `--ours` / `--theirs` during a rebase or merge.
   - Treat every incoming commit on `origin/main` as intentional work from a peer agent or the user that must be understood, preserved, and integrated with your own changes.
2. **Audit for Accidental Overwrites ("Anti-Stomp Check")**:
   - When two agents edit the same file around the same time, a later commit that rewrites or restructures a file (e.g., reframing `IMPLEMENTED.md`, repackaging to `org.suppressingfire.wemi`, or refactoring a Compose dialog) can inadvertently drop lines added by an earlier commit.
   - Always diff your recent commits against the latest `origin/main` to verify that none of your features, test tags, documentation sections, or links were lost.
3. **Keep Code, Tests, User Guides, Change Log, and Skills Coherent**:
   - After integrating incoming commits, verify that version numbers (`versionCode` / `versionName` in `app/build.gradle.kts`), file line counts, `Modifier.testTag(...)` identifiers, `IMPLEMENTED.md`, `UPCOMING_FEATURES.md`, `USER_GUIDE.md`, `AGENTS.md`, `ARCHITECTURE.md`, and `.agents/skills/*/SKILL.md` all agree with each other.
4. **Respect Exclusive Ownership of `UX_DESIGN.md`, `UX_DESIGN_AND_EXPERIENCE.md` & `wemi-ux-design-and-experience`**:
   - [`UX_DESIGN.md`](../../../UX_DESIGN.md), [`UX_DESIGN_AND_EXPERIENCE.md`](../../../UX_DESIGN_AND_EXPERIENCE.md), and [`.agents/skills/wemi-ux-design-and-experience/SKILL.md`](../wemi-ux-design-and-experience/SKILL.md) are **owned exclusively by the Antigravity UX & CUJ Agent (`ux_and_cuj`)**.
   - Other agents must read and follow those files to understand the app's UX guidelines, navigation patterns, accessibility standards, behavioral modeling, layout invariants, and CUJs, **but must never edit, overwrite, or reformat them**.
5. **Respect Exclusive Ownership of `DEBUGGING_AND_SUPPORT.md`, `wemi-device-telemetry-debug` & `docs/user-guide/telemetry-and-troubleshooting.md`**:
   - [`DEBUGGING_AND_SUPPORT.md`](../../../DEBUGGING_AND_SUPPORT.md), [`.agents/skills/wemi-device-telemetry-debug/SKILL.md`](../wemi-device-telemetry-debug/SKILL.md), and [`docs/user-guide/telemetry-and-troubleshooting.md`](../../../docs/user-guide/telemetry-and-troubleshooting.md) are **owned exclusively by the Antigravity Debugging & Support Agent**.
   - Other agents must read and follow those files to preserve the `10.22.22.1` provisioning diagnostics, screenshot debug panel, and `wemi-telemetry-latest.txt` exporter invariants, **but must never edit, overwrite, or delete them**.
6. **Respect Exclusive Ownership of `DISCOVERY_AND_ROOM_GROUPING.md` & `wemi-discovery-and-room-grouping`**:
   - [`DISCOVERY_AND_ROOM_GROUPING.md`](../../../DISCOVERY_AND_ROOM_GROUPING.md) and [`.agents/skills/wemi-discovery-and-room-grouping/SKILL.md`](../wemi-discovery-and-room-grouping/SKILL.md) are **owned exclusively by the Antigravity Device Discovery & Room Grouping Agent**.
   - Other agents must read and follow those files to preserve the SSDP/unicast discovery orchestration, 3-tier hardware identity resolution (`matchesDiscoveredDevice`), and automatic room inference/migration (`inferRoomFromName` & `resolveDeviceRoomAssignment`) invariants, **but must never edit, overwrite, or delete them**.
7. **Respect Exclusive Ownership of `SECURITY_AND_PRIVACY.md` & `wemi-security-and-privacy`**:
   - [`SECURITY_AND_PRIVACY.md`](../../../SECURITY_AND_PRIVACY.md) and [`.agents/skills/wemi-security-and-privacy/SKILL.md`](../wemi-security-and-privacy/SKILL.md) are **owned exclusively by the Antigravity Security & Privacy Agent (`security_and_privacy`)**.
   - Other agents must read and follow those files to preserve Android IPC, local-LAN SSRF/CRLF/DoS, untrusted SQLite `rules.db`, Wi-Fi credential lifecycle, backup/Privacy-Policy parity, and CI/CD supply-chain invariants, **but must never edit, overwrite, or delete them**.
8. **Respect Exclusive Ownership of `LICENSE_GOVERNANCE.md`, `wemi-license-governance` & `LicenseAndBrandGovernanceTest.kt`**:
   - [`LICENSE_GOVERNANCE.md`](../../../LICENSE_GOVERNANCE.md), [`.agents/skills/wemi-license-governance/SKILL.md`](../wemi-license-governance/SKILL.md), and [`LicenseAndBrandGovernanceTest.kt`](../../../app/src/test/java/org/suppressingfire/wemi/LicenseAndBrandGovernanceTest.kt) are **owned exclusively by the Antigravity License & Brand Governance Agent**.
   - Other agents must read and follow those files to preserve MIT license parity, the permissive dependency allowlist, `org.suppressingfire.wemi` namespace/filename hygiene, and Play Store trademark boundaries, **but must never edit, overwrite, or delete them**.
9. **Single-Source Documentation Layout (`ALL_CAPS.md` at Root Only, User Guides in `docs/user-guide/`)**:
   - All `ALL_CAPS.md` files (`AGENTS.md`, `ARCHITECTURE.md`, `UX_DESIGN.md`, `UX_DESIGN_AND_EXPERIENCE.md`, `DEBUGGING_AND_SUPPORT.md`, `DISCOVERY_AND_ROOM_GROUPING.md`, `SECURITY_AND_PRIVACY.md`, `LICENSE_GOVERNANCE.md`, `RELEASE_PROCESS.md`, `RELEASE_SIGN_OFF.md`, `IMPLEMENTED.md`, `UPCOMING_FEATURES.md`, `USER_GUIDE.md`) live **exclusively at the repository root (`/`)**.
   - The `docs/` directory is dedicated **only** to the human-focused user guides (`docs/user-guide/*.md` — including `docs/user-guide/release-notes.md` — and `docs/README.md`). Never duplicate or copy `ALL_CAPS.md` files into `docs/`, and never recreate root `RELEASE_NOTES.md`.

---

## 2. Step-by-Step Sync, Review, Reapply & Submit Workflow

### Step 1: Fetch & Inspect Incoming Commits Before Touching Files
Run a non-destructive fetch and inspect the commit graph and diffs between your local `HEAD` and `origin/main`:
```bash
git fetch --all
git status
git log --graph --oneline --decorate -n 15 HEAD origin/main
```
If `origin/main` has new commits (`HEAD..origin/main` is non-empty), inspect every incoming commit in detail:
```bash
git log -p --stat HEAD..origin/main
```

### Step 2: Run the Anti-Stomp Audit on Your Previous Commits
Identify the files you created or modified in your recent commits and check whether incoming commits touched or renamed any of those same files:
```bash
# List files modified in your recent commit(s) vs incoming commits
git diff --name-status <your-earliest-commit>..origin/main
```
Check specifically for:
1. **Dropped Additions in Shared Files**:
   - If an incoming commit rewrote a file you also edited (`IMPLEMENTED.md`, `AGENTS.md`, `USER_GUIDE.md`, `MainActivity.kt`, `MoreScreen.kt`, etc.), inspect `git diff <your-commit>..origin/main -- <file>`.
   - If any of your additions (such as a new section, test tag, bug fix, or skill link) were accidentally overwritten, **reapply them cleanly** into the new structure of the file.
2. **File Renames or Deletions**:
   - If an incoming commit renamed or deleted a file (for example, repackaging `com.example` to `org.suppressingfire.wemi` or removing `WeMo` filename prefixes), search the entire workspace for stale references:
     ```bash
     grep -rn "<old-file-name>" . .agents/
     ```
   - Update every link in your plans, docs, and skills to point to the new file path.
3. **Version & Metric Drift**:
   - Check `app/build.gradle.kts` (`versionCode` / `versionName`) and `wc -l $(find app/src -name "*.kt" | sort)`.
   - If another agent bumped the version (e.g., `v33.0` → `v34.0`) or added UI/network code, update your documentation and plans to reflect the new version and any new components or `testTag`s.

### Step 3: Rebase & Resolve Conflicts Additively
Integrate incoming commits using rebase so history stays linear and readable:
```bash
git pull --rebase origin main
```
If Git reports a conflict in any file:
1. Open the conflicting file and inspect both `<<<<<<< HEAD` (incoming `origin/main`) and `>>>>>>> <commit>` (your change).
2. **Merge both sides additively**:
   - In `IMPLEMENTED.md`: keep both reverse-chronological table rows and both detailed sections ordered newest-first by timestamp.
   - In `AGENTS.md` / `SKILL.md` / `USER_GUIDE.md`: keep all document and skill links from both commits.
   - In Kotlin source/test files: preserve both agents' methods, parameters, imports, and `Modifier.testTag(...)` attributes.
3. Stage the resolved files (`git add <file>`) and run `git rebase --continue`.

### Step 4: Verify Documentation Organization & Skill Synchronization
Before committing or pushing your integrated changes:
1. **Verify Single-Source Root `ALL_CAPS.md` Layout**:
   - Confirm that all `ALL_CAPS.md` files (`AGENTS.md`, `ARCHITECTURE.md`, `UX_DESIGN.md`, `UX_DESIGN_AND_EXPERIENCE.md`, `DEBUGGING_AND_SUPPORT.md`, `DISCOVERY_AND_ROOM_GROUPING.md`, `SECURITY_AND_PRIVACY.md`, `LICENSE_GOVERNANCE.md`, `RELEASE_PROCESS.md`, `RELEASE_SIGN_OFF.md`, `IMPLEMENTED.md`, `UPCOMING_FEATURES.md`, `USER_GUIDE.md`) exist only at the repository root (`/`) and are **not** duplicated inside `docs/`.
   - Do not modify files exclusively owned by another agent.
2. **Sync Repository Skills (`.agents/skills/`) with Persistent Agent Skills**:
   - Whenever any `.agents/skills/<skill-name>/SKILL.md` is added or updated in the repository, also call `save_skill(overwrite = true, skill_dir = "/home/antigravity/MichaelRHead/WeMi-light-control/.agents/skills/<skill-name>")` so the persistent skill registry stays in lockstep with GitHub.

### Step 5: Mandatory Pre-Push Verification, Agent Commit Attribution & Atomic Push
1. If any Kotlin source, resource, or test files were modified, run the mandatory build, hygiene & test gate:
   ```bash
   ./gradlew testDebugUnitTest --rerun lintDebug assembleDebug
   PYTHONDONTWRITEBYTECODE=1 python3 -W default scripts/check_repo_hygiene.py
   ```
2. Stage, commit **with a concise, human-readable plain-English message and mandatory trailer attribution** per [`agent-commit-attribution`](../agent-commit-attribution/SKILL.md) (plain-English `<= 72`-char Conventional Commits subject with no `[...Agent]` tag; short reflowable plain-text body explaining what changed and why without symbol dumps, semicolon chains, nested parentheses, or raw `**bold**`/`` `backticks` ``; brief `Verified:` trailer `<= 120` chars; and mandatory `Agent: <Canonical Agent Name> (<role_id>)` trailer), and push atomically:
   ```bash
   git add -A
   ./.agents/skills/agent-commit-attribution/scripts/commit_as_agent.sh \
     <your_role_id> \
     "<type>(<scope>): <plain-English summary <= 72 chars>" \
     "- Explain what changed and why in plain English." \
     --verified "<brief checks, e.g. 166/166 Kotlin tests, 48/48 Python tests, lint & hygiene clean>"
   git pull --rebase origin main && git push origin main
   ```
