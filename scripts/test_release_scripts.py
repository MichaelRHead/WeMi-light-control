#!/usr/bin/env python3
"""Integration tests for scripts/advance_release_turn.sh state machine guards."""

from __future__ import annotations

import json
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parent.parent


def _init_temp_repo(tmp: Path) -> Path:
    repo = tmp / "repo"
    (repo / "app").mkdir(parents=True)
    (repo / "scripts").mkdir(parents=True)
    shutil.copy2(REPO_ROOT / "scripts/advance_release_turn.sh", repo / "scripts/advance_release_turn.sh")
    (repo / "app/build.gradle.kts").write_text(
        'android {\n  defaultConfig {\n    versionCode = 99\n    versionName = "98.0"\n  }\n}\n',
        encoding="utf-8",
    )
    (repo / "RELEASE_SIGN_OFF.md").write_text(
        "# Ledger\n\n"
        "<!-- RELEASE_STATE_BEGIN -->\n"
        "RELEASE_VERSION: v97.0\n"
        "VERSION_CODE: 98\n"
        "ROUND_NUMBER: 1\n"
        "RELEASE_STATUS: PROMOTED_TO_CLOSED_TESTING\n"
        "CURRENT_TURN: NONE\n"
        "CANDIDATE_BASE_SHA: abc1234\n"
        "SIGN_OFF_UX_AND_CUJ: PENDING\n"
        "SIGN_OFF_DISCOVERY_AND_GROUPING: PENDING\n"
        "SIGN_OFF_TELEMETRY_AND_DEBUGGING: PENDING\n"
        "SIGN_OFF_SECURITY_AND_PRIVACY: PENDING\n"
        "SIGN_OFF_CODE_QUALITY_AND_TESTING: PENDING\n"
        "SIGN_OFF_LICENSE_GOVERNANCE: PENDING\n"
        "SIGN_OFF_APP_PROMOTER: PENDING\n"
        "FINAL_RELEASE_SHA: NONE\n"
        "CONCLUDED_AT: NONE\n"
        "PROMOTED_VERSION_CODE: NONE\n"
        "PROMOTED_TRACK: NONE\n"
        "PROMOTED_AT: NONE\n"
        "<!-- RELEASE_STATE_END -->\n\n"
        "## 2. Current Release Candidate Sign-Off Status (`v97.0` / `versionCode = 98`)\n\n"
        "<!-- SIGN_OFF_TABLE_BEGIN -->\n"
        "| Stage | Role ID | Agent | Status | Verified Commit SHA | Timestamp (PST) | Verification Summary |\n"
        "| :---: | :--- | :--- | :---: | :---: | :---: | :--- |\n"
        "| **1 (Initiate)** | `ux_and_cuj` | **UX** | `PENDING` | `-` | `-` | - |\n"
        "| **2 (Review 1)** | `discovery_and_grouping` | **Discovery** | `PENDING` | `-` | `-` | - |\n"
        "| **3 (Review 2)** | `telemetry_and_debugging` | **Telemetry** | `PENDING` | `-` | `-` | - |\n"
        "| **4 (Review 3)** | `security_and_privacy` | **Security** | `PENDING` | `-` | `-` | - |\n"
        "| **5 (Review 4)** | `code_quality_and_testing` | **Quality** | `PENDING` | `-` | `-` | - |\n"
        "| **6 (Review 5)** | `license_governance` | **License** | `PENDING` | `-` | `-` | - |\n"
        "| **7 (Conclude)** | `ux_and_cuj` | **Conclude** | `PENDING` | `-` | `-` | - |\n"
        "| **8 (Promote)** | `app_promoter` | **Promote** | `PENDING` | `-` | `-` | - |\n"
        "<!-- SIGN_OFF_TABLE_END -->\n\n"
        "<!-- AUDIT_LOG_END -->\n",
        encoding="utf-8",
    )
    subprocess.run(["git", "init", "-q"], cwd=repo, check=True)
    subprocess.run(["git", "config", "user.name", "Test"], cwd=repo, check=True)
    subprocess.run(["git", "config", "user.email", "test@example.com"], cwd=repo, check=True)
    subprocess.run(["git", "add", "-A"], cwd=repo, check=True)
    subprocess.run(["git", "commit", "-q", "-m", "init"], cwd=repo, check=True)
    return repo


