# Fireplace

A wood fire in a brick fireplace, filling the screen in pixel art, as the TV's screensaver and as a card on Home.
It is meant to run for hours as a calm background: slow flames, glowing coals, no sound.

- **Lit like a real firebox.** The fireplace is a small 3D model, ray-cast once and then kept in the app's cache: a
  splayed brick firebox seen through a long lens, an ash floor and seven logs piled at random. Every brick, log and
  coal is lit by the flames by distance and angle, shadowed by the logs, with soot climbing the back wall.
- **Flames with depth.** Three layers of flame burn between the logs: tall ones behind the pile, more in the middle
  and short ones licking over the front logs, each drawn behind the logs in front of it. Every tongue rises at its
  own pace, some broad and some slim, and their colour is added to the wall behind, so thin flame stays see-through.
  The logs are charred in an alligator pattern whose cracks glow, and the coal bed glows lump by lump.
- **Calm for a long time.** The glow drifts slowly from side to side, the tongues wander and grow and shrink over
  minutes, and there are no sudden jumps in brightness.
- **Made for Ambilight.** The side walls and floor at the screen's edges are lit by the fire and by
  warm bounce light, so the border is never black: warmest at the bottom, a little dimmer at the top, and it moves
  with the fire.

The scene is drawn at 640x360 and scaled up with sharp pixels, three to one on a 1080p picture, on one render thread
at about 30 frames a second. The bricks, logs, flames, icon and banner are drawn in code for this add-on. The first
start after an install takes about five seconds on a TV while the hearth is ray-cast; later starts read it back from
the cache (about 8 MB, which Android may clear when space runs low) in a fraction of a second.

On cleanyourtv's Home it is a module card, **Fireplace**: it opens the fire full screen, and Back leaves it. As a
screensaver any key wakes the TV, as usual.

- Package: `io.github.cleanyourtv.fireplace`
- Tested on: Philips Android TV 12 (32-bit ARM, armeabi-v7a), card screen only: about 31 ms a frame (99th
  percentile 36 ms) against a 33 ms budget, over 300-frame windows; about 30 MB of memory (PSS). The screensaver was
  not switched on during testing.

## Permissions

None. No network access (no `INTERNET` permission): nothing leaves the TV. No background service: it runs only
while the screensaver or the card's screen is showing.

## Build and install

JDK 17 and Android SDK 34, as for the launcher. From the repo root, build, install and make it the screensaver in
one go:

```bash
TV_HOST=<tv ip> addons/fireplace/build-and-install.sh
```

On Windows: `addons\fireplace\build-and-install.ps1 -TvHost <tv ip>`. Add `START=1` (or `-Start`) to see it now.
No JDK? Build in Docker with `tools/docker-build.sh addons/fireplace`, then install with `SKIP_BUILD=1` (or
`-SkipBuild`). The script keeps the screensaver the TV had before, in `/data/local/tmp/cyt-fireplace-before`.

Or by hand, as for any add-on, without touching the screensaver setting:

```bash
cd addons/fireplace && ./gradlew assembleRelease && cd ../..
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py --push addons/fireplace/app/build/outputs/apk/release/app-release.apk /data/local/tmp/addon.apk
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'pm install -r /data/local/tmp/addon.apk; rm -f /data/local/tmp/addon.apk'
```

then pick **Fireplace** as the screensaver in Settings (Device Preferences > Screen saver, or System > Ambient mode
on Google TV; the menu's name depends on the TV).

To see it now: `TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'am start -n io.github.cleanyourtv.fireplace/.FireActivity'`
Frame times go to `logcat -s Fireplace` every 300 frames.

## Undo

```bash
TV_HOST=<tv ip> addons/fireplace/build-and-install.sh --uninstall
```

puts the previous screensaver back and removes the app. Without the script: pick another screensaver in Settings,
then `TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'pm uninstall io.github.cleanyourtv.fireplace'`.

## Change the look

- The firebox, logs, lights and brick and soot colours: `Hearth.java` (sizes in metres, the camera at the top).
- The flames: the layers, how many tongues, their heights and widths and how fast they rise in `Fire.java`; their
  colours in `FireRenderer.java`.
