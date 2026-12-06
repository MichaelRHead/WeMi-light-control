#!/usr/bin/env python3
"""Release preparation & readiness inspection helper for WeMi Light Control (stdlib only).

Subcommands:
  status      Inspect current app/build.gradle.kts version, RELEASE_SIGN_OFF.md state,
              Play Store listing/release-notes character budgets, JUnit XML test totals,
              and commits since the latest v* Git tag.
  bump        Safely bump versionCode and versionName in app/build.gradle.kts (default:
              versionCode + 1 and next major "<N+1>.0") and print the release checklist.
"""

from __future__ import annotations

import argparse
import re
import subprocess
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

SCRIPT_DIR = Path(__file__).resolve().parent
if str(SCRIPT_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPT_DIR))

import promote_play_release as promote_mod  # noqa: E402
import sync_play_assets as assets_mod  # noqa: E402

VERSION_CODE_RE = re.compile(r"(^\s*versionCode\s*=\s*)(\d+)(\s*$)", re.MULTILINE)
VERSION_NAME_RE = re.compile(r'(^\s*versionName\s*=\s*")([^"]+)("\s*$)', re.MULTILINE)


def compute_next_version_name(current_version: str) -> str:
    """Compute the next major '<N+1>.0' version string from '<major>.<minor>'."""
    match = re.match(r"^(\d+)(?:\.\d+)*$", current_version.strip())
    if not match:
        raise ValueError(f"Unsupported versionName format: {current_version!r}")
    return f"{int(match.group(1)) + 1}.0"


def summarize_junit_results(results_dir: Path) -> dict[str, int] | None:
    """Aggregate TEST-*.xml counts from Gradle's JUnit test results directory."""
    if not results_dir.is_dir():
        return None
    xml_files = sorted(results_dir.glob("TEST-*.xml"))
    if not xml_files:
        return None
    total = failures = errors = skipped = 0
    for xml_file in xml_files:
        root = ET.parse(xml_file).getroot()
        total += int(root.attrib.get("tests", "0"))
        failures += int(root.attrib.get("failures", "0"))
        errors += int(root.attrib.get("errors", "0"))
        skipped += int(root.attrib.get("skipped", "0"))
    return {
        "suites": len(xml_files),
        "tests": total,
        "failures": failures,
        "errors": errors,
        "skipped": skipped,
    }


def latest_release_tag(repo_root: Path) -> str | None:
    """Return the latest annotated/lightweight v* Git tag reachable from HEAD."""
    proc = subprocess.run(
        ["git", "describe", "--tags", "--abbrev=0", "--match", "v*"],
        cwd=repo_root,
        capture_output=True,
        text=True,
        check=False,
    )
    if proc.returncode != 0:
        return None
    tag = proc.stdout.strip()
    return tag or None


def commits_since_tag(repo_root: Path, tag: str | None) -> list[str]:
    """Return one-line commit summaries since tag (or recent commits if no tag exists)."""
    cmd = ["git", "log", "--no-merges", "--oneline"]
    if tag:
        cmd.append(f"{tag}..HEAD")
    else:
        cmd.extend(["-n", "10"])
    proc = subprocess.run(cmd, cwd=repo_root, capture_output=True, text=True, check=False)
    if proc.returncode != 0:
        return []
    return [line.strip() for line in proc.stdout.splitlines() if line.strip()]


def bump_gradle_version(
    gradle_path: Path,
    new_version_name: str | None = None,
    new_version_code: int | None = None,
    dry_run: bool = False,
) -> tuple[str, int, str, int]:
    """Update versionCode and versionName in app/build.gradle.kts."""
    content = gradle_path.read_text(encoding="utf-8")
    current_code = promote_mod.parse_gradle_version_code(content)
    current_name = promote_mod.parse_gradle_version_name(content)
    if current_code is None or not current_name:
        raise ValueError(f"Could not locate versionCode/versionName in {gradle_path}")

    target_code = new_version_code if new_version_code is not None else current_code + 1
    target_name = (new_version_name or compute_next_version_name(current_name)).lstrip("v")

    if target_code <= current_code:
        raise ValueError(
            f"Target versionCode ({target_code}) must be strictly greater than current versionCode ({current_code})."
        )
    if not re.match(r"^\d+(\.\d+)+$", target_name):
        raise ValueError(f"Target versionName ({target_name!r}) must look like '<major>.<minor>' (e.g. '44.0').")

    updated, code_subs = VERSION_CODE_RE.subn(rf"\g<1>{target_code}\g<3>", content, count=1)
    updated, name_subs = VERSION_NAME_RE.subn(rf"\g<1>{target_name}\g<3>", updated, count=1)
    if code_subs != 1 or name_subs != 1:
        raise ValueError(f"Failed to replace versionCode/versionName cleanly in {gradle_path}")

    if not dry_run:
        gradle_path.write_text(updated, encoding="utf-8")
    return (current_name, current_code, target_name, target_code)


