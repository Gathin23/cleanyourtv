#!/usr/bin/env python3
"""One place for the project's add-ons, themes and switches: what each is, its screenshot, what is on the TV,
and installing or updating it the way its creator wrote it down. Nothing is downloaded: everything comes
from this checkout of the repo, and every install runs the creator's own script (an add-on's install.sh or
build-and-install.sh, or the steps in addons/README.md; tools/theme.sh or theme.ps1 for themes). `remove` is the
exception: it sends `pm uninstall <package>` and runs no script, so an add-on whose own --uninstall puts something
back first - the screensaver the TV had, or the service it added to the accessibility list - is removed with that
script rather than with `remove`.

    tools/venv/bin/python -I tools/manage.py list [addons|themes|switches]
    tools/venv/bin/python -I tools/manage.py show <add-on, theme or switch>
    TV_HOST=<tv ip> tools/venv/bin/python -I tools/manage.py status
    TV_HOST=<tv ip> tools/venv/bin/python -I tools/manage.py install <add-on or theme> [script arguments]
    TV_HOST=<tv ip> tools/venv/bin/python -I tools/manage.py remove <add-on>
    TV_HOST=<tv ip> tools/venv/bin/python -I tools/manage.py set <switch> <json value> --theme <your theme folder>

install on an installed add-on updates it (pm install -r). show prints every picture a switch's row carries in
docs/switches.md, since a few keys have two (the pill up and at rest for `vpn_pill`), and a reader who copies
only the first path would see half of what the page documents. status asks the TV which package answers HOME
with the launcher's own MainActivity, because a build made with -PlauncherApplicationId (some firmware only lets
an allowlisted name be Home) keeps the class and moves the id: that is the package it reports, and the
`/sdcard/Android/data/<id>/files/config.json` it reads the pushed theme from. set writes the key into a theme folder of your own and
pushes it with the platform's theme script, as themes/README.md describes; it never edits a folder in this checkout, so pointing
--theme at the project's themes/ or examples/ is refused before anything is written. set reads the value the way
the key's own type in the Keys table needs - true or false for a bool, a JSON list, object or number where the
table says so, the text itself for a string - and refuses one the launcher would ignore or a number outside the
range the table states. A list of keycodes is read the same way one entry at a time, because the launcher's
intArray() answers a list holding a word or a number under 1 with the built-in default instead of the list.
A string whose row names the values it takes (glow_style, glass_style, wallpaper_order, clock_format) is held to
them, since the launcher answers any other value with its own default. A colour a row gives as `#RRGGBB` is held
to the shape its own parser reads - six hex digits, and no background alpha, which Config.color() overwrites - so
a malformed colour is refused rather than written as one the theme already had. A list of app_keys is read one entry at a
time the way the launcher reads it: a key that is a keycode or a KEYCODE_ name and a target that is a package, an
activity, an action word, input:, guide:, action: or inputs, since RemoteKeys skips an entry it cannot read without a word
and that button would open nothing. A list of `"package=value"` entries (`app_labels`, `app_banners`,
`launch_actions`) is read one entry at a time too: Config.packageMap() keeps only an entry with a package before
the '=' and a value after it, so an entry without both halves is refused rather than written as one the tile never
reads, and so is an `app_banners` name the launcher cannot draw: AppAdapter.bundledBanner() answers null for anything
but a `banner_*` drawable this checkout ships, so `com.netflix.ninja=magenta` is a banner the theme says is set and
the tile never shows; a `launch_actions` value of `input:` or `view:` with nothing after the prefix is
refused too, since LaunchActions.inputId() and viewUri() answer null for an empty tail and the tile falls back
to its normal launch. The two keys the Inputs menu reads a vendor number out of are read the same way:
`input_sources` entries one at a time, since InputSources.mapped() skips an entry it cannot match to an input id,
and `source_panel_extra` as the `"name=value"` pair openSourcePanel() sends, since a value without a name or a
whole number before the '=' sends no extra at all. A `race_calendar` list is read race by race and session by
session, because Config.raceCalendar() drops a race without a sessions array, a session with no name, and a
session whose start java.time.Instant.parse() throws on, so a hand-edited calendar would lose that weekend with
no word on the TV. A `wallpaper_moods` object is read group by group for the same
reason: Config.moods() walks WallpaperMood.ALL's morning, evening and night and keeps only a name
ThemeFiles.collectionImage() accepts, and WallpaperMood.select() answers a group holding none of the collection's
pictures with the whole collection, so a group named anything else, an empty group, and a name this theme does not
ship in `wallpapers/` are refused rather than written as a group that never shows. A theme's config.json is hand-edited, so one
that cannot be read, is not JSON, or is not a JSON object is named before the key is written, and a write it cannot
make says so instead of ending in a traceback. An edit whose UTF-8 config would exceed the launcher's 64 KB
read limit is refused before writing or pushing; the previous file is kept. A value holding a lone UTF-16
surrogate - a JSON \\uXXXX escape for half a pair - is refused before that size check, and so is a config.json
that still holds one in another value or object key after the edit: config.json is written as UTF-8, which
cannot encode one, so such a value ended the run in a UnicodeEncodeError traceback instead of a refusal.
Replacing the setting that holds it repairs the file; an edit to any other key leaves the file untouched.
set's own arguments are read first: a switch without a value, a --theme without the folder behind it, and a word
left over are answered with the usage line and exit 2 before a theme folder is read or written. list, status,
show, install and remove read their own words the same way, before anything is read from this checkout or asked
of the TV. install then reads the add-on's entry: extra arguments are passed to its custom installer, but an
add-on without one takes only its name and refuses extra arguments before anything is built, pushed or installed.
A --theme folder that is not there is refused by name, not made: set starts a config.json in a folder
of your own that exists, and the push it ends with replaces the theme on the TV and empties that theme's
wallpapers, so a mistyped path would leave a one-key theme behind.

On Windows, theme install and set use PowerShell (pwsh, or powershell when pwsh is not on PATH) with
-ExecutionPolicy Bypass - the flag every .ps1 command these pages hand out carries - so the script still loads
under the Restricted policy Windows 10 and 11 ship; the flag applies to that one process and changes nothing on
the machine. No profile is loaded. Add-ons with their own shell installer still need Bash; an install whose bash
or Gradle wrapper cannot start says which and what to install, and exits 1 before anything is built or pushed. A theme install
takes only its name; script arguments belong to add-ons. If set saves the local file but the push fails, it
reports that separately: exit 2 means nothing was sent to the TV, any other code means the TV may have
received only part of the theme.

Exit status: 0 the command ran, 1 a command on the TV or a script this checkout runs failed, 2 the command line
asked for something this script does not do - a command it does not have, or a word the command would drop - which
is answered before a script is started or the TV is asked anything. 2 is also a run that ends with nothing asked of
the TV: no TV_HOST, a checkout with no tools/venv, and a TV tools/tv.py answered 2 for because it never reached it
(a refused port, a Wireless debugging port that answers TLS, an address with no route to it). check.py answers the
first two of those with 2 as well, and b64push.py the second.
"""
import datetime
import errno
import json
import math
import os
import re
import shutil
import stat
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
TOOLS = ROOT / "tools"
LAUNCHER_PKG = "com.gathin.tvhome"
# The launcher does not always run under its default id: some firmware only lets a package name it allowlists be
# Home, so launcher/app/build.gradle takes -PlauncherApplicationId and the device notes send people there
# (docs/devices/xiaomi-mitv-mftr0-debloat-home.md wants com.ts.launcher on a China Xiaomi set, and
# docs/devices/skyworth-7t861-a23.md com.coocaa.tvhome on a Coocaa one). The activity class does not move with
# the id - it is always <applicationId>/com.gathin.tvhome.MainActivity - so the TV is asked which package wears
# it, with the same HOME query tools/disable.sh reads its claimants with. status read the default id and its
# directory, so on such a set it answered "launcher: not installed" about an installed launcher and "theme: none
# (the built-in config.xml)" about a theme it had just pushed (#3703).
LAUNCHER_ACTIVITY = "com.gathin.tvhome.MainActivity"
CLAIM_QUERY = "cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME"
LAUNCHER_ID = re.compile(r"^[A-Za-z_][A-Za-z0-9_]*(\.[A-Za-z0-9_]+)+$")


# ---------------------------------------------------------------- reading the repo
# The README tables are read back through tools/tables.py, the one Markdown-table reader in the
# repo (gen_tables.py writes them; this reads them; the schema is documented there).

# `python3 -I tools/manage.py`, the form its header gives, leaves the script's own folder off sys.path.
sys.path.insert(0, str(Path(__file__).resolve().parent))
from tables import img_src, img_srcs, plain, table_rows  # noqa: E402


def addons(root=ROOT):
    text = (root / "addons" / "README.md").read_text(encoding="utf-8")
    out = []
    for c in table_rows(text, "| Add-on |"):
        m = re.match(r"\[([^\]]+)\]\(([^)/]+)/\)", c[0])
        if not m:
            continue
        name, folder = m.group(1), m.group(2)
        d = root / "addons" / folder
        shot = img_src(c[5]) if len(c) > 5 else None
        out.append({
            "kind": "add-on", "name": name, "id": folder, "what": plain(c[1]), "author": plain(c[2]),
            "tested": plain(c[3]), "permissions": plain(c[4]),
            "screenshot": str(root / "addons" / shot) if shot else None,
            "package": package(d), "script": script(d),
        })
    return out


def package(folder):
    for name in ("build.gradle", "build.gradle.kts"):
        f = folder / "app" / name
        if f.is_file():
            m = re.search(r"applicationId\s*=?\s*['\"]([^'\"]+)['\"]", f.read_text(encoding="utf-8"))
            # The id goes into `pm uninstall` on the TV's shell, so only a package-shaped name
            # (the shape disable.sh's PKG_RE accepts) counts; anything else reads as no package.
            if m and re.fullmatch(r"[A-Za-z_][A-Za-z0-9_]*(\.[A-Za-z0-9_]+)+", m.group(1)):
                return m.group(1)
    return None


def script(folder):
    """The creator's own installer, if the add-on has one."""
    for name in ("install.sh", "build-and-install.sh"):
        if (folder / name).is_file():
            return name
    return None


def themes(root=ROOT):
    text = (root / "themes" / "README.md").read_text(encoding="utf-8")
    out = []
    for c in table_rows(text, "| Theme |"):
        folder = plain(c[0]).strip("/")
        if not folder:
            continue
        shot = img_src(c[2]) if len(c) > 2 else None
        out.append({"kind": "theme", "name": folder, "id": folder, "what": plain(c[1]),
                    "screenshot": str(root / "themes" / shot) if shot else None})
    return out


def switches(root=ROOT):
    text = (root / "themes" / "README.md").read_text(encoding="utf-8")
    keys_part = text[text.index("## Keys"):] if "## Keys" in text else text
    shots = {}
    sw = root / "docs" / "switches.md"
    if sw.is_file():
        for c in table_rows(sw.read_text(encoding="utf-8"), "| Key |"):
            srcs = [str((sw.parent / s).resolve()) for s in img_srcs(c[1]) if s] if len(c) > 1 else []
            if srcs:
                for k in re.findall(r"`([a-z_]+)`", c[0]):
                    shots[k] = srcs
    out = []
    for c in table_rows(keys_part, "| Key |"):
        for k in re.findall(r"`([a-z_]+)`", c[0]):
            pictures = shots.get(k, [])
            out.append({"kind": "switch", "name": k, "id": k, "type": plain(c[1]) if len(c) > 1 else "",
                        "what": plain(c[2]) if len(c) > 2 else "",
                        "screenshot": pictures[0] if pictures else None, "screenshots": pictures})
    return out


