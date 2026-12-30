#!/usr/bin/env bash
# 用法：build.sh <來源資料夾> <輸出 apk> <版本號>。只用 Android SDK 內建工具，不依賴任何第三方套件。
set -euo pipefail
S=$1 OUT=$2 VER=$3
BT=$(ls -d "$ANDROID_HOME"/build-tools/3[5-9].* | grep -v rc | sort -V | tail -1); JAR="$ANDROID_HOME/platforms/android-35/android.jar"
W=$(mktemp -d); mkdir "$W/gen" "$W/cls"
"$BT/aapt2" compile --dir "$S/res" -o "$W/res.zip"
"$BT/aapt2" link -I "$JAR" --manifest "$S/AndroidManifest.xml" --java "$W/gen" --min-sdk-version 28 --target-sdk-version 35 --version-code "$VER" --version-name "1.$VER" -o "$W/app.apk" "$W/res.zip"
javac -proc:none -encoding UTF-8 -Xlint:-options -source 17 -target 17 -classpath "$JAR" -d "$W/cls" $(find "$S/src" "$W/gen" -name '*.java')
"$BT/d8" --release --min-api 28 --lib "$JAR" --output "$W" $(find "$W/cls" -name '*.class')
(cd "$W" && zip -qj app.apk classes.dex)
"$BT/zipalign" -f 4 "$W/app.apk" "$OUT"
