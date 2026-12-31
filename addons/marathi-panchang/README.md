# Marathi Panchang (मराठी पंचांग)

A Marathi panchang with a Warli-style screensaver. By day the Sun moves along an arc from sunrise to
sunset over a Warli village; by night the Moon takes the same path. It shows the tithi, nakshatra, yoga,
Shalivahan Shaka year, date and time in Marathi, and counts down to the festivals you choose.

![Marathi Panchang on a TV](screenshot.jpg)

- **Festivals:** 58 Marathi, Hindu and national days, with dates from 2027 to 2031.
- **Sankashti and Ekadashi:** every one to the end of 2031, with Mumbai's moonrise on Sankashti.
- **A week's notice:** the festivals you pick are announced from 7 days before, up to four at once.
- **Bank holidays:** marked "बँक सुट्टी", from Maharashtra's official list for 2027.
- **A card for Home:** opens the same Warli screen. Left and Right change the day; OK opens a menu with
  today, a month grid, a choice of 44 cities and the TV's screensaver setting where it has one.

Everything is worked out or stored on the TV, so it needs no network.

## Choose your festivals

Open [`holidays/picker.html`](holidays/picker.html) in a browser and choose "Week ahead", "On the day" or
"Don't show" for each festival. Press **Copy my choices**, save the text as `holidays/picks.json`, and run
this in the add-on's folder:

```sh
python3 holidays/make.py
```

Then build. Without a `picks.json` the suggested choices are used.

If an AI assistant is doing this for you, it reads [`AGENTS.md`](AGENTS.md), which tells it to offer you
this page before it changes anything. [`CLAUDE.md`](CLAUDE.md) and [`GEMINI.md`](GEMINI.md) point to the
same guide.

## Build

JDK 17 and Android SDK 34, in this folder:

```sh
./gradlew --no-daemon testReleaseUnitTest lintRelease assembleRelease
```

## Install

Install the APK with the repository's tools, as [the add-ons page](../README.md) describes. To use the
screensaver, open the app, press OK and choose **स्क्रीनसेव्हर**. Where the TV has no screensaver setting, use ADB.
Note the first command's answer, which is the screensaver to go back to:

```sh
settings get secure screensaver_components
settings put secure screensaver_components io.github.abhaymhatre.marathipanchang/.PanchangDream
```

Before removing the app, put the old value back with the same `settings put` command.

## Permissions

None. There is no network access, no background service and no telemetry. The screensaver service runs only
while Android shows the screensaver.

## Where the dates come from

The panchang itself is calculated on the TV. Festival, Sankashti and Ekadashi dates were taken from
[Drik Panchang's Marathi calendar](https://www.drikpanchang.com/marathi/calendar/marathi-calendar.html?geoname-id=1275339&year=2027)
for Mumbai and compared with Google's public holiday calendar for India. Where the two differ by a day
(Makar Sankranti 2027, Holika Dahan 2027, Janmashtami 2031) the Drik Panchang date is used.

Limits to know about:

- Festival dates are Mumbai's. Sunrise, sunset and tithi follow the city you choose; the dates don't.
- Eid al-Fitr, Eid al-Adha, Muharram, Eid-e-Milad and Parsi New Year are listed for 2027 only, and Mahavir
  Jayanti to 2030.
- Bank holidays after 2027 are not marked, because the state has not announced them.
- After 2031 the panchang keeps working, but without festivals until new dates are added.

## Tested on

Xiaomi MiTV-AXSO0, Android TV 9 (PI.6036), 1280×720.

## Credits

Built on the [Panchang add-on](../hindu-calendar/) by [@Your-Voldemort](https://github.com/Your-Voldemort),
which supplies the astronomy and the month grid. The Warli scene is drawn in code. The lettering is
[Baloo 2](https://github.com/EkType/Baloo2) under the SIL Open Font License
([licence](app/src/main/assets/baloo2-OFL.txt)).
