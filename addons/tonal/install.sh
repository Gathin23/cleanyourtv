#!/usr/bin/env bash
# Build Tonal, install it on an Android TV over adb, and switch on what it needs.
#   ./install.sh               build, install, grant the spectrum's audio permission, enable the background service
#   ./install.sh --uninstall   switch the service off and remove the app (the TV sounds as it came from the factory)
# Needs JDK 17+, the Android SDK (platform 34, build-tools 34.0.0) and adb already connected: adb connect <tv ip>
set -euo pipefail
cd "$(dirname "$0")"
PKG=io.github.kondus00.tonal
SVC=$PKG/.FxService

current=$(adb shell settings get secure enabled_accessibility_services | tr -d '\r')
[ "$current" = "null" ] && current=""

if [ "${1:-}" = "--uninstall" ]; then
  rest=$(printf '%s' "$current" | tr ':' '\n' | grep -v "^$PKG/" | paste -sd: - || true)
  adb shell settings put secure enabled_accessibility_services "\"$rest\""
  adb uninstall "$PKG"
  echo "Removed. The TV sounds as it came from the factory."
  exit 0
fi

./gradlew --console=plain assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
# The live spectrum reads the output mix (nothing is recorded); the normal dialog would ask the same.
adb shell pm grant "$PKG" android.permission.RECORD_AUDIO
# TCL firmware only binds an app's service while it holds the auto-start app-op.
adb shell "cmd appops set $PKG AUTO_START allow 2>/dev/null; cmd appops set $PKG APP_AUTO_START allow 2>/dev/null; appops write-settings 2>/dev/null; true"
# Android switches an updated app's accessibility service off; write the list back so it binds again.
rest=$(printf '%s' "$current" | tr ':' '\n' | grep -v "^$PKG/" | paste -sd: - || true)
adb shell settings put secure enabled_accessibility_services "\"\""
adb shell settings put secure enabled_accessibility_services "\"${rest:+$rest:}$SVC\""
adb shell settings put secure accessibility_enabled 1
echo "Installed. Open Tonal from the app grid."
