#!/bin/bash
# Firebase エミュレータと仮想デバイスを起動し、エミュレータにつながるアプリを入れて開く。
# 仮想デバイスを閉じるか Ctrl+C で、起動したものをすべて止める。
#
# 使い方: scripts/run-with-emulators.sh [Gradle に渡す引数...]
# 環境変数 AVD で仮想デバイス名を選べる。省略時は一覧の先頭を使う。
set -euo pipefail
# Ctrl+C をこのスクリプトだけが受け取り、順番に止められるようにする
set -m

cd "$(dirname "$0")/.."

readonly APP_ID=net.eggc.ryoikumemo
readonly PORT=5554
readonly SERIAL="emulator-$PORT"
readonly SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
readonly ADB="$SDK/platform-tools/adb"
readonly EMULATOR="$SDK/emulator/emulator"
readonly APK=app/build/outputs/apk/debug/app-debug.apk

fail() {
    echo "エラー: $*" >&2
    exit 1
}

firebase_pid=
device_pid=
log_dir="$(mktemp -d)"

cleanup() {
    trap - EXIT
    trap '' INT TERM
    echo "終了しています..."
    # エミュレータにつながるアプリを、誤って実機に入れないようにする
    if [ -n "$device_pid" ]; then
        rm -f "$APK"
        "$ADB" -s "$SERIAL" emu kill >/dev/null 2>&1 || kill "$device_pid" 2>/dev/null || true
        wait "$device_pid" 2>/dev/null || true
    fi
    if [ -n "$firebase_pid" ]; then
        kill -INT "$firebase_pid" 2>/dev/null || true
        wait "$firebase_pid" 2>/dev/null || true
    fi
}

# 使い方: wait_for <名前> <プロセス ID> <ログ> <条件のコマンド...>
wait_for() {
    local name=$1 pid=$2 log=$3
    shift 3
    echo "$name の起動を待っています..."
    for _ in $(seq 180); do
        if ! kill -0 "$pid" 2>/dev/null; then
            tail -20 "$log" >&2
            fail "$name を起動できませんでした"
        fi
        if "$@"; then return; fi
        sleep 1
    done
    fail "$name の起動が時間内に終わりませんでした。ログ: $log"
}

# 起動直後は接続が一瞬切れることがあるので、何度か試す
run_adb() {
    local output
    for _ in $(seq 10); do
        if output="$("$ADB" -s "$SERIAL" "$@" 2>&1)"; then return; fi
        echo "やり直します: adb $1 $2"
        sleep 2
    done
    fail "adb $* に失敗しました: $output"
}

# 起動処理の最後にホーム画面が前に出るので、アプリが前に残るまで開き直す
open_app() {
    for _ in $(seq 10); do
        run_adb shell am start -n "$APP_ID/.AuthActivity"
        sleep 3
        if "$ADB" -s "$SERIAL" shell dumpsys activity activities 2>/dev/null |
            grep 'ResumedActivity' | grep "$APP_ID/" >/dev/null; then return; fi
    done
    fail "アプリを開けませんでした"
}

firebase_ready() { grep -q 'All emulators ready' "$log_dir/firebase.log"; }
device_ready() { [ "$("$ADB" -s "$SERIAL" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]; }

command -v firebase >/dev/null || fail "Firebase CLI がありません。README の準備を確認してください"
[ -x "$EMULATOR" ] || fail "Android SDK がありません: $SDK"
jdk25="$(brew --prefix openjdk@25 2>/dev/null)/libexec/openjdk.jdk/Contents/Home"
[ -x "$jdk25/bin/java" ] || fail "JDK 25 がありません。README の準備を確認してください"
jdk21=
for dir in "$HOME"/.gradle/jdks/*/jbrsdk_jcef-21*/Contents/Home; do
    if [ -x "$dir/bin/java" ]; then jdk21=$dir; fi
done
[ -n "$jdk21" ] || fail "Gradle が取得した JDK 21 がありません。Android Studio で一度ビルドしてください"
avd="${AVD:-$("$EMULATOR" -list-avds | grep -v '^INFO' | head -1)}"
[ -n "$avd" ] || fail "仮想デバイスがありません。Android Studio の Device Manager で作ってください"
# アプリのデータを消すので、普段使っている仮想デバイスには触らない
if "$ADB" devices | grep -q '^emulator-'; then
    fail "仮想デバイスがすでに動いています。閉じてから実行してください"
fi

trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM

JAVA_HOME="$jdk25" PATH="$jdk25/bin:$PATH" \
    firebase emulators:start --only auth,firestore >"$log_dir/firebase.log" 2>&1 &
firebase_pid=$!

"$EMULATOR" -avd "$avd" -port "$PORT" -read-only -no-snapshot >"$log_dir/device.log" 2>&1 &
device_pid=$!

wait_for "Firebase エミュレータ" "$firebase_pid" "$log_dir/firebase.log" firebase_ready

echo "アプリを作っています..."
JAVA_HOME="$jdk21" ./gradlew -q "$@" -PuseFirebaseEmulator=true :app:assembleDebug

wait_for "仮想デバイス $avd" "$device_pid" "$log_dir/device.log" device_ready

run_adb install -r "$APK"
run_adb shell pm clear "$APP_ID"
open_app

cat <<EOS

起動しました。アプリで「ログインせずに利用する」を選んでください。
  データの確認: http://127.0.0.1:4000
  ログ: $log_dir
  終了: 仮想デバイスを閉じるか Ctrl+C
EOS

wait "$device_pid" || true
