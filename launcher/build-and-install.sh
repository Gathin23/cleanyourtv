#!/usr/bin/env bash
# Build the launcher APK and install it on the TV as the default home screen.
set -euo pipefail
# Timestamped progress lines: a first build can sit for minutes while Gradle downloads its distribution
# and dependencies, so each step says when it starts and how long the previous one took (#4860).
START_SECONDS=$SECONDS
LAST_SECONDS=$SECONDS
say() {
  local since=$((SECONDS - LAST_SECONDS))
  LAST_SECONDS=$SECONDS
  printf '[%s] %s (%ss)\n' "$(date +%H:%M:%S)" "$*" "$since"
}
cd "$(dirname "$0")"
: "${TV_HOST:?set TV_HOST to the TV IP address, e.g. TV_HOST=192.168.1.50 $0}"
TOOLS="$(cd ../tools && (pwd -W 2>/dev/null || pwd))"   # absolute (Windows form on Git Bash, for Windows Python), so the venv's Python doesn't warn about "../" in its prefix
PY=$TOOLS/venv/bin/python
[ -x "$PY" ] || PY=$TOOLS/venv/Scripts/python.exe
# No venv yet: say how to make one (as tools/disable.sh does) instead of failing on the Windows path (#1142).
[ -x "$PY" ] || { echo "run: python3 -m venv tools/venv && tools/venv/bin/pip install -r tools/requirements.txt" >&2; exit 1; }
export MSYS_NO_PATHCONV=1
# Below minSdk, `pm install` refuses the APK with INSTALL_FAILED_OLDER_SDK - and only after gradle has
# spent a minute building and b64push has pushed the APK to the TV (#576). Ask the TV first. The
# number comes from the build file, so it follows the launcher instead of a hard-coded copy here.
MIN_SDK=$(sed -n 's/^[[:space:]]*minSdk[[:space:]][[:space:]]*\([0-9]\{1,3\}\)[[:space:]]*$/\1/p' app/build.gradle 2>/dev/null | head -n 1 || true)
say "Checking the TV"
TV_SDK=$("$PY" -I "$TOOLS/tv.py" 'getprop ro.build.version.sdk' 2>/dev/null | tr -dc '0-9' || true)
if [ -n "$MIN_SDK" ] && [ -n "$TV_SDK" ] && [ "$TV_SDK" -lt "$MIN_SDK" ]; then
  echo "ERROR: this TV runs SDK $TV_SDK and the launcher is built with minSdk $MIN_SDK (app/build.gradle)," >&2
  echo "so pm install would answer INSTALL_FAILED_OLDER_SDK. Nothing was built, pushed or disabled." >&2
  echo "The debloat half of the repo still applies to that set, from its own home screen; the launcher" >&2
  echo "half would need your own build with a lower minSdk (docs/TROUBLESHOOTING.md)." >&2
  exit 1
fi
# The applicationId the APK is built under. Empty leaves app/build.gradle's default (com.gathin.tvhome),
# which is what every set but the ones below wants. LAUNCHER_APPLICATION_ID=<pkg> overrides it, for firmware
# that only hands HOME to a launcher installed under a name on its allowlist: Xiaomi China sets on Android 14
# (HyperOS TV 3) want com.ts.launcher, and the same APK under the default falls through to
# com.xiaomi.mitv.settings/.entry.FallbackHome with a black picture
# (docs/devices/xiaomi-mitv-mftr0-hyperos3.md). Opt-in on purpose: nothing here can tell a China set from a
# global one before the launcher is installed - the allowlist is a property of the installed launcher, not
# something the TV reports - so guessing would rebuild working sets under a name they do not need.
LAUNCHER_APPLICATION_ID="${LAUNCHER_APPLICATION_ID:-}"
# The default in app/build.gradle, read from the file so this script does not keep a second copy of it. Every
# step below (build, start, verify, grants) addresses this one value.
DEFAULT_APPLICATION_ID=$(sed -n "s/.*gradleProperty('launcherApplicationId').getOrElse('\([^']*\)').*/\1/p" app/build.gradle 2>/dev/null | head -n 1 || true)
[ -n "$DEFAULT_APPLICATION_ID" ] || DEFAULT_APPLICATION_ID=com.gathin.tvhome
APP_ID="${LAUNCHER_APPLICATION_ID:-$DEFAULT_APPLICATION_ID}"
# The activity and service classes stay in the Java namespace, which does not follow the applicationId.
# With the default identity the two are the same package, and the shorthand component
# "com.gathin.tvhome/.MainActivity" is what every existing doc and log shows. Under an allowlisted id they
# differ, and the shorthand expands to a class that does not exist - `am start -n com.ts.launcher/.MainActivity`
# answers "Error type 3: Activity class {com.ts.launcher/com.ts.launcher.MainActivity} does not exist" - so
# the class has to be spelled out. Prefixing with this one value gives "$APP_ID/.MainActivity" in the default
# case and "$APP_ID/com.gathin.tvhome.MainActivity" otherwise, and the same for the accessibility services.
APP_CLASS_PKG=$(sed -n "s/^[[:space:]]*namespace[[:space:]]*['\"]\([^'\"]*\)['\"].*/\1/p" app/build.gradle 2>/dev/null | head -n 1 || true)
[ -n "$APP_CLASS_PKG" ] || APP_CLASS_PKG=$DEFAULT_APPLICATION_ID
if [ "$APP_ID" = "$APP_CLASS_PKG" ]; then
  APP_CLASS_PREFIX=.
