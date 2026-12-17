#!/usr/bin/env bash
set -euo pipefail
capture(){ adb logcat -d -s SeoOrbitBoot:I AndroidRuntime:E chromium:E > seo-orbit-runtime.log || true; adb exec-out screencap -p > seo-orbit-final.png || true; }
trap capture EXIT
adb install SEO-Orbit.apk
adb logcat -c
adb shell am start -W -n in.doz.seoorbit/.MainActivity --ez doz_ci_test true
for i in $(seq 1 8); do
 sleep 5
 adb shell uiautomator dump /sdcard/seo-window.xml >/dev/null 2>&1 || continue
 adb pull /sdcard/seo-window.xml seo-window.xml >/dev/null 2>&1 || continue
 grep -Fq 'Set up your SEO workspace' seo-window.xml && break
done
grep -Fq 'Set up your SEO workspace' seo-window.xml
adb logcat -d -s SeoOrbitBoot:I | grep 'Workspace rendered'
adb exec-out screencap -p > seo-orbit-android.png
node seo-orbit/tests/android-cdp.mjs | tee seo-orbit-native-test.log
