#!/usr/bin/env bash
# Push custom/theme to the launcher on the TV. The video build must already be installed.
#   TV_HOST=192.168.1.50 custom/scripts/push-theme.sh
set -euo pipefail
CUSTOM="$(cd "$(dirname "$0")/.." && pwd)"
: "${TV_HOST:?set TV_HOST to the TV address, e.g. TV_HOST=192.168.1.50 $0}"
"$CUSTOM/scripts/apply.sh"
FORK="${FORK:-$CUSTOM/fork}"
if [ ! -x "$FORK/tools/venv/bin/python" ] && [ ! -L "$FORK/tools/venv" ]; then
  echo "tools/venv is missing. From the repo root: python3 -m venv tools/venv && tools/venv/bin/pip install -r tools/requirements.txt" >&2
  exit 1
fi
TV_HOST="$TV_HOST" "$FORK/tools/theme.sh" "$CUSTOM/theme"
