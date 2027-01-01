# Overhead

A screensaver (Android's "Daydream") for any Android TV or Google TV that shows the aircraft above a place you
choose, live, on a map drawn for the screen: each plane with its callsign, altitude and speed, a fading trail of
where it has been, and a card about one of them (airline, type, registration, the route when it is believable, altitude,
climb or descent, speed and track). A plane that has just come into view gets the card first; otherwise the card
moves to the next plane every 10 seconds. Between the 4-second updates every plane flies on smoothly with its
speed, turn and climb, so nothing jumps. Helicopters get their own icon with a turning rotor. A clock and
"12 planes in the air" sit in a corner.

Six looks: **Night radar** (green rings and a turning sweep), **Light minimal**, **Dark minimal** (the same flat
drawing in muted slate, no glow), **Retro CRT** (amber, scanlines),
**Aeronautical chart** (navy, compass rose, planes coloured by altitude) and **Aurora** (slow coloured veils).

The screensaver takes no keys: any key wakes the TV back to where it was. Package `com.gathin.overhead`. On Android TV it is
listed as **Overhead** in the TV's screensaver settings; Google TV's settings offer only Google's own Ambient
screensaver, so there `setup.sh` makes Overhead the screensaver. On cleanyourtv's Home it is also a module card, **Overhead**: OK
shows the picture at once, Left and Right change the style (and keep it, for the screensaver too), OK opens the
settings, Back goes back to Home.

![Overhead on a TV: planes over a map in the night radar style](screenshot.jpg)

## What you can set

| Setting | Default | `setup.sh` | On the TV |
|---|---|---|---|
| Centre map using TV location | `off` | TV only | OK to enable or disable |
| Centre of the map, decimal degrees | 51.4700, -0.4543 (London Heathrow, as an example) | `LAT=` `LON=` | two text fields |
| Radius: from the centre to the left and right edge | 20 km | `RADIUS_KM=` 5 to 125 | 5, 10, 15, 20, 30, 40, 60, 80, 125 km |
| Style | `radar` | `STYLE=` `radar`, `minimal`, `dusk` (dark minimal), `retro`, `chart`, `aurora` | OK steps through them; Left and Right on the card |
| Units | `aviation` (ft and flight levels, knots) | `UNITS=` `aviation` or `metric` (m, km/h) | OK steps |
| HUD corners: where the card and the clock may sit | `rotate` (all four corners, in turn) | `HUD=` `rotate` or `diagonal` (top right and bottom left only) | OK steps |
| Centre mark: the centre dot, its pulsing ring and the compass ring | `auto` (only at an airport) | `CENTRE_MARK=` `auto`, `on` or `off` | OK steps |
| Trails: how much of each plane's path is drawn | `short` (about the last 90 s) | `TRAIL=` `short`; the last `30s`, `60s`, `120s` or `300s`; the last `2km`, `5km`, `10km`, `20km` or `40km` of path; or `full` (the whole path since the plane came into view) | OK steps |
| Clock text: the clock and its "planes in the air" line | `100` (%) | `CLOCK_SIZE=` `100`, `115`, `130`, `150`, `175` or `200` | OK steps |
| Card text: the card about one plane, which grows with it | `100` (%) | `CARD_SIZE=` the same choices | OK steps |
| Plane labels: the callsign and altitude next to each plane | `100` (%) | `LABEL_SIZE=` the same choices | OK steps |
| Runway in use: a line under "planes in the air", such as "BUD · landing 13R · taking off 13L" | `off` | `RUNWAY_INFO=` `off` or `on` | OK steps |
| Busy places while nothing is in the air | `off` | `BUSY_PLACES=` `off` or `on` | OK steps |
| Which airport the runway line is about | `auto` (the airport nearest the centre that has runways on the map) | `RUNWAY_AIRPORT=` `auto`, or an IATA (`BUD`) or ICAO (`LHBP`) code | `setup.sh` only |
| When the screensaver starts: minutes without a key press | the TV's own | `IDLE_MINUTES=` | the TV's own screensaver or energy settings |

The visible area is 2 x radius wide and as tall as the screen's shape gives: 40 x 22.5 km at the default 20 km on a
16:9 TV. The map's detail follows the scale, not the style: at 20 km you see villages and suburbs and roads down to
the minor ones, at 40 km towns and the bigger roads, at 80 km cities. The radar rings step with it (1, 2, 5, 10, 20
or 50 km), at most five.

Everything is kept in `settings.txt` in the app's own storage, one `key=value` per line:

```
lat=51.4700
lon=-0.4543
radius_km=20
style=radar
units=aviation
hud=rotate
centre_mark=auto
trail=short
clock_size=100
card_size=100
label_size=100
runway_info=off
runway_airport=auto
busy_places=off
auto_location=off
```

A missing key or a value out of range gives that key's default; `lat` and `lon` only count together.

By default the centre mark and the compass ring show only when an airport is within 3 km of the centre, so they are
not drawn when the centre was chosen to frame, say, a home and an airport in two corners. `centre_mark=on` always
draws them, `off` never. The radar range rings are not affected.

A trail gets a point every half second. `short` keeps the last 180 points (about 90 seconds) and fades them out
towards the tail. The time and km choices keep the points of that last stretch and fade out the same way; `full` keeps
the whole path while the plane is on screen and fades only its oldest 30%, down to 35% of the brightness,
so where it came from stays readable. When the plane leaves, its trail fades out with it. The text sizes multiply
the style's own (Retro CRT's text is already larger); at 200% the clock and the card still fit inside the screen's
margins, and the plane icons keep their size.

