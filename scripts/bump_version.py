#!/usr/bin/env python3
"""Naik taraf versi semantik berdasarkan commit Conventional Commits.

Peraturan (sebenar digunakan):
  feat:                    -> minor
  feat! / BREAKING CHANGE: -> major
  apa-apa commit lain      -> patch

Nota: setiap push ke `main` mencetuskan `release-apk.yml`, jadi setiap push
menghasilkan release baharu dengan versionName yang menaik secara monoton.
Commit berlabel `[skip ci]` (contohnya auto-bump `version.txt`) dilangkau.

Keluaran: versi baharu dicetak ke stdout.
"""
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
VERSION_FILE = ROOT / "version.txt"
SEMVER = re.compile(r"^(\d+)\.(\d+)\.(\d+)$")


def git(*args: str) -> str:
    try:
        return subprocess.check_output(
            ["git", *args], cwd=ROOT, stderr=subprocess.DEVNULL, text=True
        ).strip()
    except subprocess.CalledProcessError:
        return ""


def current_version() -> str:
    if VERSION_FILE.exists():
        raw = VERSION_FILE.read_text(encoding="utf-8").strip()
        if SEMVER.match(raw):
            return raw
    return "1.0.0"


def bump(version: str, level: str) -> str:
    major, minor, patch = (int(x) for x in SEMVER.match(version).groups())
    if level == "major":
        return str(major + 1) + ".0.0"
    if level == "minor":
        return str(major) + "." + str(minor + 1) + ".0"
    return str(major) + "." + str(minor) + "." + str(patch + 1)


def detect_level() -> str:
    last_tag = git("describe", "--tags", "--abbrev=0")
    rng = (last_tag + "..HEAD") if last_tag else "HEAD"
    log = git("log", rng, "--pretty=%s%n%b")
    level = "patch"
    for line in log.splitlines():
        subject = line.strip()
        if subject.startswith("feat!"):
            return "major"
        if subject.startswith("feat"):
            level = "minor"
        if "BREAKING CHANGE" in subject:
            return "major"
    return level


def main() -> int:
    level = sys.argv[1] if len(sys.argv) > 1 and sys.argv[1] in {"major", "minor", "patch"} else detect_level()
    print(bump(current_version(), level))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
