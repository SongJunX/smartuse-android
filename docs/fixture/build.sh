#!/usr/bin/env bash
# Build a separate, offline Android test surface. Never installs software or changes settings.
set -eu
cd "$(dirname "$0")"
: "${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK location}"
tools="$ANDROID_HOME/build-tools/35.0.0"
sdk="$ANDROID_HOME/platforms/android-35/android.jar"
keystore="${ANDROID_USER_HOME:-$HOME/.android}/debug.keystore"
test -f "$keystore" || { echo 'Run ./gradlew assembleDebug before building the fixture.' >&2; exit 1; }
mkdir -p build
cd build
javac --release 8 -classpath "$sdk" -d . ../Board.java
"$tools/d8" --lib "$sdk" --min-api 29 local/automation/board/Board.class
"$tools/aapt" package -f -M ../AndroidManifest.xml -I "$sdk" -F raw.apk
"$tools/aapt" add raw.apk classes.dex
"$tools/zipalign" -f 4 raw.apk Board.apk
"$tools/apksigner" sign --ks "$keystore" --ks-pass pass:android --key-pass pass:android Board.apk
"$tools/apksigner" verify Board.apk
echo "Built $PWD/Board.apk"
