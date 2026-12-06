#!/usr/bin/env python3
"""Verify WeMi Light Control repository hygiene checks (stdlib only).

Checks enforced locally and in GitHub Actions CI:
  1. Kotlin modularity line budget (< 500 lines per .kt file under app/src/)
  2. Relative Markdown link integrity across active root docs, docs/, play_store_assets/, and skills (including references/)
  3. AGENTS.md size cap (<= 12,288 bytes / 12 KB to avoid prompt-injection truncation)
  4. Shell script syntax (bash -n) across tracked .sh scripts
  5. Standard executable (100755) permissions on gradlew and tracked .sh/.py scripts
  6. GitHub Actions workflow security (40-char SHA pinning, least-privilege top-level contents: read, zero ${{ }} inside run: blocks)
  7. Optional commit-message validation via validate_commit_msg.sh (--check-commits <range>)
"""

from __future__ import annotations

import argparse
import os
import re
import subprocess
import sys
from pathlib import Path
from typing import Iterable

DEFAULT_MAX_KOTLIN_LINES = 500
DEFAULT_MAX_AGENTS_MD_BYTES = 12288
LINK_RE = re.compile(r"!?\[[^\]]*\]\(([^)]+)\)")
SKIP_LINK_PREFIXES = ("http://", "https://", "mailto:", "file://", "#")
USES_RE = re.compile(r"^\s*(?:-\s*)?uses:\s*([^\s#]+)")
SHA_PIN_RE = re.compile(r"@[0-9a-f]{40}$")
RUN_KEY_RE = re.compile(r"^(\s*)(?:-\s*)?run:\s*(.*)$")


def discover_executable_scripts(repo_root: Path) -> list[Path]:
    """Return sorted list of tracked-style script paths that should carry 100755 (+x)."""
    candidates: list[Path] = []
    gradlew = repo_root / "gradlew"
    if gradlew.is_file():
        candidates.append(gradlew)

    scripts_dir = repo_root / "scripts"
    if scripts_dir.is_dir():
        for ext in ("*.sh", "*.py"):
            candidates.extend(sorted(p for p in scripts_dir.glob(ext) if p.is_file()))

    commit_scripts_dir = repo_root / ".agents/skills/agent-commit-attribution/scripts"
    if commit_scripts_dir.is_dir():
        candidates.extend(sorted(p for p in commit_scripts_dir.glob("*.sh") if p.is_file()))

    return sorted(set(candidates))


def discover_markdown_files(repo_root: Path) -> list[Path]:
    """Return active Markdown files checked for relative link integrity."""
    files: list[Path] = []
    files.extend(
        sorted(
            p
            for p in repo_root.glob("*.md")
            if p.is_file() and not p.name.endswith("_ARCHIVE.md")
        )
    )
    docs_dir = repo_root / "docs"
    if docs_dir.is_dir():
        files.extend(sorted(p for p in docs_dir.rglob("*.md") if p.is_file()))
    play_dir = repo_root / "play_store_assets"
    if play_dir.is_dir():
        files.extend(sorted(p for p in play_dir.glob("*.md") if p.is_file()))
    skills_dir = repo_root / ".agents/skills"
    if skills_dir.is_dir():
        files.extend(sorted(p for p in skills_dir.glob("*/SKILL.md") if p.is_file()))
        files.extend(sorted(p for p in skills_dir.glob("*/references/*.md") if p.is_file()))
    return sorted(set(files))


def check_kotlin_line_budget(repo_root: Path, max_lines: int = DEFAULT_MAX_KOTLIN_LINES) -> tuple[list[str], int, int, str]:
    """Verify every .kt file under app/src has strictly fewer than max_lines lines."""
    src_dir = repo_root / "app/src"
    if not src_dir.is_dir():
        return ([], 0, 0, "")

    violations: list[str] = []
    total_files = 0
    max_seen = 0
    max_file = ""
    for kt_file in sorted(p for p in src_dir.rglob("*.kt") if p.is_file()):
        total_files += 1
        line_count = len(kt_file.read_text(encoding="utf-8").splitlines())
        rel = kt_file.relative_to(repo_root).as_posix()
        if line_count > max_seen:
            max_seen = line_count
            max_file = rel
        if line_count >= max_lines:
            violations.append(f"{rel}: {line_count} lines (must be < {max_lines})")
    return (violations, total_files, max_seen, max_file)


