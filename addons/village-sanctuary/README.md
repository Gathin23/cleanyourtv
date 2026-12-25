# Village Sanctuary

A calm pixel-art Indian countryside screensaver (`DreamService`) and module card for CleanYourTV, synced in real time to local sunrise/sunset light phases and Open-Meteo weather.

![Village Sanctuary on a TV](screenshot.jpg)

- **Handcrafted 320×180 pixel-art scene** scaled cleanly with nearest-neighbor filtering (`setFilterBitmap(false)`) at a capped 30 fps with zero per-frame allocations—smooth on 1 GB RAM TVs.
- **Foreground & midground detail:** Banyan and neem canopies across the upper frame, mud-and-thatch village huts with porch *charpai* cot and earthen *matka* pots, dirt footpath, open green fields, distant stone *shikhara* temple with an animated saffron *dhwaja* flag, and a calm reflective pond.
- **Dynamic daylight & dusk lighting:** Smoothly shifts palette across Night, Dawn, Morning, Afternoon, Golden Hour, and Dusk around local/Open-Meteo sunrise and sunset times. After dusk, warm flickering oil lamps (*diyas*) light the hut doorway and veranda, a lamp glows inside the temple, moonlight reflects on the pond, and fireflies drift through the bushes.
- **Live Open-Meteo weather sync (no API key):** Polls temperature, WMO weather condition, wind speed, and sunrise/sunset every 35 minutes, caching the latest reading in `SharedPreferences` and falling back to a local seasonal estimate when offline.
- **Wind physics & atmospheric weather:** Wind speed drives canopy sway, temple flag flutter, and drifting green/gold leaves plus pink/white/marigold petals (making expanding ripples on the pond), alongside monsoon clouds, distant birds, wind-angled rain streaks, thunderstorm lightning flashes, and morning fog layers.

On CleanYourTV's Home it is a module card, **Village Sanctuary**:

| Key | What it does |
|---|---|
| OK / Enter | Trigger an immediate wind gust, shaking canopies, speeding up the temple flag, and showering extra leaves and petals |
| Left / Right | Cycle temporary 30-second **Preview Mode** presets (`Sunrise`, `Afternoon`, `Golden Hour`, `Dusk`, `Night`, `Rain`, `Thunderstorm`, `Morning Fog`) |
| Up / Down | Toggle the top-left pixel HUD (weather icon, clock, `°C`) on or off |
| Back | Exit Preview Mode back to Live Sync (or exit the activity when already live) |

- Package: `com.gathin.villagesanctuary`
- Author: [@iamavinashsingh](https://github.com/iamavinashsingh)
- Tested on: Xiaomi Mi TV 4A (`MiTV4I`), Android TV 9 (SDK 28, `1280x720`, Mali-450 GPU, 991 MB RAM) — verified interactive Home card, D-pad gust/preview/HUD controls, live Open-Meteo sync, and `DreamService` screensaver locked at 30.0 fps (`~18.6–20.6 ms` work/frame, `~10.3 MB` total PSS), zero frames rendered when backgrounded

## Permissions

- `INTERNET` (`android.permission.INTERNET`) — optional background polling of the keyless Open-Meteo API (`api.open-meteo.com`) for current temperature, wind speed, weather code, and sunrise/sunset times. No location permission, account sign-in, ads, or analytics are included; offline TVs fall back automatically to the local clock and seasonal daylight estimate.

## Configure Location

Edit the city constants at the top of `app/src/main/java/com/gathin/villagesanctuary/SanctuaryConfig.java`:

```java
public static final String LOCATION_NAME = "Kanpur, IN";
public static final double LATITUDE = 26.4499;
public static final double LONGITUDE = 80.3319;
```

## Build and install

JDK 17 and Android SDK 34, as for the launcher. From the repo root:

```bash
TV_HOST=<tv ip> addons/village-sanctuary/build-and-install.sh
```

On Windows:

```powershell
addons\village-sanctuary\build-and-install.ps1 -TvHost <tv ip>
```

Add `START=1` (`-Start` in PowerShell) to preview the screensaver immediately, or build offline/in Docker with `tools/docker-build.sh addons/village-sanctuary` and pass `SKIP_BUILD=1` (`-SkipBuild`).

## Undo

```bash
TV_HOST=<tv ip> addons/village-sanctuary/build-and-install.sh --uninstall
```

Or on Windows (`addons\village-sanctuary\build-and-install.ps1 -TvHost <tv ip> -Uninstall`), which restores your previous screensaver from `/data/local/tmp/cyt-village-before` and uninstalls `com.gathin.villagesanctuary`.
