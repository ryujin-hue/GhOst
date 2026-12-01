#!/usr/bin/env python3
"""Tulis versionCode / versionName terus ke dalam app/build.gradle.kts.

Blok yang dikawal (di dalam android.defaultConfig):

    // BEGIN GENERATED VERSION
    versionCode = 1
    versionName = "1.0.0"
    // END GENERATED VERSION

Digunakan oleh:
  - .github/workflows/release-apk.yml (auto-versioning CI/CD)
  - pembangun secara lokal: ./scripts/set_version.py 42 1.0.43
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
TARGET = ROOT / "app" / "build.gradle.kts"

BEGIN = "// BEGIN GENERATED VERSION"
END = "// END GENERATED VERSION"
PATTERN = re.compile(re.escape(BEGIN) + r".*?" + re.escape(END), re.DOTALL)
VERSION_NAME_RE = re.compile(r"^[0-9]+(\.[0-9]+){0,3}(-[0-9A-Za-z.-]+)?$")


def main() -> int:
    if len(sys.argv) < 3:
        print("Usage: set_version.py <versionCode> <versionName>", file=sys.stderr)
        return 2
    version_code = int(sys.argv[1])
    version_name = sys.argv[2].strip()
    if not VERSION_NAME_RE.match(version_name):
        print("Invalid versionName: " + version_name, file=sys.stderr)
        return 2

    source = TARGET.read_text(encoding="utf-8")
    block = (
        BEGIN + "\n"
        "        versionCode = " + str(version_code) + "\n"
        '        versionName = "' + version_name + '"\n'
        "        " + END
    )
    if not PATTERN.search(source):
        print("Marker block not found in " + str(TARGET), file=sys.stderr)
        return 1
    TARGET.write_text(PATTERN.sub(lambda _: block, source), encoding="utf-8")
    print("versionCode=" + str(version_code) + " versionName=" + version_name)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
