#!/usr/bin/env bash
set -euo pipefail
OUT=$(realpath "$1"); cd "$(dirname "$0")/.."; T=$(mktemp -d)
SM="$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager"; BT=$(ls -d "$ANDROID_HOME"/build-tools/3[5-9].* | grep -v rc | sort -V | tail -1)
IMG="system-images;android-35;google_apis;x86_64"
(yes 2>/dev/null || true) | "$SM" --install "$IMG" emulator platform-tools "platforms;android-35" > "$T/sdk.log" 2>&1 & SDK=$!
echo "== 計算與合併"
curl -fsSL -o "$T/json.jar" https://repo1.maven.org/maven2/org/json/json/20240303/json-20240303.jar
echo "3cf6cd6892e32e2b4c1c39e0f52f5248a2f5b37646fdfbb79a66b46b618414ed  $T/json.jar" | sha256sum -c -
javac -proc:none -encoding UTF-8 -cp "$T/json.jar" -d "$T/t" src/io/github/kevinwang3612/checkin/Core.java test/CoreTest.java
java -cp "$T/json.jar:$T/t" io.github.kevinwang3612.checkin.CoreTest
wait $SDK || { tail -20 "$T/sdk.log"; exit 1; }
echo "== 打包"
bash build.sh . "$T/real.apk" 1; ls -l "$T/real.apk"
# 測試版：只把 GitHub 網址換成本機的假伺服器
cp -r . "$T/fake"; sed -i 's#"https://api.github.com";#"http://10.0.2.2:8000";#' "$T/fake/src/io/github/kevinwang3612/checkin/Sync.java"; sed -i 's/usesCleartextTraffic="false"/usesCleartextTraffic="true" android:debuggable="true"/' "$T/fake/AndroidManifest.xml"
cp -r "$T/fake" "$T/small"; sed -i 's/views(this, true)/views(this, false)/; s/LayoutParams(-1, Ui.dp(this, 172))/LayoutParams(Ui.dp(this, 160), Ui.dp(this, 150))/' "$T/small/src/io/github/kevinwang3612/checkin/MainActivity.java"
keytool -genkeypair -keystore "$T/d.p12" -storetype PKCS12 -storepass testtest -alias t -keyalg RSA -keysize 2048 -dname CN=test -validity 30 2>/dev/null
for v in fake small; do bash build.sh "$T/$v" "$T/$v.u.apk" 1; "$BT/apksigner" sign --ks "$T/d.p12" --ks-pass pass:testtest --out "$T/$v.apk" "$T/$v.u.apk"; done
echo "== 虛擬手機"
export ANDROID_AVD_HOME="$HOME/.android/avd"; mkdir -p "$ANDROID_AVD_HOME"; df -h / | tail -1
trap '[ $? = 0 ] || { echo "== 模擬器紀錄"; tail -40 "$T/emu.log"; adb devices; }' EXIT
sudo chmod 666 /dev/kvm; export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
echo no | "$ANDROID_HOME/cmdline-tools/latest/bin/avdmanager" create avd -n p -k "$IMG" -d pixel_6 > /dev/null
nohup emulator -avd p -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect -memory 3072 > "$T/emu.log" 2>&1 &
timeout 240 adb wait-for-device; timeout 240 bash -c 'until [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d "\r")" = 1 ]; do sleep 2; done'; sleep 12
adb install -r "$T/fake.apk"
timeout 600 python3 -u test/e2e.py "$OUT"
adb install -r "$T/small.apk"; adb shell am start -W -n io.github.kevinwang3612.checkin/.MainActivity >/dev/null; sleep 3; adb exec-out screencap -p > "$OUT/10-small.png"
adb emu kill || true
