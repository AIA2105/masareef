#!/bin/bash
# Build an unsigned Android APK with aapt2, javac, d8, and zipalign.
set -e

: "${JAVA_HOME:?Set JAVA_HOME to a JDK 17 installation}"
: "${ANDROID_SDK_ROOT:?Set ANDROID_SDK_ROOT to an Android SDK installation}"
export PATH="$JAVA_HOME/bin:$PATH"
export LANG=C.UTF-8
BT="${ANDROID_SDK_ROOT}/build-tools/34.0.0"
PLAT="${ANDROID_SDK_ROOT}/platforms/android-34/android.jar"
cd "$(dirname "$0")"
rm -rf build
mkdir -p build/gen build/classes build/dex
echo "[1/5] aapt2 compile"
"$BT/aapt2" compile --dir res -o build/res.zip
echo "[2/5] aapt2 link"
"$BT/aapt2" link -o build/base.apk -I "$PLAT" --manifest AndroidManifest.xml -R build/res.zip \
  --java build/gen --min-sdk-version 21 --target-sdk-version 34 \
  -A assets \
  --auto-add-overlay
echo "[3/5] javac"
find src build/gen -name '*.java' > build/sources.txt
javac -source 8 -target 8 -encoding UTF-8 -classpath "$PLAT" -d build/classes @build/sources.txt
echo "[4/5] d8"
find build/classes -name '*.class' > build/classes.txt
"$BT/d8" --lib "$PLAT" --min-api 21 --output build/dex @build/classes.txt
echo "[5/5] package"
python3 - <<'PY'
import zipfile
zin = zipfile.ZipFile('build/base.apk')
zout = zipfile.ZipFile('build/unsigned.apk', 'w')
for item in zin.infolist():
    data = zin.read(item.filename)
    zi = zipfile.ZipInfo(item.filename, (1980, 1, 1, 0, 0, 0))
    zi.compress_type = zipfile.ZIP_STORED if item.filename == 'resources.arsc' else zipfile.ZIP_DEFLATED
    zout.writestr(zi, data)
zi = zipfile.ZipInfo('classes.dex', (1980, 1, 1, 0, 0, 0))
zi.compress_type = zipfile.ZIP_DEFLATED
zout.writestr(zi, open('build/dex/classes.dex', 'rb').read())
zout.close(); zin.close()
PY
"$BT/zipalign" -f 4 build/unsigned.apk build/aligned.apk
printf "%s\n" "Unsigned, aligned APK: build/aligned.apk"