def _strip_link_target(raw_target: str) -> str:
    cleaned = raw_target.strip()
    if cleaned.startswith("<") and ">" in cleaned:
        cleaned = cleaned[1 : cleaned.index(">")].strip()
    else:
        # Strip optional Markdown link title: (path/to/file.md "title")
        cleaned = re.split(r"\s+", cleaned, maxsplit=1)[0]
    return cleaned.split("#", 1)[0].split("?", 1)[0].strip()


def check_markdown_links(repo_root: Path, markdown_files: Iterable[Path] | None = None) -> tuple[list[str], int]:
    """Verify all relative links across active Markdown files resolve within repo_root."""
    resolved_root = repo_root.resolve()
    files = list(markdown_files) if markdown_files is not None else discover_markdown_files(repo_root)
    broken: list[str] = []
    for md_file in files:
        rel_md = md_file.relative_to(repo_root).as_posix()
        in_fence = False
        fence_char = ""
        for line_no, raw_line in enumerate(md_file.read_text(encoding="utf-8").splitlines(), start=1):
            stripped = raw_line.lstrip()
            if stripped.startswith("```") or stripped.startswith("~~~"):
                marker = stripped[:3]
                if not in_fence:
                    in_fence = True
                    fence_char = marker
                elif marker == fence_char:
                    in_fence = False
                    fence_char = ""
                continue
            if in_fence:
                continue

            # Ignore inline code spans when scanning links
            scan_line = re.sub(r"`[^`]*`", "", raw_line)
            for match in LINK_RE.finditer(scan_line):
                raw_target = match.group(1).strip()
                if not raw_target or raw_target.startswith(SKIP_LINK_PREFIXES):
                    continue
                target_path = _strip_link_target(raw_target)
                if not target_path or target_path.startswith(SKIP_LINK_PREFIXES):
                    continue
                resolved = (md_file.parent / target_path).resolve()
                if not resolved.is_relative_to(resolved_root):
                    broken.append(f"{rel_md}:{line_no} -> {raw_target} (escapes repository root)")
                elif not resolved.exists():
                    broken.append(f"{rel_md}:{line_no} -> {raw_target}")
    return (broken, len(files))


def check_agents_md_size(repo_root: Path, max_bytes: int = DEFAULT_MAX_AGENTS_MD_BYTES) -> tuple[list[str], int]:
    """Verify AGENTS.md stays within the 12 KB size budget so it is never truncated."""
    agents_md = repo_root / "AGENTS.md"
    if not agents_md.is_file():
        return ([], 0)
    size_bytes = agents_md.stat().st_size
    if size_bytes > max_bytes:
        return ([f"AGENTS.md is {size_bytes} bytes (must be <= {max_bytes} bytes / 12 KB)"], size_bytes)
    return ([], size_bytes)


def check_workflow_security(repo_root: Path) -> tuple[list[str], int]:
    """Verify GitHub Actions workflows enforce SHA pinning, contents: read, and zero ${{ }} inside run: blocks."""
    wf_dir = repo_root / ".github/workflows"
    if not wf_dir.is_dir():
        return ([], 0)

    wf_files = sorted(p for p in wf_dir.glob("*.yml") if p.is_file())
    errors: list[str] = []
    for wf_file in wf_files:
        rel = wf_file.relative_to(repo_root).as_posix()
        text = wf_file.read_text(encoding="utf-8")
        if not re.search(r"(?m)^permissions:\s*\n\s+contents:\s*read\b", text):
            errors.append(f"{rel}: missing top-level 'permissions: contents: read'")

        lines = text.splitlines()
        in_run_block = False
        run_block_indent = 0
        for line_no, line in enumerate(lines, start=1):
            stripped = line.strip()
            if in_run_block:
                if stripped and (len(line) - len(line.lstrip(" "))) <= run_block_indent:
                    in_run_block = False
                else:
                    if "${{" in line:
                        errors.append(f"{rel}:{line_no}: expression '${{{{ ... }}}}' inside run: block (bind via env:)")
                    continue

            uses_match = USES_RE.match(line)
            if uses_match:
                ref = uses_match.group(1).strip().strip("'\"")
                if not ref.startswith("./") and not SHA_PIN_RE.search(ref):
                    errors.append(f"{rel}:{line_no}: action '{ref}' is not pinned to a 40-char commit SHA")

            run_match = RUN_KEY_RE.match(line)
            if run_match:
                indent_len = len(run_match.group(1))
                if line.lstrip().startswith("- "):
                    indent_len += 2
                rhs = run_match.group(2).strip()
                if rhs.startswith(("|", ">")):
                    in_run_block = True
                    run_block_indent = indent_len
                elif "${{" in rhs:
                    errors.append(f"{rel}:{line_no}: expression '${{{{ ... }}}}' inside run: command (bind via env:)")
    return (errors, len(wf_files))


