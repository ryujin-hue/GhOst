#!/usr/bin/env bash
# Sahkan bahawa APK baharu boleh dipasang DI ATAS APK lama:
#   1) sijil signing mesti sama (SHA-256 fingerprint)
#
# Nota: APK moden ditandatangani dengan v2/v3 (bukan v1/JAR), jadi
# "keytool -printcert -jarfile" tidak boleh digunakan - hanya apksigner.
set -euo pipefail

NEW_APK="${1:?usage: check_update_compatibility.sh <new.apk> <old.apk>}"
OLD_APK="${2:?usage: check_update_compatibility.sh <new.apk> <old.apk>}"

# Pilotkan build-tools: utamakan 36.0.0 (apksigner serasi dengan JDK 17),
# kemudian build-tools paling baru yang tersedia.
detect_build_tools() {
  if [ -n "${ANDROID_HOME:-}" ]; then
    for V in 36.0.0 35.0.1 35.0.0; do
      if [ -x "${ANDROID_HOME}/build-tools/${V}/apksigner" ]; then
        echo "${ANDROID_HOME}/build-tools/${V}"
        return 0
      fi
    done
    ls -d "${ANDROID_HOME}"/build-tools/* 2>/dev/null | sort -V | tail -1 || true
  fi
}

APKSIGNER="${APKSIGNER:-}"
if [ -z "${APKSIGNER}" ]; then
  BUILD_TOOLS="$(detect_build_tools)"
  if [ -n "${BUILD_TOOLS}" ]; then
    APKSIGNER="${BUILD_TOOLS}/apksigner"
  else
    APKSIGNER="apksigner"
  fi
fi

echo "Menggunakan apksigner: ${APKSIGNER}"

cert_of() {
  # `|| true`: jika apksigner tiada atau gagal, biarkan CERT kosong supaya
  # pemeriksaan di bawah memberi mesej ralat yang jelas (bukan kod 127 samar).
  "${APKSIGNER}" verify --print-certs "${1}" 2>/dev/null \
    | awk -F': ' '/SHA-256 digest/ {print tolower($2); exit}' || true
}

NEW_CERT="$(cert_of "${NEW_APK}")"
OLD_CERT="$(cert_of "${OLD_APK}")"

if [ -z "${NEW_CERT}" ] || [ -z "${OLD_CERT}" ]; then
  echo "Gagal membaca sijil signing (apksigner tidak dijumpai / tidak berfungsi?)" >&2
  echo "APKSIGNER=${APKSIGNER}" >&2
  exit 1
fi

echo "Cert lama  : ${OLD_CERT}"
echo "Cert baharu: ${NEW_CERT}"

if [ "${NEW_CERT}" != "${OLD_CERT}" ]; then
  echo "GAGAL: sijil signing berbeza - APK baharu TIDAK boleh update di atas APK lama." >&2
  exit 1
fi

echo "OK: sijil signing sama -> update di atas APK lama dibenarkan."