else
  APP_CLASS_PREFIX="$APP_CLASS_PKG."
fi
if [ -n "$LAUNCHER_APPLICATION_ID" ]; then
  echo "Building under applicationId $APP_ID (LAUNCHER_APPLICATION_ID; classes stay in $APP_CLASS_PKG)"
fi
# SKIP_BUILD=1 installs the APK already built (tools/docker-build.sh builds it in Docker, with no JDK here).
if [ "${SKIP_BUILD:-}" != 1 ]; then
# macOS: java_home or Homebrew; Linux: the java on PATH.
# `/usr/libexec/java_home -v 17` means "17 or newer", so on a Mac whose only JDK is newer it prints
# that one and exits 0, and the Homebrew fallback below never runs. Gradle 8.9 then stops with
# "Unsupported class file major version" (68 for JDK 24) before it reads a line of this project.
# Homebrew's openjdk@17 is keg-only and is never registered where java_home would find it, so check
# the version it answers with and fall through when it is not a 17. `java -version` goes to a
# variable rather than through `grep -q`, whose early exit can SIGPIPE the JVM under `set -o pipefail`.
# A JRE (Temurin ships one) answers as a 17 but has no jlink, which the Android Gradle plugin needs,
# so skip it too and fall through to Homebrew (#1255).
if [ -z "${JAVA_HOME:-}" ]; then
  JH="$(/usr/libexec/java_home -v 17 2>/dev/null || true)"
  if [ -n "$JH" ]; then
    case "$("$JH/bin/java" -version 2>&1 || true)" in *'version "17.'*) ;; *) JH="" ;; esac
  fi
  if [ -n "$JH" ] && [ ! -x "$JH/bin/jlink" ]; then JH=""; fi
  if [ -z "$JH" ] && [ -d /opt/homebrew/opt/openjdk@17 ]; then JH=/opt/homebrew/opt/openjdk@17; fi
  if [ -z "$JH" ]; then JH="$(java -XshowSettings:properties -version 2>&1 | awk '/java.home/ {print $3}')"; fi
  JAVA_HOME="$JH"
