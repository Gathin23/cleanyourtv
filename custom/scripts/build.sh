#!/usr/bin/env bash
# Apply the overlay, build the release APK, and optionally install it.
#   custom/scripts/build.sh
#   TV_HOST=192.168.1.50 custom/scripts/build.sh --install
set -euo pipefail
CUSTOM="$(cd "$(dirname "$0")/.." && pwd)"
REPO="$(cd "$CUSTOM/.." && pwd)"
INSTALL=0
if [ "${1:-}" = --install ]; then INSTALL=1; fi
"$CUSTOM/scripts/apply.sh"
FORK="${FORK:-$CUSTOM/fork}"
( cd "$FORK/launcher" && ./gradlew --no-daemon assembleRelease )
APK="$FORK/launcher/app/build/outputs/apk/release/app-release.apk"
mkdir -p "$CUSTOM/build"
cp "$APK" "$CUSTOM/build/launcher.apk"
echo "APK $CUSTOM/build/launcher.apk ($(wc -c < "$CUSTOM/build/launcher.apk" | tr -d ' ') bytes)"
if [ "$INSTALL" -eq 1 ]; then
  : "${TV_HOST:?set TV_HOST to the TV address, e.g. TV_HOST=192.168.1.50 $0 --install}"
  PY="$REPO/tools/venv/bin/python"
  [ -x "$PY" ] || { echo "run: python3 -m venv tools/venv && tools/venv/bin/pip install -r tools/requirements.txt" >&2; exit 1; }
  "$PY" -I "$REPO/tools/b64push.py" "$CUSTOM/build/launcher.apk" /data/local/tmp/cyt-launcher.apk
  "$PY" -I "$REPO/tools/tv.py" "pm install -r /data/local/tmp/cyt-launcher.apk; rm -f /data/local/tmp/cyt-launcher.apk"
  echo "installed"
fi