def run_status(repo_root: Path) -> int:
    gradle_path = repo_root / "app/build.gradle.kts"
    gradle_text = gradle_path.read_text(encoding="utf-8")
    curr_code = promote_mod.parse_gradle_version_code(gradle_text)
    curr_name = promote_mod.parse_gradle_version_name(gradle_text)
    print(f"Gradle Version : v{curr_name} (versionCode = {curr_code})")
    if curr_name and curr_code is not None:
        print(f"Suggested Next : v{compute_next_version_name(curr_name)} (versionCode = {curr_code + 1})")

    sign_off_path = repo_root / "RELEASE_SIGN_OFF.md"
    if sign_off_path.is_file():
        state = promote_mod.read_release_sign_off_state(sign_off_path)
        print(
            "Release Ledger : "
            f"{state.get('RELEASE_VERSION', '?')} (vc={state.get('VERSION_CODE', '?')}) "
            f"status={state.get('RELEASE_STATUS', '?')} turn={state.get('CURRENT_TURN', '?')}"
        )

    listing_path = repo_root / "play_store_assets/STORE_LISTING.md"
    if listing_path.is_file():
        listing = assets_mod.parse_store_listing_markdown(listing_path)
        print(
            "Store Listing  : "
            f"title={len(listing.title)}/{assets_mod.MAX_TITLE_CHARS}, "
            f"short={len(listing.short_description)}/{assets_mod.MAX_SHORT_DESCRIPTION_CHARS}, "
            f"full={len(listing.full_description)}/{assets_mod.MAX_FULL_DESCRIPTION_CHARS}"
        )

    notes_path = repo_root / "play_store_assets/RELEASE_NOTES.txt"
    if notes_path.is_file():
        notes_text = notes_path.read_text(encoding="utf-8").strip()
        remaining = assets_mod.MAX_RELEASE_NOTES_CHARS - len(notes_text)
        print(
            f"Release Notes  : {len(notes_text)}/{assets_mod.MAX_RELEASE_NOTES_CHARS} chars "
            f"({remaining} remaining)"
        )

    junit = summarize_junit_results(repo_root / "app/build/test-results/testDebugUnitTest")
    if junit:
        print(
            f"Last JUnit XML : {junit['tests']}/{junit['tests']} tests across {junit['suites']} suites "
            f"(failures={junit['failures']}, errors={junit['errors']}, skipped={junit['skipped']})"
        )
    else:
        print("Last JUnit XML : none found (run ./gradlew testDebugUnitTest --rerun)")

    tag = latest_release_tag(repo_root)
    commits = commits_since_tag(repo_root, tag)
    label = f"Commits Since {tag}" if tag else "Recent Commits"
    print(f"{label} ({len(commits)}):")
    for line in commits[:15]:
        print(f"  - {line}")
    return 0


def run_bump(repo_root: Path, version: str | None, code: int | None, dry_run: bool) -> int:
    gradle_path = repo_root / "app/build.gradle.kts"
    old_name, old_code, new_name, new_code = bump_gradle_version(
        gradle_path, new_version_name=version, new_version_code=code, dry_run=dry_run
    )
    prefix = "[DRY RUN] Would bump" if dry_run else "Bumped"
    print(f"{prefix} app/build.gradle.kts: v{old_name} (vc={old_code}) -> v{new_name} (vc={new_code})")
    print("\nNext release preparation checklist:")
    print(f"  1. Prepend v{new_name} to app/src/main/java/org/suppressingfire/wemi/ui/components/ReleaseHistoryCatalog.kt")
    print(f"  2. Add v{new_name} (versionCode = {new_code}) to docs/user-guide/release-notes.md")
    print(f"  3. Update play_store_assets/RELEASE_NOTES.txt (<= 500 chars) and play_store_assets/STORE_LISTING.md")
    print("  4. Verify: ./gradlew testDebugUnitTest --rerun lintDebug assembleDebug")
    print("  5. Verify: PYTHONDONTWRITEBYTECODE=1 python3 -W default scripts/sync_play_assets.py validate-local && scripts/check_repo_hygiene.py")
    print(f"  6. Commit via commit_as_agent.sh and run: ./scripts/advance_release_turn.sh initiate \"<summary>\"")
    return 0


def build_arg_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description="WeMi Light Control release preparation helper.")
    parser.add_argument("--repo-root", default=str(SCRIPT_DIR.parent))
    sub = parser.add_subparsers(dest="command", required=True)
    sub.add_parser("status", help="Inspect current version, Play Store char budgets, JUnit XML totals, and recent commits.")
    bump_p = sub.add_parser("bump", help="Bump versionCode and versionName in app/build.gradle.kts.")
    bump_p.add_argument("--version", default=None, help="Target versionName (e.g. 44.0). Defaults to <major+1>.0.")
    bump_p.add_argument("--code", type=int, default=None, help="Target versionCode. Defaults to current + 1.")
    bump_p.add_argument("--dry-run", action="store_true", help="Print planned bump without modifying files.")
    return parser


def main(argv: list[str] | None = None) -> int:
    args = build_arg_parser().parse_args(argv)
    repo_root = Path(args.repo_root).resolve()
    if args.command == "status":
        return run_status(repo_root)
    if args.command == "bump":
        return run_bump(repo_root, args.version, args.code, args.dry_run)
    return 2


if __name__ == "__main__":
    raise SystemExit(main())