def check_shell_syntax(repo_root: Path) -> tuple[list[str], int]:
    """Run `bash -n` across all .sh scripts in scripts/ and commit-attribution helper."""
    sh_files = [p for p in discover_executable_scripts(repo_root) if p.suffix == ".sh"]
    errors: list[str] = []
    for sh_file in sh_files:
        proc = subprocess.run(
            ["bash", "-n", str(sh_file)],
            cwd=repo_root,
            capture_output=True,
            text=True,
            check=False,
        )
        if proc.returncode != 0:
            rel = sh_file.relative_to(repo_root).as_posix()
            detail = (proc.stderr or proc.stdout).strip().splitlines()[0] if (proc.stderr or proc.stdout).strip() else f"exit {proc.returncode}"
            errors.append(f"{rel}: {detail}")
    return (errors, len(sh_files))


def check_script_modes(repo_root: Path) -> tuple[list[str], int]:
    """Verify gradlew and tracked .sh/.py scripts are executable (100755)."""
    scripts = discover_executable_scripts(repo_root)
    if not scripts:
        return (["No repository scripts discovered."], 0)

    errors: list[str] = []
    is_windows = os.name == "nt"
    rel_paths = [p.relative_to(repo_root).as_posix() for p in scripts]

    if not is_windows:
        for script_path, rel in zip(scripts, rel_paths):
            if not os.access(script_path, os.X_OK):
                errors.append(f"{rel}: missing executable (+x) filesystem permission")

    if (repo_root / ".git").exists():
        proc = subprocess.run(
            ["git", "ls-files", "-s", "--", *rel_paths],
            cwd=repo_root,
            capture_output=True,
            text=True,
            check=False,
        )
        if proc.returncode == 0:
            for line in proc.stdout.splitlines():
                line = line.strip()
                if not line:
                    continue
                if not line.startswith("100755 "):
                    errors.append(f"Git index mode must be 100755: {line}")

    return (errors, len(scripts))


def check_commit_messages(repo_root: Path, rev_range: str) -> tuple[list[str], int]:
    """Validate non-merge commits in rev_range using validate_commit_msg.sh."""
    validator = repo_root / ".agents/skills/agent-commit-attribution/scripts/validate_commit_msg.sh"
    if not validator.is_file():
        return ([f"Commit validator not found: {validator}"], 0)

    rev_proc = subprocess.run(
        ["git", "rev-list", "--no-merges", rev_range],
        cwd=repo_root,
        capture_output=True,
        text=True,
        check=False,
    )
    if rev_proc.returncode != 0:
        detail = (rev_proc.stderr or rev_proc.stdout).strip()
        return ([f"Unable to list commits for range '{rev_range}': {detail}"], 0)

    shas = [line.strip() for line in rev_proc.stdout.splitlines() if line.strip()]
    errors: list[str] = []
    for sha in shas:
        msg_proc = subprocess.run(
            ["git", "log", "-1", "--pretty=%B", sha],
            cwd=repo_root,
            capture_output=True,
            text=True,
            check=False,
        )
        val_proc = subprocess.run(
            ["bash", str(validator), "-"],
            cwd=repo_root,
            input=msg_proc.stdout,
            capture_output=True,
            text=True,
            check=False,
        )
        if val_proc.returncode != 0:
            short_sha = sha[:7]
            detail = (val_proc.stderr or val_proc.stdout).strip()
            errors.append(f"Commit {short_sha} failed validation:\n{detail}")
    return (errors, len(shas))