fi
export JAVA_HOME
# Android Studio's default SDK location on macOS, then on Linux, then Homebrew's command-line tools.
# Homebrew lives in /opt/homebrew on Apple silicon and in /usr/local on Intel, and a Mac that moved from one to
# the other can still have its Homebrew in /usr/local. Without the second, such a Mac got the first written
# into local.properties, and Gradle stopped with "SDK location not found".
export ANDROID_HOME="${ANDROID_HOME:-$(for d in ~/Library/Android/sdk ~/Android/Sdk /opt/homebrew/share/android-commandlinetools /usr/local/share/android-commandlinetools; do [ -d "$d" ] && echo "$d" && break; done)}"
export ANDROID_HOME="${ANDROID_HOME:-/opt/homebrew/share/android-commandlinetools}"
export PATH="$JAVA_HOME/bin:$PATH"
# local.properties is a Java properties file, where a backslash is an escape. Git Bash on Windows hands us
# C:\Users\...\Sdk, which Gradle then reads as a broken path ("The filename, directory name, or volume label
# syntax is incorrect"), and since the file is only written when missing, build-and-install.ps1 kept failing
# on it too. Forward slashes work everywhere.
[ -f local.properties ] || echo "sdk.dir=$(printf '%s' "$ANDROID_HOME" | tr '\\' '/')" > local.properties
# BOOT_LISTING=1 builds the do-nothing BootListing receiver enabled, so Hisense's Launch Management (Device Assistant >
# App Manager > Self-launched applications) lists the launcher and it can be switched on there; on songshan
# (Android 11) that is what lets the remote's helpers bind after a restart (#3304). Off, the receiver is built disabled.
# Gradle reads the property from the environment, so the build lines below stay as they are.
if [ "${BOOT_LISTING:-0}" = 1 ]; then export ORG_GRADLE_PROJECT_bootListing=true; else export ORG_GRADLE_PROJECT_bootListing=false; fi
# The Gradle wrapper downloads its distribution on the first build (~136 MB) and then the dependencies.
# Say so before Gradle runs, or the silent wait looks like a hang (#4860).
GRADLE_DIST=$(sed -n 's|.*/\([^/]*\)\.zip$|\1|p' gradle/wrapper/gradle-wrapper.properties 2>/dev/null | head -n 1 || true)
if [ -n "$GRADLE_DIST" ] && [ -z "$(ls -A "${GRADLE_USER_HOME:-$HOME/.gradle}/wrapper/dists/$GRADLE_DIST" 2>/dev/null || true)" ]; then
  GRADLE_VERSION=$(printf '%s' "$GRADLE_DIST" | sed -E 's/^gradle-//; s/-bin$//')
  say "First build: downloading Gradle $GRADLE_VERSION (~136 MB) and dependencies; this can take several minutes"
fi
say "Building the launcher APK"
if [ -n "$LAUNCHER_APPLICATION_ID" ]; then
  ./gradlew assembleRelease --console=plain -PlauncherApplicationId="$APP_ID"
else
  ./gradlew assembleRelease --console=plain
fi
elif [ ! -f app/build/outputs/apk/release/app-release.apk ]; then
  echo "ERROR: SKIP_BUILD=1 but there is no app/build/outputs/apk/release/app-release.apk; build it first (tools/docker-build.sh)." >&2
  exit 1
