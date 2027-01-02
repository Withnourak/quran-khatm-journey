#!/bin/sh
# Builds download/khatm.apk. Debian/Ubuntu packages: aapt apksigner zipalign dalvik-exchange libandroid-23-java default-jdk-headless
# KEYSTORE (path) and KEYPASS (password) name the signing key, which is not kept in this repository.
set -e
cd "$(dirname "$0")"; unset JAVA_TOOL_OPTIONS
J=/usr/lib/android-sdk/platforms/android-23/android.jar; rm -rf build; mkdir -p build/gen build/cls ../download
./ort.sh
cp ../index.html ../version.json assets/
aapt package -f -m -0 arsc -J build/gen -S res -A assets -M AndroidManifest.xml -I $J --min-sdk-version 24 --target-sdk-version 36 --version-code 33 --version-name "$(python3 -c 'import json;print(json.load(open("../version.json"))["web"])')" -F build/a.apk
javac -nowarn -source 8 -target 8 -bootclasspath $J -encoding UTF-8 -cp build-ort/cls -d build/cls $(find src build/gen -name '*.java')
dalvik-exchange --dex --min-sdk-version=24 --output=build/classes.dex build/cls build-ort/cls
(cd build && aapt add a.apk classes.dex >/dev/null && cp -r ../build-ort/lib . && aapt add a.apk lib/*/*.so >/dev/null)
zipalign -f -p 4 build/a.apk build/b.apk
apksigner sign --ks "$KEYSTORE" --ks-pass env:KEYPASS --out ../download/khatm.apk build/b.apk
apksigner verify --verbose ../download/khatm.apk | head -4
