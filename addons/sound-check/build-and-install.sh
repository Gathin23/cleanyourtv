#!/usr/bin/env bash
# Build Sound Check, install it on the TV and open it.
#
# Usage: TV_HOST=192.168.1.50 addons/sound-check/build-and-install.sh
#        TV_HOST=192.168.1.50 SKIP_BUILD=1 addons/sound-check/build-and-install.sh  # the APK tools/docker-build.sh built
#        TV_HOST=192.168.1.50 addons/sound-check/build-and-install.sh --uninstall   # remove it again
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && (pwd -W 2>/dev/null || pwd))"
TOOLS="$HERE/../../tools"
case "${1:-}" in ''|--uninstall) ;; *) echo "unknown option: $1 (only --uninstall)" >&2; exit 2 ;; esac
: "${TV_HOST:?set TV_HOST to the TV IP address, e.g. TV_HOST=192.168.1.50 $0}"
PY="$TOOLS/venv/bin/python"
[ -x "$PY" ] || PY="$TOOLS/venv/Scripts/python.exe"
[ -x "$PY" ] || { echo "run: python3 -m venv tools/venv && tools/venv/bin/pip install -r tools/requirements.txt" >&2; exit 1; }
export MSYS_NO_PATHCONV=1
PKG=io.github.betelheize.soundcheck
APK="$HERE/app/build/outputs/apk/release/app-release.apk"
REMOTE=/data/local/tmp/soundcheck.apk

# tv.py answers 0 for a command that reached the TV and failed there, so each step below looks for the TV's own word.
tv() { "$PY" -I "$TOOLS/tv.py" "$@"; }
said() { printf '%s\n' "$1" | tr -d '\r' | grep -qx "$2"; }

if [ "${1:-}" = --uninstall ]; then
  OUT="$(tv "pm uninstall $PKG")"
  echo "$OUT"
  said "$OUT" Success || { echo "ERROR: pm uninstall failed" >&2; exit 1; }
  echo "Removed: Sound Check changed nothing else on the TV."
  exit 0
fi

if [ "${SKIP_BUILD:-}" != 1 ]; then
  (cd "$HERE" && ./gradlew assembleRelease -q) || { echo "build failed (JDK 17 and Android SDK 34 needed, or build in Docker: tools/docker-build.sh addons/sound-check, then SKIP_BUILD=1)" >&2; exit 1; }
fi
[ -f "$APK" ] || { echo "ERROR: no $APK; build it first (tools/docker-build.sh addons/sound-check)." >&2; exit 1; }
"$PY" -I "$TOOLS/b64push.py" "$APK" "$REMOTE" >/dev/null || { echo "ERROR: sending the APK failed" >&2; exit 1; }
OUT="$(tv "pm install -r $REMOTE; rm -f $REMOTE")"
echo "$OUT"
said "$OUT" Success || { echo "ERROR: pm install failed" >&2; exit 1; }
OUT="$(tv "am start -n $PKG/.SoundCheckActivity")"
case "$OUT" in
  *Error*|*Exception*) echo "$OUT" >&2; echo "ERROR: it is installed but did not open" >&2; exit 1 ;;
  *Starting:*) ;;
  *) echo "$OUT" >&2; echo "ERROR: it is installed but the TV did not say that it opened" >&2; exit 1 ;;
esac
echo "Installed and opened. Undo with: addons/sound-check/build-and-install.sh --uninstall"