def find(name, root=ROOT):
    n = name.strip().strip("/").lower()
    for item in addons(root) + themes(root) + switches(root):
        if n in (item["id"].lower(), item["name"].lower()):
            return item
    return None


# ---------------------------------------------------------------- a switch's value

# The Keys-table cell of a colour a theme names: `background_color` and `accent_color`. Its two readers are
# parsers of their own rather than Config.string(), which is why a value can be a String and still be dropped.
COLOUR_CELL = "#RRGGBB"
# android.graphics.Color.parseColor() lowercases a name, then looks it up in this fixed map.
ANDROID_COLOUR_NAMES = ("black", "darkgray", "gray", "lightgray", "white", "red", "green", "blue", "yellow",
                        "cyan", "magenta", "aqua", "fuchsia", "darkgrey", "grey", "lightgrey", "lime", "maroon",
                        "navy", "olive", "purple", "silver", "teal")


def declared_kind(item):
    """How the launcher reads a switch, from the type column of the Keys table in themes/README.md.

    Every reader in Config.java is strict about the JSON type - bool() takes a Boolean and nothing else,
    string() a String, integer() a Number in its range, the list readers an array - and a value of another type
    is not an error there: the built-in default comes back, so the key silently does nothing on the TV while set
    reports it as written. The table states the type of every key, so set reads the value the way that type needs
    and refuses one the launcher would drop.
    """
    cell = (item.get("type") or "").strip()
    if "config.xml only" in cell:
        return "config-only"
    if cell == "bool":
        return "bool"
    if cell.startswith("list"):
        return "list"
    if cell == "object":
        return "object"
    if cell == COLOUR_CELL:
        return "colour"
    if declared_range(cell) != (None, None):
        return "number"
    return "string" if cell else None


def declared_range(cell):
    """The (low, high) of a range cell such as '1 to 8', or (None, None) when the cell is not a range."""
    m = re.fullmatch(r"(-?\d+) to (-?\d+)", cell or "")
    return (int(m.group(1)), int(m.group(2))) if m else (None, None)


def number_in_range(key, item, parsed, text):
    """An int the launcher's integer() would keep: truncated like Number.intValue(), inside the table's range.

    integer() is `int i = ((Number) v).intValue(); return i < min || i > max ? fallback : i;`, so a float is
    truncated on the TV and anything outside the range is silently the default. The range comes from the Keys
    table, so the value set writes is one the launcher reads back. (lunar_utc_offset's floor in Config.java is
    -1, the "by locale" sentinel the table's Meaning column calls Unset rather than a number to pass.)
    """
    cell = (item.get("type") or "").strip()
    low, high = declared_range(cell)
    if low is None or high is None:
        # declared_kind() only sends a range cell here; a cell whose shape changed must not pass unchecked.
        sys.exit(f"{key} has no range in the Keys table, so there is nothing to check {text} against")
    # json.loads accepts NaN and Infinity; int() has no answer for them and integer() keeps the default.
    if isinstance(parsed, float) and not math.isfinite(parsed):
        sys.exit(f"{key} takes {cell}, so pass a finite number, not {text}")
    value = int(parsed)
    if not low <= value <= high:
        sys.exit(f"{key} takes {cell}, so {text} is out of range and the launcher would keep the default")
    return value


# The Keys-table cell of a list the launcher reads with intArray() - `[83, 176]` for the remote buttons those
# keys add. A list with anything else in it is answered with the built-in default, not the list.
KEYCODES = "list of keycodes"
JAVA_INT_MAX = 2147483647


def keycode_problem(values):
    """The first entry intArray() would throw the whole list away for, or None.

    intArray() is `if (!(item instanceof Number)) return fallback; ... if (out[i] < 1) return fallback;`, so one
    entry that is a word, or a number under 1, gives the launcher config.xml's array instead of the list: the
    remote buttons the key was meant to add do nothing while set has already reported the list as written.
    Number.intValue() truncates, so a fraction is read as the whole number below it rather than dropped.
    """
    for entry in values:
        if isinstance(entry, bool) or not isinstance(entry, (int, float)):
            return f"{entry!r} is not a number"
        if isinstance(entry, float) and not math.isfinite(entry):
            return f"{entry} is not a finite number"
        if entry != int(entry):
            return f"{entry} is not a whole number (the launcher reads it as {int(entry)})"
        if int(entry) < 1:
            return f"{int(entry)} is below 1"
        if int(entry) > JAVA_INT_MAX:
            # intValue() keeps the low 32 bits: 4294967297 becomes keycode 1, 4294967296 becomes 0.
            wrapped = (int(entry) + 2**31) % 2**32 - 2**31
            return f"{int(entry)} is above {JAVA_INT_MAX}, the largest the launcher reads; it would read {wrapped}"
    return None


# The Keys table's only `list of strings` row. Config.stringList() drops the one entry it cannot read and keeps the
# rest, so a list of package names survives a wrong entry; app_keys does not, because RemoteKeys.parseAppKeys() and
# parseAppScancodes() read each entry themselves and skip one they cannot: a key that is neither a number nor a
# KEYCODE_ name, a keycode of 0, a scancode that is not a number, no colon, no target, or a target launch() has no
# way to open. Nothing on the TV says which button went dead, so such a list reads as written and half works.
APP_KEYS = "list of strings"

# RemoteKeys.java's own shapes: NUMERIC_KEY = Pattern.compile("[0-9]{1,6}"), KEYCODE_KEY =
# Pattern.compile("KEYCODE_[A-Z0-9_]+"), `if (code > 0) keys.put(...)`, and the eleven words isAction() answers. A key
# listed twice is the launcher's documented last-one-wins rule, so a repeat is left alone: config.xml and a theme
# both hand over the whole list, and the entry that wins is the one the owner wrote last.
APP_KEY_NUMBER = re.compile(r"[0-9]{1,6}")
APP_KEY_NAME = re.compile(r"KEYCODE_[A-Z0-9_]+")
APP_KEY_WORDS = ("back", "home", "recents", "mute", "sleep", "screensaver", "settings", "wifi", "library", "ignore", "notifications")
PACKAGE_NAME = re.compile(r"[A-Za-z_][A-Za-z0-9_]*(\.[A-Za-z0-9_]+)+")

# Four string keys carry the package name of an installed app: live_tv_package (the Live TV app the button opens),
# vpn_app (the app the network pill opens), game_day (the add-on whose provider publishes the games) and
# stock_home_redirect (the stock launcher sent back Home when the firmware revives it). Config.string() trims each
# with Java's trim(), and the launcher then hands the name to PackageManager:
#
#     MainActivity.liveTvIntent()          getLeanbackLaunchIntentForPackage(liveTvPkg)       // null for a bad name
#     MainActivity.vpnAppIntent()          getLeanbackLaunchIntentForPackage(vpnApp)          // then the launch one
#     GameDay.create()                     pm.getApplicationInfo(pkg.trim(), ...)             // NameNotFoundException
#     HomeKeyService                       new Intent(Intent.ACTION_MAIN)...setPackage(config.stockHomeRedirect)
#
# None of them has a word for a value that is not a package name - a display name like "NordVPN" or "Google TV" - so
# the lookup finds no app and the feature simply does nothing while set reports the key as written. The empty
# string is the documented off for all four and is kept, as package_pair_problem() keeps refusing a left half that
# is not a package name.
PACKAGE_NAME_KEYS = ("live_tv_package", "vpn_app", "game_day", "stock_home_redirect")
# What java.lang.String.trim() removes - the characters up to U+0020, as Config.string() trims these values.
JAVA_SPACE = "".join(map(chr, range(33)))


def package_name_problem(value):
    """Why the launcher would find no app for this value, or None."""
    text = value.strip(JAVA_SPACE)
    if not text:
        return None
    if not PACKAGE_NAME.fullmatch(text):
        return (f"{value!r} is not a package name, so the launcher looks up a package no app has - a package "
                f"name has a dot and only letters, digits and underscores, like com.nordvpn.android")
    return None


def app_key_problem(entry):
    """The first thing the launcher would skip this app_keys entry for, or None."""
    if not isinstance(entry, str):
        return f"{entry!r} is not a string, so stringList() drops it"
    text = entry.strip()
    if not text:
        return "an empty entry, which stringList() drops"
    for prefix in ("hold:", "front:"):
        if text.startswith(prefix):
            text = java_trim(text[len(prefix):])
            break
    if ":" not in text:
        return f"{entry!r} has no colon, so RemoteKeys finds no key in it"
    # parseAppScancodes() trims the word before the first colon, so "scan :490:a.b" is a scancode too.
    if java_trim(text.partition(":")[0]) == "scan":
        parts = text.split(":", 2)
        if len(parts) != 3 or not java_trim(parts[2]):
            return f"{entry!r} names a scancode but nothing it opens"
        code, target, label = java_trim(parts[1]), java_trim(parts[2]), "scancode"
    else:
        key, _, rest = text.partition(":")
        code, target, label = java_trim(key), java_trim(rest), "keycode"
        if not target:
            return f"{entry!r} names a keycode but nothing it opens"
    if not APP_KEY_NUMBER.fullmatch(code):
        if label == "scancode":
            return f"{entry!r}: {code!r} is not a scancode, which is a number"
        if not APP_KEY_NAME.fullmatch(code):
            return (f"{entry!r}: {code!r} is not a key the launcher reads, which is a keycode (190) or a "
                    f"KEYCODE_ name (KEYCODE_BUTTON_3)")
        if code == "KEYCODE_UNKNOWN":
            return f"{entry!r}: {label} 0 is not a button the launcher reads, which keeps only a key above 0"
    elif int(code) < 1:
        return f"{entry!r}: {label} 0 is not a button the launcher reads, which keeps only a key above 0"
    return app_key_target_problem(entry, target)


def app_key_target_problem(entry, target):
    """Why launch() would open nothing for this target, or None.

    launch() reads a target as an action word (isAction()'s eleven), the input switcher ("inputs"), an input
    ("input:<input id>"), a program guide ("guide:<package>"), an intent action ("action:<intent action>"), an
    activity ("package/.Activity") or a package; a target that is none of those - "youtube" without its dots,
    "guide:" with no package, "action:" with no dotted action - finds no launch intent and does nothing. A package name always has a dot, which is how isAction() tells a word from an app.
    """
    if target in APP_KEY_WORDS or target == "inputs":
        return None
    if target.startswith("input:"):
        if java_trim(target[len("input:"):]):
            return None
        return f"{entry!r}: input: names no input id"
    if target.startswith("guide:"):
        package = java_trim(target[len("guide:"):])
        if PACKAGE_NAME.fullmatch(package):
            return None
        return f"{entry!r}: guide: takes the Live TV app's package (guide:com.tcl.tv), not {package!r}"
    if target.startswith("action:"):
        # An intent action is a dotted name like a package; a bare word has no activity to answer it.
        action = java_trim(target[len("action:"):])
        if PACKAGE_NAME.fullmatch(action):
            return None
        return (f"{entry!r}: action: takes an intent action (action:android.settings.DISPLAY_SETTINGS), "
                f"not {action!r}")
    package, slash, activity = target.partition("/")
    if slash and not java_trim(activity):
        return f"{entry!r}: {target!r} names no activity after the slash"
    if slash and "/" in activity:
        return f"{entry!r}: {target!r} names an activity with another slash"
    if PACKAGE_NAME.fullmatch(java_trim(package)):
        return None
    words = ", ".join(APP_KEY_WORDS)
    return (f"{entry!r}: {target!r} is nothing the launcher opens - a package name has a dot "
            f"(com.google.android.youtube.tv), and the words are {words}, inputs, input:<input id>, "
            f"guide:<package> and action:<intent action>")


