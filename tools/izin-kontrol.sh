#!/usr/bin/env bash
# Derlenen APK'de yasak izin olmadığını doğrular (değişmez kural 1: internet yok).
set -euo pipefail
apk="$1"
aapt2="$(ls -d "${ANDROID_HOME:?ANDROID_HOME tanımlı değil}"/build-tools/*/ | sort -V | tail -1)aapt2"
perms="$("$aapt2" dump permissions "$apk")"
echo "$perms"
yasak=(android.permission.INTERNET android.permission.ACCESS_NETWORK_STATE com.google.android.gms.permission.AD_ID)
# İkinci argüman "play" ise: Play sürümünde kısıtlı kurma izni de olmamalı (Ekrem'in kararı, 2026-12-20).
if [ "${2:-}" = "play" ]; then yasak+=(android.permission.REQUEST_INSTALL_PACKAGES); fi
for p in "${yasak[@]}"; do
  if grep -q "name='$p'" <<<"$perms"; then
    echo "HATA: yasak izin bulundu: $p" >&2
    exit 1
  fi
done
# V11: Play sürümünde VPN hizmeti olmamalı ("İnternetsiz çalıştır" yalnızca GitHub sürümünde).
if [ "${2:-}" = "play" ] && "$aapt2" dump xmltree --file AndroidManifest.xml "$apk" | grep -q "android.permission.BIND_VPN_SERVICE"; then
  echo "HATA: Play sürümünde VPN hizmeti bulundu" >&2
  exit 1
fi
echo "İzin kontrolü geçti (${2:-github}): yasak izin yok."
