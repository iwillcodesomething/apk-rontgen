#!/usr/bin/env bash
# Derlenen APK'de yasak izin olmadığını doğrular (değişmez kural 1: internet yok).
set -euo pipefail
apk="$1"
aapt2="$(ls -d "${ANDROID_HOME:?ANDROID_HOME tanımlı değil}"/build-tools/*/ | sort -V | tail -1)aapt2"
perms="$("$aapt2" dump permissions "$apk")"
echo "$perms"
yasak=(android.permission.INTERNET android.permission.ACCESS_NETWORK_STATE com.google.android.gms.permission.AD_ID)
for p in "${yasak[@]}"; do
  if grep -q "name='$p'" <<<"$perms"; then
    echo "HATA: yasak izin bulundu: $p" >&2
    exit 1
  fi
done
echo "İzin kontrolü geçti: internet/reklam izni yok."
