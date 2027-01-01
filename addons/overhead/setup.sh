#!/usr/bin/env bash
# Make Overhead the TV's screensaver, and set where it looks (LAT, LON), how far (RADIUS_KM), its style, units, HUD corners, centre mark,
# trails, text sizes, the runway-in-use line and the busy places,
# and how long the TV waits before it starts. Only what you pass is changed; the rest of settings.txt on the TV
# stays as it is. Install the app first with build-and-install.sh.
#
# Usage: TV_HOST=192.168.1.50 LAT=51.4700 LON=-0.4543 addons/overhead/setup.sh       # centre of the map
#        TV_HOST=192.168.1.50 RADIUS_KM=40 STYLE=chart UNITS=metric addons/overhead/setup.sh
#        TV_HOST=192.168.1.50 HUD=diagonal addons/overhead/setup.sh                  # card and clock top right and bottom left
#        TV_HOST=192.168.1.50 CENTRE_MARK=off addons/overhead/setup.sh               # no centre dot and compass
#        TV_HOST=192.168.1.50 TRAIL=full addons/overhead/setup.sh                    # each plane's whole path
#        TV_HOST=192.168.1.50 CLOCK_SIZE=150 CARD_SIZE=130 LABEL_SIZE=115 addons/overhead/setup.sh   # bigger text
#        TV_HOST=192.168.1.50 RUNWAY_INFO=on RUNWAY_AIRPORT=BUD addons/overhead/setup.sh   # Budapest's runway in use
#        TV_HOST=192.168.1.50 BUSY_PLACES=on addons/overhead/setup.sh                # busy airports while your sky is empty
#        TV_HOST=192.168.1.50 IDLE_MINUTES=10 addons/overhead/setup.sh               # start it after 10 idle minutes
#        TV_HOST=192.168.1.50 START=1 addons/overhead/setup.sh                       # and show it now
#        TV_HOST=192.168.1.50 LAT=51.4700 LON=-0.4543 addons/overhead/setup.sh --settings-only
#                                              # settings.txt only: the TV keeps its screensaver and its timeout
#        TV_HOST=192.168.1.50 addons/overhead/setup.sh --defaults                    # settings back to the defaults; the screensaver stays
#        TV_HOST=192.168.1.50 addons/overhead/setup.sh --off                         # previous screensaver and timeout back
#
# STYLE: radar, minimal, dusk, retro, chart or aurora. UNITS: aviation (ft, kt) or metric (m, km/h). HUD: rotate (all four corners, in turn) or diagonal (top right and bottom left only). CENTRE_MARK: auto (only at an airport), on or off. RADIUS_KM: 5 to 125,
# the distance from the centre to the left and right edge of the screen. TRAIL: short (about 90 s), 30s, 60s, 120s, 300s, 2km,
# 5km, 10km, 20km, 40km or full (the whole path). CLOCK_SIZE, CARD_SIZE, LABEL_SIZE: 100, 115, 130, 150, 175 or 200 (percent).
# RUNWAY_INFO: off or on (the runway in use, under the plane count). RUNWAY_AIRPORT: auto (the airport nearest the centre)
# or an IATA (BUD) or ICAO (LHBP) code. BUSY_PLACES: off or on (visit busy airports while nothing is in the air at home).
set -euo pipefail
# RUNWAY_AIRPORT is checked with an ASCII range, `^[A-Za-z]{3,4}$`, and in a Turkish locale bash leaves i and I out
# of [A-Za-z] (glibc's collation, the same reason tools/disable.sh pins it, #3286), so a code such as LIRF would be
# refused. Match by bytes.
export LC_ALL=C
ARG="${1:-}"
case "$ARG" in
  ""|--off|--defaults|--settings-only) ;;
  *) echo "unknown option $ARG (use --settings-only, --defaults or --off)" >&2; exit 1 ;;
esac
cd "$(dirname "$0")/../../tools"
: "${TV_HOST:?set TV_HOST to the TV IP address, e.g. TV_HOST=192.168.1.50 $0}"
PY=venv/bin/python
[ -x "$PY" ] || PY=venv/Scripts/python.exe
[ -x "$PY" ] || { echo "run: python3 -m venv tools/venv && tools/venv/bin/pip install -r tools/requirements.txt" >&2; exit 1; }
export MSYS_NO_PATHCONV=1
PKG=com.gathin.overhead
DREAM=$PKG/.OverheadDream
URI=content://$PKG.files
TMP=/data/local/tmp/cyt-overhead.txt
# The screensaver and screen-off timeout the TV had before the first run, so --off can put them back.
BEFORE=/data/local/tmp/cyt-overhead-before
IDLE_MINUTES="${IDLE_MINUTES:-0}"
LAT="${LAT:-}"
LON="${LON:-}"
RADIUS_KM="${RADIUS_KM:-}"
STYLE="${STYLE:-}"
UNITS="${UNITS:-}"
HUD="${HUD:-}"
CENTRE_MARK="${CENTRE_MARK:-}"
TRAIL="${TRAIL:-}"
CLOCK_SIZE="${CLOCK_SIZE:-}"
CARD_SIZE="${CARD_SIZE:-}"
LABEL_SIZE="${LABEL_SIZE:-}"
RUNWAY_INFO="${RUNWAY_INFO:-}"
RUNWAY_AIRPORT="${RUNWAY_AIRPORT:-}"
BUSY_PLACES="${BUSY_PLACES:-}"
tv() { "$PY" -I tv.py "$@"; }