class AdvanceReleaseTurnTests(unittest.TestCase):
    def test_out_of_order_sign_off_rejected_and_parallel_reviews_succeed(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            repo = _init_temp_repo(Path(tmp))
            script = str(repo / "scripts/advance_release_turn.sh")

            # Cannot sign off before initiate (status != IN_REVIEW)
            bad_status = subprocess.run(
                [script, "sign_off", "discovery_and_grouping", "Early review", "--no-push"],
                cwd=repo,
                capture_output=True,
                text=True,
                check=False,
            )
            self.assertNotEqual(bad_status.returncode, 0)
            self.assertIn("expected 'IN_REVIEW'", bad_status.stderr)

            # Initiate Stage 1
            init_proc = subprocess.run(
                [script, "initiate", "UX audit passed", "--no-push"],
                cwd=repo,
                capture_output=True,
                text=True,
                check=False,
            )
            self.assertEqual(init_proc.returncode, 0, init_proc.stderr)
            ledger = (repo / "RELEASE_SIGN_OFF.md").read_text(encoding="utf-8")
            self.assertIn("RELEASE_VERSION: v98.0", ledger)
            self.assertIn("VERSION_CODE: 99", ledger)
            self.assertIn("RELEASE_STATUS: IN_REVIEW", ledger)
            self.assertIn("CURRENT_TURN: discovery_and_grouping", ledger)

            # Out-of-order serial sign_off is blocked without --parallel
            out_of_order = subprocess.run(
                [script, "sign_off", "security_and_privacy", "Out of order", "--no-push"],
                cwd=repo,
                capture_output=True,
                text=True,
                check=False,
            )
            self.assertNotEqual(out_of_order.returncode, 0)
            self.assertIn("Out-of-order sign_off", out_of_order.stderr)

            # Record all Stage 2-6 reviews atomically via record_parallel_reviews
            reviews = {
                "discovery_and_grouping": "Discovery verified cleanly.",
                "telemetry_and_debugging": "Telemetry and docs verified cleanly.",
                "security_and_privacy": "Security boundaries verified cleanly.",
                "code_quality_and_testing": "Quality and full test suite verified cleanly.",
                "license_governance": "MIT license and trademark checks verified cleanly.",
            }
            parallel_proc = subprocess.run(
                [script, "record_parallel_reviews", "--reviews-file", "-", "--no-push"],
                cwd=repo,
                input=json.dumps(reviews),
                capture_output=True,
                text=True,
                check=False,
            )
            self.assertEqual(parallel_proc.returncode, 0, parallel_proc.stderr)
            ledger = (repo / "RELEASE_SIGN_OFF.md").read_text(encoding="utf-8")
            self.assertIn("RELEASE_STATUS: AWAITING_FINAL_CONCLUSION", ledger)
            self.assertIn("CURRENT_TURN: ux_and_cuj", ledger)
            for key in (
                "SIGN_OFF_DISCOVERY_AND_GROUPING",
                "SIGN_OFF_TELEMETRY_AND_DEBUGGING",
                "SIGN_OFF_SECURITY_AND_PRIVACY",
                "SIGN_OFF_CODE_QUALITY_AND_TESTING",
                "SIGN_OFF_LICENSE_GOVERNANCE",
            ):
                self.assertIn(f"{key}: SIGNED_OFF (", ledger)

            # Conclude Stage 7 and Promote Stage 8
            conclude_proc = subprocess.run(
                [script, "conclude", "All reviews complete", "--no-push"],
                cwd=repo,
                capture_output=True,
                text=True,
                check=False,
            )
            self.assertEqual(conclude_proc.returncode, 0, conclude_proc.stderr)
            ledger = (repo / "RELEASE_SIGN_OFF.md").read_text(encoding="utf-8")
            self.assertIn("RELEASE_STATUS: APPROVED_FOR_PLAY_STORE", ledger)
            self.assertIn("CURRENT_TURN: NONE", ledger)

            promote_proc = subprocess.run(
                [script, "promote", "Promoted build 99", "--version-code", "99", "--track", "alpha", "--no-push"],
                cwd=repo,
                capture_output=True,
                text=True,
                check=False,
            )
            self.assertEqual(promote_proc.returncode, 0, promote_proc.stderr)
            ledger = (repo / "RELEASE_SIGN_OFF.md").read_text(encoding="utf-8")
            self.assertIn("RELEASE_STATUS: PROMOTED_TO_CLOSED_TESTING", ledger)
            self.assertIn("PROMOTED_VERSION_CODE: 99", ledger)

    def test_dirty_tree_guard_blocks_push_mode_without_allow_dirty(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            repo = _init_temp_repo(Path(tmp))
            script = str(repo / "scripts/advance_release_turn.sh")
            (repo / "app/build.gradle.kts").write_text(
                'android {\n  defaultConfig {\n    versionCode = 100\n    versionName = "99.0"\n  }\n}\n',
                encoding="utf-8",
            )
            blocked = subprocess.run(
                [script, "initiate", "Dirty test"],
                cwd=repo,
                capture_output=True,
                text=True,
                check=False,
            )
            self.assertNotEqual(blocked.returncode, 0)
            self.assertIn("uncommitted changes outside RELEASE_SIGN_OFF.md", blocked.stderr)

    def test_partial_parallel_reviews_and_request_rereview(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            repo = _init_temp_repo(Path(tmp))
            script = str(repo / "scripts/advance_release_turn.sh")
            subprocess.run([script, "initiate", "UX ready", "--no-push"], cwd=repo, check=True, capture_output=True)

            # Partial parallel batch leaves remaining roles PENDING and sets CURRENT_TURN to first remaining role
            partial = {
                "discovery_and_grouping": "Discovery clean.",
                "security_and_privacy": "Security clean.",
            }
            proc = subprocess.run(
                [script, "record_parallel_reviews", "--reviews-file", "-", "--no-push"],
                cwd=repo,
                input=json.dumps(partial),
                capture_output=True,
                text=True,
                check=False,
            )
            self.assertEqual(proc.returncode, 0, proc.stderr)
            ledger = (repo / "RELEASE_SIGN_OFF.md").read_text(encoding="utf-8")
            self.assertIn("RELEASE_STATUS: IN_REVIEW", ledger)
            self.assertIn("CURRENT_TURN: telemetry_and_debugging", ledger)

            # Requesting a rereview increments ROUND_NUMBER and resets downstream roles
            rereview = subprocess.run(
                [script, "request_rereview", "security_and_privacy", "ux_and_cuj", "Fix badge contrast", "--no-push"],
                cwd=repo,
                capture_output=True,
                text=True,
                check=False,
            )
            self.assertEqual(rereview.returncode, 0, rereview.stderr)
            ledger2 = (repo / "RELEASE_SIGN_OFF.md").read_text(encoding="utf-8")
            self.assertIn("ROUND_NUMBER: 2", ledger2)
            self.assertIn("CURRENT_TURN: ux_and_cuj", ledger2)
            self.assertIn("SIGN_OFF_DISCOVERY_AND_GROUPING: PENDING", ledger2)


if __name__ == "__main__":
    unittest.main()
