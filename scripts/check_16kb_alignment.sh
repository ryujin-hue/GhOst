#!/usr/bin/env bash
# Semak keselarasan 16 KB page size untuk pustaka native dalam APK.
set -euo pipefail

APK="${1:?usage: check_16kb_alignment.sh <apk>}"
ZIPALIGN="${ZIPALIGN:-$ANDROID_HOME/build-tools/36.0.0/zipalign}"

echo "== Semakan zipalign -P 16 =="
if "${ZIPALIGN}" -c -P 16 -v 4 "${APK}" >/dev/null; then
  echo "OK: semua pustaka native sejajar 16 KB"
else
  echo "GAGAL: APK tidak sejajar 16 KB" >&2
  exit 1
fi

echo "== Semakan ELF LOAD segment =="
if command -v llvm-readelf >/dev/null 2>&1; then
  TMP="$(mktemp -d)"
  unzip -o -q "${APK}" 'lib/*' -d "${TMP}" || true
  BAD=0
  for so in "${TMP}"/lib/*/*.so; do
    [ -e "${so}" ] || continue
    if llvm-readelf -l "${so}" | awk '/LOAD/ && $3 !~ /0x4000/ {found=1} END {exit found?1:0}'; then
      :
    else
      echo "WARN: ${so} mungkin tidak sejajar 16 KB"
      BAD=1
    fi
  done
  rm -rf "${TMP}"
  [ "${BAD}" -eq 0 ] && echo "OK: semua .so sejajar 16 KB"
fi