def app_keys_problem(values):
    """The first entry parseAppKeys()/parseAppScancodes() would skip, or None."""
    for entry in values:
        problem = app_key_problem(entry)
        if problem:
            return problem
    return None


# The three Keys-table rows whose entries are `package=value` pairs (`app_labels`, `app_banners`,
# `launch_actions`). Config.stringList() keeps such an entry, and Config.packageMap() then reads it:
#
#     int eq = entry.indexOf('=');
#     if (eq <= 0) continue;
#     String pkg = entry.substring(0, eq).trim(), value = entry.substring(eq + 1).trim();
#     if (!pkg.isEmpty() && !value.isEmpty()) out.put(pkg, value);
#
# so an entry with no '=', with nothing before it or with nothing after it is skipped without a word, and the
# tile keeps the name, banner or action it had - while set has reported the list as written and the theme as
# pushed. The left half is looked up against installed package names (`appLabels.containsKey(pkg)`), so a
# name that is not a package name finds nothing either. Both halves are trimmed, as packageMap() trims them.
PAIR_CELLS = ('list of "package=',)


def package_pair_problem(values):
    """The first entry Config.packageMap() would skip, or None.

    packageMap() reads one entry at a time and keeps only one with both halves: no '=' at all, the '=' first
    (`=banner_tv`), nothing after it (`com.netflix.ninja=`), and the entry is gone without a word. The left half
    is the key looked up against the installed app's package name, so `TV=MagentaTV` - a label written as though
    the app's name were the key - is kept by the map and never read.
    """
    for entry in values:
        if not isinstance(entry, str):
            return f"{entry!r} is not a string, so stringList() drops it"
        text = entry.strip()
        if not text:
            return "an empty entry, which stringList() drops"
        package, equals, value = text.partition("=")
        if not equals:
            return f"{entry!r} has no '=' in it, so packageMap() skips it"
        if not package.strip():
            return f"{entry!r} names no package before the '=', so packageMap() skips it"
        if not value.strip():
            return f"{entry!r} names a package but nothing to set for it, so packageMap() skips it"
        if not PACKAGE_NAME.fullmatch(java_trim(package)):
            return (f"{entry!r}: {java_trim(package)!r} is not a package name, so the entry is looked up as one "
                    f"and no app answers it")
    return None


# The banner_* drawables the launcher bundles. AppAdapter.bundledBanner() is
#     if (name == null || !name.startsWith("banner_")) return null;
#     int id = ctx.getResources().getIdentifier(name, "drawable", ctx.getPackageName());
#     return id != 0 ? ctx.getDrawable(id) : null;
# and a null banner leaves the tile with the app's own art, so the other half of an app_banners entry is not
# free text: `com.netflix.ninja=magenta` - the app's colour where a bundled banner's name goes - is a banner
# the theme reports as set and the TV never draws, and `banner_tv2` is the same. The names are read out of this
# checkout's res/ rather than listed here, because the launcher a theme is pushed to is built from this tree.
LAUNCHER_RES = ROOT / "launcher" / "app" / "src" / "main" / "res"
BANNER_SUFFIXES = (".xml", ".png", ".webp", ".jpg")


def bundled_banners(root=ROOT):
    """The banner_* drawable names this checkout's launcher ships, in a stable order."""
    names = set()
    for folder in (Path(root) / LAUNCHER_RES.relative_to(ROOT)).glob("drawable*"):
        if not folder.is_dir():
            continue
        for path in folder.iterdir():
            if path.name.startswith("banner_") and path.suffix.lower() in BANNER_SUFFIXES:
                names.add(path.stem)
    return sorted(names)


# LaunchActions.java reads two prefixes out of a launch_actions value, and both answer null when the tail is
# empty after trim():
#
#     static String inputId(String action) {
#         if (action == null || !action.startsWith("input:")) return null;
#         String id = action.substring(INPUT_PREFIX.length()).trim();
#         return id.isEmpty() ? null : id;
#     }
#     static String viewUri(String value) {
#         if (value == null || !value.startsWith("view:")) return null;
#         String uri = value.substring(VIEW_PREFIX.length()).trim();
#         return uri.isEmpty() ? null : uri;
#     }
#
# packageMap() has already trimmed the right half, so `com.x=input:` or `com.x=view:   ` is a value the launcher
# answers null for: the tile (or top-bar button) falls back to the app's normal launch while the theme says the
# action is set. Any other value is an intent action, which stays free text.
LAUNCH_ACTION_PREFIXES = (("input:", "input id", "inputId()"), ("view:", "URI", "viewUri()"))


def launch_action_problem(values):
    """The first launch_actions value whose input: or view: prefix names nothing, or None.

    A pair package_pair_problem() has already refused is not read here: an entry with no '=' or an empty half
    never reaches the map, so its value is never read by LaunchActions either.
    """
    for entry in values:
        if not isinstance(entry, str):
            continue
        text = entry.strip()
        if "=" not in text:
            continue
        value = text.partition("=")[2].strip()
        for prefix, what, reader in LAUNCH_ACTION_PREFIXES:
            if value.startswith(prefix) and not value[len(prefix):].strip():
                return (f"{entry!r} gives `{prefix}` with no {what} after it, and LaunchActions.{reader} answers "
                        f"null for an empty one, so the tile keeps its normal launch")
    return None


def banner_problem(values, root=ROOT):
    """The first app_banners entry whose banner name the launcher cannot draw, or None.

    A pair package_pair_problem() has already refused is not read here: an entry with no '=' or an empty half
    never reaches the map, so nothing of its value is drawn either way.
    """
    have = bundled_banners(root)
    for entry in values:
        if not isinstance(entry, str):
            continue
        text = entry.strip()
        if "=" not in text:
            continue
        name = java_trim(text.partition("=")[2])
        if not name:
            continue
        if not name.startswith("banner_"):
            return (f"{entry!r} names {name!r}, and bundledBanner() answers null for a name that does not "
                    f"start with `banner_`, so the tile keeps the art it had")
        if name not in have:
            return (f"{entry!r} names {name!r}, which is not a drawable the launcher ships "
                    f"({', '.join(have) if have else 'none'}), so the tile keeps the art it had")
    return None


# java.lang.String.trim() removes only the characters up to U+0020. Python's str.strip() also removes U+00A0 and
# other Unicode spaces, so a half padded with a no-break space reads as trimmed here while the launcher's
# readers keep the padding: `190:\u00a0com.foo` or `HW5=\u00a023` is accepted by str.strip() and skipped by
# RemoteKeys / answered null by InputSources.mapped(), which both trim with Java's rule. The validators read
# the text the launcher will see, so a value padded with those characters is refused like any other malformed one.
JAVA_TRIM_CHARS = "".join(map(chr, range(33)))


def java_trim(text):
    """What java.lang.String.trim() leaves: the string without the characters up to U+0020."""
    return text.strip(JAVA_TRIM_CHARS)


# The half of a value both Inputs-menu readers hand to Integer.parseInt(), after the '='. Java's parse takes an
# optional sign and digits only, and throws on anything outside an int, which is caught and answered with "no
# number": openSourcePanel() swallows the NumberFormatException, and mapped() answers null, "not mapped".
INT_MIN, INT_MAX = -2 ** 31, 2 ** 31 - 1


def whole_number(text):
    """True when Integer.parseInt() reads the whole of text as an int."""
    if not re.fullmatch(r"[+-]?\d+", text):
        return False
    return INT_MIN <= int(text) <= INT_MAX


def input_source_problem(values):
    """The first input_sources entry InputSources.mapped() cannot read, or None.

    mapped() reads one entry at a time:

        int equals = mapping.indexOf('=');
        if (equals <= 0 || !mapping.substring(0, equals).trim().equals(input)) continue;
        String value = mapping.substring(equals + 1).trim();
        if (value.equals("-")) return -1;
        try { return Integer.parseInt(value); } catch (NumberFormatException ignored) { return null; }

    where `input` is the input id's last part (`HW5` out of `.../.hdmi.HDMIInputService/HW5`). So an entry with no
    '=', with the '=' first, or with a '/' in its left half matches no input at all, and one whose right half is
    neither '-' nor a whole number answers null - the row is not mapped - while the theme says the number is set.
    The loop returns on the first entry naming an input, so a second entry for the same one is never read either.
    """
    seen = {}
    for entry in values:
        if not isinstance(entry, str):
            return f"{entry!r} is not a string, and stringList() keeps only strings"
        text = entry.strip()
        equals = text.find("=")
        if equals < 0:
            return f"{entry!r} has no '=', so mapped() skips it and the row is not mapped"
        left = java_trim(text[:equals])
        right = java_trim(text[equals + 1:])
        if not left:
            return f"{entry!r} has nothing before its '=', so mapped() skips it and the row is not mapped"
        if "/" in left:
            return (f"{entry!r} names {left!r}, and mapped() compares that half with an input id's last part - "
                    f"the text after its '/', such as `HW5` - so this entry matches no input")
        if left != left.strip():
            return (f"{entry!r} names {left!r}, which still carries a space after Java's trim(), and mapped() "
                    f"compares that half with an input id's last part like `HW5` - so this entry matches no input")
        if right != "-" and not whole_number(right):
            return (f"{entry!r} gives {right!r} after the '=', which is neither `-` (hide the input) nor a whole "
                    f"number mapped() can send, so it answers null and the row is not mapped")
        if left in seen:
            return (f"{entry!r} names {left!r} a second time, and mapped() returns on the first entry for an "
                    f"input, so this one is never read")
        seen[left] = text
    return None


# Config.raceCalendar() reads a theme's race_calendar one race and one session at a time and leaves out what it
# cannot read, without a word:
#
#     JSONObject r = list.optJSONObject(i);
#     JSONArray sessions = r == null ? null : r.optJSONArray("sessions");
#     if (sessions == null) continue;
#     ...
#     String name = s.optString("name", "").trim();
#     try {
#         if (!name.isEmpty()) parsed.add(new RaceWeekend.Session(name, java.time.Instant.parse(s.optString("start", ""))));
#     } catch (java.time.format.DateTimeParseException ignored) {}
#     ...
#     if (!parsed.isEmpty()) races.add(...)
#
# so a race that is not an object or has no sessions array, a session that is not an object, has an empty name or
# a start Instant.parse() throws on, and a race left with no session at all are dropped: the panel never shows
# that weekend (12 hours before its first session, then 4 hours after the race, themes/README.md) while set
# reports the calendar as written.
#
# Instant.parse() reads the ISO-8601 instant form - a date, 'T', a time, an optional fraction of up to nine
# digits, then Z (an offset like +02:00 throws on Android 8, the launcher's minSdk, and reads on newer releases,
# so it is not refused here) - and does not trim the string.
INSTANT_TEXT = re.compile(
    r"(\d{4}-\d{2}-\d{2})[Tt](\d{2}):(\d{2}):(\d{2})(?:\.\d{1,9})?(?:[Zz]|([+-])(\d{2}):(\d{2}))",
    re.ASCII,
)


