#!/usr/bin/env bash
# Jana changelog automatik untuk GitHub Release.
set -euo pipefail

PREV_TAG="${PREV_TAG:-}"
RANGE="${RANGE:-}"
if [ -z "${RANGE}" ]; then
  if [ -n "${PREV_TAG}" ]; then
    RANGE="${PREV_TAG}..HEAD"
  else
    RANGE="HEAD"
  fi
fi

VERSION="${VERSION:-dev}"
OUT="${1:-release-notes.md}"

{
  echo "## GhOst ${VERSION}"
  echo
  echo "### Ringkasan perubahan"
  echo
  if git rev-parse --verify "${RANGE}" >/dev/null 2>&1; then
    git log ${RANGE} --pretty=format:'- %s (%h)'
  else
    echo "- Tiada commit dalam julat ${RANGE}"
  fi
  echo
  echo
  echo "### Perubahan breaking"
  echo
  BREAKING="$(git log ${RANGE} --pretty=%s%n%b 2>/dev/null | grep -iE 'BREAKING CHANGE|^feat!' || true)"
  if [ -n "${BREAKING}" ]; then
    echo "${BREAKING}"
  else
    echo "- Tiada"
  fi
  echo
  echo
  echo "### Nota"
  echo
  echo "- APK ini ditandatangani dengan keystore release yang sama seperti release sebelumnya."
  echo "- Pasang terus di atas APK lama; data instance dikekalkan."
} > "${OUT}"

echo "Changelog ditulis ke ${OUT}"
