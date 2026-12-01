#!/usr/bin/env bash
# Semak keselarasan 16 KB page size untuk pustaka native dalam APK.
set -euo pipefail

APK="${1:?usage: check_16kb_alignment.sh <apk>}"

if [ -z "${ZIPALIGN:-}" ]; then
  BUILD_TOOLS=""
  if [ -n "${ANDROID_HOME:-}" ]; then
    for V in 36.0.0 35.0.1 35.0.0; do
      if [ -x "${ANDROID_HOME}/build-tools/${V}" ]; then BUILD_TOOLS="${ANDROID_HOME}/build-tools/${V}"; break; fi
    done
  fi
  if [ -z "${BUILD_TOOLS}" ]; then
    BUILD_TOOLS="$(ls -d "${ANDROID_HOME:-/nonexistent}"/build-tools/* 2>/dev/null | sort -V | tail -1 || true)"
  fi
  if [ -n "${BUILD_TOOLS}" ]; then
    ZIPALIGN="${BUILD_TOOLS}/zipalign"
  else
    ZIPALIGN="zipalign"
  fi
fi

if ! command -v "${ZIPALIGN}" >/dev/null 2>&1 && [ ! -x "${ZIPALIGN}" ]; then
  echo "WARNING: zipalign tidak dijumpai - semakan 16 KB dilangkau"
  exit 0
fi

echo "== Semakan zipalign -P 16 (${ZIPALIGN}) =="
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
else
  echo "llvm-readelf tidak tersedia - analisis ELF dilangkau"
fi