# Checked before anything reaches the TV.
[[ "$IDLE_MINUTES" =~ ^[0-9]+$ ]] && [ "$IDLE_MINUTES" -le 1440 ] || { echo "IDLE_MINUTES takes 0 to 1440 (0 keeps the TV's own idle timeout)" >&2; exit 1; }
# Base 10: bash reads 08 and 09 as bad octal and the timeout was never set.
IDLE_MINUTES=$((10#$IDLE_MINUTES))
if [ -n "$LAT$LON" ]; then
  [ -n "$LAT" ] && [ -n "$LON" ] || { echo "give LAT and LON together" >&2; exit 1; }
  NUM='^[-+]?[0-9]{1,3}(\.[0-9]{1,8})?$'
  [[ "$LAT" =~ $NUM ]] && awk -v v="$LAT" 'BEGIN { exit !(v >= -85 && v <= 85) }' \
    || { echo "LAT takes -85 to 85 in decimal degrees, e.g. 51.4700" >&2; exit 1; }
  [[ "$LON" =~ $NUM ]] && awk -v v="$LON" 'BEGIN { exit !(v >= -180 && v <= 180) }' \
    || { echo "LON takes -180 to 180 in decimal degrees, e.g. -0.4543" >&2; exit 1; }
fi
[ -z "$RADIUS_KM" ] || { [[ "$RADIUS_KM" =~ ^[0-9]{1,3}$ ]] && [ "$((10#$RADIUS_KM))" -ge 5 ] \
  && [ "$((10#$RADIUS_KM))" -le 125 ]; } || { echo "RADIUS_KM takes 5 to 125" >&2; exit 1; }
[ -z "$RADIUS_KM" ] || RADIUS_KM=$((10#$RADIUS_KM))
case "$STYLE" in ""|radar|minimal|dusk|retro|chart|aurora) ;; *) echo "STYLE takes radar, minimal, dusk, retro, chart or aurora" >&2; exit 1 ;; esac
case "$UNITS" in ""|aviation|metric) ;; *) echo "UNITS takes aviation or metric" >&2; exit 1 ;; esac
case "$HUD" in ""|rotate|diagonal) ;; *) echo "HUD takes rotate or diagonal" >&2; exit 1 ;; esac
case "$CENTRE_MARK" in ""|auto|on|off) ;; *) echo "CENTRE_MARK takes auto, on or off" >&2; exit 1 ;; esac
case "$TRAIL" in ""|short|30s|60s|120s|300s|2km|5km|10km|20km|40km|full) ;;
  *) echo "TRAIL takes short, 30s, 60s, 120s, 300s, 2km, 5km, 10km, 20km, 40km or full" >&2; exit 1 ;; esac
case "$RUNWAY_INFO" in ""|off|on) ;; *) echo "RUNWAY_INFO takes off or on" >&2; exit 1 ;; esac
[ -z "$RUNWAY_AIRPORT" ] || [[ "$RUNWAY_AIRPORT" =~ ^[A-Za-z]{3,4}$ ]] \
  || { echo "RUNWAY_AIRPORT takes auto, or an IATA (BUD) or ICAO (LHBP) code" >&2; exit 1; }
case "$BUSY_PLACES" in ""|off|on) ;; *) echo "BUSY_PLACES takes off or on" >&2; exit 1 ;; esac
for SIZE in "CLOCK_SIZE=$CLOCK_SIZE" "CARD_SIZE=$CARD_SIZE" "LABEL_SIZE=$LABEL_SIZE"; do
  case "${SIZE#*=}" in ""|100|115|130|150|175|200) ;; *) echo "${SIZE%%=*} takes 100, 115, 130, 150, 175 or 200" >&2; exit 1 ;; esac
done
[ "$ARG" != --off ] || [ -z "$LAT$LON$RADIUS_KM$STYLE$UNITS$HUD$CENTRE_MARK$TRAIL$CLOCK_SIZE$CARD_SIZE$LABEL_SIZE$RUNWAY_INFO$RUNWAY_AIRPORT$BUSY_PLACES" ] || { echo "--off changes no settings; run without it" >&2; exit 1; }

