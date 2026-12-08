#!/usr/bin/env bash
# Checks the Markdown that GitHub renders: relative links, heading anchors,
# duplicate headings, fence languages, and trailing whitespace.
set -euo pipefail

cd "$(dirname "$0")/.."

python3 - <<'PY'
from __future__ import annotations

import pathlib
import re
import sys
import urllib.parse

ROOT = pathlib.Path(".")
SKIP = {".git", "node_modules", ".codebase-memory", "app/build", ".gradle", "build"}

FENCE = re.compile(r"^(\s*)(`{3,}|~{3,})(.*)$")
HEADING = re.compile(r"^(#{1,6})\s+(.*?)\s*#*\s*$")
LINK = re.compile(r"!?\[[^\]]*\]\(\s*<?([^)\s>]+)>?(?:\s+\"[^\"]*\")?\s*\)")
IMG_SRC = re.compile(r"<img\b[^>]*\bsrc=\"([^\"]+)\"", re.IGNORECASE)


def files() -> list[pathlib.Path]:
    return sorted(
        p for p in ROOT.rglob("*.md")
        if not any(part in SKIP for part in p.parts)
    )


def slug(text: str) -> str:
    text = re.sub(r"<[^>]+>", "", text)
    text = text.replace("`", "")
    text = text.strip().lower()
    out = []
    for ch in text:
        if ch.isalnum() or ch in "-_":
            out.append(ch)
        elif ch.isspace():
            out.append("-")
    return "".join(out)


def anchors(path: pathlib.Path) -> set[str]:
    result: set[str] = set()
    counts: dict[str, int] = {}
    in_fence = False
    for line in path.read_text(encoding="utf-8").splitlines():
        match = FENCE.match(line)
        if match:
            in_fence = not in_fence
            continue
        if in_fence:
            continue
        heading = HEADING.match(line)
        if heading:
            base = slug(heading.group(2))
            count = counts.get(base, 0)
            counts[base] = count + 1
            result.add(base if count == 0 else f"{base}-{count}")
    return result


def check_file(path: pathlib.Path, all_files: set[pathlib.Path]) -> list[str]:
    errors: list[str] = []
    lines = path.read_text(encoding="utf-8").splitlines()
    in_fence = False
    fence_marker: str | None = None
    h1_count = 0
    previous_level = 0
    seen_headings: dict[str, int] = {}

    for number, line in enumerate(lines, 1):
        fence = FENCE.match(line)
        if fence:
            marker, info = fence.group(2), fence.group(3).strip()
            if not in_fence:
                in_fence = True
                fence_marker = marker
                if not info:
                    errors.append(f"{path}:{number}: fenced code block has no language")
            elif (
                marker[0] == fence_marker[0]
                and len(marker) >= len(fence_marker)
                and not info
            ):
                in_fence = False
                fence_marker = None
            continue

        if in_fence:
            continue

        if line.rstrip() != line:
            errors.append(f"{path}:{number}: trailing whitespace")
        if "\t" in line:
            errors.append(f"{path}:{number}: tab character")

        heading = HEADING.match(line)
        if heading:
            level = len(heading.group(1))
            text = heading.group(2)
            if level == 1:
                h1_count += 1
            if previous_level and level > previous_level + 1:
                errors.append(
                    f"{path}:{number}: heading jumps from H{previous_level} to H{level}"
                )
            previous_level = level
            # Keep a Changelog repeats `### Added`/`### Fixed` in every
            # version; only duplicates inside one version are an error.
            if path.name == "CHANGELOG.md" and level == 2:
                seen_headings.clear()
            key = text.strip().lower()
            if key in seen_headings:
                errors.append(f"{path}:{number}: duplicate heading \"{text}\"")
            seen_headings[key] = number

        for link in LINK.finditer(line):
            target = link.group(1).strip()
            if target.startswith(("http://", "https://", "mailto:", "tel:", "data:", "#")):
                if not target.startswith("#"):
                    continue
                target_path = path
                anchor = target[1:]
            else:
                raw_path, _, anchor = target.partition("#")
                raw_path = urllib.parse.unquote(raw_path)
                if not raw_path:
                    target_path = path
                else:
                    candidate = (path.parent / raw_path).resolve()
                    try:
                        target_path = candidate.relative_to(ROOT.resolve())
                    except ValueError:
                        errors.append(f"{path}:{number}: link leaves the repository: {target}")
                        continue
                    if candidate.is_dir():
                        if anchor:
                            errors.append(f"{path}:{number}: anchor points at a directory: {target}")
                        continue
                    if not candidate.exists():
                        errors.append(f"{path}:{number}: missing link target: {target}")
                        continue

            if anchor:
                if target_path not in all_files:
                    errors.append(
                        f"{path}:{number}: anchor target is not a Markdown file: {target}"
                    )
                    continue
                if anchor not in anchors(target_path):
                    errors.append(f"{path}:{number}: missing anchor: {target}")

        for image in IMG_SRC.finditer(line):
            raw = image.group(1).strip()
            if raw.startswith(("http://", "https://", "data:")):
                continue
            candidate = (path.parent / urllib.parse.unquote(raw)).resolve()
            try:
                candidate.relative_to(ROOT.resolve())
            except ValueError:
                errors.append(f"{path}:{number}: image leaves the repository: {raw}")
                continue
            if not candidate.exists():
                errors.append(f"{path}:{number}: missing image: {raw}")

    if path.name != "pull_request_template.md" and h1_count != 1:
        errors.append(f"{path}: expected exactly one H1, found {h1_count}")

    return errors


def main() -> int:
    all_paths = files()
    all_set = {p.resolve().relative_to(ROOT.resolve()) for p in all_paths}
    errors: list[str] = []
    for path in all_paths:
        errors.extend(check_file(path, all_set))

    if errors:
        print("\n".join(errors))
        print(f"\n{len(errors)} documentation error(s).", file=sys.stderr)
        return 1

    print(f"Documentation check passed ({len(all_paths)} files).")
    return 0


if __name__ == "__main__":
    sys.exit(main())
PY
