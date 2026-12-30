# Marble Clock

A rolling-ball clock that lets one marble go every minute.

![Marble Clock on a TV](screenshot.jpg)

- The wheel turns once a minute and carries a marble to the top, through the loop and on to the **minutes**.
- The fifth marble tips the four out and rolls on to the **fives**; the twelfth of those rolls on to the **hours**.
- Read it by adding up: hours, plus fives, plus minutes. The time is also written above.
- It is worked out from the clock, so it is right from the first frame.

It is a screensaver, and a module card on CleanYourTV's Home that shows it at once: Back leaves. Right goes to just before the next five minutes, and then to the hour, when most marbles fall.
German on a German TV, Portuguese on a Portuguese one, English on any other.

A moving picture: [the author's repository](https://github.com/magicdude4eva/CleanyourTV-TCL-65Q7D-Pro/tree/main/addons/marble-clock).

- Package: `io.github.magicdude4eva.marbleclock`
- Author: [@magicdude4eva](https://github.com/magicdude4eva)
- Tested on: TCL 65Q7D Pro (G08_4K_GB), Google TV 14: screensaver and card, about 30 frames a second

## Permissions

None. No network access (no `INTERNET` permission): nothing leaves the TV. No background service: it runs only while
the screensaver or the card's screen is showing.

## Build and install

JDK 17 and Android SDK 34, as for the launcher. From the repo root:

```bash
cd addons/marble-clock && ./gradlew assembleRelease && cd ../..
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py --push addons/marble-clock/app/build/outputs/apk/release/app-release.apk /data/local/tmp/addon.apk
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'pm install -r /data/local/tmp/addon.apk; rm -f /data/local/tmp/addon.apk'
```

Then pick **Marble Clock** as the screensaver in Settings (Device Preferences > Screen saver, or System > Ambient mode on
Google TV; the menu's name depends on the TV). If the menu does not list it, note the screensaver you have now and set
this one:

```bash
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'settings get secure screensaver_components'
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'settings put secure screensaver_components io.github.magicdude4eva.marbleclock/.SaverDream'
```

## Undo

Pick your earlier screensaver in Settings, or put back the value you noted, then remove the app:

```bash
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'settings put secure screensaver_components <the value you noted>'
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'pm uninstall io.github.magicdude4eva.marbleclock'
```
