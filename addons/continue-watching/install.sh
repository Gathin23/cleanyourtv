#!/usr/bin/env bash
# Build, install, grant TV listings access, and open Continue watching.
set -euo pipefail
: "${TV_HOST:?set TV_HOST to the TV IP address}"
cd "$(dirname "$0")"
TOOLS="$(cd ../../tools && pwd)"
PY=$TOOLS/venv/bin/python
[ -x "$PY" ] || PY=$TOOLS/venv/Scripts/python.exe
export MSYS_NO_PATHCONV=1
PKG=io.github.kanishksachdeva.continuewatching
tv() { "$PY" -I ../../tools/tv.py "$@"; }

if [ "${1:-}" = "--uninstall" ]; then
    tv "pm uninstall $PKG"
    exit 0
fi

[ -f local.properties ] || { [ -n "${ANDROID_HOME:-}" ] && echo "sdk.dir=${ANDROID_HOME//\\//}" > local.properties; } || true
if [ -n "${JAVA_HOME:-}" ]; then export PATH="$JAVA_HOME/bin:$PATH"; fi
./gradlew assembleRelease -q --console=plain

"$PY" -I ../../tools/b64push.py app/build/outputs/apk/release/app-release.apk /data/local/tmp/continue-watching.apk
OUT=$(tv 'pm install -r /data/local/tmp/continue-watching.apk; rm -f /data/local/tmp/continue-watching.apk')
echo "$OUT"
case "$OUT" in *Success*) ;; *) echo "ERROR: pm install failed" >&2; exit 1 ;; esac

GRANT=$(tv "pm grant $PKG android.permission.READ_TV_LISTINGS 2>&1; dumpsys package $PKG | grep -m1 'READ_TV_LISTINGS: granted=true' || true")
case "$GRANT" in
    *"granted=true"*) echo "permissions granted" ;;
    *) echo "ERROR: READ_TV_LISTINGS was not granted: $GRANT" >&2; exit 1 ;;
esac
tv "am start -n $PKG/.MainActivity >/dev/null; echo opened"
echo "Installed. Continue watching is open on the TV; press Home and answer Show card for the card."