def instant_problem(text):
    """Why java.time.Instant.parse() would throw for a session start, or None."""
    if not isinstance(text, str):
        return f"{text!r} is not a string, and optString() turns it into text Instant.parse() throws on"
    m = INSTANT_TEXT.fullmatch(text)
    if not m:
        return (f"{text!r} is not an instant like 2026-10-23T17:30:00Z, the only form Instant.parse() reads")
    try:
        datetime.date.fromisoformat(m.group(1))
    except ValueError:
        return f"{text!r} is not a day on the calendar"
    if int(m.group(2)) > 23 or int(m.group(3)) > 59 or int(m.group(4)) > 59:
        return f"{text!r} is not a time of day"
    if m.group(5):
        offset_h, offset_m = int(m.group(6)), int(m.group(7))
        if offset_h > 18 or offset_m > 59 or (offset_h == 18 and offset_m > 0):
            return f"{text!r} does not have a valid UTC offset (-18:00 to +18:00)"
    return None


def race_calendar_problem(values):
    """The first race_calendar entry Config.raceCalendar() leaves out, or None."""
    for number, race in enumerate(values, 1):
        if not isinstance(race, dict):
            return f"race {number} is {race!r}, which optJSONObject() answers null for"
        sessions = race.get("sessions")
        if not isinstance(sessions, list):
            return f"race {number} has no sessions array, so Config skips the race"
        if not sessions:
            return f"race {number} has an empty sessions array, so Config leaves the race with no session"
        for index, session in enumerate(sessions, 1):
            if not isinstance(session, dict):
                return f"race {number}'s session {index} is {session!r}, which optJSONObject() answers null for"
            name = session.get("name")
            if name is None or (isinstance(name, str) and not name.strip("".join(map(chr, range(33))))):
                return f"race {number}'s session {index} has no name, so Config drops it"
            problem = instant_problem(session.get("start", ""))
            if problem:
                return f"race {number}'s session {index} ({name!r}): {problem}"
    return None


def panel_extra_problem(text):
    """The source_panel_extra value openSourcePanel() sends no extra for, or None.

    openSourcePanel() reads

        int eq = sourcePanelExtra.indexOf('=');
        if (eq > 0) {
            i.putExtra(sourcePanelExtra.substring(0, eq).trim(),
                       Integer.parseInt(sourcePanelExtra.substring(eq + 1).trim()));
        } catch (NumberFormatException ignored) {}

    so a value with no '=', with nothing before it, or with a half that is not a whole number sends no extra at
    all: the panel opens without the command the theme names (Coocaa OS's `control_center_command=100`). The
    built-in default is the empty string, which is kept.
    """
    value = java_trim(text)
    if not value:
        return None
    equals = value.find("=")
    if equals <= 0:
        return (f"{text!r} has no name before a '=', and openSourcePanel() sends an extra only when there is "
                f"one, so the panel opens without it")
    name = java_trim(value[:equals])
    number = java_trim(value[equals + 1:])
    if not name:
        return (f"{text!r} has no name before its '=', and openSourcePanel() sends an extra only when there is "
                f"one, so the panel opens without it")
    if name != name.strip():
        return (f"{text!r}: the name before the '=' still carries a space Java's trim() keeps, so the panel "
                f"would receive the extra under {name!r} instead of the name written")
    if not whole_number(number):
        return (f"{text!r} gives {number!r} after the '=', and openSourcePanel() catches the NumberFormatException "
                f"a half that is not a whole number throws, so it sends no extra at all")
    return None


# The groups of a rotating wallpaper collection: WallpaperMood.ALL, the three Config.moods() walks
# (`for (String mood : WallpaperMood.ALL)`), so a group named anything else - `dusk`, `Morning` - is never looked
# at. Each name is then kept only when ThemeFiles.collectionImage() takes it, a name without a leading dot matched
# whole by IMAGE, and WallpaperMood.select() answers a group holding none of the collection's pictures with the
# whole collection. Every one of those is a group that never shows what the theme says it shows, with nothing on
# the TV saying so. A shipped theme is held to both halves by tests/test_theme_wallpaper_moods.py; this is the
# same rule for the folder set writes.
WALLPAPER_MOODS = ("morning", "evening", "night")
MOOD_PICTURE = re.compile(r"[A-Za-z0-9_.-]+\.(jpg|jpeg|png|webp)", re.IGNORECASE)
WALLPAPERS = "wallpapers"


def moods_problem(value, folder):
    """The first wallpaper_moods group or picture name the launcher drops, or None.

    The reader is three steps, and each drops what it cannot read without a word:

        // Config.moods(JSONObject)
        JSONArray names = o.optJSONArray(mood);           // only for mood in WallpaperMood.ALL
        String name = names.optString(i, "").trim();
        if (ThemeFiles.collectionImage(name)) group.add(name);

        // WallpaperMood.select()
        return group.isEmpty() ? all : group;

    so a group named off the three, one that is not a list, an empty group, a name the launcher's filter refuses,
    and a name the theme does not ship in `wallpapers/` all end as no group at that time of day: the whole
    collection rotates through instead, and `set` has already reported the object as written.
    """
    if not isinstance(value, dict):
        return f"{value!r} is not an object of groups"
    allowed = ", ".join(WALLPAPER_MOODS[:-1]) + " or " + WALLPAPER_MOODS[-1]
    pictures = None
    for mood, names in value.items():
        if mood not in WALLPAPER_MOODS:
            return (f"the group {mood!r} is not one the launcher reads ({allowed}), so Config.moods() never "
                    f"looks at it and its pictures never show")
        if not isinstance(names, list):
            return (f"the group {mood!r} holds {type(names).__name__}, not a list of picture names, so "
                    f"Config.moods() drops the group")
        if not names:
            return (f"the group {mood!r} is empty, and WallpaperMood.select() answers an empty group with the "
                    f"whole collection, so the group would change nothing")
        for name in names:
            if not isinstance(name, str) or not java_trim(name):
                return f"the group {mood!r} holds {name!r}, which is not a picture name"
            name = java_trim(name)   # moods() trims every name it reads, with Java's rule
            if name.startswith(".") or not MOOD_PICTURE.fullmatch(name):
                return (f"the group {mood!r} names {name!r}, which ThemeFiles.collectionImage() refuses (a "
                        f".jpg, .jpeg, .png or .webp name, and no leading dot), so Config.moods() drops it")
            if pictures is None:
                collection = folder / WALLPAPERS
                pictures = ({p.name for p in collection.iterdir() if p.is_file()}
                            if collection.is_dir() else set())
            if name not in pictures:
                return (f"the group {mood!r} names {name!r}, which this theme does not ship in "
                        f"{WALLPAPERS}/: WallpaperMood.select() matches the kept names against the collection's "
                        f"pictures, so a group holding none of them shows every picture instead")
    return None


# The string keys a Keys-table row names the values of, with the one the launcher answers instead and whether its
# reader ignores case. Config.glowStyle() is `GLOW_HORIZON.equalsIgnoreCase(value.trim()) ? GLOW_HORIZON :
# GLOW_RADIAL` and glassStyle() answers glass to anything else; WallpaperRotation.validOrder() is
# `ORDER_SEQUENTIAL.equals(order) || ORDER_SHUFFLE.equals(order)`, so `Sequential` is shuffle; ClockFormat applies
# "12" or "24" and lets every other mode follow the TV, which is what `system` means, so a capital in SYSTEM is the
# same mode. A value outside these sets is not an error on the TV - the default comes back - so set would report a
# switch it left where it was, the dead `"glow_style": "off"` #3429 removed from two themes.
ENUMS = {
    "glow_style": (("radial", "horizon"), "radial", True),
    "glass_style": (("glass", "rim", "halo"), "glass", True),
    "clock_format": (("12", "24", "system"), "system", True),
    "wallpaper_order": (("shuffle", "sequential"), "shuffle", False),
}


def enum_value(key, value):
    """The string as the key's own reader keeps it, or a refusal naming the values it takes.

    The launcher trims every string it reads (`string()`, `v instanceof String ? ((String) v).trim() : fallback`),
    so the value written is the trimmed one. A key with no closed set - a name, a festival, a locale - is handed
    back untouched, and so is a number written for a string key (`set greeting_name 42` is the text 42).
    """
    rule = ENUMS.get(key)
    if rule is None:
        return value
    values, fallback, ignores_case = rule
    trimmed = value.strip()
    kept = trimmed.lower() if ignores_case else trimmed
    if kept not in values:
        allowed = ", ".join(values[:-1]) + " or " + values[-1]
        sys.exit(f"{key} takes {allowed}, so {value!r} is not one the launcher keeps: it answers "
                 f"{fallback} instead, and the theme would change nothing. Nothing was written or pushed.")
    return trimmed


def colour_value(key, text):
    """The colour as the key's own reader keeps it, or a refusal naming what that reader does with it.

    A `#RRGGBB` key is a String, so the type check above passes anything; it is the parser behind the key that
    decides. Neither parser throws, so a value it cannot read is the colour the theme already had, and set
    would report a key that changes nothing on the TV - the same dead value #3429 removed from two shipped
    themes and ENUMS refuses for the four string keys.

    Config.color() is `Color.parseColor(((String) v).trim()) | 0xFF000000` inside a try whose catch keeps the
    built-in black, so `#12345` is dropped and the alpha of an `#AARRGGBB` is overwritten rather than shown.
    Festival.parseColor() is `if (!t.matches("#[0-9A-Fa-f]{6}")) return 0;`: accent_color reads six hex digits
    and nothing else, and 0 means the skin's own accent (diya gold, pumpkin for halloween).

    A value with no '#' has to be in Color.parseColor()'s own table of names (black, red, ...);
    accent_color refuses every name because Festival.parseColor() reads none at all.
    """
    value = text.strip()
    digits = value[1:] if value.startswith("#") else None
    if key == "accent_color":
        if digits is None or not re.fullmatch(r"[0-9A-Fa-f]{6}", digits):
            sys.exit(f"accent_color takes {COLOUR_CELL}, so {text!r} is not one the launcher keeps: "
                     f"Festival.parseColor() reads six hex digits after the '#' and answers every other value "
                     f"with the skin's own accent colour, so the theme would show no change. "
                     f"Nothing was written or pushed.")
        return value
    # background_color, the other half of the cell: Config.color() and Color.parseColor().
    if digits is None:
        if value.lower() in ANDROID_COLOUR_NAMES:
            return value
        if not value:
            sys.exit("background_color takes #RRGGBB or an Android colour name, so an empty string cannot be "
                     "read by Color.parseColor(). Config.color() would keep the colour the theme already had. "
                     "Nothing was written or pushed.")
        sys.exit(f"background_color takes #RRGGBB or an Android colour name, so {text!r} is not one "
                 f"Color.parseColor() reads. Config.color() would keep the colour the theme already had. "
                 f"Nothing was written or pushed.")
    if not re.fullmatch(r"[0-9A-Fa-f]{6}|[0-9A-Fa-f]{8}", digits):
        sys.exit(f"background_color takes {COLOUR_CELL}, so {text!r} is not one the launcher keeps: "
                 f"Color.parseColor() cannot read it and Config.color() keeps the colour the theme already had, "
                 f"so the theme would show no change. Nothing was written or pushed.")
    if len(digits) == 8 and digits[:2].upper() != "FF":
        shown = "#FF" + digits[2:].upper()
        sys.exit(f"background_color takes {COLOUR_CELL}, and Config.color() makes every colour opaque, so the "
                 f"alpha in {text!r} would be overwritten: the TV would show {shown}. Nothing was written or "
                 f"pushed.")
    return value


