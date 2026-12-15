#!/usr/bin/env python3
"""Fail CI when generated artifacts, signing material, secrets, or stale version metadata are tracked."""
from __future__ import annotations

import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
tracked = subprocess.check_output(["git", "ls-files", "-z"], cwd=ROOT).decode().split("\0")
tracked = [p for p in tracked if p]

forbidden_suffixes = (".apk", ".aab", ".jks", ".keystore", ".p12", ".pfx", ".zip")
forbidden_parts = {".gradle", "build"}
problems: list[str] = []

for raw in tracked:
    path = Path(raw)
    lower = raw.lower()
    if lower.endswith(forbidden_suffixes):
        problems.append(f"generated/archive/signing artifact is tracked: {raw}")
    if path.name == "local.properties" or any(part in forbidden_parts for part in path.parts):
        problems.append(f"local/generated build file is tracked: {raw}")

def read_version_property(name: str) -> str | None:
    props = (ROOT / "gradle.properties").read_text(encoding="utf-8")
    match = re.search(rf"(?m)^{re.escape(name)}=(.+)$", props)
    return match.group(1).strip() if match else None

version = (ROOT / "VERSION").read_text(encoding="utf-8").strip()
build = (ROOT / "BUILD_NUMBER").read_text(encoding="utf-8").strip()
if version != read_version_property("superhub.versionName"):
    problems.append("VERSION does not match gradle.properties superhub.versionName")
if build != read_version_property("superhub.versionCode"):
    problems.append("BUILD_NUMBER does not match gradle.properties superhub.versionCode")

secret_patterns = [
    re.compile(r"-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----"),
    re.compile(r"\bgh[pousr]_[A-Za-z0-9]{30,}\b"),
    re.compile(r"\bAKIA[0-9A-Z]{16}\b"),
    re.compile(r"\bxox[baprs]-[A-Za-z0-9-]{10,}\b"),
]
for raw in tracked:
    path = ROOT / raw
    if not path.is_file() or path.stat().st_size > 2_000_000:
        continue
    try:
        content = path.read_text(encoding="utf-8")
    except (UnicodeDecodeError, OSError):
        continue
    for pattern in secret_patterns:
        if pattern.search(content):
            problems.append(f"possible secret material found in tracked text file: {raw}")
            break

readme = (ROOT / "README.md").read_text(encoding="utf-8")
for target in re.findall(r"\[[^\]]+\]\(([^)]+)\)", readme):
    target = target.split("#", 1)[0].strip()
    if not target or target.startswith(("https://", "http://", "mailto:")):
        continue
    if not (ROOT / target).exists():
        problems.append(f"README link target does not exist: {target}")

if problems:
    print("Repository hygiene FAILED:")
    for problem in problems:
        print(f"- {problem}")
    sys.exit(1)

print(f"Repository hygiene passed ({len(tracked)} tracked files); version/build and README links are consistent.")
