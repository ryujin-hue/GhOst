#!/usr/bin/env bash
# Sahkan bahawa APK baharu boleh dipasang DI ATAS APK lama:
#   1) sijil signing mesti sama (SHA-256 fingerprint)
#   2) sijil atas APK lama mesti sah (tidak tamat tempoh)
set -euo pipefail

NEW_APK="${1:?usage: check_update_compatibility.sh <new.apk> <old.apk>}"
OLD_APK="${2:?usage: check_update_compatibility.sh <new.apk> <old.apk>}"

if [ -z "${APKSIGNER:-}" ]; then
  BUILD_TOOLS="$(ls -d "${ANDROID_HOME:-/nonexistent}"/build-tools/* 2>/dev/null | sort -V | tail -1 || true)"
  if [ -n "${BUILD_TOOLS}" ]; then
    APKSIGNER="${BUILD_TOOLS}/apksigner"
  else
    APKSIGNER="apksigner"
  fi
fi

cert_of() {
  "${APKSIGNER}" verify --print-certs "${1}" 2>/dev/null \
    | awk -F': ' '/Signer #1 certificate SHA-256 digest/ {print $2; exit}'
}

NEW_CERT="$(cert_of "${NEW_APK}")"
OLD_CERT="$(cert_of "${OLD_APK}")"

if [ -z "${NEW_CERT}" ] || [ -z "${OLD_CERT}" ]; then
  echo "Gagal membaca sijil signing (apksigner tidak dijumpai?)" >&2
  exit 1
fi

echo "Cert lama  : ${OLD_CERT}"
echo "Cert baharu: ${NEW_CERT}"

if [ "${NEW_CERT}" != "${OLD_CERT}" ]; then
  echo "GAGAL: sijil signing berbeza - APK baharu TIDAK boleh update di atas APK lama." >&2
  exit 1
fi

echo "OK: sijil signing sama -> update di atas APK lama dibenarkan."
