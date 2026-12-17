# Photo screensaver

A system screensaver (Android's "Daydream") for any Android TV or Google TV that shows your own pictures
and MP4 clips, separate from the launcher. Pictures go in filename order, each displayed for 20 seconds
(or what you set through sync or settings) and fade into the next with optional Ken Burns animation (zoom
and drift). A clip plays once, muted and cropped to fill the screen, then the loop moves on; a lone clip 
loops. Any key wakes the TV back to where it was.

Package `com.gathin.photodream`. You see it as **Photos** (Dutch: **Foto's**) in the TV's screensaver
settings. On cleanyourtv's Home it is also a module card, **Photos**: OK starts the same slideshow at once,
holding OK, Menu or the remote's Settings button opens the settings, Back leaves. TCL Google TV remotes
send their gear button as `KEYCODE_NOTIFICATION`, which the slideshow takes as Settings too.

## Options

Except for Ken Burns animation, all options are off by default. Change them in the screensaver's own
settings (TV settings > screensaver > Photos > settings), or by holding OK (or pressing Menu) in the card's
slideshow. Google TV has no settings entry for other screensavers, so there it is the slideshow only:

| Option | What it does |
|---|---|
| Ken Burns animation (zoom and drift) | Enable the slow zoom and drift effect on each picture. On by default; turn it off for a static slideshow. |
| Sharp pictures | Draws the pictures at the panel's own resolution, for 4K TVs that lay their apps out at 1080p. Full screen only |
| Time per picture | Seconds each picture stays on screen, from 5 to 3600. Starts with sync's value from `seconds.txt` (20 seconds if missing or invalid); changing it in settings overrides sync. |
| Shuffle | Full screen: a new random order for every round instead of filename order, and a round never opens with the picture the last one closed on. Three prints are shuffled already |
| Time and date | A line along the bottom with the time and the date, moved a little every minute against burn-in |
| The time with each picture | The line shows for 10 seconds as each picture comes in, then fades away, so nothing stays on screen. Full screen only: with three prints the line stays |
| When a picture was taken | Month and year, from a name ending in the date (`trip-20231202.jpg`) or else the camera's EXIF date |
| Bing photos of the day | 100 of Bing's photos of the day (about 340 MB on a 4K TV), the newest and others from December 2023 on, downloaded while the slideshow runs, each with its credit in the top right corner. Full screen only; see [Bing photos of the day](#bing-photos-of-the-day) |
| Three prints | Three pictures at a time as tilted prints, the whole picture, never cropped; clips are skipped |
| Sky | Behind the prints, a sky that follows the time of day |
| Weather | Temperature and a symbol from Open-Meteo every 30 minutes, for a town you type or else the TV's rough location |

For the weather, press **Town for the weather** under its switch and type your town (with the country if the
name is common); Open-Meteo's geocoding finds it, and the settings show the place it found. A town needs no
location access. Without one, the weather uses the TV's own location, which needs location access (asked when
you switch the weather on) and the TV's location services on; the settings say when they are off and open
the TV's location settings. A TV has no GPS, so that location comes from Google's network location only,
which on Google TV also needs Google's location consent: with it off (`dumpsys activity service
com.google.android.gms/com.google.android.location.internal.GoogleLocationManagerService` prints `nlp
consent=false`) the TV never knows where it is and no weather shows. The prints, the sky and the date on a
picture come from Photo Prints by [@shivamsingh262](https://github.com/shivamsingh262) (#936).

## Sharp pictures

Many 4K TVs lay their apps out at 1920x1080 and enlarge the result (`wm size` then prints a physical size
of 3840x2160 and an override of 1920x1080). A picture in an ordinary view never has more than 1080 lines
of its own there, however large the file. With this option on, the pictures are drawn into a surface the
size of the panel instead, which reaches it pixel for pixel; the time, the date and the weather stay in the
window above it. It changes nothing on a TV whose apps already run at the panel's size.

It costs memory: two panel-sized pictures in full colour, about 33 MB each at 4K, and for a moment up to
160 MB more while a large camera original is fitted to the panel. Leave it off on a TV with 1 GB of RAM.
Clips are unaffected: they play in the window, as before.

## Install

JDK 17 and Android SDK 34, as for the launcher, and the `tools/venv` from the main README. The small
`gradlew` scripts reuse the launcher's pinned Gradle wrapper with this folder as the project, so no wrapper
JAR is copied into the add-on; keep this folder inside the repository when building.

```sh
TV_HOST=192.168.1.50 addons/photo-screensaver/build-and-install.sh
```

```powershell
powershell -ExecutionPolicy Bypass -File addons\photo-screensaver\build-and-install.ps1 -TvHost 192.168.1.50
```

## Your pictures

Create a `pictures/` folder here (it is gitignored, so your pictures stay yours), put pictures (JPG, PNG,
WebP, up to 10 MB, 4K at most) and MP4 clips (H.264 or HEVC, up to 1 GB) in it, named with letters, digits,
`-`, `_` and `.` only, at most 100 files, and run:

```sh
TV_HOST=192.168.1.50 addons/photo-screensaver/sync.sh                          # or pass another folder
TV_HOST=192.168.1.50 SECONDS_PER_PICTURE=30 IDLE_MINUTES=5 START=1 addons/photo-screensaver/sync.sh
TV_HOST=192.168.1.50 START=1 addons/photo-screensaver/sync.sh                  # and show it now
TV_HOST=192.168.1.50 addons/photo-screensaver/sync.sh --off                    # previous screensaver back
```

```powershell
addons\photo-screensaver\sync.ps1 -TvHost 192.168.1.50 [-Seconds 30] [-IdleMinutes 5] [-Start]
addons\photo-screensaver\sync.ps1 -TvHost 192.168.1.50 -Off
```

It makes Photos the TV's screensaver and syncs the folder by md5: only new or changed files are sent, and
files you removed are removed from the TV. A sync that broke off (standby, Wi-Fi drop) is finished by
running it again. Files go through the shell as base64, about 200 KB/s, so keep clips short: a minute of
1080p at 8 Mbit/s is about 60 MB, roughly five minutes to send. The screensaver the TV had before the
first run is remembered for `--off`; `build-and-install.sh --uninstall` does `--off` and removes the app.

Set the time per picture with `sync.ps1 -Seconds` or `SECONDS_PER_PICTURE` for `sync.sh` (5 to 3600 seconds,
default 20). Sync writes `seconds.txt`, which supplies the interval until you change it in the app's
settings. Merely opening settings or focusing the field does not save an override. A saved override takes
priority over later syncs, in both full-screen and three-prints modes. Open the screensaver settings on
your TV (TV settings > screensaver > Photos > settings) or hold OK / press Menu in the Photos card on the
launcher's Home. The idle timeout (when the screensaver starts) is set via `sync.ps1 -IdleMinutes` or the
`IDLE_MINUTES` environment variable with `sync.sh`.

## Bing photos of the day

Off by default. With it on, the slideshow adds pictures it downloads itself to the ones you synced, so it
also works with an empty `pictures/` folder. It keeps a pool of 100 of Bing's photos of the day on the TV:

- **The newest days**, from Bing's own feed (`www.bing.com/HPImageArchive.aspx`, in the TV's market), which
  lists the last 15 days and is asked at most every six hours.
- **Past days**, picked at random from the list that the open-source
  [Bing Wallpaper Archive](https://github.com/npanuhin/Bing-Wallpaper-Archive) publishes for Bing's US
  edition. That list is a third-party file (`bing.npanuhin.me/US/en.json`, about 5 MB), read at most once a
  week and kept on the TV as a text file of about 185 KB. Only its days with a 4K picture on bing.com are
  used, which is December 2023 on: 1,089 days in December 2026. Bing's own feed reaches back only 15 days.

Once the pool is full, 10 of the pictures downloaded longest ago are traded each day for others from the
list. Every picture comes from bing.com itself: an address in the list that is not a 4K picture on bing.com
is ignored, so the list cannot send the TV anywhere else. If the archive goes away, the feed carries on
alone.

Only pictures at least as large as the TV's panel are kept, so nothing on screen is an enlargement: 3840x2160
on a 4K TV, and Bing's 1080p version on a 1080p panel. Each picture's credit (what it shows and who took it)
is stored beside it and shown in the top right corner while the picture is on screen. Three prints use the
synced pictures only.

**Download size:** at 4K the pictures average about 3.4 MB, so the pool takes about 340 MB in
`Android/data/com.gathin.photodream/files/web`. After that, a day the screensaver runs costs about 40 MB (the
10 traded pictures and the new day's), plus the 5 MB list once a week. Downloads happen only while the
screensaver or the card's slideshow runs, never in the background, and stop when it stops. On the first run
"Fetching photos from the web" shows until the first picture lands. The pictures stay on the TV when the
option is switched off, unseen, and go when the app is removed.

## Memory

At most two screen-sized pictures are held, as GPU bitmaps, and one hardware video player. A 4K picture
is decoded at screen size. On a TCL 43P69K (1.5 GB) a 1080p clip played with the screensaver at about
42 MB and 705 MB RAM still free.

With sharp pictures on, the two pictures are the panel's size instead. On a TCL 75QM8L (2.3 GB, Mali-G57)
the screensaver showed 3840x2160 pictures at a steady 60 frames a second, crossfades included, at about
49 MB of its own and 680 MB RAM still free.

## Permissions

- **Network: `INTERNET` and `ACCESS_COARSE_LOCATION`**. `INTERNET` is used only by the weather and the Bing
  photos options, both off by default, and the location only by the weather without a typed town. With the
  weather on, the typed town's coordinates, or else the TV's rough location, rounded to two decimals (about
  1 km), go to `api.open-meteo.com` every 30 minutes while the screensaver runs, and the temperature and
  weather code come back, with whether it is day. A typed town goes once, as typed, with the TV's language,
  to `geocoding-api.open-meteo.com`, when it is entered; with a town set, the location permission is not
  asked for. With Bing photos on, the app asks Bing's feed at `www.bing.com` which pictures there are, reads
  the list of past ones from the third-party `bing.npanuhin.me` once a week, and downloads the pictures from
  `bing.com`, about 340 MB for the pool on a 4K TV ([Bing photos of the day](#bing-photos-of-the-day)).
  Those requests carry the app's name and this repository's address as the User-Agent, and the feed's also
  the TV's language and country (`mkt=en-US`); no location, no account and nothing that identifies the TV
  beyond its network address. Nothing else goes out; with both options off, the app makes no network
  connection at all.
- No storage permission and no background service: the pictures stay on the TV in the app's own folders
  (`Android/data/com.gathin.photodream/files/pictures`, and `files/web` for Bing's), removed with the app.
- **`SlideshowActivity`** (exported) is the module card; **`SettingsActivity`** (exported) is opened by the
  TV's screensaver settings. Both only show the slideshow or change its options.
- **`FilesProvider`** (exported) is how `sync.sh` writes the pictures, so the app owns them: on TCL G10 a
  file the adb shell copies into `Android/data` is unreadable for the app. Only callers holding
  `WRITE_SECURE_SETTINGS` may use it, which the adb shell has and ordinary apps cannot get, and only
  picture and clip names and `seconds.txt` are accepted.
- **`PhotoDream`** is the screensaver service, bound by the system only (`BIND_DREAM_SERVICE`).
- **TCL only:** `build-and-install.sh` allows `APP_AUTO_START` with `appops`, because TCL's TclAppBoot
  blocks the provider without it. Elsewhere that op doesn't exist and the line does nothing.

## Tested on

TCL 43P69K (G10, Google TV 12, Realtek), Netherlands.

Bing photos of the day: TCL 75QM8L (G17, Google TV 14, MediaTek), US, from 14 November to 9 December 2026,
one unit. The pool filled to 100 pictures from the feed and the archive's list, 343 MB in all, and a picture
taken out of it was downloaded again at 3840x2160 with its credit.