def festival_until_problem(value):
    """Why Festival.parse() would turn the skin off for this end date, or None."""
    # Java's trim() drops only characters up to U+0020, so a no-break space stays and fails the parse.
    text = java_trim(value)
    if not text:
        return None
    # fromisoformat() alone also takes 20261130 and 2026-W48-1, which LocalDate.parse() rejects.
    if not re.fullmatch(r"\d{4}-\d{2}-\d{2}", text, re.ASCII):
        return f"{value!r} is not a date written like 2026-11-30"
    try:
        datetime.date.fromisoformat(text)
    except ValueError:
        return f"{value!r} is not a day on the calendar"
    return None


# LauncherLocale.parse() reads the locale key with its own pattern and answers null for anything else:
#
#     private static final Pattern TAG = Pattern.compile("[a-z]{2,3}(-[A-Za-z0-9]{1,8})*");
#     if (tag == null || !TAG.matcher(tag.trim()).matches()) return null;
#
# and wrap() leaves the TV's own language on null. So `VI` (a capitalised language), `vi_VN` (an underscore) or
# `English` is a locale set reports as written that changes nothing on the TV. The subtags stay free - "pt-BR",
# "sr-Latn" and "ar-EG-u-nu-latn" all match the pattern - and the empty string is the documented default, which
# follows the TV.
LOCALE_TAG = re.compile(r"[a-z]{2,3}(-[A-Za-z0-9]{1,8})*")


def locale_problem(value):
    """Why LauncherLocale.parse() would leave the TV's language instead of this tag, or None."""
    # Config.string() and parse() trim with Java's trim(), which stops at U+0020.
    text = value.strip("".join(map(chr, range(33))))
    if not text:
        return None
    if not LOCALE_TAG.fullmatch(text):
        return (f"{value!r} is not a language tag parse() reads: a lowercase two- or three-letter language, "
                f"then optional subtags of 1 to 8 letters or digits, such as vi, pt-BR or ar-EG-u-nu-latn")
    return None


def value_as(key, item, text):
    """The argument read the way the key's type needs, or a refusal naming what the key takes.

    A decoded string holding a lone UTF-16 surrogate is refused here, before any size check or write: see
    lone_surrogate().
    """
    value = read_value(key, item, text)
    bad = lone_surrogate(value)
    if bad is not None:
        sys.exit(f"{key} takes {item.get('type')}, and a string in it holds the lone surrogate U+{ord(bad):04X}: "
                 f"a JSON \\uXXXX escape for half a pair. config.json is written as UTF-8, which cannot encode "
                 f"one, so the value could not be saved; write the whole character instead. Nothing was "
                 f"written or pushed.")
    return value


def lone_surrogate(value):
    """The first lone UTF-16 surrogate in a decoded JSON value, or None.

    json.loads() takes a \\uXXXX escape for half a surrogate pair (``"\\ud800"``) and hands back a Python
    string holding that code point on its own. config.json is written as UTF-8 with ensure_ascii=False, and
    UTF-8 cannot encode a lone surrogate: such a value ended cmd_set() in a UnicodeEncodeError traceback from
    the 64 KB size check, exit 1, rather than a refusal - and the file was read as UTF-8 by the launcher too,
    so no byte sequence could have carried it. JSON's own paired escapes (``"\\ud83d\\ude00"``) decode to one
    astral character and are kept.
    """
    if isinstance(value, str):
        for ch in value:
            if 0xD800 <= ord(ch) <= 0xDFFF:
                return ch
        return None
    if isinstance(value, list):
        for entry in value:
            bad = lone_surrogate(entry)
            if bad is not None:
                return bad
        return None
    if isinstance(value, dict):
        for name, entry in value.items():
            bad = lone_surrogate(name)
            if bad is None:
                bad = lone_surrogate(entry)
            if bad is not None:
                return bad
    return None


def read_value(key, item, text):
    """value_as()'s reading of the value for its type, before the UTF-8 check on the result."""
    kind = declared_kind(item)
    if kind == "config-only":
        sys.exit(f"{key} is only read from config.xml, not from a theme, so a theme push cannot set it")
    if kind == "bool":
        if text.strip().lower() not in ("true", "false"):
            sys.exit(f"{key} is a bool, so pass true or false, not {text}")
        return text.strip().lower() == "true"
    if kind == "colour":
        # Colours are strings too: decode JSON string arguments as the other string keys do.
        # Validate the decoded colour, so its JSON quotes cannot hide a malformed hex value.
        try:
            parsed = json.loads(text)
        except ValueError:
            parsed = text
        return colour_value(key, parsed if isinstance(parsed, str) else text)
    if kind in (None, "string"):
        try:
            parsed = json.loads(text)
        except ValueError:
            value = enum_value(key, text)
        else:
            # A string key is read as a String only, so `set greeting_name 42` means the text 42, not a number.
            value = enum_value(key, parsed if isinstance(parsed, str) else text)
        if key in INTENT_KEYS:
            # These four keys become an Intent's action or component; a value neither shape can resolve leaves
            # the TV with nothing while set reports the key as written.
            problem = intent_problem(key, value)
            if problem:
                sys.exit(f"{key} takes {INTENT_KEYS[key]}, and {problem}. The launcher builds an Intent from "
                         f"this value, so it would carry nothing the TV can resolve. Nothing was written or "
                         f"pushed.")
        if key == "festival_until":
            problem = festival_until_problem(value)
            if problem:
                sys.exit(f"{key} takes YYYY-MM-DD or nothing, and {problem}. Festival.parse() turns the whole "
                         f"festival skin off for a date it cannot read. Nothing was written or pushed.")
        # Festival.parse(): Java trim() (characters up to U+0020), lowercase, then length() in UTF-16 units.
        # surrogatepass counts a lone surrogate as the one unit Java's length() would; value_as() refuses it
        # afterwards, and without it this count ended the run in a UnicodeEncodeError traceback.
        if key in ("festival", "seasonal_skin") and len(
                java_trim(value).lower().encode("utf-16-le", "surrogatepass")) // 2 > 40:
            sys.exit(f"{key} takes a name of at most 40 characters, and {value!r} is longer. Festival.parse() "
                     f"returns no skin for a longer name, so the festival would be off. Nothing was written or "
                     f"pushed.")
        if key == "source_panel_extra":
            problem = panel_extra_problem(value)
            if problem:
                sys.exit(f"{key} takes {item.get('type')}, and {problem}. Nothing was written or pushed.")
        if key == "locale":
            problem = locale_problem(value)
            if problem:
                sys.exit(f"{key} takes a language tag, and {problem}. LauncherLocale.parse() answers null such "
                         f"a tag, so the launcher would keep the TV's own language. Nothing was written or "
                         f"pushed.")
        return value
    try:
        parsed = json.loads(text)
    except ValueError:
        parsed = None
    wanted = {"list": list, "object": dict, "number": (int, float)}[kind]
    # A Python bool is an int, so it would pass the number test while the launcher's integer() drops it.
    if not isinstance(parsed, wanted) or isinstance(parsed, bool):
        example = {"list": '["a", "b"]', "object": '{"key": "value"}', "number": "6"}[kind]
        sys.exit(f"{key} takes {item.get('type')}, so pass {example}, not {text}")
    if kind == "number":
        return number_in_range(key, item, parsed, text)
    if (item.get("type") or "").strip() == KEYCODES:
        problem = keycode_problem(parsed)
        if problem:
            sys.exit(f"{key} takes {KEYCODES}, so every entry has to be a whole number from 1 to {JAVA_INT_MAX}: "
                     f"{problem}, and the launcher ignores the whole list when one entry is below 1, or maps another "
                     f"button, so those remote buttons would not do what you set. Nothing was written or pushed.")
    if (item.get("type") or "").strip() == APP_KEYS:
        problem = app_keys_problem(parsed)
        if problem:
            sys.exit(f"{key} takes {APP_KEYS} the launcher reads, and this list has an entry it would skip: "
                     f"{problem}. RemoteKeys drops such an entry without a word, so that button would open "
                     f"nothing while the theme says it is set. Nothing was written or pushed.")
        # stringList() trims every entry it keeps, so the file holds what the TV reads.
        return [entry.strip() for entry in parsed or []]
    cell = (item.get("type") or "").strip()
    if cell == "list of package names":
        # Config.stringList() drops non-strings and strings empty after Java trim().
        # Refuse before writing or pushing, rather than reporting a partly applied list.
        # Java trim() removes only characters up to U+0020, unlike Python str.strip().
        for index, entry in enumerate(parsed, 1):
            if not isinstance(entry, str) or not java_trim(entry):
                sys.exit(f"{key} takes {cell}, but entry {index} is not a non-empty string. "
                         f"Config.stringList() would drop it. Nothing was written or pushed.")
    if cell.startswith(PAIR_CELLS):
        problem = package_pair_problem(parsed)
        if problem:
            sys.exit(f"{key} takes {cell}, and this list has an entry the launcher would skip: {problem}. "
                     f"Config.packageMap() keeps only an entry with a package before the '=' and a value after "
                     f"it, so that tile would keep what it had while the theme says it is set. Nothing was "
                     f"written or pushed.")
        # packageMap() trims both halves, so the file holds the pair the map keeps.
        if key == "app_banners":
            # The right half is a bundled drawable's name, not free text: bundledBanner() draws only a
            # banner_* name this checkout ships, and a null banner leaves the tile with the app's own art.
            problem = banner_problem(parsed)
            if problem:
                sys.exit(f"{key} takes {cell}, and this list has an entry the launcher cannot draw: {problem}. "
                         f"Nothing was written or pushed.")
        if key == "launch_actions":
            # input:/view: with no tail is not a free-text action: LaunchActions answers null for it and the
            # tile falls back to its normal launch.
            problem = launch_action_problem(parsed)
            if problem:
                sys.exit(f"{key} takes {cell}, and this list has an entry the launcher ignores: {problem}. "
                         f"Nothing was written or pushed.")
        return [entry.strip() for entry in parsed or []]
    if key == "input_sources":
        # InputSources.mapped() reads one entry at a time and answers null for one it cannot match to an input
        # id, or cannot turn into a number: the row falls back to the standard path with no word on the TV.
        problem = input_source_problem(parsed)
        if problem:
            sys.exit(f"{key} takes {cell}, and this list has an entry the Inputs menu would not map: {problem}. "
                     f"Nothing was written or pushed.")
        # mapped() trims both halves, so the file holds the mapping the launcher reads.
        return [entry.strip() for entry in parsed or []]
    if key == "race_calendar":
        # Config.raceCalendar() skips a race or session it cannot read without a word (see race_calendar_problem).
        problem = race_calendar_problem(parsed)
        if problem:
            sys.exit(f"{key} takes {cell}, and this list has an entry the launcher would leave out: {problem}. "
                     f"Config.raceCalendar() drops such a race or session without a word, so the panel would "
                     f"never show it while the theme says it is set. Nothing was written or pushed.")
    return parsed