### Busy places

With `busy_places=on` the map does not stay on an empty sky. When nothing has been in the air on your screen for two
minutes, it moves to a busy airport, 20 km around it: London Heathrow, Frankfurt, Dubai, Tokyo Haneda, Sydney or Los
Angeles. The line under the clock then names the place. It stays up to three minutes, and moves on after 30 seconds
when that place is empty too. Every eighth request asks about your own centre instead, so about every half minute; as
soon as something is in the air there, the map comes home. The next map loads before the screen changes. The runway
line shows on your own centre only. When adsb.fi does not answer, the map stays where it is.

### Runway in use

With `runway_info=on` the clock block gets one more line, in the same text as the plane count: the airport's code
and the runway it seems to be using, for example `BUD · landing 13R · taking off 13L` (in Hungarian
`BUD · leszállás 13R · felszállás 13L`), only the part seen so far (`BUD · landing 13R`), or `BUD · runway 31` when
landings and take-offs use the same end. Nothing shows until a plane gives it away; when the last sign is over 10 minutes old the
line says so (`· 25 min ago`). It is a guess from the traffic, not information from air traffic control.

How it guesses, at each poll: a plane below 4000 ft that descends at 300 ft/min or more, flies within 15° of a
runway's direction and within 400 m of its extended centreline, between 8 km before that end and the runway's
middle, is landing on that end. One that climbs the same way, from the runway's middle to 8 km past its far end, is
taking off; so is one rolling along the runway, within 100 m of its centreline, at 40 kt or more and at least 5 kt faster than its previous fix (a landing slows
down there, so it does not count). Only fresh positions count. A sign for the opposite direction clears the other
mode, as the airport has turned round. The runways are the map's own (OpenMapTiles' runway lines within 4 km of the
airport's label); the airport is `RUNWAY_AIRPORT`, or with `auto` the one nearest the centre of the screen that has
runways on the map. The line is left out when that airport or its runways are not on the map.

Limits: it needs traffic, so a quiet night shows nothing or an old answer. The altitude rule is a fixed 4000 ft
(pressure altitude), so airports high above sea level are not covered. The designators come from the map's runway
`ref` when it has one; without it they are worked out from the true bearing, rounded to 10°, while real designators
are magnetic, so where the magnetic variation is large (more than about 5°) the number can be one off; L, C and R
then come from how parallel runways lie side by side. The airport is chosen with `setup.sh` only; the TV's settings
switch the line on and off.

The settings on the TV are in the screensaver's own entry (TV settings > Screensaver > Overhead > settings) and
behind OK on the card. Google TV has no settings entry for other screensavers, so there use the card or `setup.sh`.

## Install

JDK 17 and Android SDK 34, as for the launcher, and the `tools/venv` from the main README. The small `gradlew`
scripts reuse the launcher's pinned Gradle wrapper with this folder as the project, so keep this folder inside the
repository when building.

```sh
TV_HOST=192.168.1.50 addons/overhead/build-and-install.sh
```

```powershell
powershell -ExecutionPolicy Bypass -File addons\overhead\build-and-install.ps1 -TvHost 192.168.1.50
```

## Centre the map on the TV

Open Overhead, press OK and select **Centre map using TV location**. Confirm and grant approximate
location if you want the map to follow the TV when you move it. Android location services must be on.
Switch the setting off to return to the coordinates you entered. The setup scripts preserve this choice.

Each time the card or screensaver appears, Overhead checks Android’s last approximate position.
If it is missing or more than ten minutes old, Overhead waits up to five seconds for one new fix. If permission is denied, the TV
has no compatible provider or no usable fix arrives, the map uses your saved coordinates.
Overhead rounds a fix to two decimal places before fetching flights and tiles. It never writes the fix
to your settings. Map tiles for the area are cached as usual.

## Set the place and make it the screensaver

Try it from the card first and keep your current screensaver: `--settings-only` (`-SettingsOnly`) writes the
settings and changes nothing else on the TV. Open Overhead from Home to see it.

