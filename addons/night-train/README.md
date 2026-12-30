# Night Train

The view from a sleeping car on its way round Austria, for as long as you leave it on.

![Night Train on a TV](screenshot.jpg)

- **The clock runs it.** The light follows the real sunrise and sunset of the season at about 47.5° north, and winter
  brings snow to the ground. The Moon has its real phase.
- **On the hour the train stands at a stop** whose platform clock shows the time, with the landmarks of the place in the
  window. The brass plate has the time, the next stop and its province.
- **26 stops, one an hour, clockwise round the country** and through all nine provinces: Vienna, Neusiedl am See,
  Eisenstadt, Forchtenstein, Semmering, Riegersburg, Graz, Hochosterwitz, Klagenfurt, Maria Wörth, Heiligenblut, Lienz,
  St. Johann im Pongau, Krimml, Innsbruck, St. Anton am Arlberg, Feldkirch, Bregenz, Reutte, Kufstein, Salzburg,
  Hallstatt, Linz, Melk, Dürnstein, St. Pölten. The places are real; the line and its timetable are invented.
- **The Koralm tunnel** between Graz and Hochosterwitz takes four minutes, with the kilometres on the brass plate. Look
  out of the window: bats, a miner, Saint Barbara and a few others who are not on the timetable.
- **The country in between changes too:** flat around Lake Neusiedl, rolling in Styria, high peaks and tunnels in Tyrol.

It is a screensaver, and a module card on CleanYourTV's Home that shows it at once: Back leaves. Right goes to
the next arrival, and after Graz to the Koralm tunnel first, so 27 presses take you round once.
German on a German TV, Portuguese on a Portuguese one, English on any other.

All 26 stops and a moving picture: [the author's repository](https://github.com/magicdude4eva/CleanyourTV-TCL-65Q7D-Pro/tree/main/addons/night-train).

- Package: `io.github.magicdude4eva.nighttrain`
- Author: [@magicdude4eva](https://github.com/magicdude4eva)
- Tested on: TCL 65Q7D Pro (G08_4K_GB), Google TV 14: screensaver and card, about 30 frames a second

## Permissions

None. No network access (no `INTERNET` permission): nothing leaves the TV. No background service: it runs only while
the screensaver or the card's screen is showing.

## Build and install

JDK 17 and Android SDK 34, as for the launcher. From the repo root:

```bash
cd addons/night-train && ./gradlew assembleRelease && cd ../..
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py --push addons/night-train/app/build/outputs/apk/release/app-release.apk /data/local/tmp/addon.apk
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'pm install -r /data/local/tmp/addon.apk; rm -f /data/local/tmp/addon.apk'
```

Then pick **Night Train** as the screensaver in Settings (Device Preferences > Screen saver, or System > Ambient mode on
Google TV; the menu's name depends on the TV). If the menu does not list it, note the screensaver you have now and set
this one:

```bash
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'settings get secure screensaver_components'
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'settings put secure screensaver_components io.github.magicdude4eva.nighttrain/.SaverDream'
```

## Undo

Pick your earlier screensaver in Settings, or put back the value you noted, then remove the app:

```bash
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'settings put secure screensaver_components <the value you noted>'
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'pm uninstall io.github.magicdude4eva.nighttrain'
```
