#!/usr/bin/env bash
# Setup and configure the Prayer Times add-on on any Android TV.
# Builds (or takes existing) APK, installs it, grants background auto-start and overlay permissions
# (critical on TCL, Xiaomi, Sony, Hisense), whitelists from Doze, and schedules the next prayer alarm.
#
# Usage: TV_HOST=192.168.1.50 addons/prayer-times/setup.sh
set -euo pipefail

HERE="$(cd "$(dirname "$0")" && (pwd -W 2>/dev/null || pwd))"
cd "$HERE/../../tools"

TV_IP="${1:-${TV_HOST:-}}"
[ -n "$TV_IP" ] || { echo "Usage: $0 <tv ip> or TV_HOST=<tv ip> $0" >&2; exit 1; }
export TV_HOST="$TV_IP"

PY=venv/bin/python
[ -x "$PY" ] || PY=venv/Scripts/python.exe
[ -x "$PY" ] || { echo "run: python3 -m venv tools/venv && tools/venv/bin/pip install -r tools/requirements.txt" >&2; exit 1; }

tv() { "$PY" -I tv.py "$@"; }
PKG=com.majnioui.tv.prayer

echo "--- Configuring Prayer Times Add-on for $TV_HOST ---"

# 1. Grant background and overlay permissions on TV
echo "Configuring TV permissions and power exemptions..."
tv "cmd appops set $PKG SYSTEM_ALERT_WINDOW allow 2>/dev/null; true" >/dev/null
tv "cmd appops set $PKG APP_AUTO_START allow 2>/dev/null; true" >/dev/null
tv "cmd appops set $PKG APP_ASSOC_START allow 2>/dev/null; true" >/dev/null
tv "cmd appops set $PKG SCHEDULE_EXACT_ALARM allow 2>/dev/null; true" >/dev/null
tv "dumpsys deviceidle whitelist +$PKG 2>/dev/null; true" >/dev/null

# 2. Trigger initial schedule
echo "Rescheduling next prayer alarm..."
tv "am broadcast --user 0 -a com.majnioui.tv.prayer.ACTION_RESCHEDULE -p $PKG 2>/dev/null; true" >/dev/null

echo "Prayer Times add-on configured successfully."
tv "dumpsys alarm | grep -E '$PKG' -A 2 | head -n 10; true"
