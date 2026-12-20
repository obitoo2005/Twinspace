set -euo pipefail
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/emulator:$ANDROID_HOME/platform-tools:$PATH"
image="system-images;android-$1;google_apis;x86_64"
sdkmanager "emulator" "$image"
echo no | avdmanager create avd -n test -k "$image" --force
emulator -avd test -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect -no-metrics > emulator.log 2>&1 &
trap 'adb logcat -d -s AndroidRuntime:E PackageInstaller:E | tail -100 || true; tail -15 emulator.log; adb emu kill || true' EXIT
timeout 240 bash -c 'until adb shell getprop sys.boot_completed 2>/dev/null | grep -q 1; do sleep 3; done'
adb shell input keyevent 82
bash ci/test.sh