```sh
TV_HOST=192.168.1.50 LAT=51.4700 LON=-0.4543 RADIUS_KM=30 addons/overhead/setup.sh --settings-only
```

When you like it, run it without the flag: that makes Overhead the TV's screensaver as well.

```sh
TV_HOST=192.168.1.50 LAT=51.4700 LON=-0.4543 addons/overhead/setup.sh
TV_HOST=192.168.1.50 STYLE=chart UNITS=metric IDLE_MINUTES=10 START=1 addons/overhead/setup.sh
TV_HOST=192.168.1.50 addons/overhead/setup.sh --defaults            # settings back to the defaults; the screensaver stays
TV_HOST=192.168.1.50 addons/overhead/setup.sh --off                 # previous screensaver and timeout back
```

```powershell
addons\overhead\setup.ps1 -TvHost 192.168.1.50 -Lat 51.4700 -Lon -0.4543 -RadiusKm 30 -SettingsOnly
addons\overhead\setup.ps1 -TvHost 192.168.1.50 -Lat 51.4700 -Lon -0.4543 [-Style chart] [-Units metric] [-IdleMinutes 10] [-Start]
addons\overhead\setup.ps1 -TvHost 192.168.1.50 -Defaults
addons\overhead\setup.ps1 -TvHost 192.168.1.50 -Off
```

Only what you pass is changed; the other settings on the TV stay as they are. The values are checked before anything
reaches the TV, and written through the app's own provider, which only the ADB shell may use. The screensaver and screen-off timeout the TV
had before the first run are remembered for `--off`, which puts both back; `build-and-install.sh --uninstall` does `--off` and removes the
app.

`IDLE_MINUTES` sets `screen_off_timeout`, after which the TV starts its screensaver; on most TVs the same value is in
TV settings > Screensaver (or Energy saving) as "When to start". Some sets go to standby instead of the screensaver at
that point: then pick the time in the TV's own settings.

Overhead is an ordinary screensaver and does not hold the screen on: while it runs the TV still counts as idle, so the
TV's own "turn off after" timer (for example 15 minutes without a key press) switches the set off as it would with the
stock screensaver. The card opened from Home is an ordinary app screen, so the TV's screensaver may start over it too.

CleanYourTV's own clock screen is separate from the screensaver chosen in the TV's settings, and two theme keys
open it from Home (aerial, for one, sets both). Overhead needs no launcher change; what the keys do with it:

| Theme key | What happens on Home |
|---|---|
| `home_idle_clock_minutes` above 0 | After that many minutes the clock opens instead of Overhead, and Overhead only starts over the clock when the TV's own idle time runs out. Set it to 0 so the TV's idle time starts Overhead directly. |
| `back_opens_clock: true` | Back opens the clock. It does not keep the screen on, so Overhead still starts after the TV's idle time. |
| `back_opens_clock: false` (the default) | Back on Home does nothing; Overhead starts after the TV's idle time. |

Back on Home cannot start Overhead itself: the launcher opens only its own clock there.

Your coordinates stay on the TV (the provider, `settings.txt`, and the requests below); keep them out of screenshots
you share, and out of commits.

## Data sources and their terms

