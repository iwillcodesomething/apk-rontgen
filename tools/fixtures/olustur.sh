#!/usr/bin/env bash
# Sentetik (bizim ürettiğimiz, kod içermeyen, zararsız) test APK'lerini üretir.
# Çıktı: core-analysis/src/test/resources/apks/*.apk
# Gerekli: ANDROID_HOME (platforms;android-36, build-tools;36.0.0), keytool.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
root="$(cd "$here/../.." && pwd)"
bt="$(ls -d "${ANDROID_HOME:?}"/build-tools/*/ | sort -V | tail -1)"
jar="$ANDROID_HOME/platforms/android-36/android.jar"
out="$root/core-analysis/src/test/resources/apks"
work="$(mktemp -d)"; trap 'rm -rf "$work"' EXIT
mkdir -p "$out"

key() { # ad dname
  keytool -genkeypair -keystore "$work/$1.p12" -storetype PKCS12 -alias k -keyalg RSA -keysize 2048 \
    -validity 10000 -storepass sentetik -keypass sentetik -dname "$2" >/dev/null 2>&1
}
key debug "CN=Android Debug, O=Android, C=US"
key normal "CN=Sentetik Temiz, O=APK Rontgen Test, C=TR"

build() { # ad min target imza-anahtarı imza-bayrakları...
  local name="$1" min="$2" target="$3" keyname="$4"; shift 4
  local src="$here/$name"
  rm -rf "$work/$name"; mkdir -p "$work/$name"
  "$bt/aapt2" compile --dir "$src/res" -o "$work/$name/res.zip"
  "$bt/aapt2" link -o "$work/$name/u.apk" -I "$jar" --manifest "$src/AndroidManifest.xml" \
    --min-sdk-version "$min" --target-sdk-version "$target" --version-code 7 --version-name "1.2.3" \
    "$work/$name/res.zip"
  if [ -d "$src/java" ]; then
    mkdir -p "$work/$name/cls" "$work/$name/dex"
    find "$src/java" -name '*.java' > "$work/$name/srcs.txt"
    javac -nowarn -source 8 -target 8 -bootclasspath "$jar" -d "$work/$name/cls" @"$work/$name/srcs.txt" 2>/dev/null
    "$bt/d8" --release --min-api "$min" --lib "$jar" --output "$work/$name/dex" $(find "$work/$name/cls" -name '*.class')
    python3 "$here/addzip.py" "$work/$name/u.apk" classes.dex "$work/$name/dex/classes.dex"
  fi
  if [ -d "$src/lib" ]; then
    (cd "$src" && find lib -type f) | while read -r f; do python3 "$here/addzip.py" "$work/$name/u.apk" "$f" "$src/$f"; done
  fi
  "$bt/zipalign" -f 4 "$work/$name/u.apk" "$work/$name/a.apk"
  "$bt/apksigner" sign --ks "$work/$keyname.p12" --ks-pass pass:sentetik --ks-key-alias k \
    --min-sdk-version "$min" "$@" --out "$out/$name.apk" "$work/$name/a.apk"
  rm -f "$out/$name.apk.idsig"
  echo "üretildi: $out/$name.apk"
}

build riskli 21 34 debug --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled false
build temiz 26 35 normal --v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled true
build tehlikeli 21 22 normal --v1-signing-enabled true --v2-signing-enabled false --v3-signing-enabled false
