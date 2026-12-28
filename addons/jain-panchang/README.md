# Jain Panchang

An offline Digambar Jain panchang (जैन पंचांग). The card opens a month calendar: each day shows its
udaya tithi and the Moon's shape, with Ashtami, Chaturdashi, festivals and the kalyanaks of all 24
Tirthankaras in saffron. The panel beside it has the chosen day's tithi end time, next tithi,
nakshatra, sunrise, sunset, festival and kalyanaks, and the next four parv days and kalyanaks.

![Jain Panchang on a TV](screenshot.jpg)

The text is in Hindi. The header gives the lunar months, Vira Nirvana Samvat and Vikram Samvat.

## Install

From the repo root, with JDK 17 and Android SDK 34:

```bash
cd addons/jain-panchang && ./gradlew --no-daemon assembleRelease && cd ../..
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py --push addons/jain-panchang/app/build/outputs/apk/release/app-release.apk /data/local/tmp/addon.apk
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'pm install -r /data/local/tmp/addon.apk; rm -f /data/local/tmp/addon.apk'
```

On Home, approve **Jain Panchang** when the launcher asks about its card, or turn it on later under
Settings → Module cards. The app is also in the TV's own app list.

It is the same app as [saranshj4/jain-panchang-tv](https://github.com/saranshj4/jain-panchang-tv),
with the same package name. If you installed the APK from there, uninstall it first: the two are
signed with different keys, so one cannot update the other.

To remove it: `pm uninstall com.jainpanchang.tv`.

## Remote

| Button | Does |
| --- | --- |
| ◀ ▶ | previous / next day |
| ▲ ▼ | previous / next week |
| CH+ / CH− (or ⏩ ⏪) | next / previous month |
| OK | jump to today |
| Hold OK, or Menu | settings: city, month style |
| Back | leave |

The app asks for a city on first open and uses it only to work out sunrise and sunset. The list has
cities across India and a few abroad; add a row to `Cities.java` for another. Times are in the TV's
own time zone. Months are Purnimant (north India) or Amanta (Gujarat, Maharashtra, south).

## How dates are worked out

Sun and Moon positions are calculated on the TV. A day takes the tithi running at sunrise, and
skipped (kshaya) and repeated (vriddhi) tithis are handled. Tithi end times are within a few minutes
of printed panchangs. If your community's printed calendar differs by a day, follow the printed one.

Kalyanak tithis come from the chart on [Jinvani Sangrah](https://www.jinvanisangrah.com/) and
Wikipedia's [Panch Kalyanaka](https://en.wikipedia.org/wiki/Panch_Kalyanaka). They are in
`KALYANAK_TITHIS` in `JainPanchang.java`; corrections with a source are welcome.

`./gradlew testReleaseUnitTest` checks published festival dates for 2025 and 2026.

## Permissions

None. No network access, background service, ads or tracking. The city and month style stay in the
app's own storage.

## Tested on

Hisense HiSmartTV A4 (Vu firmware), Android TV 9.

## Licence

MIT, like the rest of this repo. The bundled Outfit font is under the SIL Open Font Licence
(`app/src/main/assets/OFL.txt`).