tv "pm path $PKG; true" | grep -q package: \
  || { echo "Overhead is not on the TV: run addons/overhead/build-and-install.sh first" >&2; exit 1; }

if [ "$ARG" = --off ]; then
  tv "if [ -f $BEFORE ]; then { read c; read e; read t; } < $BEFORE; if [ \"\$c\" = null ]; then settings delete secure screensaver_components >/dev/null; else settings put secure screensaver_components \"\$c\"; fi; [ \"\$e\" = null ] || settings put secure screensaver_enabled \"\$e\"; case \"\$t\" in ''|null) ;; *) settings put system screen_off_timeout \"\$t\";; esac; rm -f $BEFORE; else case \"\$(settings get secure screensaver_components)\" in $PKG/*) settings delete secure screensaver_components >/dev/null; echo no saved screensaver: Overhead switched off;; esac; fi; echo screensaver: \$(settings get secure screensaver_components)"
  exit 0
fi

if [ "$ARG" = --defaults ]; then
  tv "content delete --uri $URI/settings.txt" >/dev/null
  echo "settings: the built-in defaults"
fi

if [ -n "$LAT$LON$RADIUS_KM$STYLE$UNITS$HUD$CENTRE_MARK$TRAIL$CLOCK_SIZE$CARD_SIZE$LABEL_SIZE$RUNWAY_INFO$RUNWAY_AIRPORT$BUSY_PLACES" ]; then
  # Merge with what the TV has: keep every key that was not passed.
  CURRENT="$(tv "content read --uri $URI/settings.txt 2>/dev/null; true" | tr -d '\r' || true)"
  get() { printf '%s\n' "$CURRENT" | sed -n "s/^$1=//p" | tail -n 1 | tr -cd 'A-Za-z0-9.+-'; }
  NEW=""
  for KEY in lat lon radius_km style units hud centre_mark trail clock_size card_size label_size runway_info runway_airport busy_places auto_location; do
    case "$KEY" in
      lat) V="$LAT" ;; lon) V="$LON" ;; radius_km) V="$RADIUS_KM" ;; style) V="$STYLE" ;; units) V="$UNITS" ;; hud) V="$HUD" ;; centre_mark) V="$CENTRE_MARK" ;;
      trail) V="$TRAIL" ;; clock_size) V="$CLOCK_SIZE" ;; card_size) V="$CARD_SIZE" ;; label_size) V="$LABEL_SIZE" ;;
      runway_info) V="$RUNWAY_INFO" ;; runway_airport) V="$RUNWAY_AIRPORT" ;;
      busy_places) V="$BUSY_PLACES" ;;
      auto_location) V="" ;;  # Only the TV can ask for permission.
    esac
    [ -n "$V" ] || V="$(get "$KEY")"
    [ -z "$V" ] || NEW="$NEW$KEY=$V\\n"
  done
  # Every value is checked above or read back filtered to [A-Za-z0-9.+-], so it is safe inside printf '...'.
  tv "printf '$NEW' > $TMP; content write --uri $URI/settings.txt < $TMP; rm -f $TMP" >/dev/null
fi

if [ "$ARG" = --defaults ]; then
  [ "$IDLE_MINUTES" -eq 0 ] || echo "--defaults: IDLE_MINUTES left as the TV has it" >&2
elif [ "$ARG" != --settings-only ]; then
  tv "[ -f $BEFORE ] || { settings get secure screensaver_components; settings get secure screensaver_enabled; settings get system screen_off_timeout; } > $BEFORE; settings put secure screensaver_components $DREAM; settings put secure screensaver_enabled 1" >/dev/null
  [ "$IDLE_MINUTES" -eq 0 ] || tv "settings put system screen_off_timeout $((IDLE_MINUTES * 60000))" >/dev/null
elif [ "$IDLE_MINUTES" -ne 0 ]; then
  echo "--settings-only: IDLE_MINUTES left as the TV has it" >&2
fi
echo "On the TV now:"
tv "s=\$(content read --uri $URI/settings.txt 2>/dev/null); echo \"\${s:-(the built-in defaults)}\" | sed 's/^/  /'; echo \"  screensaver: \$(settings get secure screensaver_components)\"; echo \"  screen_off_timeout: \$(( \$(settings get system screen_off_timeout) / 60000 )) min\""
if [ "$ARG" = --defaults ]; then
  echo "The TV's screensaver is unchanged."
elif [ "$ARG" = --settings-only ]; then
  echo "Settings saved; the TV's screensaver is unchanged. Open Overhead from Home to see it."
else
  echo "Screensaver: Overhead. Undo with: addons/overhead/setup.sh --off"
  [ -z "${START:-}" ] || tv "am start -n com.android.systemui/.Somnambulator >/dev/null; sleep 3; dumpsys dreams | grep mCurrentDreamName"
fi