| What | From | How often | Terms |
|---|---|---|---|
| Aircraft positions, callsigns, types, registrations | [adsb.fi](https://adsb.fi) open data API (`opendata.adsb.fi/api/v3/lat/…/lon/…/dist/…`), no key | every 4 s while on screen; after an error 8 s doubling to 2 min (server or network) or 60 s doubling to 15 min (a refused request), so a TV never hammers it | personal, non-commercial use, at most 1 request per second, and adsb.fi must be credited: the screen always shows "adsb.fi" |
| The map | [OpenFreeMap](https://openfreemap.org) vector tiles (OpenMapTiles schema) | once per place: the tiles and the built map are cached on the TV for 30 days (for a busy place only the built map) | © OpenMapTiles, © OpenStreetMap contributors (ODbL), always shown on screen |
| Routes and airlines on the card | [adsbdb.com](https://www.adsbdb.com) first, then [hexdb.io](https://hexdb.io), by callsign; adsbdb's airline list by the callsign's three-letter prefix | for the aircraft on screen, the card's first; at most one request every 2 s across both, each callsign cached for 7 days | free APIs, no key (adsbdb allows 512 requests a minute per address); the route lists are the work of David J Taylor and Jim Mason and are only looked up and shown, never shipped with the app |

The attribution line "adsb.fi · © OpenMapTiles · © OpenStreetMap" is always on screen and moves with the clock and the
card.

**Rate limits, and several TVs in one home.** These are free services; please keep within their limits. Every TV in a
home reaches them from the same public address, so their requests add up:

| Service | One TV at most | Three TVs | The limit |
|---|---|---|---|
| adsb.fi | 1 request every 4 s | 0.75 a second | 1 a second per address |
| adsbdb.com | 20 a minute, and only for callsigns it hasn't seen in 7 days | 60 a minute | 512 a minute per address |
| hexdb.io | 10 a minute, likewise | 30 a minute | none published; a refusal pauses it for a minute |
| OpenFreeMap | once per place, then 30 days from the cache | | |

Up to three TVs running Overhead at the same time stay within every limit. A fourth would reach adsb.fi's one request
a second, and more would go over it: adsb.fi then refuses requests, and each TV backs off on its own (60 s doubling to
15 min), so the TVs slow down instead of hammering it, and the map goes stale. Keep it to three at once. Route lookups stay low
however busy the sky is: each callsign is asked once a week, one request at a time with a 2 s gap.

**Why some cards have no route.** Both services' routes come from community lists that are often out of date, or
belong to another flight with the same callsign, and each knows routes the other lacks, so both are asked and the
first route that passes three checks is shown: confirmed within the last year (hexdb.io gives a date; adsbdb doesn't,
so its routes count as fresh), the plane is on the way (going via it adds at most 30% to the direct distance), and it
is heading for the destination (within 75 degrees). Near either airport (60 km) the last two are not checked, as
planes turn there. With the runway line on, what the plane was just seen doing counts too: one seen landing at that
airport gets no route to somewhere else, and with no route at all the card says so itself ("BUD · landing 13R").
Anything that fails is left off rather than shown wrong. The airline is shown whenever adsbdb knows the callsign's
prefix, route or not.

The map loads while a "Loading map… 42%" line shows in the corner; with no network the screen still shows what it has
and says "No flight data – retrying in 2 min", and it never stops on an error.

## Burn-in

Nothing stands still. The map, the rings, the compass and the centre move together on a slow ±16 px figure (periods
of 23 and 31 minutes), in steps far below a pixel. The clock, the card and the attribution swap corners every 10
minutes with a 3-second fade, and drift ±10 px on their own meanwhile. With `hud=diagonal` they swap between top right and bottom left only (the attribution stays bottom right), which keeps the top-left and bottom-right corners free, for a home and an airport placed there. The sweep, the aurora and the planes move
anyway. The dark styles keep the map dim: the brightest element that stays put is under 35%.

## Memory

The app keeps one map bitmap: the size of the screen plus a 48 px margin, RGB_565 (about 4.7 MB at 1080p). A
background thread draws it once per place and style. With `busy_places=on`, the app keeps a second bitmap while the
next map loads. Everything per frame is lines, circles and short text. The app draws these about 30 times a second
with almost no allocations. A `short` trail is 1.4 KB per plane; the longer ones start at 0.8 KB and double as needed,
skip points closer than 2 px (a hovering helicopter adds none) and stop at 4,096 points (48 KB): there the older half
is thinned to every other point, so a long `full` trail keeps its tail. The map's data is simplified to the screen's
resolution and kept on disk, so a start with a cached map needs no tile downloads. A few background threads (map
download, map drawing, aircraft, routes), and only while the picture is on screen: when the screensaver or the card
closes, they stop. Made for TVs with 1 GB of RAM.

## Permissions

| Permission | Why |
|---|---|
| `INTERNET` | To fetch the aircraft from adsb.fi, the map tiles from OpenFreeMap and the routes and airlines from adsbdb.com and hexdb.io, over HTTPS, while the screensaver or the card is on screen. |

That is all. What goes out: the map's centre and radius to adsb.fi (that is the question it answers; with `busy_places=on` also those of the busy places), tile requests
to OpenFreeMap (which reveal the area), and the callsign of the plane on the card to adsbdb.com and hexdb.io, each with the user
agent `cleanyourtv-overhead/1.0`; each service sees the TV's IP address, as with any visit. No account, no key, no
telemetry, no ads, no background service. Optional `ACCESS_COARSE_LOCATION` lets Android supply the map centre while
Overhead is visible. This shares the approximate area with adsb.fi and OpenFreeMap as described above.
Overhead makes no IP geolocation request. Settings and the
caches stay in the app's own storage (backups are off). The provider that `setup.sh` writes through requires
`WRITE_SECURE_SETTINGS`, which the ADB shell has and apps don't, so no other app can change the settings.

## Tested on

TCL Smart TV Pro (G08), Google TV 14 (firmware AU02): the card in the radar, chart and minimal styles, in English and Hungarian, and Overhead as the TV's screensaver
(started after the idle time, and the TV still switched itself off at its own power-off timer).
Config parsing, the map pipeline, the motion model, the trail buffer, the provider parser, the
backoff and the route checks have JVM unit tests (`./gradlew testReleaseUnitTest`).
