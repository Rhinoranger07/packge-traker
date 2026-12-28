#!/usr/bin/env bash
# Builds a signed APK without Gradle. See README.md for setup.
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_HOME:?Set ANDROID_HOME to your Android SDK folder}"
BT="$ANDROID_HOME/build-tools/35.0.0"
JAR="$ANDROID_HOME/platforms/android-35/android.jar"
ZX=libs/core-3.4.1.jar
KEY="${KEYSTORE:-release.jks}"
ALIAS="${KEY_ALIAS:-release}"
source version.properties

for f in "$BT/aapt2" "$BT/d8" "$BT/zipalign" "$BT/apksigner" "$JAR"; do
  [ -e "$f" ] || { echo "Missing: $f"; exit 1; }
done
# Never create a key here: a different key cannot update an installed app.
[ -f "$KEY" ] || { echo "Missing $KEY. Copy your release.jks here (first release: see README.md)."; exit 1; }
LAST=$(cat .last_release 2>/dev/null || echo 0)
[ "$VERSION_CODE" -gt "$LAST" ] || { echo "Raise VERSION_CODE in version.properties (last release: $LAST)."; exit 1; }

if [ ! -f "$ZX" ]; then
  curl -fL -o "$ZX.part" https://repo1.maven.org/maven2/com/google/zxing/core/3.4.1/core-3.4.1.jar
  mv "$ZX.part" "$ZX"
fi

./test.sh
rm -rf build && mkdir -p build/classes build/dex build/gen
"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -I "$JAR" --manifest AndroidManifest.xml \
  --min-sdk-version 24 --target-sdk-version 35 \
  --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" \
  --java build/gen -o build/unsigned.apk build/res.zip
javac --release 8 -encoding utf-8 -classpath "$JAR:$ZX" -d build/classes src/com/packagetracker/app/*.java build/gen/com/packagetracker/app/R.java
"$BT/d8" --release --min-api 24 --lib "$JAR" --output build/dex $(find build/classes -name '*.class') "$ZX"
(cd build/dex && zip -q ../unsigned.apk classes*.dex)
"$BT/zipalign" -f 4 build/unsigned.apk build/aligned.apk
OUT="build/PackageTracker-$VERSION_NAME.apk"
"$BT/apksigner" sign --ks "$KEY" --ks-key-alias "$ALIAS" ${KS_PASS:+--ks-pass env:KS_PASS} --out "$OUT" build/aligned.apk
"$BT/apksigner" verify "$OUT"
echo "$VERSION_CODE" > .last_release
echo "Built $OUT"