# Four Keys-table string keys are not free text: the launcher builds an Intent out of each one. `live_tv_action`
# is the action liveTvIntent() sends to `live_tv_package`, `source_panel_service` the component
# openSourcePanel() sets, `source_panel_action` that intent's action, and `input_action` an action of its own or,
# when InputSources.isComponent() sees one slash with text on both sides, the activity inputActionIntent() starts:
#
#     // MainActivity.liveTvIntent()
#     Intent byAction = new Intent(liveTvAction).setPackage(liveTvPkg);
#     return getPackageManager().resolveActivity(byAction, 0) != null ? byAction : null;
#
#     // MainActivity.openSourcePanel()
#     Intent i = new Intent(action);
#     ComponentName c = ComponentName.unflattenFromString(service);
#     if (c != null) i.setComponent(c);
#
#     // MainActivity.inputActionIntent()
#     ComponentName component = InputSources.isComponent(inputAction)
#             ? ComponentName.unflattenFromString(inputAction) : null;
#     return component != null ? new Intent().setComponent(component) : new Intent(inputAction);
#
# `new Intent(text)` carries the whole string as the action, so a component written into an action key
# (`com.tcl.tv/.TVActivity` in `live_tv_action`, `source_panel_action` or `input_action`), a display name
# ("TCL TV") or a bare word can never resolve: liveTvIntent() answers null and the Live TV row leaves the Inputs
# menu, and openSourcePanel()/openInput() fall back with the theme saying the intent is set. And
# ComponentName.unflattenFromString() answers null for a component without a package before its '/' and a class
# after it, so `source_panel_service` set to a bare package name is dropped from the intent without a word. An
# intent action is a dotted name like android.intent.action.MAIN - the same rule app_key_target_problem() applies
# to an `action:` target - and a component is `package/.Activity` or `package/full.Class`, as the Keys table
# gives them. The empty string is the documented "not set" for all four and is kept.
INTENT_KEYS = {
    "live_tv_action": "an intent action",
    "source_panel_action": "an intent action",
    "source_panel_service": "a `package/.Activity` component",
    "input_action": "an intent action or a `package/.Activity` component",
}
# A component's class half: the `.Activity` shorthand ComponentName.unflattenFromString() expands with the
# package, or a full dotted class name; `$` is kept for a nested class.
ACTIVITY_NAME = re.compile(r"(?:\.[A-Za-z_$][A-Za-z0-9_$]*(?:\.[A-Za-z_$][A-Za-z0-9_$]*)*"
                           r"|[A-Za-z_$][A-Za-z0-9_$]*(?:\.[A-Za-z_$][A-Za-z0-9_$]*)+)")


def component_problem(value):
    """Why ComponentName.unflattenFromString() would leave the launcher without a component, or None."""
    # Config.string() trims the value with Java's trim(), which stops at U+0020.
    text = value.strip("".join(map(chr, range(33))))
    if not text:
        return None
    package, slash, cls = text.partition("/")
    if not slash:
        return (f"{value!r} has no '/' in it, and ComponentName.unflattenFromString() answers null for a "
                f"string without a package before a '/' and a class after it, so the launcher leaves the "
                f"component out")
    if "/" in cls:
        return (f"{value!r} carries a second '/': a component is `package/.Activity` or `package/full.Class`, "
                f"and a class name holds no slash, so nothing answers this component")
    if not package or not cls:
        return (f"{value!r} has an empty half around its '/', and ComponentName.unflattenFromString() answers "
                f"null for it, so the launcher leaves the component out")
    if not PACKAGE_NAME.fullmatch(package):
        return (f"{value!r}: {package!r} is not a package name, so no app has that component")
    if not ACTIVITY_NAME.fullmatch(cls):
        return (f"{value!r}: {cls!r} is not a class name - write the activity as `.Activity` or "
                f"`package.Activity`")
    return None


def action_problem(value):
    """Why `new Intent(value)` would carry no action an activity can answer, or None."""
    text = value.strip("".join(map(chr, range(33))))
    if not text:
        return None
    if "/" in text:
        return (f"{value!r} is a `package/.Activity` component, not an intent action, and the launcher does "
                f"`new Intent(text)` here: the text goes out as the action string and no activity answers it")
    if not PACKAGE_NAME.fullmatch(text):
        return (f"{value!r} is not an intent action, which is a dotted name like android.intent.action.MAIN")
    return None


def intent_problem(key, value):
    """Why the Intent the launcher builds from this key's value would carry nothing it can resolve, or None."""
    text = value.strip("".join(map(chr, range(33))))
    if not text:
        return None
    if key == "source_panel_service":
        return component_problem(value)
    if key == "input_action" and "/" in text:
        return component_problem(value)
    return action_problem(value)


# ---------------------------------------------------------------- the theme folder set writes into

# Both folders hold config.json files this checkout ships and its tests hold to the launcher's readers
# (tests/test_shipped_config_values.py): a theme author who pointed --theme at one would rewrite a tracked
# file, and the edit would ride along in their next pull request.
PROJECT_FOLDERS = ("themes", "examples")


def reason(error):
    """The short reason from an OSError or a decoding error, without the errno prefix Python repeats."""
    return getattr(error, "strerror", None) or str(error)


def json_kind(value):
    """What a parsed JSON value is, in the words a reader would use."""
    for kind, name in ((bool, "a boolean"), (list, "an array"), (str, "a string"), (int, "a number"),
                       (float, "a number"), (type(None), "null")):
        if isinstance(value, kind):
            return name
    return type(value).__name__


def looked_at(path):
    """What is at `path`: ('folder'|'file'|'missing', None), or ('refused', why) when the filesystem will not say.

    `Path.exists()` answers False for a path that is not there and re-raises every other OSError, so a --theme
    whose name no filesystem can hold (a component longer than NAME_MAX), or a folder this user may not
    traverse, ended the run in an OSError traceback with exit 1 - the status this file keeps for "a command on
    the TV or a script this checkout runs failed", over a run that never looked at a TV and wrote nothing.
    Judged once, with the reason, the shape becomes the refusal it was meant to be.
    """
    try:
        info = os.stat(path)
    except OSError as error:
        # What Path.exists() answers with False for: nothing is there, or nothing that is a folder.
        if error.errno in (errno.ENOENT, errno.ENOTDIR, errno.ELOOP, errno.EBADF):
            return "missing", None
        return "refused", (error.strerror or str(error))
    except ValueError:      # a NUL in the name, which os.stat refuses before the filesystem sees it
        return "missing", None
    return ("folder" if stat.S_ISDIR(info.st_mode) else "file"), None


def own_folder_problem(folder):
    """Why set may not write into `folder`, or None: it is one of the folders this checkout ships, a file, or
    not there at all."""
    if folder == ROOT:
        # The checkout itself is no theme folder: set would start a config.json beside README.md and push the
        # whole checkout as the theme.
        return (f"{folder} is this checkout itself: set writes into a theme folder of your own, so make one "
                f"somewhere else first. Nothing was written or pushed.")
    for name in PROJECT_FOLDERS:
        project = ROOT / name
        if folder == project or project in folder.parents:
            return (f"{folder} is inside this checkout's {name}/: set writes into a theme folder of your own, "
                    f"so copy one somewhere else first. Nothing was written or pushed.")
    kind, why = looked_at(folder)
    if kind == "refused":
        return (f"{folder} cannot be looked at ({why}): --theme takes a theme folder of your own, and set writes "
                f"into one that can be read. A name the filesystem refuses is usually a folder edited or pasted "
                f"wrong. Nothing was written or pushed.")
    if kind == "file":
        return f"{folder} is a file, not a folder: --theme takes a theme folder of your own."
    if kind == "missing":
        # A path with a file in the middle of it cannot be made at all, which is not a typo to point at the
        # folder for: name the file that is in the way, as the write used to.
        for parent in folder.parents:
            if parent.exists() and not parent.is_dir():
                return f"cannot write {folder / 'config.json'}: {parent} is a file, not a folder. Nothing was pushed."
        # mkdir(parents=True) used to make whatever a typo named, write one key into it and push it: the push
        # replaces the theme on the TV and empties the wallpapers/ collection it pushed last time, so a
        # mistyped path left a one-key theme on a TV whose theme and pictures were gone. A folder of their own
        # that exists is still started (no config.json yet is fine); a path that is not there is not.
        return (f"{folder} is not there: --theme takes a theme folder of your own, and set writes into one that "
                f"exists - an empty folder is fine, it starts the config.json. A path that is not there is "
                f"usually a typo, and the push set ends with replaces the theme on the TV and empties its "
                f"wallpapers, so a mistyped path would leave a one-key theme there. "
                f"Nothing was written or pushed.")
    return None


def theme_config(folder):
    """(data, problem): the theme folder's config.json as an object, or why set cannot use it.

    The file is the owner's own, hand-edited and pushed by tools/theme.sh, so the ways it can be unreadable are
    the owner's next problem to fix: a comma left after the last key, a list where the launcher reads an object,
    a file saved in another encoding. Each is named with its path before the key is written, and nothing is
    pushed, rather than a JSONDecodeError traceback from halfway through the command.
    """
    path = folder / "config.json"
    try:
        # On Python 3.14 is_file() also returns False on I/O errors. Starting from an empty
        # object then loses every other setting if the subsequent write succeeds.
        try:
            mode = path.stat().st_mode
        except FileNotFoundError:
            return {}, None  # a new theme or a dangling config link
        except OSError as e:
            if e.errno == errno.ELOOP:
                return {}, f"cannot write {path}: {reason(e)}. Nothing was pushed."
            raise
        if not stat.S_ISREG(mode):
            return {}, f"{path} is not a file. Nothing was written or pushed."
        text = path.read_text(encoding="utf-8-sig")
    except (OSError, UnicodeDecodeError) as e:
        return {}, f"cannot read {path}: {reason(e)}. Nothing was written or pushed."
    try:
        data = json.loads(text)
    except ValueError as e:
        return {}, (f"{path} is not valid JSON ({e}); fix it, then run set again. "
                    f"Nothing was written or pushed.")
    if not isinstance(data, dict):
        return {}, (f"{path} holds {json_kind(data)}, not a JSON object, and a theme's config.json is an object "
                    f"of keys. Nothing was written or pushed.")
    return data, None


# ---------------------------------------------------------------- the TV

def platform_usage(text):
    if sys.platform == "win32":
        return text.replace("TV_HOST=<tv ip> ", "$env:TV_HOST = '<tv ip>'; ").replace(
            "tools/venv/bin/python -I tools/manage.py",
            r".\tools\venv\Scripts\python.exe -I .\tools\manage.py")
    return text


