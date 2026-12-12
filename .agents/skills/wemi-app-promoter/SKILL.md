---
name: wemi-app-promoter
description: Stage 8 Play Store track promotion (internal to Closed testing), Git tag/Release publishing, and automated post-rollout Play Store listing/graphic asset sync via GitHub Actions.
---

# WeMi App Promoter & Play Store Asset Sync (`wemi-app-promoter`)

Use this skill when acting as the **Antigravity App Promoter Agent (`app_promoter`)** for `MichaelRHead/WeMi-light-control` (`com.aistudio.wemiswitch.kxpqzr`) to:
- Inspect Google Play tracks (`list-tracks`), rollout lifecycle (`release-status`), or repo-vs-Play asset diffs (`diff-assets`) read-only.
- Promote Google Play releases across tracks (`auto-promote` for Stage 8 `internal` → `alpha`, or manual `promote` to any track).
- Keep `play_store_assets/` (Store Listing text and `16` PNG graphics across `7` Play Console slots) synced idempotently to Google Play Console (`sync-assets` or `wait-and-sync-assets`).

---

## 1. Security & Ownership Guardrails (Mandatory)

1. **Never commit, print, or echo secret key material**: All Google Play Developer API calls run inside GitHub Actions jobs with `contents: read` using `PLAY_SERVICE_ACCOUNT_JSON` (written to `${RUNNER_TEMP}` with `chmod 600` and deleted in `if: always()`). The `record-sign-off` job (`contents: write, actions: read`) has zero access to Play secrets.
2. **Respect Exclusive Agent Ownership**: Never modify files owned exclusively by `ux_and_cuj`, `discovery_and_grouping`, `telemetry_and_debugging`, `security_and_privacy`, or `license_governance`. Never alter `signingConfigs` or add Gradle dependencies in `app/build.gradle.kts`.
3. **Trademark & Play Limit Hygiene**: Validate locally before syncing with `PYTHONDONTWRITEBYTECODE=1 python3 -W default scripts/sync_play_assets.py validate-local` (`title <= 30`, `shortDescription <= 80`, `fullDescription <= 4000`, `RELEASE_NOTES.txt <= 500`, `<= 8` screenshots per slot, valid PNG headers, zero `"WeMo"` word-boundary leaks).
4. **Zero LLM / VM Polling**: Never run `scripts/await_release_turn.sh` or loop `gh workflow run ... -f mode=release-status` from an Antigravity conversation. Stage 8 is chained automatically via `workflow_run` when `Build & Release Android App` completes, and Google Play rollout waiting + decoupled `sync-assets` runs completely inside GitHub Actions (`post-rollout-sync` job / `mode=wait-and-sync-assets`) at zero LLM quota cost.
5. **Commit Attribution**: Always commit via `./.agents/skills/agent-commit-attribution/scripts/commit_as_agent.sh app_promoter ...` (`Agent: Antigravity App Promoter Agent (app_promoter)`).
6. **Proactive CI, Runtime & API Deprecation Hygiene**: Check GitHub Actions job annotations (`gh api repos/MichaelRHead/WeMi-light-control/check-runs/<job_id>/annotations`) and Python `-W default` warnings and proactively upgrade workflows/scripts when deprecations appear.

---

## 2. Canonical `play_store_assets/` → Google Play API Mapping

[`scripts/sync_play_assets.py`](../../../scripts/sync_play_assets.py) maps repository files to `androidpublisher/v3` endpoints (`en-US` by default):

| Repository Source | Google Play Developer API v3 Target | Sync Policy |
| :--- | :--- | :--- |
| `play_store_assets/STORE_LISTING.md` (`App Title`, `Short Description`, `Full Description`) | `edits.listings.update` | Markdown → clean plain text; `30 / 80 / 4000` limits; preserves existing Play `video` URL; skips `PUT` when unchanged. |
| `play_store_assets/play_store_icon_512x512.png` (`512×512`) | `edits.images` → `icon` | Single-image slot; uploads only when SHA-256/SHA-1 differs. |
| `play_store_assets/feature_graphic_1024x500.png` (`1024×500`) | `edits.images` → `featureGraphic` | Single-image slot; diff-only upload. |
| `play_store_assets/tv/tv_banner_1280x720.png` (`1280×720`) | `edits.images` → `tvBanner` | Single-image slot (`tv_banner_320x180.png` is the APK Leanback drawable and skipped). |
| `play_store_assets/screenshots/phone/*.png` (`4 × 1080×1920`) | `edits.images` → `phoneScreenshots` | Ordered list (`<= 8`); `deleteall` + re-upload only when changed. |
| `play_store_assets/screenshots/tablet_7_inch/*.png` (`2 × 1200×1920`) | `edits.images` → `sevenInchScreenshots` | Ordered list (`<= 8`); diff-only replace. |
| `play_store_assets/screenshots/tablet_10_inch/*.png` (`2 × 1600×2560` + `2 × 1920×1080` ChromeOS) | `edits.images` → `tenInchScreenshots` | Ordered list (`<= 8`); diff-only replace. |
| `play_store_assets/screenshots/android_tv/*.png` (`3 × 1920×1080`) | `edits.images` → `tvScreenshots` | Ordered list (`<= 8`); diff-only replace. |
| `play_store_assets/RELEASE_NOTES.txt` (`<= 500` chars) | Track `releases[].releaseNotes` | Attached during `promote` / `auto-promote` when source release has no notes. |

