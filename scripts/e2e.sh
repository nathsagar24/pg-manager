#!/usr/bin/env bash
# Runs the UI flow tests on the emulator and collects screenshots + generated PDFs.
set -uo pipefail
PKG=com.pgmanager.app
OUT=e2e-out
mkdir -p "$OUT"
fail=0

adb logcat -c
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
# Keep system pop-ups out of screenshots and the film: the emulator's launcher often hangs ("isn't responding") on CI.
adb shell settings put global hide_error_dialogs 1
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null 2>&1 || true
sleep 3

RUNNER=$PKG.test/androidx.test.runner.AndroidJUnitRunner
for t in FlowTest#fullLifecycle FlowTest#demoTour GuidedTourTest#wholeJourney; do
  echo "=== $t ==="
  adb shell am instrument -w -r -e class "$PKG.$t" $RUNNER | tee "$OUT/${t#*#}.txt"
  if grep -q "^OK (" "$OUT/${t#*#}.txt"; then echo "PASS: $t"; else echo "FAIL: $t"; fail=1; fi
done

echo "=== Filming the demo video ==="
# The launcher is the app that hangs on CI; switch it off just for filming (turning it off earlier disturbs the tests).
adb shell pm disable-user --user 0 com.google.android.apps.nexuslauncher >/dev/null 2>&1 || true
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null 2>&1 || true
sleep 3

adb shell am instrument -w -r -e class "$PKG.DemoVideo" $RUNNER | tee "$OUT/demo-video.txt"
mkdir -p "$OUT/clips"
adb pull /sdcard/Download/rentnest-demo/. "$OUT/clips/" || true
python3 scripts/stitch.py "$OUT/clips" "$OUT/RentNest-demo.mp4" || echo "WARN: stitching failed"
cp "$OUT/clips/scenes.txt" "$OUT/clips/FAIL.png" "$OUT/" 2>/dev/null; rm -rf "$OUT/clips"

mkdir -p "$OUT/shots"
adb pull /sdcard/Android/data/$PKG/files/shots/. "$OUT/shots/" || true
adb logcat -d > "$OUT/logcat.txt"
ls -la "$OUT/shots" || true
exit $fail