def tv_python():
    for p in (TOOLS / "venv" / "bin" / "python", TOOLS / "venv" / "Scripts" / "python.exe"):
        if p.is_file():
            return str(p)
    # Nothing reached the TV: this checkout has no tools/venv, so tools/tv.py cannot even be imported by a
    # Python that has adb_shell. sys.exit(str) answers 1, which the docstring keeps for a command on the TV
    # or a script of this checkout that failed, so a clone with no venv read as an install or a removal that
    # ran and failed - and status/install/remove would have changed nothing either way. b64push.py answers
    # this shape, and check.py the same and the one below, with 2.
    if sys.platform == "win32":
        run = (r"run: python -m venv tools\venv; "
               r".\tools\venv\Scripts\python.exe -m pip install -r tools\requirements.txt")
    else:
        run = "run: python3 -m venv tools/venv && tools/venv/bin/pip install -r tools/requirements.txt"
    sys.stderr.write(f"cannot load tools/tv.py (tools/venv is not there).\n{run}\nNothing was asked of the TV.\n")
    raise SystemExit(2)


def tv(command, quiet=False):
    # Stripped as tools/tv.py strips TV_HOST: a value of only spaces is no address, but the untrimmed check
    # let it through to tv.py, which exits 1 for an empty TV_HOST - the status of a command the TV ran and
    # failed - instead of 2 and the "Nothing was asked of the TV." line for a run with no TV to ask.
    if not (os.environ.get("TV_HOST") or "").strip():
        # The same two lines tools/tv.py prints for this, and the status check.py answers it with: without
        # TV_HOST there is no TV to ask anything, which is not the same as a command that failed on one.
        if sys.platform == "win32":
            sys.stderr.write("set $env:TV_HOST to the TV IP address\n")
        else:
            sys.stderr.write("set TV_HOST to the TV IP address, e.g.  TV_HOST=192.168.1.50 tools/tv.py --probe\n"
                             "(find it under Settings → Network, or look for the TV in `arp -a`)\n")
        sys.stderr.write("Nothing was asked of the TV.\n")
        raise SystemExit(2)
    r = subprocess.run([tv_python(), "-I", str(TOOLS / "tv.py"), command], capture_output=True, text=True)
    # An answer this run can do without: `cmd package query-activities` is missing on some Android 8 firmware, and
    # that is not a reason to stop a status that can still read the launcher's config.json.
    if quiet:
        return r.stdout if not r.returncode else ""
    # A failed read is unknown, not empty: never report "not installed" for a TV that didn't answer.
    if r.returncode:
        sys.stderr.write((r.stderr.strip() or r.stdout.strip()
                          or f"tv.py exited with status {r.returncode}") + "\n")
        # tools/tv.py answers 2 for a TV it never reached (a refused port, a Wireless debugging port that answers
        # TLS, an address with no route to it, a Mac that was never granted Local Network) and 1 for a command the
        # TV ran and failed; a status it does not document, from a crash of its own, is a command that failed too.
        # Flattened to 1, a set that was asleep read as a status/install/remove that ran and failed, which is the
        # one thing the reader of this status has to tell apart: install and remove change the TV, so "nothing was
        # asked of it" cannot look like "the TV refused it".
        raise SystemExit(2 if r.returncode == 2 else 1)
    return r.stdout


def launcher_package():
    """The package the TV answers HOME with, when it wears this launcher's MainActivity, else the default id.

    `com.gathin.tvhome` stays the answer for a TV that says nothing: it is the build almost every reader has, and a
    set that cannot answer the query (an Android 8 firmware without `cmd package query-activities`) still gets the
    directory that build writes.
    """
    for line in tv(CLAIM_QUERY, quiet=True).splitlines():
        line = line.strip()
        if not line.endswith("/" + LAUNCHER_ACTIVITY):
            continue
        candidate = line[: -len("/" + LAUNCHER_ACTIVITY)]
        if LAUNCHER_ID.match(candidate):
            return candidate
    return LAUNCHER_PKG


def installed_packages():
    return {line.split(":", 1)[1].strip() for line in tv("pm list packages").splitlines() if line.startswith("package:")}


def run(cmd, cwd):
    print("$ " + " ".join(cmd), flush=True)
    return subprocess.run(cmd, cwd=cwd).returncode


def theme_command(folder):
    if sys.platform == "win32":
        shell = shutil.which("pwsh") or shutil.which("powershell")
        if not shell:
            sys.exit("PowerShell was not found: put pwsh or powershell on PATH. Nothing was written or pushed.")
        # -ExecutionPolicy Bypass is the flag every .ps1 command these pages hand out carries: Windows 10 and 11
        # ship Restricted, which refuses to load a script, and the flag covers that one process only (#3894).
        return [shell, "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass",
                "-File", str(TOOLS / "theme.ps1"), "-Theme", str(folder)]
    return ["bash", str(TOOLS / "theme.sh"), str(folder)]


def push_theme(command):
    try:
        return run(command, ROOT)
    except OSError as e:
        sys.stderr.write(f"cannot start {command[0]}: {reason(e)}. Nothing was pushed.\n")
        return 1


def cannot_start(program, error, fix):
    """A build or installer that never started: nothing ran, so name the program, why, and what to do."""
    sys.stderr.write(f"cannot start {program}: {reason(error)}. {fix} Nothing was built, pushed or installed.\n")
    return 1


def install_addon(item, extra):
    folder = ROOT / "addons" / item["id"]
    if item["script"]:
        # The creator's own script, as their README says to run it.
        try:
            return run(["bash", str(folder / item["script"])] + extra, ROOT)
        except OSError as e:
            where = ("on Windows, install Git for Windows (it brings Git Bash) or WSL"
                     if sys.platform == "win32" else "install it with your package manager")
            return cannot_start("bash", e, f"{item['id']}'s installer is {item['script']}, a Bash script: "
                                           f"{where}, and put bash on PATH.")
    if extra:
        sys.stderr.write(f"{item['id']} has no custom installer, so install takes only its name, "
                         f"not {' '.join(extra)!r}: {USAGE_LINES['install']}. "
                         "Nothing was built, pushed or installed.\n")
        return 2
    # No script: the steps addons/README.md gives for every add-on.
    # Windows resolves a relative program against this process's directory, not cwd, so give the full path.
    gradlew = str(folder / "gradlew.bat") if os.name == "nt" else "./gradlew"
    try:
        code = run([gradlew, "assembleRelease"], folder)
    except OSError as e:
        return cannot_start(gradlew, e, f"{item['id']} builds with the Gradle wrapper in addons/{item['id']}/, "
                                        f"so restore it from this checkout (git checkout -- addons/{item['id']}) "
                                        f"and make sure it is executable.")
    if code:
        return code
    apk = folder / "app" / "build" / "outputs" / "apk" / "release" / "app-release.apk"
    py = tv_python()
    code = run([py, "-I", str(TOOLS / "tv.py"), "--push", str(apk), "/data/local/tmp/addon.apk"], ROOT)
    if code:
        return code
    out = tv("pm install -r /data/local/tmp/addon.apk; rm -f /data/local/tmp/addon.apk")
    print(out.strip())
    return 0 if pm_succeeded(out) else 1


def pm_succeeded(out):
    """pm printed its own Success line; a Failure line that names a package containing the word is not one."""
    return "Success" in (line.strip() for line in out.splitlines())


# ---------------------------------------------------------------- commands

# A list line is one entry per row, so a description longer than this is cut: the Keys table's cells run
# to hundreds of characters, and `list` is a directory, not the guide. It is cut at a word and marked with
# "..." rather than sliced at the character, because a slice leaves a reader looking at a word that ends
# mid-way ("(true by default); fals", "in the Inputs menu, ahe") with nothing saying the text goes on, and
# that reads as a typo in the table rather than as this command's abbreviation. ASCII dots, not "…": the
# same output is read on a Windows console whose code page may not carry the character.
SUMMARY_MAX = 90


def summary(text):
    """The description, cut at a word boundary at SUMMARY_MAX characters and marked as cut."""
    if len(text) <= SUMMARY_MAX:
        return text
    head = text[:SUMMARY_MAX].rsplit(" ", 1)[0].rstrip(" ,;:.-")
    # One unbroken word longer than the limit has no boundary to cut at; the mark is then the only
    # signal that the text continues.
    return f"{head or text[:SUMMARY_MAX].rstrip()} ..."


def show_line(item, installed=None):
    mark = ""
    if installed is not None and item["kind"] == "add-on":
        mark = "  [on the TV]" if item["package"] in installed else ""
    return f"  {item['id']:<24} {summary(item['what'])}{mark}"


def cmd_list(what):
    groups = {"addons": addons, "themes": themes, "switches": switches}
    for g in ([what] if what else list(LIST_GROUPS)):
        if g not in groups:
            sys.stderr.write(f"list takes addons, themes or switches, not {g!r}: {USAGE_LINES['list']}\n")
            return 2
        items = groups[g]()
        print(f"{g} ({len(items)})")
        for item in items:
            print(show_line(item))
    return 0


def cmd_show(name):
    item = find(name)
    if not item:
        sys.exit(f"no add-on, theme or switch called {name}")
    for k in ("kind", "name", "what", "type", "author", "tested", "permissions", "package"):
        if item.get(k):
            print(f"{k:>12}: {item[k]}")
    # A switch's row in docs/switches.md may carry more than one picture (the state on each side of the
    # switch); print every one, or a reader copying a path gets half of what the page shows.
    pictures = item.get("screenshots") or ([item["screenshot"]] if item.get("screenshot") else [])
    for picture in pictures:
        print(f"{'screenshot':>12}: {picture}")
    if item["kind"] == "add-on":
        how = item["script"] or "the steps in addons/README.md"
        if sys.platform == "win32" and item["script"]:
            how += "; requires Bash"
        label = "install"
        instruction = f"TV_HOST=<tv ip> tools/venv/bin/python -I tools/manage.py install {item['id']}  (runs {how})"
    elif item["kind"] == "theme":
        label = "install"
        if sys.platform == "win32":
            instruction = f"TV_HOST=<tv ip> tools/venv/bin/python -I tools/manage.py install {item['id']}"
        else:
            instruction = f"TV_HOST=<tv ip> tools/theme.sh themes/{item['id']}"
    else:
        label = "set"
        if declared_kind(item) == "config-only":
            # set refuses this key with "only read from config.xml", so the command show printed for it could
            # never run: name the file the value belongs in, as docs/switches.md tells the reader to.
            instruction = ("write the value into launcher/app/src/main/res/values/config.xml before the build; "
                           "a theme cannot set it")
        else:
            instruction = f"TV_HOST=<tv ip> tools/venv/bin/python -I tools/manage.py set {item['id']} <value> --theme <your theme folder>"
    print(f"{label:>12}: {platform_usage(instruction)}")
    return 0