fi
# Which app owns Home differs by build (com.google.android.tvlauncher on Android TV,
# com.google.android.apps.tv.launcherx on newer Google TV), so ask the TV instead of guessing.
# Only a launcher we recognise is accepted: the answer can also be Android's chooser ("android"),
# the setup wizard, or another third-party launcher, none of which should be disabled by accident.
# Pass STOCK_LAUNCHER=<package> to name it yourself, or STOCK_LAUNCHER=none to disable nothing.
# ColorOS TV's com.heytap.tv.launcher stays out of the list below: recognising it would disable
# the stock home, and the default applicationId is refused as Home on that firmware.
# docs/devices/oppo-k9-55-oppocnm632.md.
KNOWN_STOCK_LAUNCHERS="com.google.android.tvlauncher com.google.android.apps.tv.launcherx com.google.android.leanbacklauncher com.mitv.tvhome com.droidlogic.mboxlauncher"
# A STOCK_LAUNCHER=none passed in keeps the stock launcher as Home on purpose (stock_home_redirect), so the Home
# check after the install accepts it (#4070). The none picked below when Home is already ours does not.
if [ "${STOCK_LAUNCHER:-}" = none ]; then KEEP_STOCK_HOME=1; else KEEP_STOCK_HOME=0; fi
if [ -z "${STOCK_LAUNCHER:-}" ]; then
  say "Checking which launcher owns Home"
  HOME_PKG=$("$PY" -I ../tools/tv.py 'cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME' \
    | tail -n 1 | tr -d '\r' | cut -d/ -f1) || {
    echo "ERROR: could not ask the TV which launcher owns Home. Check TV_HOST and the debugging prompt on the TV," >&2
    echo "or pass STOCK_LAUNCHER=<package> yourself." >&2; exit 1; }
  case " $KNOWN_STOCK_LAUNCHERS " in
    *" $HOME_PKG "*) STOCK_LAUNCHER=$HOME_PKG ;;
    *)
      if [ "$HOME_PKG" = "$APP_ID" ]; then
        STOCK_LAUNCHER=none; echo "Home already belongs to this launcher; nothing will be disabled."
      elif [ "$HOME_PKG" = android ]; then
        # Android's chooser: two or more launchers tie and no default is set, which is where a TV lands
        # after tools/restore.sh followed by a re-applied list. Take the one known stock launcher among
        # the HOME claimants, if there is exactly one.
        CLAIMANTS=$("$PY" -I ../tools/tv.py 'cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME' \
          | tr -d '\r' | grep -o '[A-Za-z0-9_.]*/' | tr -d / | sort -u)
        FOUND=""; N=0
        for k in $KNOWN_STOCK_LAUNCHERS; do
          if printf '%s\n' "$CLAIMANTS" | grep -qx "$k"; then FOUND=$k; N=$((N + 1)); fi
        done
        if [ "$N" -eq 1 ]; then
          STOCK_LAUNCHER=$FOUND; echo "Home is Android's chooser; the stock launcher among the candidates is $STOCK_LAUNCHER."
        else
          echo "ERROR: Home is Android's launcher chooser and $N known stock launchers claim Home: pick a default on the TV first," >&2
          echo "or run again with STOCK_LAUNCHER=<package to disable> or STOCK_LAUNCHER=none." >&2
          echo "HOME candidates on this TV: $(printf '%s' "$CLAIMANTS" | tr '\n' ' ')" >&2; exit 1
        fi
      else
        # List the TV's actual HOME claimants so the message names the packages that could be passed as
        # STOCK_LAUNCHER=, instead of leaving the reader to find them by hand (#3471).
        CLAIMANTS=$("$PY" -I ../tools/tv.py 'cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME' \
          | tr -d '\r' | grep -o '[A-Za-z0-9_.]*/' | tr -d / | sort -u 2>/dev/null) || CLAIMANTS=""
        echo "ERROR: Home currently resolves to '${HOME_PKG:-nothing}', which is not a stock launcher this script knows." >&2
        echo "  android                                  = Android's launcher chooser (two launchers tie); pick a default on the TV first" >&2
        echo "  com.google.android.tungsten.setupwraith  = Google TV's setup wizard; see README, Troubleshooting" >&2
        echo "  anything else                            = another launcher is the default" >&2
        if [ -n "$CLAIMANTS" ]; then
          echo "HOME candidates on this TV: $(printf '%s' "$CLAIMANTS" | tr '\n' ' ')" >&2
        fi
        echo "Run again with STOCK_LAUNCHER=<package to disable> or STOCK_LAUNCHER=none." >&2; exit 1
      fi ;;
  esac
fi
echo "Stock launcher: $STOCK_LAUNCHER"
# Skyworth/Coocaa Google TV boards ship a persistent key service that, once a second Android user exists,
# queries launcherx's content provider on every app button. With launcherx disabled that throws until
# RescueParty resets settings (#2973, docs/TROUBLESHOOTING.md), so stop before anything is pushed.
if [ "$STOCK_LAUNCHER" = com.google.android.apps.tv.launcherx ]; then
  # Both probes chain with && so the marker prints only if both queries succeeded: a failed call must stop, not pass.
  PROBE=$("$PY" -I ../tools/tv.py 'pm list packages --user 0 com.smartdevice.global.service && pm list users && echo launcherx-guard-probed') || PROBE=""
  PROBE=$(printf '%s\n' "$PROBE" | tr -d '\r')
  if ! printf '%s\n' "$PROBE" | grep -qx 'launcherx-guard-probed'; then
    echo "ERROR: could not check this TV for a second Android user and com.smartdevice.global.service." >&2
    if [ -n "$PROBE" ]; then printf '%s\n' "$PROBE" | tail -n 5 >&2; fi
    echo "Nothing was pushed or disabled. Run again, or use STOCK_LAUNCHER=none to keep launcherx and skip the check." >&2
    exit 1
  fi
  KEY_SERVICE=$(printf '%s\n' "$PROBE" | grep -x 'package:com.smartdevice.global.service' || true)
  USERS=$(printf '%s\n' "$PROBE" | grep -c 'UserInfo{' || true)
  if [ -n "$KEY_SERVICE" ] && [ "${USERS:-0}" -gt 1 ]; then
    echo "ERROR: this TV has $USERS Android users and com.smartdevice.global.service, which crashes on the remote's" >&2
    echo "app buttons once launcherx is disabled, until RescueParty resets settings (#2973). Nothing was pushed or disabled." >&2
    echo "Keep launcherx and run again with STOCK_LAUNCHER=none (stock_home_redirect), or remove a profile nobody uses" >&2
    echo "with 'pm remove-user <id>' first; docs/TROUBLESHOOTING.md has both." >&2
    exit 1
  fi