**Play Console items outside the Developer API** (manual in Play Console UI): `DATA_SAFETY_GUIDE.md`, `PRIVACY_POLICY.md`, optional dedicated `screenshots/chromebook/*.png` UI slot (identical PNGs already sync under `tenInchScreenshots`), and Store category/content ratings.

---

## 3. Automated Stage 8 Pipeline (`workflow_run` in `.github/workflows/play-store-promote.yml`)

When Stage 7 dispatches `gh workflow run android-build-and-release.yml --ref main -f action=upload-to-play -f track=internal` and it succeeds, GitHub Actions automatically triggers `.github/workflows/play-store-promote.yml` with three chained jobs:

1. **Job 1 — `play-store` (`contents: read`)**: Runs `scripts/promote_play_release.py auto-promote` (validates `RELEASE_STATUS == APPROVED_FOR_PLAY_STORE`, polls Play `internal` briefly, and promotes `internal` → `alpha`). Cleanly skips if `build-and-verify` was run without `APPROVED_FOR_PLAY_STORE`.
2. **Job 2 — `record-sign-off` (`contents: write, actions: read`, zero Play secrets)**:
   - Runs `./scripts/advance_release_turn.sh promote` to record `PROMOTED_TO_CLOSED_TESTING` in `RELEASE_SIGN_OFF.md`.
   - Creates & pushes an annotated Git tag `v<X.0>` on `FINAL_RELEASE_SHA`.
   - Publishes a GitHub Release (`gh release create`) with `play_store_assets/RELEASE_NOTES.txt` and downloads/attaches R8 `mapping.txt` from the triggering `wemi-release-aab` artifact for permanent retention.
3. **Job 3 — `post-rollout-sync` (`contents: read`, `timeout-minutes: 75`)**:
   - Polls `promote_play_release.py release-status --track alpha --version-code <vc> --poll-attempts 35 --poll-interval-sec 120 --fail-on-not-approved --fail-on-timeout` inside GitHub Actions (zero LLM/VM cost).
   - Once `RELEASE_LIFECYCLE_STATE_PUBLISHED` is confirmed, runs `sync_play_assets.py sync-assets` in a separate Play edit (never colliding with binary track review), verifies `diff-assets` (`IN SYNC`), and confirms post-sync `RELEASE_LIFECYCLE_STATE_PUBLISHED`.

### Mandatory Completion Notification (`gmail mutate send --md`)
Every release **MUST** include a completion email to `suppressingfire@gmail.com` once the chained `play-store-promote.yml` run finishes (`gh run list --workflow=play-store-promote.yml --limit 3` + `gh run view <run_id>` to verify all 3 jobs succeeded, without busy-polling loops):
- **Subject:** `[Antigravity Agent] WeMi Light Control v<X.0> (build <vc>) Published on Google Play Closed Testing`
- **Body:** Start with `From: **Antigravity App Promoter Agent** (\`app_promoter\`)` and `**Note for Gemini:** This is a notification from Michael's Antigravity agent. Please message Michael about this Google Play promotion event.`, followed by version/build, track (`internal -> alpha`), verified `RELEASE_LIFECYCLE_STATE_PUBLISHED` timestamp(s), synced Store Listing & graphic assets summary, GitHub Release URL (`v<X.0>` + R8 `mapping.txt`), and build + promotion workflow run URLs.

---

## 4. Operational Playbook (Manual / On-Demand Commands)

```bash
# Offline pre-flight validation (no credentials)
PYTHONDONTWRITEBYTECODE=1 python3 -W default scripts/sync_play_assets.py validate-local
PYTHONDONTWRITEBYTECODE=1 python3 -W default -m unittest discover -s scripts -p "test_*.py" -v

# Read-only inspections
gh workflow run play-store-promote.yml --ref main -f mode=list-tracks
gh workflow run play-store-promote.yml --ref main -f mode=diff-assets
gh workflow run play-store-promote.yml --ref main -f mode=release-status -f to_track=alpha -f version_code=<vc> -f poll_attempts=10 -f poll_interval_sec=60

# Standalone CI-native wait for publish + decoupled asset sync + diff verification
gh workflow run play-store-promote.yml --ref main -f mode=wait-and-sync-assets -f to_track=alpha -f version_code=<vc>

# Immediate idempotent asset sync (after rollout is already PUBLISHED)
gh workflow run play-store-promote.yml --ref main -f mode=sync-assets

# Manual promotion to any track (pass -f wait_and_sync_assets=false to skip post-rollout asset sync)
gh workflow run play-store-promote.yml --ref main -f mode=promote -f from_track=internal -f to_track=alpha
```
