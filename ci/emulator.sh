set -euo pipefail
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/emulator:$ANDROID_HOME/platform-tools:$PATH"
image="system-images;android-$1;google_apis;x86_64"
sdkmanager "emulator" "$image"
export ANDROID_AVD_HOME="$RUNNER_TEMP/avd"
mkdir -p "$ANDROID_AVD_HOME"
avdmanager create avd -n test -k "$image" --device pixel_5 --path "$ANDROID_AVD_HOME/test.avd" --force
printf 'avd.ini.encoding=UTF-8\npath=%s/test.avd\ntarget=android-%s\n' "$ANDROID_AVD_HOME" "$1" > "$ANDROID_AVD_HOME/test.ini"
emulator -list-avds
emulator -avd test -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect -no-metrics > emulator.log 2>&1 &
pid=$!
trap 'tail -30 emulator.log; timeout 6 adb logcat -d -s AndroidRuntime:E PackageInstaller:E | tail -100 || true; adb emu kill || true' EXIT
until adb shell getprop sys.boot_completed 2>/dev/null | grep -q 1; do
  kill -0 "$pid" && (( SECONDS < 420 )) || exit 1
  sleep 3
done
adb shell input keyevent 82
bash ci/test.sh