fi
HOME_QUERY='cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME'
if [ "$STOCK_LAUNCHER" = none ]; then DISABLE_STOCK="echo stock launcher left alone"
else DISABLE_STOCK="pm disable-user --user 0 $STOCK_LAUNCHER"; fi
APK=app/build/outputs/apk/release/app-release.apk
say "Pushing the APK to the TV"
"$PY" -I ../tools/b64push.py "$APK" /data/local/tmp/tvhome.apk
# Install on its own: in the batch below a failed install (e.g. "not enough space" on a full /data)
# would not stop the stock launcher from being disabled.
say "Installing the APK"
OUT=$("$PY" -I ../tools/tv.py 'pm install -r /data/local/tmp/tvhome.apk; rm -f /data/local/tmp/tvhome.apk')
echo "$OUT"
case "$OUT" in
  *Success*) ;;
  *INSTALL_FAILED_OLDER_SDK*)
    # The pre-flight above missed it (a TV whose getprop did not answer, or an APK built elsewhere):
    # name the real cause instead of leaving the raw Failure line to be read as an ADB problem.
    echo "ERROR: pm install refused the APK as too new for this set (INSTALL_FAILED_OLDER_SDK): the TV runs an older SDK than the launcher's minSdk ${MIN_SDK:-in app/build.gradle}." >&2
    echo "The stock launcher was left untouched. Read both numbers and see docs/TROUBLESHOOTING.md." >&2
    exit 1 ;;
  *) echo "ERROR: pm install failed; the stock launcher was left untouched." >&2; exit 1 ;;
esac
# Replacing the launcher while it is Home lets Android restart it mid-update, and on a TCL G03
# (Android 11) that instance came up with mOccludesParent=false: Home then left the previous app or
# HDMI picture on screen (#1101). `am start` below would only reuse it, so stop it first; the start
# then creates a fresh one. A force stop also takes the key helpers off the enabled list, so a helper
# that was on is written back (cleared first: Android binds again only when the list changes).
"$PY" -I ../tools/tv.py "s=\$(settings get secure enabled_accessibility_services); a=\$(settings get secure accessibility_enabled); am force-stop $APP_ID; case \"\$s\" in *$APP_ID*) settings put secure enabled_accessibility_services ''; settings put secure enabled_accessibility_services \"\$s\"; settings put secure accessibility_enabled \"\$a\" ;; esac" >/dev/null
# Start the launcher on its own, before the stock Home is touched. In the batch below a start that
# fails only prints an "Error:" line, and the stock launcher would be disabled anyway, leaving the TV
# with no usable Home (#239). "Status: ok" from `am start -W` means the activity really came up;
# the HOME resolution further down only names a component, it does not prove the activity starts.
# With STOCK_LAUNCHER=none the stock launcher stays Home (stock_home_redirect): a MAIN+HOME start would
# make this launcher the home process until a restart, and Android then blocks the stock launcher's
# remote-button launches (BAL_BLOCK, #1274). The component alone still proves the activity comes up.
if [ "$STOCK_LAUNCHER" = none ]; then
  START_CMD="am start -W -n $APP_ID/${APP_CLASS_PREFIX}MainActivity"
else
  START_CMD="am start -W -a android.intent.action.MAIN -c android.intent.category.HOME -n $APP_ID/${APP_CLASS_PREFIX}MainActivity"
