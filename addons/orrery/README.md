# Orrery

A brass orrery that winds itself up to today, then the sky above you tonight. Two minutes each, in turn.

![Orrery on a TV](screenshot.jpg)

- **The planets stand where they are.** Positions come from JPL's approximate orbital elements, good to a fraction of a
  degree between 1800 and 2050. Orbits and sizes are not to scale. The red pointer marks the Earth on the ring of months.
- **The sky** has the constellations, bright stars, Moon and visible planets, looking south (north in the southern
  hemisphere). By day it shows this evening at 22:00. The faintest stars are decoration.
- **The place comes from the TV's time zone**, so it is right to within a few hundred kilometres in most countries,
  and nothing asks for your location.

It is a screensaver, and a module card on CleanYourTV's Home that shows it at once: Back leaves. Right switches between the orrery and the sky.
German on a German TV, Portuguese on a Portuguese one, English on any other.

A moving picture: [the author's repository](https://github.com/magicdude4eva/CleanyourTV-TCL-65Q7D-Pro/tree/main/addons/orrery).

- Package: `io.github.magicdude4eva.orrery`
- Author: [@magicdude4eva](https://github.com/magicdude4eva)
- Tested on: TCL 65Q7D Pro (G08_4K_GB), Google TV 14: screensaver and card, about 30 frames a second

## Permissions

None. No network access (no `INTERNET` permission): nothing leaves the TV. No background service: it runs only while
the screensaver or the card's screen is showing.

## Build and install

JDK 17 and Android SDK 34, as for the launcher. From the repo root:

```bash
cd addons/orrery && ./gradlew assembleRelease && cd ../..
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py --push addons/orrery/app/build/outputs/apk/release/app-release.apk /data/local/tmp/addon.apk
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'pm install -r /data/local/tmp/addon.apk; rm -f /data/local/tmp/addon.apk'
```

Then pick **Orrery** as the screensaver in Settings (Device Preferences > Screen saver, or System > Ambient mode on
Google TV; the menu's name depends on the TV). If the menu does not list it, note the screensaver you have now and set
this one:

```bash
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'settings get secure screensaver_components'
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'settings put secure screensaver_components io.github.magicdude4eva.orrery/.SaverDream'
```

## Undo

Pick your earlier screensaver in Settings, or put back the value you noted, then remove the app:

```bash
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'settings put secure screensaver_components <the value you noted>'
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'pm uninstall io.github.magicdude4eva.orrery'
```
