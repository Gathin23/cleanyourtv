# Add-ons

Small, optional Android TV apps that plug into the launcher as a **module card**, kept in this repo
so they are easy to find, build and review. The launcher in [`launcher/`](../launcher/) never
depends on them: it is built, tested and size-checked without this folder, so an add-on can't make
the core bigger or change how it behaves. You install an add-on only if you want it.

## Add-ons

| Add-on | What it does | Author | Tested on | Permissions | Screenshot |
|---|---|---|---|---|---|
| [Tatami](tatami/) | A screensaver of small rooms that rearrange themselves in slow, quiet motion, in two looks that take turns, drawn live on the TV with no network; the card shows it full screen, with its effects one press away | [@PBandDev](https://github.com/PBandDev) | Sony Android TV 10 (model private) | None | <img src="tatami/screenshot.jpg" width="240" alt="Tatami on a TV"> |
| [Marble Clock](marble-clock/) | A rolling-ball clock as the screensaver and a card: a wheel lifts one marble a minute, and five-minute and hour rails tip over as they fill; drawn on the TV with no network | [@magicdude4eva](https://github.com/magicdude4eva) | TCL 65Q7D Pro (Google TV 14) | None | <img src="marble-clock/screenshot.jpg" width="240" alt="Marble Clock on a TV"> |
| [Jewish Calendar](jewish-calendar/) | Offline Hebrew and Gregorian dates, holiday/Shabbat greetings, and an optional clock screensaver | [lionlev21](https://github.com/lionlev21) | Android TV 12 (model private) | None | <img src="jewish-calendar/screenshot.jpg" width="240" alt="Jewish Calendar on a TV"> |
| [Nepali Calendar](nepali-calendar/) | Offline Bikram Sambat and Gregorian dates in Devanagari and Latin, a BS month grid with weekends and fixed-date national days in red, and an optional clock screensaver | [@1yuv](https://github.com/1yuv) | Hisense 50A6H4 (SmartTV 4K, songshan), Android TV 11 | None | <img src="nepali-calendar/screenshot.jpg" width="240" alt="Nepali Calendar on a TV"> |
| [Frigate Glance](frigate-glance/) | Frigate camera pop-ups over whatever is playing | [NickLD](https://github.com/NickLD) | TCL 65Q650G | overlay, accessibility (card keys), network, foreground service, start at boot | <img src="frigate-glance/screenshot.jpg" width="240" alt="Frigate Glance on a TV"> |
| [Capacity Stats](capacity-stats/) | Processor identity, RAM/storage bars, last PSS ranking and manual background-app closure with exceptions | [lionlev21](https://github.com/lionlev21) | Android TV 12 (model private); TCL 65QM751G (Android 12) | `DUMP`, `PACKAGE_USAGE_STATS` for the process ranking; `KILL_BACKGROUND_PROCESSES` for manual closure | <img src="capacity-stats/screenshot.jpg" width="240" alt="Capacity Stats on a TV"> |
| [Weather](weather/) | The weather for one city: now, US air quality and the next three days, from Open-Meteo (no key) | [@Sumyabazar1](https://github.com/Sumyabazar1) | Hisense SmartTV 4K FFM (lushan), Google TV 12 | `INTERNET` | <img src="weather/screenshot.jpg" width="240" alt="Weather on a TV"> |
| [Phone Remote](phone-remote/) | An iPhone as the TV's remote over the home network, encrypted and paired with a code: keys, HDMI inputs, backlight, typing, and a switch for an AirPlay receiver with a PIN (made for a CVTE board; Hebrew) | [@Ofekwece](https://github.com/Ofekwece) | Muller (CVTE mt5867), Android 11 | `INTERNET`, network state, multicast (home network only), foreground service, start at boot; `WRITE_SECURE_SETTINGS` granted by ADB | <img src="phone-remote/screenshot.jpg" width="240" alt="Phone Remote on a TV"> |
| [Photo Prints](photo-prints/) | Your own photos as a screensaver: dated prints dealt in on a time-of-day sky, and a card that starts the slideshow | [@shivamsingh262](https://github.com/shivamsingh262) | Sony BRAVIA KD-65X82L (Google TV 12) | None | <img src="photo-prints/screenshot.jpg" width="240" alt="Photo Prints on a TV"> |
| [Photo screensaver](photo-screensaver/) | Your own pictures and MP4 clips as the TV's screensaver and as a card, slowly zooming and crossfading (20 s each by default); optional time, photo dates, prints on a sky, weather and Bing's photos of the day | [JorickGU](https://github.com/JorickGU) | TCL 43P69K (Google TV 12), TCL 75QM8L (Google TV 14) | `INTERNET`, only with the weather option on; coarse location, only for the weather without a typed town. `INTERNET` also with Bing photos of the day on (off by default): Bing's feed and pictures from bing.com, a list of past days from the third-party bing.npanuhin.me, about 340 MB of pictures kept on the TV | <img src="photo-screensaver/screenshot.jpg" width="240" alt="Photo screensaver on a TV"> |
| [Prayer Times](prayer-times/) | Today's prayer times for one city from Aladhan (no key), the next prayer with a countdown, Gregorian and Hijri dates | [@majnioui](https://github.com/majnioui) | Xiaomi TV (MiTV-MOOR2), Google TV 11 | `INTERNET`, start at boot, wake lock, exact alarm, overlay (only with reminders on) | <img src="prayer-times/screenshot.jpg" width="240" alt="Prayer Times on a TV"> |
| [TV Hub](tv-hub/) | One live-TV guide for M3U/XMLTV playlists, Dispatcharr and HDHomeRun tuners, with a Media3 player and shortcuts to installed live-TV apps | [@maxhayim](https://github.com/maxhayim) | MOKA R8G (Android TV 14) | `INTERNET` | <img src="tv-hub/screenshot.jpg" width="240" alt="TV Hub on a TV"> |
| [Headphones](headphones/) | Bluetooth headphones made easy: where the sound goes, paired pairs with battery, a pairing shortcut, and a quiet guard that pauses and mutes the speakers when headphones drop | [@maxhayim](https://github.com/maxhayim) | MOKA R8G (Android 14) | Bluetooth (paired devices only) | <img src="headphones/screenshot.jpg" width="240" alt="Headphones on a TV"> |
| [TV Static](tv-static/) | An off-the-air moment each time the screen turns on: the picture opens from a bright line, snow and hiss, colour bars or an old "no signal" screen for 3 to 10 s, then fades into what was on screen; the card sets style, sound and length | [@luyzfernando08](https://github.com/luyzfernando08) | Xiaomi Mi Box S (Android TV 9), Philco by Skyworth (Android TV 14) | foreground service (screen-on watcher), start at boot, display over other apps | <img src="tv-static/screenshot.jpg" width="240" alt="TV Static on a TV"> |
| [Open on wake](wake-app/) | Opens the app you choose each time the screen turns on, optionally at a link (a video, a channel); the card shows the app as a picture and sets the wait | [@luyzfernando08](https://github.com/luyzfernando08) | Xiaomi Mi Box S (Android TV 9), Philco by Skyworth (Android TV 14) | foreground service (screen-on watcher), start at boot, display over other apps | <img src="wake-app/screenshot.jpg" width="240" alt="Open on wake on a TV"> |
| [Brightness](brightness/) | Dims the picture below the TV's own minimum over every app (and the picture settings on Realtek TVs), with a warm night mode on a schedule and a one-press normal screen | [@maxhayim](https://github.com/maxhayim) | MOKA R8G (Android 14) | overlay, foreground service, start at boot | <img src="brightness/screenshot.jpg" width="240" alt="Brightness on a TV"> |
| [Sleep Timer](sleep-timer/) | A sleep timer: 15 to 120 minutes, a one-minute countdown over what is playing with "15 more minutes", then standby; over HDMI-CEC the TV turns off with the box | [@luyzfernando08](https://github.com/luyzfernando08) | Xiaomi Mi Box S (Android TV 9) | accessibility (lock-screen action only), display over other apps, exact alarms, wake lock, start at boot | <img src="sleep-timer/screenshot.jpg" width="240" alt="Sleep Timer on a TV"> |
| [Scoreboard](scoreboard/) | Streaming app usage leaderboard tracking launches and watch time with D-pad click-to-launch | [@EricWoodford](https://github.com/EricWoodford) | TiVo Stream 4K (Android TV 12) | `PACKAGE_USAGE_STATS` (granted via ADB) | <img src="scoreboard/screenshot.jpg" width="240" alt="Scoreboard on a TV"> |
| [Quiet Hours](quiet-hours/) | A volume cap for the night (or all day): the volume is brought back down to the cap whenever it goes above, a muted TV is left alone, headphones can stay uncapped | [@maxhayim](https://github.com/maxhayim) | MOKA R8G (Android 14) | foreground service, start at boot | <img src="quiet-hours/screenshot.jpg" width="240" alt="Quiet Hours on a TV"> |
| [Remote Access](remote-access/) | Whether the TV is open to remote control: network debugging (ADB) and its port, the TV's address, Tailscale, and a button that switches network debugging off | [@maxhayim](https://github.com/maxhayim) | MOKA R8G (Android 14) | network state; `WRITE_SECURE_SETTINGS` granted by ADB, only for the off button | <img src="remote-access/screenshot.jpg" width="240" alt="Remote Access on a TV"> |
| [Bluetooth Connect](bluetooth-connect/) | Paired Bluetooth speakers and headphones with a Connect / Disconnect button, which the TV's own settings lack | [@thenewnano](https://github.com/thenewnano) | Philips UHD Android TV (Android 14) | Nearby devices (`BLUETOOTH_CONNECT`), granted by ADB | <img src="bluetooth-connect/screenshot.jpg" width="240" alt="Bluetooth Connect on a TV"> |
| [AirPlay Status](airplay-status/) | How iPhones and Macs see this TV: its AirPlay name, screen mirroring offered or audio only (and why), and the other AirPlay receivers on the network | [@maxhayim](https://github.com/maxhayim) | MOKA R8G (Android 14) | network (mDNS listening only), network state | <img src="airplay-status/screenshot.jpg" width="240" alt="AirPlay Status on a TV"> |
| [Sources](sources/) | The TV's sources by the names devices give themselves over HDMI-CEC ("PlayStation 5", not "HDMI 2"), with their state, and Live TV; OK switches | [@maxhayim](https://github.com/maxhayim) | MOKA R8G (Android 14) | None | <img src="sources/screenshot.jpg" width="240" alt="Sources on a TV"> |
| [Smart Home](smart-home/) | Home Assistant on the TV: weather and fuel prices at a glance, scenes, lights and switches (OK toggles, left and right dim), climate, temperature and humidity, doors and windows, and locks shown but never opened | [@maxhayim](https://github.com/maxhayim) | MOKA R8G (Android 14); Sony BRAVIA (Android 9) | `INTERNET` (your Home Assistant only) | <img src="smart-home/screenshot.jpg" width="240" alt="Smart Home on a TV"> |
| [Ad Blocking](ad-blocking/) | Your Pi-hole (6 or 5) or AdGuard Home on the TV: today's queries and blocked share, and one OK to pause blocking for five minutes | [@maxhayim](https://github.com/maxhayim) | MOKA R8G (Android 14) | `INTERNET` (your blocker only) | <img src="ad-blocking/screenshot.jpg" width="240" alt="Ad Blocking on a TV"> |
| [Startup & Branding](startup-branding/) | A welcome screen of your own: your picture, a background colour and a line of text, full screen for a few seconds or until Back or OK, with a live preview, Fit/Fill/Stretch/Original scaling and a compatibility check of what the TV allows without root | [@maxhayim](https://github.com/maxhayim) | MOKA M1G (Android TV 11) | None | <img src="startup-branding/screenshot.jpg" width="240" alt="Startup & Branding on a TV"> |
| [World Clock](world-clock/) | One to six offline clocks with dates, UTC offsets and day differences; city search and D-pad controls | [@SaviorOneZero](https://github.com/SaviorOneZero) | Samsung C71KW-200 / AT&T Osprey (Android TV 11) | None | <img src="world-clock/screenshot.jpg" width="240" alt="World Clock on a TV"> |
| [Flock](flock/) | An interactive flocking simulation using separation, alignment and cohesion, controlled with the TV remote | CleanYourTV contributors | TCL 32S5K (Android TV 14) | None | <img src="flock/screenshot.jpg" width="240" alt="Flock on TCL Android TV"> |
| [News screensaver](news-screensaver/) | Headlines from your own RSS and Atom feeds as the TV's screensaver and as a card, one at a time with source, age, a QR code to the article and Left/Right paging; feeds (with names), seconds per headline and idle time are set with `setup.sh` or on the TV | [@modist](https://github.com/modist) | Philips 2021/22 UHD Android TV (Android 11) | `INTERNET` | <img src="news-screensaver/screenshot.jpg" width="240" alt="News screensaver on a TV"> |
| [Digital Rain](digital-rain/) | A Matrix-style screensaver: mirrored katakana and digits falling in green trails with bright heads, drawn on the TV with no network; the card starts it at once | [@dennis-oleary](https://github.com/dennis-oleary) | NVIDIA SHIELD Android TV Pro 2019 (Android TV 11) | None | <img src="digital-rain/screenshot.jpg" width="240" alt="Digital Rain on a TV"> |
| [Winter Cabin](winter-cabin/) | A quiet cabin screensaver with falling snow, firelight and twinkling tree lights drawn on the TV; the card opens a full-screen preview | [@TylerBuza](https://github.com/TylerBuza) | Hisense SmartTV 4K FFM (Android TV 11) | None | <img src="winter-cabin/screenshot.jpg" width="240" alt="Winter Cabin screensaver on a TV"> |
| [Night Train](night-train/) | The view from a sleeping car going round Austria: the train takes an hour from stop to stop and stands at one of 26 places on the hour, landmarks in the window and the time on the platform clock; the light and the snow follow the clock and the season, and the Koralm tunnel has bats; drawn on the TV with no network | [@magicdude4eva](https://github.com/magicdude4eva) | TCL 65Q7D Pro (Google TV 14) | None | <img src="night-train/screenshot.jpg" width="240" alt="Night Train on a TV"> |
| [Bluetooth Toggle](bluetooth-toggle/) | For Android 12 and older (13 and newer do not let apps switch Bluetooth). A one-press Bluetooth switch: the tile turns Bluetooth off or on, a small panel says which, and Pair accessory is one press away | [@justin-newman](https://github.com/justin-newman) | Hisense 75U75N (hengshan), Google TV 12 | Bluetooth (`BLUETOOTH_CONNECT`) | <img src="bluetooth-toggle/screenshot.jpg" width="240" alt="Bluetooth Toggle on a TV"> |
| [TV Inspector](tv-inspector/) | What the remote sends (key name, key code, scan code, device) and what the TV can play: display modes, HDR, video decoders, audio outputs and formats, input devices; every line also in logcat for a `tv.json` or a bug report | [@shaharukhs](https://github.com/shaharukhs) | Sansui TV (Skyworth eleonas, MediaTek MT9676), Android TV 14 | None | <img src="tv-inspector/screenshot.jpg" width="240" alt="TV Inspector on a TV"> |
| [Game Day](game-day/) | Each team's next game on Home, counted down ("Puck drop in 2h 18m", then "Live now"), from calendar links you add: any team, any sport, no scores; one turn per team, rotating, with the theme's F1 weekend | [@justin-newman](https://github.com/justin-newman) | Hisense 75U75N (hengshan), Google TV 12 | `INTERNET` (your calendar links only) | <img src="game-day/screenshot.jpg" width="240" alt="Game Day on a TV"> |
| [Haunted](haunted/) | A Halloween screensaver (and a card that starts it): the theme's night photos crossfading, bats drifting across, a ghost floating up, a flickering jack-o'-lantern glow and a small clock, drawn on the TV with no network | CleanYourTV contributors | Xiaomi Mi TV 4A (MiTV-MOOQ1), Android 10 | None | <img src="haunted/screenshot.jpg" width="240" alt="Haunted on a TV"> |
| [Orrery](orrery/) | A brass orrery with the planets where they are today, then the sky above you tonight with its constellations, Moon and visible planets, in turn every two minutes; the place comes from the TV's time zone, not from its location; drawn on the TV with no network | [@magicdude4eva](https://github.com/magicdude4eva) | TCL 65Q7D Pro (Google TV 14) | None | <img src="orrery/screenshot.jpg" width="240" alt="Orrery on a TV"> |
| [Lịch Vạn Niên](lich-van-nien/) | Vietnamese lunar almanac, offline: the tile says whether today is hoàng đạo (auspicious) or hắc đạo and lists the day's good hours; OK opens the lunar date, can chi, the day's star and trực, a 12-hour ring with the zodiac animals, and what the day suits or should avoid; Left/Right page through days | [@mevvmevvcodinggarg](https://github.com/mevvmevvcodinggarg) | Expressluck AiPro4K (sepolia), Android TV 14 | start at boot (re-enable today's tile) | <img src="lich-van-nien/screenshot.jpg" width="240" alt="Lịch Vạn Niên on a TV"> |
| [Neon Dream](neon-dream/) | A neon screensaver and a card: a city in the rain or a synthwave grid with a clock drifting over it; scene, colours (magenta, amber, green) and clock are set in its own screen, with a Preview and a shortcut to the screensaver menu | [@SmartGenius2](https://github.com/SmartGenius2) | Challenger R3 (Android TV 11) | None | <img src="neon-dream/screenshot.jpg" width="240" alt="Neon Dream on a TV"> |
| [Koi Pond](koi-pond/) | A pixel-art koi pond seen from above as the screensaver and a card: koi and fry over a rippling, light-netted floor, lily pads and lotus, the time of day from the clock with fireflies after dark, rain now and then, and on the card OK starts a breathing guide (in 4 s, out 6 s) while arrows drop a pebble; drawn on the TV with no network | [@nottoobright](https://github.com/nottoobright) | TCL Smart TV Pro G08 (Google TV 14) | None | <img src="koi-pond/screenshot.jpg" width="240" alt="Koi Pond on a TV"> |
| [Cuckoo Clock](cuckoo-clock/) | A chalet cuckoo clock as the screensaver and a card: the cuckoo comes out on the hour and once at half past, dancers, water wheel and woodcutter move, and there is snow on the roof in winter; the call is off until OK on the card switches it on, and silent from 22:00 to 8:00; drawn on the TV with no network | [@magicdude4eva](https://github.com/magicdude4eva) | TCL 65Q7D Pro (Google TV 14) | None | <img src="cuckoo-clock/screenshot.jpg" width="240" alt="Cuckoo Clock on a TV"> |
| [Files card](files-card/) | A card for your file manager: OK opens Amaze File Manager, or another installed one (X-plore, Solid Explorer, FX, CX, Files by Google); it only starts the app | [@maxhayim](https://github.com/maxhayim) | MOKA R8G (Android 14) | None | <img src="files-card/screenshot.jpg" width="240" alt="Files card on a TV"> |
| [Panchang](hindu-calendar/) | Today's Hindu panchang read at sunrise: tithi, nakshatra, yoga and karana with the time each ends, sunrise and sunset, the day's Rahu Kala, Yamaganda, Gulika and Abhijit, the month and day number in one of five regional calendars (north Indian, Gujarati, Marathi, Tamil, Bengali) for a city you pick, and a month grid with each day's tithi and nakshatra, worked out offline | [@Your-Voldemort](https://github.com/Your-Voldemort) | Noble Skiodo NS 2K SmartTV (Skyworth sunnyvale), Android TV 14 | None | <img src="hindu-calendar/screenshot.jpg" width="240" alt="Panchang on a TV"> |
| [Hindi Panchang](hindi-panchang/) | Offline Hindu Lunar Panchang and Vikram Samvat calendar with 12 monthly artworks, 3D Moon orbs, Tithi, festivals, Suvichar, bundled cities, and manual coordinates | [@anujmishra11](https://github.com/anujmishra11) | Hisense 65U8G (Android TV 10) | None | <img src="hindi-panchang/screenshot.jpg" width="240" alt="Hindi Panchang on a TV"> |
| [Floating Clock](floating-clock/) | A minimalist floating `HH:mm.ss` clock screensaver and card: the first five digits float gently in place and drift slowly upward only across a carry, while the last second digit flows continuously upward as a swaying, fading stream over a subtle ambient glow, drawn live on the TV with no network | [@shirui-liu](https://github.com/shirui-liu) | TCL Google TV (TCL C02_2K_GLB, Android 9) | None | <img src="floating-clock/screenshot.jpg" width="240" alt="Floating Clock on a TV"> |
| [Releases](releases/) | Your Sonarr and Radarr on one screen: what was added last, what is released today and what comes in the next 7 days, with a link to the download queue: each download with its progress and time left, and each blocked import with its reason | [@Pauwelz](https://github.com/Pauwelz) | Sony XR-55X90J (BRAVIA_VH2_EU), Google TV 12 | `INTERNET` (your Sonarr and Radarr only; the API keys stay in the app's own storage) | <img src="releases/screenshot.jpg" width="240" alt="Releases on a TV"> |
| [Overhead](overhead/) | A screensaver and card of the aircraft above a place you choose, live from adsb.fi on a vector map drawn for the screen, in six styles (night radar, light minimal, dark minimal, retro CRT, aeronautical chart, aurora): callsigns, altitudes, fading trails and a card about one plane with its route when it is believable; place, radius, style and units are set with `setup.sh` or on the TV | CleanYourTV contributors | TCL Smart TV Pro (G08), Google TV 14 | `INTERNET` | <img src="overhead/screenshot.jpg" width="240" alt="Overhead on a TV"> |
| [Jain Panchang](jain-panchang/) | Offline Digambar Jain panchang in Hindi: a month grid with each day's udaya tithi and Moon shape, Ashtami, Chaturdashi, festivals and the kalyanaks of all 24 Tirthankaras in saffron, and the chosen day's tithi end, nakshatra, sunrise and upcoming parv days, for a city you pick | [@saranshj4](https://github.com/saranshj4) | Hisense HiSmartTV A4 (Vu firmware), Android TV 9 | None | <img src="jain-panchang/screenshot.jpg" width="240" alt="Jain Panchang on a TV"> |
| [Preview rows](preview-rows/) | Apps' preview-channel rows (`TvContract.PreviewPrograms`) as still cards; OK opens the item, never autoplays video | [@jain05vaibhav](https://github.com/jain05vaibhav) | Xiaomi Mi TV 4A (MiTV-MOOQ1), Android TV 10; Xiaomi Mi Box 4 (MIBOX4), Android TV 9 | `READ_TV_LISTINGS` (runtime or `pm grant`) | <img src="preview-rows/screenshot.jpg" width="240" alt="Preview rows on a TV"> |
| [Fireplace](fireplace/) | A wood fire in a brick fireplace filling the screen in pixel art, as the screensaver and a card: a ray-cast 3D firebox with seven logs, three layers of flame lit by the fire, glowing coals and drifting sparks, with a warm glow at the screen edges for Ambilight; drawn on the TV with no network | [@mparuszewski](https://github.com/mparuszewski) | Philips 50PUS8804 (Android TV 12) | None | <img src="fireplace/screenshot.jpg" width="240" alt="Fireplace on a TV"> |
| [Continue watching](continue-watching/) | In-progress titles from Android TV's Watch Next, as a list: the app's banner or icon, title and app, with OK resuming the item in its app; finished and stale rows are left out | [@kanishk-sachdeva](https://github.com/kanishk-sachdeva) | TCL 55QM51L (Google TV 14) | `READ_TV_LISTINGS` | <img src="continue-watching/screenshot.jpg" width="240" alt="Continue watching on a TV"> |
| [Sound Check](sound-check/) | Is the sound late, and are left and right the right way round? Drops of light fall into still water at night and ring like bells; you move the bell with the arrows until it rings as the drop lands, or say which side you heard, and get the answer in plain words; drawn and played on the TV with no network and no microphone | [@Betelheize](https://github.com/Betelheize) | Sony XR-65X90K, Google TV 12 | None | <img src="sound-check/screenshot.jpg" width="240" alt="Sound Check on a TV"> |

A widget, an info tile, a storage or smart-home card: if it can live as its own small app, it can live
here. See the rules below.

## How an add-on works

An add-on is a normal Android TV app with its own Gradle project in `addons/<name>/`. It declares a
card with the existing module-card contract: the how-to is [`docs/modules.md`](../docs/modules.md)
and the spec is [`docs/specs/card.md`](../docs/specs/card.md). The launcher finds the card, asks the
TV owner once, and shows it as a tile with the add-on's label, caption and glow colour. Nothing else
connects the two.

Build one (JDK 17, Android SDK 34, as for the launcher), from the repo root:

**macOS / Linux:**

```bash
cd addons/<name> && ./gradlew assembleRelease && cd ../..
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py --push addons/<name>/app/build/outputs/apk/release/app-release.apk /data/local/tmp/addon.apk
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'pm install -r /data/local/tmp/addon.apk; rm -f /data/local/tmp/addon.apk'
```

**Windows (Command Prompt):**

```bat
set TV_HOST=<tv ip>
cd addons\<name>
gradlew.bat assembleRelease
cd ..\..
tools\venv\Scripts\python.exe -I tools\tv.py --push addons\<name>\app\build\outputs\apk\release\app-release.apk /data/local/tmp/addon.apk
tools\venv\Scripts\python.exe -I tools\tv.py "pm install -r /data/local/tmp/addon.apk; rm -f /data/local/tmp/addon.apk"
```

<details>
<summary><b>When something goes wrong with <code>gradlew.bat assembleRelease</code></b></summary>

If the build fails with:

```text
FAILURE: Build failed with an exception.

What went wrong:
Could not determine the dependencies of task ':app:lintVitalReportRelease'.
> SDK location not found. Define a valid SDK location with an ANDROID_HOME environment variable or by setting the sdk.dir path in your project's local properties file at 'C:\...\addons\<name>\local.properties'.
```

**Solution:**

Create a `local.properties` file inside `addons/<name>/` pointing to your Android SDK installation path:

```properties
sdk.dir=C:/Users/<user name>/AppData/Local/Android/Sdk
```

*(Replace `<user name>` with your Windows user name. Use forward slashes: a backslash is an escape character in this file.)*

</details>

Or let `tools/manage.py` do it the creator's way: it lists every add-on with its screenshot, shows which are on
the TV, and installs or updates one by running the add-on's own `install.sh` or `build-and-install.sh` (or the
three steps above when it has none):
```bash
tools/venv/bin/python -I tools/manage.py list addons
TV_HOST=<tv ip> tools/venv/bin/python -I tools/manage.py status
TV_HOST=<tv ip> tools/venv/bin/python -I tools/manage.py install weather
```

To take one off, use the add-on's own `--uninstall` where it has one. `manage.py remove <add-on>` sends
`pm uninstall <package>` and nothing else, so the app goes and whatever it set on the TV still points at it:
eight add-ons put something back first - the screensaver the TV had before it was installed (`fireplace`, `haunted`,
`koi-pond`, `news-screensaver`, `overhead`, `photo-screensaver`, `tatami`) or the service it added to the
accessibility list (`sleep-timer`).
```bash
TV_HOST=<tv ip> addons/tatami/install.sh --uninstall
TV_HOST=<tv ip> tools/venv/bin/python -I tools/manage.py remove weather
```
`tv-static`, `wake-app`, `startup-branding` and `sound-check` take `--uninstall` as well; theirs is that same `pm uninstall`.

## Rules

- **Its own app.** One folder per add-on, `addons/<name>/`, with its own Gradle project
  (`settings.gradle` or `settings.gradle.kts`, `app/`), its own package name and its own README.
- **Only through the module-card spec.** An add-on never edits anything under `launcher/`, and
  `launcher/` never references `addons/`. If your idea needs a change inside the launcher, it isn't
  an add-on. Open an issue first instead.
- **No prebuilt APKs** in the repo. People build from source, as with the launcher.
- **Permissions up front.** The add-on's README lists every permission it asks for and why, plus
  any network access or background service, and the Permissions column of the table above carries the
  same list in one line: a reader scanning it sees what each add-on can do without opening its README,
  so an add-on whose manifest asks for something the column leaves out is a bug in this page.
  The rules in [`docs/modules.md`](../docs/modules.md)
  apply: no telemetry without an opt-in, no ads, your own art.
- **What the repo does not take.** An add-on built on an accessibility service, notification access, READ_LOGS, an overlay, a boot
  receiver, WRITE_SECURE_SETTINGS, input injection or a LAN server stays out (the rule lives in
  [`MAINTAINER.md`](../.github/maintainer/MAINTAINER.md)), and a design that needs one lives in its own repository, with one row in
  [`SHOWCASE.md`](../SHOWCASE.md) instead. Network access is asked for in an issue or on the pull
  request before the folder is written, and an add-on whose point is switching wireless debugging
  back on is held rather than merged.
- **Tested on a real TV.** Say which one in the README and in the table above.
- **A screenshot.** `addons/<name>/screenshot.jpg`: the add-on on a real TV, its card in the grid or
  its own screen, as a JPEG, 16:9 (1280×720 is plenty) and under 300 KB, shown in the table's
  Screenshot column. It is what people see first here and on [cleanyour.tv/addons](https://cleanyour.tv/addons).
  Take it with `tools/tv.py --screenshot shot.png` (or `adb exec-out screencap -p > shot.png`), then
  `sips -s format jpeg -s formatOptions 85 -z 720 1280 shot.png --out screenshot.jpg` on a Mac.
  Blur anything personal: Wi-Fi names, people, addresses. Add-ons marked "wanted" in the table came
  before this rule; a screenshot for one of them is welcome.
- **The author maintains it.** Issues about an add-on are assigned to its author. An add-on that
  breaks on current Android TV versions, or goes unmaintained, may be removed. Its history stays in
  git, and you can keep it going in a fork listed in [`SHOWCASE.md`](../SHOWCASE.md).

## Adding one

Open a pull request that adds `addons/<name>/` and one row to the table above. The core CI is not
blocked by add-ons: a separate workflow builds whatever changed under `addons/`, and
`tests/test_addons.py` checks the folder rules (own Gradle project, a README with a Permissions
section, a screenshot, no APKs, a row in this table showing the screenshot) and that the launcher never includes or references this folder.
`tests/test_addon_permissions_index.py` holds each row's Permissions column and the add-on's own
Permissions section to the `uses-permission` lines in its `AndroidManifest.xml`, so a new permission
cannot reach a TV without the two pages saying so.