fi
say "Starting the launcher"
START_OUT=$("$PY" -I ../tools/tv.py "$START_CMD")
echo "$START_OUT"
# Both halves matter: some builds answer "Status: ok" for a task that was merely brought to the
# front, and an activity that cannot start still prints "Error: Activity not started".
if ! printf '%s' "$START_OUT" | grep -qF 'Status: ok' || printf '%s' "$START_OUT" | grep -qi '^Error'; then
  echo "ERROR: the new launcher did not start (see above); $STOCK_LAUNCHER was left enabled." >&2
  exit 1
fi
if [ "$STOCK_LAUNCHER" = none ]; then say "Compiling the launcher"; else say "Disabling the stock launcher"; fi
printf '%s\n' \
  "pm grant $APP_ID android.permission.ACCESS_FINE_LOCATION 2>/dev/null; echo location-granted" \
  "cmd package compile -m speed -f $APP_ID" \
  "$DISABLE_STOCK" \
  | "$PY" -I ../tools/tv.py --batch

# set-home-activity on its own, so its result is read: our launcher is a HOME candidate whenever it
# is installed, so the chooser check below cannot tell a successful switch from a failed one on its
# own (#4068). `cmd package set-home-activity` prints "Success" when the preference took; anything
# else (a SecurityException, "Failure", an empty answer from a dropped link) means it did not.
say "Setting Home"
SET_HOME_OUT=$("$PY" -I ../tools/tv.py "cmd package set-home-activity --user 0 $APP_ID/${APP_CLASS_PREFIX}MainActivity" 2>/dev/null || true)
case "$SET_HOME_OUT" in
  *Success*) SET_HOME_OK=yes ;;
  *) SET_HOME_OK=no ;;
esac

# Home's owner, or an empty string when the TV cannot be reached (pipefail would otherwise make a
# lost connection abort the script with no explanation).
query_home() {
  "$PY" -I ../tools/tv.py "$HOME_QUERY" 2>/dev/null | tail -n 1 | tr -d '\r' || true
}