def cmd_status():
    have = installed_packages()
    launcher = launcher_package()
    # The id is named only when it is not the default one: a reader on the default build has nothing to check, and
    # an owner who built under another id is looking for exactly this name.
    print(f"launcher: {'installed' if launcher in have else 'not installed'}"
          + (f" ({launcher})" if launcher != LAUNCHER_PKG else ""))
    print("add-ons on the TV:")
    for item in addons():
        if item["package"] in have:
            print(f"  {item['id']}")
    config = tv(f"cat /sdcard/Android/data/{launcher}/files/config.json 2>/dev/null")
    found = []
    if config.strip():
        try:
            pushed = json.loads(config.lstrip("\ufeff"))
        except ValueError:
            pass
        else:
            # A TV's own folder under examples/ is pushed with theme.sh the same way, and named by its path.
            candidates = [(t["id"], ROOT / "themes" / t["id"] / "config.json") for t in themes()]
            candidates += [(f"examples/{f.parent.name}", f) for f in sorted((ROOT / "examples").glob("*/config.json"))]
            for name, f in candidates:
                try:
                    matches = f.is_file() and json.loads(f.read_text(encoding="utf-8-sig")) == pushed
                except (OSError, ValueError):
                    continue
                if matches:
                    found.append(name)
    match = " or ".join(found)
    print(f"theme: {match or ('your own' if config.strip() else 'none (the built-in config.xml)')}")
    return 0


def cmd_install(name, extra):
    item = find(name)
    if not item or item["kind"] == "switch":
        sys.exit(f"no add-on or theme called {name}")
    if item["kind"] == "theme":
        if extra:
            sys.stderr.write(f"install of a theme takes only its name, not {' '.join(extra)!r}. "
                             "Nothing was pushed.\n")
            return 2
        return push_theme(theme_command(ROOT / "themes" / item["id"]))
    return install_addon(item, extra)


def cmd_remove(name):
    item = find(name)
    if not item or item["kind"] != "add-on" or not item["package"]:
        sys.exit(f"no add-on called {name}")
    out = tv(f"pm uninstall {item['package']}")
    print(out.strip())
    return 0 if pm_succeeded(out) else 1


def cmd_set(key, value, theme_folder):
    item = find(key)
    if not item or item["kind"] != "switch":
        sys.exit(f"no switch called {key}")
    key = item["id"]
    folder = Path(theme_folder).resolve()
    problem = own_folder_problem(folder)
    if problem:
        sys.exit(problem)
    data, problem = theme_config(folder)
    if problem:
        sys.exit(problem)
    parsed = value_as(key, item, value)   # before the file is written or anything is pushed
    if key in PACKAGE_NAME_KEYS:
        # These four string keys name an installed package; the launcher hands the name to PackageManager, which
        # finds no app for anything that is not a package name, and then does nothing without a word.
        problem = package_name_problem(parsed)
        if problem:
            sys.exit(f"{key} takes the package name of an app, and {problem}. Nothing was written or pushed.")
    if key == "wallpaper_moods":
        # The one refusal value_as() cannot make: whether a group's names are the pictures this theme ships is a
        # question about the folder, which is this command's argument rather than the key's row.
        problem = moods_problem(parsed, folder)
        if problem:
            sys.exit(f"{key} takes {item.get('type')}, and {problem}. Nothing was written or pushed.")
    data[key] = parsed
    f = folder / "config.json"
    # Check the complete config after replacing the key: a pre-existing escape in a different
    # value or object key can still make UTF-8 encoding fail, even though the new value is valid.
    bad = lone_surrogate(data)
    if bad is not None:
        sys.exit(f"{f} still holds the lone surrogate U+{ord(bad):04X}: a JSON \\uXXXX escape for half a pair. "
                 f"Correct it before saving the theme as UTF-8. Nothing was written or pushed.")
    command = theme_command(folder)
    text = json.dumps(data, indent=2, ensure_ascii=False) + "\n"
    size = len(text.replace("\n", os.linesep).encode("utf-8"))
    # Config.read(File) ignores the whole overlay above this limit, not just the edited key.
    if size > 64 * 1024:
        sys.exit(f"{f} would be {size} bytes: the launcher ignores a config larger than 64 KB "
                 f"(65536 bytes). Nothing was written or pushed.")
    replaced = False
    try:
        # own_folder_problem() above refuses a missing folder; an existing empty one is valid.
        folder.mkdir(parents=True, exist_ok=True)
        # Resolve the file as well as its folder: keep an owner's config.json symlink intact.
        try:
            target = f.resolve(strict=True)
        except FileNotFoundError:
            # An empty folder or a dangling link may start a config, but a link loop must be refused.
            target = f.resolve()
        except RuntimeError as e:
            # Older pathlib versions use RuntimeError for a symlink loop; report the same write refusal.
            raise OSError(str(e)) from e
        if target.exists():
            with target.open("r+b"):
                pass   # keep refusing a read-only file, even when its folder permits replacement
        with tempfile.TemporaryDirectory(prefix=".manage-config-", dir=target.parent) as staging:
            pending = Path(staging) / target.name
            pending.write_text(text, encoding="utf-8")
            if target.exists():
                shutil.copymode(target, pending)
            os.replace(pending, target)
            replaced = True
    except OSError as e:
        if not replaced:
            # Until replace succeeds, a failed write leaves the owner's previous config intact.
            sys.exit(f"cannot write {f}: {reason(e)}. Nothing was pushed.")
        # The local edit is already saved: staging cleanup must not turn that into a write failure.
        sys.stderr.write(f"Saved {f} locally, but staging cleanup failed: {reason(e)}. "
                         f"The temporary folder may remain at {staging}. Continuing with the theme push.\n")
    print(f"{key} = {json.dumps(parsed)} in {f}")
    code = push_theme(command)
    if code == 2:
        sys.stderr.write(f"Saved {f} locally, but the theme push failed (exit 2): nothing was sent to the TV. "
                         "The local edit was kept.\n")
    elif code:
        sys.stderr.write(f"Saved {f} locally, but the theme push failed (exit {code}). "
                         "The TV may be only partly updated; the local edit was kept.\n")
    return code


SET_USAGE = ("set takes a switch, its value and --theme <your theme folder>, e.g. "
             "set hidden_apps '[\"a\", \"b\"]' --theme my-theme")


class Usage(Exception):
    """A command line that cannot run: the message goes to stderr and the status is 2."""


# What each command's own line may carry, and the usage line it answers with. `list` prints one of the three
# groups: its usage line has one word because `list addons themes` printed the add-ons and exited 0, which reads as
# "both are listed". `show` and `install` take any number of words on purpose - an add-on's name in
# addons/README.md can be several ("Frigate Glance"), and install passes what is left to the creator's script.
# `remove` is the reason this is worth judging: `remove weather --dry-run` ran pm uninstall on the TV with a word
# the command never read, so the set was changed by a command line that asked for something else.
WORDS = {
    "list": (0, 1, "addons, themes or switches"),
    "show": (1, None, "an add-on, theme or switch"),
    "status": (0, 0, "no words"),
    "install": (1, None, "an add-on or a theme"),
    "remove": (1, None, "one add-on"),
}

USAGE_LINES = {
    "list": "list [addons|themes|switches]",
    "show": "show <add-on, theme or switch>",
    "status": "status",
    "install": "install <add-on or theme> [script arguments]",
    "remove": "remove <add-on>",
}

LIST_GROUPS = ("addons", "themes", "switches")


def own_words(command, args):
    """The words `command` reads, or Usage naming what is missing or what it would drop there.

    Every command here used to read the first word or two of its own line and ignore the rest, while set has
    answered a leftover word with the usage line and exit 2 since it was given one: `list addons themes` listed
    the add-ons and exited 0, `status --json` printed the status it prints without the flag, and `remove
    weather --dry-run` uninstalled the add-on. A word the command does not read is a command line that asked for
    something this script does not do, so it is answered before a README is read or the TV is asked anything.
    """
    least, most, what = WORDS[command]
    if len(args) < least:
        raise Usage(f"{command} needs {what}: {USAGE_LINES[command]}")
    if most is not None and len(args) > most:
        dropped = " ".join(args[most:])
        raise Usage(f"{command} takes {what}, and would drop {dropped!r}: {USAGE_LINES[command]}")
    if command == "list" and args and args[0] not in LIST_GROUPS:
        raise Usage(f"list takes addons, themes or switches, not {args[0]!r}: {USAGE_LINES[command]}")
    return args


def named(args):
    """(name, rest): the fewest leading words that name an add-on or theme, and the words after them.

    A name in addons/README.md can be several words ("Frigate Glance"), as show reads it; install and remove
    used to look up the first word alone and answered that name with "no add-on called Frigate".
    """
    for n in range(1, len(args) + 1):
        if find(" ".join(args[:n])):
            return " ".join(args[:n]), args[n:]
    return args[0], args[1:]


def set_args(args):
    """(key, value, theme) from set's own arguments, or Usage naming what is missing.

    --theme is lifted out wherever it sits, as it always was, and what it leaves has to be exactly the switch
    and its value. `set hidden_apps --theme <your folder>`, the value left out, reached cmd_set with one
    argument and ended in an IndexError traceback with exit 1 - the status the script otherwise keeps for a
    theme.sh push that failed, so a word left out read as "the theme was pushed and the TV refused it". A
    --theme with no folder behind it, a second --theme, and any word left over are the same mistake, and every
    one of them is judged here, before a theme folder is read or written.
    """
    rest = list(args)
    theme = None
    if not rest:
        raise Usage(f"set needs a switch, its value and --theme <your theme folder>: {SET_USAGE}")
    if "--theme" in rest:
        i = rest.index("--theme")
        if i + 1 == len(rest):
            raise Usage(f"--theme needs the folder it writes into: {SET_USAGE}")
        theme = rest[i + 1]
        del rest[i:i + 2]
        if "--theme" in rest:
            raise Usage(f"set takes one --theme and was given twice: {SET_USAGE}")
    if len(rest) > 2:
        raise Usage(f"set takes one switch and one value, and {len(rest)} words were given: {SET_USAGE}")
    missing = []
    if not rest:
        missing.append("a switch and its value")
    elif len(rest) == 1:
        missing.append(f"the value of {rest[0]}")
    if not theme:
        missing.append("--theme <your theme folder>")
    if missing:
        raise Usage(f"set needs {' and '.join(missing)}: {SET_USAGE}")
    return rest[0], rest[1], theme


def main(argv):
    # A console code page such as cp1252 cannot print every name; print a replacement character instead of stopping.
    for stream in (sys.stdout, sys.stderr):
        try:
            stream.reconfigure(errors="replace")
        except (AttributeError, ValueError):
            pass
    if not argv or argv[0] in ("-h", "--help", "help"):
        print(platform_usage(__doc__))
        return 0
    c, args = argv[0], argv[1:]
    if c == "set":
        try:
            key, value, theme = set_args(args)
        except Usage as usage:
            sys.stderr.write(f"{usage}\n")
            return 2
        return cmd_set(key, value, theme)
    if c not in WORDS:
        print(platform_usage(__doc__))
        return 2
    try:
        args = own_words(c, args)
    except Usage as usage:
        sys.stderr.write(f"{usage}\n")
        return 2
    if c == "list":
        return cmd_list(args[0] if args else None)
    if c == "show":
        return cmd_show(" ".join(args))   # a name can be several words: "Frigate Glance"
    if c == "status":
        return cmd_status()
    name, rest = named(args)
    if c == "install":
        return cmd_install(name, rest)
    if rest:
        # `remove weather --dry-run` ran pm uninstall with a word it never read: a word after the name is refused.
        sys.stderr.write(f"remove takes one add-on, and would drop {' '.join(rest)!r}: {USAGE_LINES['remove']}\n")
        return 2
    return cmd_remove(name)


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