def build_arg_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description="Run WeMi Light Control repository hygiene checks.")
    parser.add_argument("--repo-root", default=str(Path(__file__).resolve().parent.parent))
    parser.add_argument("--max-kotlin-lines", type=int, default=DEFAULT_MAX_KOTLIN_LINES)
    parser.add_argument("--max-agents-md-bytes", type=int, default=DEFAULT_MAX_AGENTS_MD_BYTES)
    parser.add_argument("--skip-kotlin-lines", action="store_true")
    parser.add_argument("--skip-links", action="store_true")
    parser.add_argument("--skip-agents-size", action="store_true")
    parser.add_argument("--skip-workflows", action="store_true")
    parser.add_argument("--skip-shell-syntax", action="store_true")
    parser.add_argument("--skip-script-modes", action="store_true")
    parser.add_argument(
        "--check-commits",
        default="",
        help="Optional git revision range (e.g. origin/main..HEAD) to validate commit messages.",
    )
    return parser


def main(argv: list[str] | None = None) -> int:
    args = build_arg_parser().parse_args(argv)
    repo_root = Path(args.repo_root).resolve()
    failures: list[str] = []

    if not args.skip_kotlin_lines:
        kt_errors, kt_count, max_seen, max_file = check_kotlin_line_budget(repo_root, args.max_kotlin_lines)
        if kt_errors:
            failures.extend(f"[kotlin-lines] {err}" for err in kt_errors)
        else:
            print(f"Kotlin Line Budget OK: {kt_count}/{kt_count} .kt files < {args.max_kotlin_lines} lines (max {max_seen}L in {max_file})")

    if not args.skip_links:
        link_errors, md_count = check_markdown_links(repo_root)
        if link_errors:
            failures.extend(f"[markdown-links] {err}" for err in link_errors)
        else:
            print(f"Markdown Links OK: 0 broken relative links across {md_count} active docs/skills")

    if not args.skip_agents_size:
        size_errors, size_bytes = check_agents_md_size(repo_root, args.max_agents_md_bytes)
        if size_errors:
            failures.extend(f"[agents-md] {err}" for err in size_errors)
        elif size_bytes > 0:
            print(f"AGENTS.md Size OK: {size_bytes}/{args.max_agents_md_bytes} bytes")

    if not args.skip_workflows:
        wf_errors, wf_count = check_workflow_security(repo_root)
        if wf_errors:
            failures.extend(f"[workflows] {err}" for err in wf_errors)
        elif wf_count > 0:
            print(f"Workflow Security OK: {wf_count}/{wf_count} workflows SHA-pinned with safe env bindings")

    if not args.skip_shell_syntax:
        sh_errors, sh_count = check_shell_syntax(repo_root)
        if sh_errors:
            failures.extend(f"[shell-syntax] {err}" for err in sh_errors)
        else:
            print(f"Shell Syntax OK: {sh_count}/{sh_count} shell scripts passed bash -n")

    if not args.skip_script_modes:
        mode_errors, script_count = check_script_modes(repo_root)
        if mode_errors:
            failures.extend(f"[script-modes] {err}" for err in mode_errors)
        else:
            print(f"Script Modes OK: {script_count}/{script_count} scripts are executable (100755)")

    rev_range = (args.check_commits or "").strip()
    if rev_range:
        commit_errors, commit_count = check_commit_messages(repo_root, rev_range)
        if commit_errors:
            failures.extend(f"[commit-msg] {err}" for err in commit_errors)
        else:
            print(f"Commit Messages OK: {commit_count} commit(s) validated in '{rev_range}'")

    if failures:
        print("Repository hygiene check failed:", file=sys.stderr)
        for item in failures:
            print(f"  - {item}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
