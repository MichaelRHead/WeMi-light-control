#!/usr/bin/env python3
"""Unit tests for scripts/prepare_release.py (stdlib only)."""

from __future__ import annotations

import io
import sys
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path

SCRIPT_DIR = Path(__file__).resolve().parent
if str(SCRIPT_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPT_DIR))

import prepare_release as prep  # noqa: E402


class PrepareReleaseTests(unittest.TestCase):
    def test_compute_next_version_name(self) -> None:
        self.assertEqual(prep.compute_next_version_name("43.0"), "44.0")
        self.assertEqual(prep.compute_next_version_name("43.2"), "44.0")
        with self.assertRaises(ValueError):
            prep.compute_next_version_name("invalid")

    def test_bump_gradle_version_updates_and_rejects_downgrade(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            gradle = Path(tmp) / "build.gradle.kts"
            gradle.write_text(
                'android {\n    defaultConfig {\n        versionCode = 44\n        versionName = "43.0"\n    }\n}\n',
                encoding="utf-8",
            )
            # Dry run leaves file untouched
            res = prep.bump_gradle_version(gradle, dry_run=True)
            self.assertEqual(res, ("43.0", 44, "44.0", 45))
            self.assertIn("versionCode = 44", gradle.read_text(encoding="utf-8"))

            # Real bump updates both values
            res2 = prep.bump_gradle_version(gradle)
            self.assertEqual(res2, ("43.0", 44, "44.0", 45))
            updated = gradle.read_text(encoding="utf-8")
            self.assertIn("versionCode = 45", updated)
            self.assertIn('versionName = "44.0"', updated)

            # Downgrade versionCode is rejected
            with self.assertRaises(ValueError):
                prep.bump_gradle_version(gradle, new_version_code=45)

    def test_summarize_junit_results_and_status_cli(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / "app").mkdir()
            (root / "app/build.gradle.kts").write_text(
                'defaultConfig {\n    versionCode = 44\n    versionName = "43.0"\n}\n',
                encoding="utf-8",
            )
            xml_dir = root / "app/build/test-results/testDebugUnitTest"
            xml_dir.mkdir(parents=True)
            (xml_dir / "TEST-A.xml").write_text(
                '<testsuite name="A" tests="10" failures="0" errors="0" skipped="0"/>',
                encoding="utf-8",
            )
            (xml_dir / "TEST-B.xml").write_text(
                '<testsuite name="B" tests="5" failures="1" errors="0" skipped="2"/>',
                encoding="utf-8",
            )
            summary = prep.summarize_junit_results(xml_dir)
            self.assertEqual(summary, {"suites": 2, "tests": 15, "failures": 1, "errors": 0, "skipped": 2})

            buf = io.StringIO()
            with redirect_stdout(buf):
                rc = prep.main(["--repo-root", str(root), "status"])
            self.assertEqual(rc, 0)
            out = buf.getvalue()
            self.assertIn("v43.0 (versionCode = 44)", out)
            self.assertIn("v44.0 (versionCode = 45)", out)
            self.assertIn("15/15 tests across 2 suites", out)


if __name__ == "__main__":
    unittest.main()
