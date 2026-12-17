#!/usr/bin/env bash
set -euo pipefail
capture() { adb logcat -d -s SocialOrbitBoot:I AndroidRuntime:E chromium:E > social-orbit-runtime.log || true; adb exec-out screencap -p > social-orbit-android.png || true; }
trap capture EXIT
adb install Social-Orbit.apk
adb logcat -c
adb shell am start -W -n in.doz.socialorbit/.MainActivity
wait_for() {
  local file="$1" pattern="$2"
  for i in $(seq 1 8); do
    sleep 5
    adb shell uiautomator dump /sdcard/doz-window.xml >/dev/null 2>&1 || continue
    adb pull /sdcard/doz-window.xml "$file" >/dev/null 2>&1 || continue
    grep -Fq "$pattern" "$file" && return 0
  done
  cat "$file" || true
  adb logcat -d -s SocialOrbitBoot:I AndroidRuntime:E chromium:E || true
  return 1
}
wait_for doz-window.xml 'Set up your workspace'
adb shell pidof in.doz.socialorbit
adb logcat -d -s SocialOrbitBoot:I | grep 'Workspace rendered'
# Verify the actual UI rather than only the launch process; the browser suite covers the full workflow.
adb exec-out screencap -p > social-orbit-android.png
echo 'PASS: Android package installed, main activity started and workspace onboarding rendered.'
