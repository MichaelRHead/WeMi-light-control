#!/usr/bin/env python3
"""Unit tests for scripts/check_repo_hygiene.py (stdlib only)."""

from __future__ import annotations

import os
import stat
import sys
import tempfile
import unittest
from pathlib import Path

SCRIPT_DIR = Path(__file__).resolve().parent
if str(SCRIPT_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPT_DIR))

import check_repo_hygiene as hygiene  # noqa: E402


class RepoHygieneTests(unittest.TestCase):
    def test_kotlin_line_budget_flags_500_or_more_lines(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            ok_file = root / "app/src/main/java/Ok.kt"
            bad_file = root / "app/src/test/java/TooBig.kt"
            ok_file.parent.mkdir(parents=True, exist_ok=True)
            bad_file.parent.mkdir(parents=True, exist_ok=True)
            ok_file.write_text("val x = 1\n" * 499, encoding="utf-8")
            bad_file.write_text("val y = 2\n" * 500, encoding="utf-8")

            violations, total, max_seen, max_file = hygiene.check_kotlin_line_budget(root, max_lines=500)
            self.assertEqual(total, 2)
            self.assertEqual(max_seen, 500)
            self.assertEqual(max_file, "app/src/test/java/TooBig.kt")
            self.assertEqual(len(violations), 1)
            self.assertIn("TooBig.kt", violations[0])

    def test_markdown_link_checker_ignores_fences_and_catches_broken_links(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / "TARGET.md").write_text("# Target\n", encoding="utf-8")
            doc = root / "README.md"
            doc.write_text(
                "# Doc\n"
                "[Good](TARGET.md#section)\n"
                "[External](https://example.com/missing)\n"
                "`[InlineCode](DOES_NOT_EXIST.md)`\n"
                "```markdown\n"
                "[InsideFence](ALSO_MISSING.md)\n"
                "```\n"
                "[Broken](MISSING.md)\n",
                encoding="utf-8",
            )
            broken, count = hygiene.check_markdown_links(root, [doc])
            self.assertEqual(count, 1)
            self.assertEqual(broken, ["README.md:8 -> MISSING.md"])

    def test_shell_syntax_and_executable_mode_checks(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            gradlew = root / "gradlew"
            gradlew.write_text("#!/bin/sh\necho ok\n", encoding="utf-8")
            gradlew.chmod(0o755)

            scripts_dir = root / "scripts"
            scripts_dir.mkdir()
            good_sh = scripts_dir / "good.sh"
            good_sh.write_text("#!/usr/bin/env bash\necho hello\n", encoding="utf-8")
            good_sh.chmod(0o755)

            bad_sh = scripts_dir / "bad.sh"
            bad_sh.write_text("#!/usr/bin/env bash\nif [ 1 = 1 ]; then\n", encoding="utf-8")
            bad_sh.chmod(0o644)

            sh_errors, sh_count = hygiene.check_shell_syntax(root)
            self.assertEqual(sh_count, 2)
            self.assertEqual(len(sh_errors), 1)
            self.assertIn("bad.sh", sh_errors[0])

            mode_errors, mode_count = hygiene.check_script_modes(root)
            self.assertEqual(mode_count, 3)
            if os.name != "nt":
                self.assertEqual(len(mode_errors), 1)
                self.assertIn("bad.sh", mode_errors[0])

            bad_sh.chmod(bad_sh.stat().st_mode | stat.S_IXUSR | stat.S_IXGRP | stat.S_IXOTH)
            mode_errors_after, _ = hygiene.check_script_modes(root)
            self.assertEqual(mode_errors_after, [])


if __name__ == "__main__":
    unittest.main()
