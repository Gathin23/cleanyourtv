# Cuckoo Clock

A chalet cuckoo clock on a parlour wall.

![Cuckoo Clock on a TV](screenshot.jpg)

- **On the hour** the door opens, the cuckoo calls the hours and the dancers turn; at half past it calls once.
- The pendulum swings, the water wheel turns, the woodcutter chops, and the pine-cone weights sink from midnight to
  midnight.
- **In winter** there is snow on the roof and flowers give way to berries. The calendar shows today.
- **It calls like a cuckoo in the forest**, once you switch the sound on, and never between 22:00 and 8:00 or over music.

It is a screensaver, and a module card on CleanYourTV's Home that shows it at once: Back leaves. Right goes to the next hour. OK switches the sound on or off.
German on a German TV, Portuguese on a Portuguese one, English on any other.

A moving picture: [the author's repository](https://github.com/magicdude4eva/CleanyourTV-TCL-65Q7D-Pro/tree/main/addons/cuckoo-clock).

- Package: `io.github.magicdude4eva.cuckooclock`
- Author: [@magicdude4eva](https://github.com/magicdude4eva)
- Tested on: TCL 65Q7D Pro (G08_4K_GB), Google TV 14: screensaver and card, about 30 frames a second

## Permissions

None. No network access (no `INTERNET` permission): nothing leaves the TV. No background service: it runs only while
the screensaver or the card's screen is showing.

## Build and install

JDK 17 and Android SDK 34, as for the launcher. From the repo root:

```bash
cd addons/cuckoo-clock && ./gradlew assembleRelease && cd ../..
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py --push addons/cuckoo-clock/app/build/outputs/apk/release/app-release.apk /data/local/tmp/addon.apk
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'pm install -r /data/local/tmp/addon.apk; rm -f /data/local/tmp/addon.apk'
```

Then pick **Cuckoo Clock** as the screensaver in Settings (Device Preferences > Screen saver, or System > Ambient mode on
Google TV; the menu's name depends on the TV). If the menu does not list it, note the screensaver you have now and set
this one:

```bash
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'settings get secure screensaver_components'
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'settings put secure screensaver_components io.github.magicdude4eva.cuckooclock/.SaverDream'
```

## Undo

Pick your earlier screensaver in Settings, or put back the value you noted, then remove the app:

```bash
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'settings put secure screensaver_components <the value you noted>'
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'pm uninstall io.github.magicdude4eva.cuckooclock'
```