# Put the stock launcher back and check that it took. A TV whose new Home does not start can only be
# rescued over ADB, so the commands go into a local file as well: when it is the connection that
# broke, the terminal that ran this script may never come back.
rollback_home() {
  if [ "$STOCK_LAUNCHER" = none ]; then
    echo "ERROR: Home is not the new launcher, and no stock launcher was disabled; nothing to roll back." >&2
    return 1
  fi
  "$PY" -I ../tools/tv.py "pm enable --user 0 $STOCK_LAUNCHER" >/dev/null 2>&1 || true
  # set-home-activity needs pkg/activity on Android 9, so resolve the component on the TV first.
  "$PY" -I ../tools/tv.py "cmd package set-home-activity --user 0 \$(cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME $STOCK_LAUNCHER | tail -n 1)" >/dev/null 2>&1 || true
  BACK=$(query_home)
  case "$BACK" in
    "$STOCK_LAUNCHER"/*) echo "$STOCK_LAUNCHER owns Home again." >&2; return 0 ;;
  esac
  REC="${HOME:-$PWD}/cleanyourtv-handover-$(printf '%s' "$TV_HOST" | tr -c 'A-Za-z0-9._-' '_').txt"
  {
    echo "# cleanyourtv: the launcher handover on $TV_HOST did not finish. From the repo root:"
    echo "TV_HOST=$TV_HOST tools/tv.py 'pm enable --user 0 $STOCK_LAUNCHER'"
    echo "TV_HOST=$TV_HOST tools/tv.py 'cmd package set-home-activity --user 0 \$(cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME $STOCK_LAUNCHER | tail -n 1)'"
    echo "# then check: TV_HOST=$TV_HOST tools/tv.py '$HOME_QUERY'"
  } > "$REC" 2>/dev/null || REC=""
  echo "ERROR: recovery is incomplete; Home still resolves to '${BACK:-nothing}'." >&2
  if [ -n "$REC" ]; then echo "The commands that finish it are in $REC; the TV still needs ADB for them." >&2
  else echo "Re-run once the TV answers: pm enable --user 0 $STOCK_LAUNCHER, then set its Home activity." >&2; fi
  return 1
}

# Order matters: the new launcher is started before the stock one is disabled, and the home
# preference is set after. Android drops the preference whenever the set of HOME apps changes, and
# on Google TV 14 the next candidate is the setup wizard's RecoveryActivity, which crash-loops
# system_server (see examples/xiaomi-tv-a-pro-2026). So check where Home ended up, and put the
# stock launcher back if it is not ours.
say "Checking Home"
HOME_NOW=$(query_home)
# A second launcher (e.g. Projectivy at HOME priority 0) can keep claiming Home, so with no user
# default resolve-activity answers with Android's chooser ("android") even though set-home-activity
# succeeded. That is a correct handover, not a failure, as long as our launcher is a HOME claimant;
# rolling back there undid a good state on a Haier MatrixTV EE (#4068). But our launcher is a HOME
# candidate whenever it is installed, so "ours is a claimant" alone would also accept a chooser left
# by a set-home-activity that did not take. Keep the handover only when set-home-activity answered
# Success (SET_HOME_OK above) and our launcher is among the claimants; otherwise fall through to the
# rollback below.
if [ "$HOME_NOW" = android ] && [ "$SET_HOME_OK" = yes ]; then
  CLAIMANTS=$("$PY" -I ../tools/tv.py 'cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME' \
    | tr -d '\r' | grep -o '[A-Za-z0-9_.]*/' | tr -d / | sort -u)
  if printf '%s\n' "$CLAIMANTS" | grep -qx "$APP_ID"; then
    HOME_NOW=$APP_ID/chooser
    echo "Home is Android's chooser; set-home-activity reported Success and $APP_ID is a registered HOME candidate (a second launcher also claims Home), so the handover is kept."
  fi
fi
case "$HOME_NOW" in
  "$APP_ID"/*) echo "Home now resolves to $HOME_NOW" ;;
  *)
    if [ -n "$HOME_NOW" ] && [ "$KEEP_STOCK_HOME" = 1 ]; then
      echo "Home stays $HOME_NOW, as STOCK_LAUNCHER=none disabled nothing (stock_home_redirect)."
      if [ "${HOME_KEY_SERVICE:-0}" != 1 ]; then
        echo "Without HOME_KEY_SERVICE=1 nothing sends Home here; run again with it for stock_home_redirect."
      fi
    else
      if [ -z "$HOME_NOW" ]; then
        echo "ERROR: the TV stopped answering while Home was being switched, so the outcome is unknown." >&2
      else
        echo "ERROR: Home resolves to $HOME_NOW, not to the new launcher." >&2
      fi
      rollback_home || true
      if [ -n "$HOME_NOW" ]; then
        echo "On Google TV this usually means com.google.android.tungsten.setupwraith also claims Home: add it to" >&2
        echo "your debloat list (see README, Troubleshooting), apply the list, then run this script again." >&2
      fi
      exit 1
    fi ;;
esac

# Optional accessibility services. Off unless asked for, and Android switches them off again on
# every reinstall, so pass the flag each time you run this script.
#   INPUT_KEY_SERVICE=1   the remote's Input button (KEYCODE_TV or TV_INPUT) opens the input switcher from any
#                         app; Google TV needs this once the stock launcher is gone (InputKeyService).
#                         It also handles input_key_keycodes and app_keys (config.xml or a theme; a YouTube button)
#   HOME_KEY_SERVICE=1    remotes whose Home button sends KEYCODE_ALL_APPS instead of HOME, e.g. Xiaomi
#                         sticks: the key is routed to the launcher (HomeKeyService)
#   RESTORE_KEY_SERVICES=1  grants WRITE_SECURE_SETTINGS (a run without it revokes it), so that with restore_key_services (config.xml or a
#                         theme) Home puts these helpers back after a force stop of the launcher
# TCL firmware (TclAppBoot) refuses to bind an app's accessibility service while the app is not running unless it
# holds the AUTO_START app-op, so grant it first; other TVs do not know the op and ignore it. Builds name it
# AUTO_START (G08, AU02) or APP_AUTO_START (G10), so set both. App-ops reach the disk lazily: without
# `appops write-settings` the next reboot drops the grant, TclAppBoot refuses the service again and Home falls back
# to the stock launcher (TCL 55Q6C, Google TV 14, UTT2.250416.001 AU02). A service that is
# already listed was refused while the APK was replaced, and binds again only once the list changes, so clear it,
# switch accessibility off and write it back (as tools/theme.sh does).
enable_service() {   # appends to enabled_accessibility_services without dropping other services
  svc=$APP_ID/$APP_CLASS_PREFIX$1
  full=$APP_ID/$APP_CLASS_PKG.$1
  "$PY" -I ../tools/tv.py "cmd appops set $APP_ID AUTO_START allow 2>/dev/null; cmd appops set $APP_ID APP_AUTO_START allow 2>/dev/null; appops write-settings 2>/dev/null; s=\$(settings get secure enabled_accessibility_services); case \":\$s:\" in *:$svc:*|*:$full:*) settings put secure enabled_accessibility_services ''; settings put secure accessibility_enabled 0; sleep 1; settings put secure enabled_accessibility_services \"\$s\" ;; :null:|::) settings put secure enabled_accessibility_services $svc ;; *) settings put secure enabled_accessibility_services \"\$s:$svc\" ;; esac; settings put secure accessibility_enabled 1; echo $1 enabled"
}
if [ "${INPUT_KEY_SERVICE:-0}" = 1 ] || [ "${HOME_KEY_SERVICE:-0}" = 1 ]; then say "Enabling the key services"; fi
if [ "${INPUT_KEY_SERVICE:-0}" = 1 ]; then enable_service InputKeyService; fi
if [ "${HOME_KEY_SERVICE:-0}" = 1 ]; then enable_service HomeKeyService; fi
# The grant follows the switch on every install: pm install -r keeps a grant, so a run without the switch takes it
# back. WRITE_SECURE_SETTINGS opens every secure and global setting, not only the accessibility list.
# tv.py does not hand back the TV shell's exit status, so each side prints its marker only once dumpsys shows the
# state it wants, and the install stops when the marker is missing. The revoke is judged by the package's
# permission state rather than pm's exit status, so a permission that was never granted counts as revoked; on
# Android 8 to 11 a revoked install permission leaves only the requested-permissions entry. A dumpsys that does
# not list the permission at all, fails, or ran out of time (it says DUMP TIMEOUT and still exits 0, cut off
# before the granted line) prints nothing.
SECURE=android.permission.WRITE_SECURE_SETTINGS
READ="s=\$(dumpsys package $APP_ID) && case \"\$s\" in *\"DUMP TIMEOUT\"*) ;; *\"$SECURE: granted=true\"*)"
if [ "${RESTORE_KEY_SERVICES:-0}" = 1 ]; then
  STEP="pm grant $APP_ID $SECURE && $READ echo restore-granted ;; esac"; MARK=restore-granted
  HINT="the launcher does not hold it, so restore_key_services cannot put the helpers back"
else
  STEP="pm revoke $APP_ID $SECURE; $READ ;; *\"$SECURE\"*) echo secure-settings-revoked ;; esac"
  MARK=secure-settings-revoked
  HINT="the launcher may still hold it; run again with RESTORE_KEY_SERVICES=1 to keep it on purpose"
fi
# A tv.py that cannot reach the TV fails here too, and gets the same message instead of stopping the script bare.
say "Finishing the install"
OUT=$("$PY" -I ../tools/tv.py "$STEP") || OUT=""
echo "$OUT"
# Only a line that is the marker and nothing else counts: the step's own text contains it too.
ACK_FOUND=0
while IFS= read -r line; do
  if [ "${line%$'\r'}" = "$MARK" ]; then ACK_FOUND=1; break; fi
done <<< "$OUT"
if [ "$ACK_FOUND" != 1 ]; then
  echo "ERROR: WRITE_SECURE_SETTINGS is not in the state this install asked for ($MARK missing): $HINT." >&2
  echo "The launcher is installed and is Home. Check by hand: tools/tv.py 'dumpsys package $APP_ID' | grep $SECURE" >&2
  exit 1
fi
printf '[%s] Done in %ss\n' "$(date +%H:%M:%S)" "$((SECONDS - START_SECONDS))"
echo "Installed. Press Home on the remote to see it."
