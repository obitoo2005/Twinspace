set -euxo pipefail
adb install fixture/build/outputs/apk/debug/fixture-debug.apk
adb install app/build/outputs/apk/debug/app-debug.apk
adb install app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w dev.twinspace.app.test/androidx.test.runner.AndroidJUnitRunner | tee result
grep -q 'OK (2 tests)' result
for i in 1 2; do
  adb exec-out run-as dev.twinspace.app cat files/copy$i/base.apk > copy$i.apk
  adb install copy$i.apk
  adb shell am start -W -n dev.twinspace.sample.twin$i/dev.twinspace.sample.Home
  sleep 1
  adb shell dumpsys activity activities | grep -E "Resumed.*dev.twinspace.sample.twin$i/"
done
adb shell pm list packages -U dev.twinspace.sample | tee packages.txt
test "$(awk '{print $2}' packages.txt | sort -u | wc -l)" = 3
adb shell am start -W -n dev.twinspace.app/.MainActivity
sleep 2
adb shell dumpsys activity activities | grep -E "Resumed.*dev.twinspace.app/"
if [[ "$(adb shell getprop ro.build.version.sdk | tr -d '\r')" == 31 ]]; then
  adb exec-out screencap -p > home.png
  python3 ci/android12.py
  python3 ci/profile.py
fi
