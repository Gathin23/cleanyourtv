#!/usr/bin/env bash
# Build Fireplace, install it on the TV and make it the TV's screensaver.
#
# Usage: TV_HOST=192.168.1.50 addons/fireplace/build-and-install.sh
#        TV_HOST=192.168.1.50 START=1 addons/fireplace/build-and-install.sh       # and show it now
#        TV_HOST=192.168.1.50 SKIP_BUILD=1 addons/fireplace/build-and-install.sh  # install the APK tools/docker-build.sh built
#        TV_HOST=192.168.1.50 addons/fireplace/build-and-install.sh --uninstall   # previous screensaver back, app removed
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && (pwd -W 2>/dev/null || pwd))"
TOOLS="$HERE/../../tools"
: "${TV_HOST:?set TV_HOST to the TV IP address, e.g. TV_HOST=192.168.1.50 $0}"
PY="$TOOLS/venv/bin/python"
[ -x "$PY" ] || PY="$TOOLS/venv/Scripts/python.exe"
[ -x "$PY" ] || { echo "run: python3 -m venv tools/venv && tools/venv/bin/pip install -r tools/requirements.txt" >&2; exit 1; }
export MSYS_NO_PATHCONV=1
PKG=io.github.cleanyourtv.fireplace
DREAM=$PKG/.FireDream
APK="$HERE/app/build/outputs/apk/release/app-release.apk"
# The screensaver the TV had before the first run, so --uninstall can put it back.
BEFORE=/data/local/tmp/cyt-fireplace-before
tv() { "$PY" -I "$TOOLS/tv.py" "$@"; }

if [ "${1:-}" = --uninstall ]; then
  tv "if [ -f $BEFORE ]; then { read c; read e; } < $BEFORE; if [ \"\$c\" = null ]; then settings delete secure screensaver_components >/dev/null; else settings put secure screensaver_components \"\$c\"; fi; [ \"\$e\" = null ] || settings put secure screensaver_enabled \"\$e\"; rm -f $BEFORE; fi; pm uninstall $PKG; echo screensaver: \$(settings get secure screensaver_components)"
  exit 0
fi

if [ "${SKIP_BUILD:-}" != 1 ]; then
  (cd "$HERE" && ./gradlew assembleRelease -q) || { echo "build failed (JDK 17 and Android SDK 34 needed, or build in Docker: tools/docker-build.sh addons/fireplace, then SKIP_BUILD=1)" >&2; exit 1; }
fi
[ -f "$APK" ] || { echo "ERROR: no $APK; build it first (tools/docker-build.sh addons/fireplace)." >&2; exit 1; }
"$PY" -I "$TOOLS/b64push.py" "$APK" /data/local/tmp/fireplace.apk >/dev/null
OUT="$(tv 'pm install -r /data/local/tmp/fireplace.apk; rm -f /data/local/tmp/fireplace.apk')"
echo "$OUT"
case "$OUT" in *Success*) ;; *) echo "ERROR: pm install failed" >&2; exit 1 ;; esac
tv "[ -f $BEFORE ] || { settings get secure screensaver_components; settings get secure screensaver_enabled; } > $BEFORE; settings put secure screensaver_components $DREAM; settings put secure screensaver_enabled 1" >/dev/null
echo "Installed: Fireplace is the screensaver. Undo with: addons/fireplace/build-and-install.sh --uninstall"
[ -z "${START:-}" ] || tv "am start -n com.android.systemui/.Somnambulator >/dev/null; sleep 3; dumpsys dreams | grep mCurrentDreamName"
