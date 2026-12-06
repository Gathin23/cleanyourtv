#!/usr/bin/env bash
# Send servers.json (the addresses and API keys of Sonarr and Radarr) to Releases on the TV, then open it.
# Build and install the add-on first (README.md). The keys travel as a file, never on a command line.
#
# Usage: TV_HOST=192.168.1.50 addons/releases/setup.sh                # servers.json from this folder
#        TV_HOST=192.168.1.50 addons/releases/setup.sh ~/servers.json # any file
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
FILE="${1:-$HERE/servers.json}"
[ -f "$FILE" ] || { echo "no file $FILE (copy servers.example.json to servers.json and edit it)" >&2; exit 1; }
: "${TV_HOST:?set TV_HOST to the TV IP address, e.g. TV_HOST=192.168.1.50 $0}"
FILE="$(cd "$(dirname "$FILE")" && pwd)/$(basename "$FILE")"
# Git Bash on Windows: the venv's Python wants C:/... rather than /c/...
if command -v cygpath >/dev/null 2>&1; then FILE="$(cygpath -m "$FILE")"; fi
cd "$HERE"
TOOLS="$(cd ../../tools && pwd)"
PY=$TOOLS/venv/bin/python
[ -x "$PY" ] || PY=$TOOLS/venv/Scripts/python.exe
[ -x "$PY" ] || { echo "run: python3 -m venv tools/venv && tools/venv/bin/pip install -r tools/requirements.txt (Windows: python -m venv tools\venv, then tools\venv\Scripts\python.exe -m pip install -r tools\requirements.txt)" >&2; exit 1; }
export MSYS_NO_PATHCONV=1
"$PY" -I -c 'import json, sys; json.load(open(sys.argv[1]))' "$FILE" || { echo "$FILE is not valid JSON" >&2; exit 1; }
PKG=dev.mpauwels.releases
STAGE=/data/local/tmp/releases-servers.json
# Script paths stay relative: with MSYS_NO_PATHCONV, Git Bash would hand Windows Python a /c/... path.
tv() { "$PY" -I ../../tools/tv.py "$@"; }

tv "pm path $PKG; true" | grep -q package: || { echo "Releases is not on the TV: build and install it first (README.md)" >&2; exit 1; }
tv --push "$FILE" "$STAGE" >/dev/null
# tv.py does not pass the remote shell's exit status through, and `content write` can print a provider error
# and still exit 0, so success needs a marker from the remote side and an empty reply from the write. Android 8
# and 9 have no `content write` (the app reads the file from its private storage, so there is no fallback).
OUT=$(tv "if w=\$(content write --uri content://$PKG.config/servers.json < $STAGE 2>&1) && [ -z \"\$w\" ]; then rm -f $STAGE; a=\$(am start -n $PKG/.MainActivity 2>&1); case \"\$a\" in *Error*|*Exception*) printf '%s\n' \"\$a\" ;; *) echo __RELEASES_SENT__ ;; esac; else rm -f $STAGE; printf '%s\n' \"\$w\"; fi")
case "$OUT" in
  *__RELEASES_SENT__*) echo "Sent. Releases is open on the TV." ;;
  *"Unsupported operation"*) echo "$OUT" >&2; echo "ERROR: this TV (Android 8 or 9) has no 'content write', so setup.sh cannot send the servers file" >&2; exit 1 ;;
  *) echo "$OUT" >&2; echo "ERROR: the servers file was not written, or Releases did not start" >&2; exit 1 ;;
esac
