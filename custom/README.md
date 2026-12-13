# Living-room stick

Home screen used on an FHD Streaming Stick (Skyworth BKK, Google TV 14). It is not part of the
upstream launcher in `launcher/`. That launcher stays the reference app. This folder is the
extra: a theme, the files that change the [wallpaper-video fork](https://github.com/dev-bhaskar8/cleanyourtv/tree/wallpaper-video),
and the scripts that build and push them.

## Layout

| Path | What it is |
|---|---|
| `theme/` | What the TV shows. `config.json` plus the still picture and the three 720p clips. |
| `overlay/` | Files copied on top of the wallpaper-video fork. Same paths as in that repo. |
| `scripts/` | `apply.sh` copies the overlay. `build.sh` builds the APK. `push-theme.sh` sends `theme/` to the TV. |
| `sources/` | The original clips before they were scaled to 720p. Not needed to build or to run. |
| `build/` | The APK, after `build.sh`. Not source. |
| `fork/` | A checkout of wallpaper-video, created by `build.sh` if you do not already have one. |

`work/` at the repo root is local scratch (old APKs, notes, an earlier still-photo theme). It is
gitignored. Do not treat it as the project.

## What the overlay changes

| File | Why |
|---|---|
| `WallpaperVideo.java` | Plays `wallpaper_videos` from the theme and switches clip on the clock, every `wallpaper_video_rotation_minutes` (10). Each clip loops until its turn ends. |
| `Config.java` | Reads that list. |
| `AppLibraryDialog.java` | App library is a grid. Right from the last column moves to the next row. Open it from the grid icon in the top bar. |
| `DockDecoration.java` | The dock is frosted light glass instead of a solid black bar. |
| `GlassView.java` | The focused app has a light-gray ring with a darker gray edge, so it shows on the glass and on a bright picture. |
| `MainActivity.java` | Side padding so a focused tile at the end of the row is not cut off. |
| `tools/theme.sh` | Also pushes every file named in `wallpaper_videos`. |
| `build.gradle` | Version `3.6-video7` (code 22), so it installs over the stock launcher. |

The theme uses 7 columns, a glass dock (`dock_glass`), and `dock_band_all` so the pill follows apps past the first screen.

Clips are H.264 720p. A 4K or HEVC file stays on the still picture on this stick.

## Tests

The overlay carries two unit tests. After `apply.sh`, from the fork's `launcher/` directory:

```bash
./gradlew --no-daemon testReleaseUnitTest \
  --tests com.gathin.tvhome.DockBlurTest \
  --tests com.gathin.tvhome.WallpaperSlotTest
```

`DockBlurTest` checks the frost: a flat colour stays flat, and a bright pixel spreads to its neighbour.
`WallpaperSlotTest` checks the 10-minute turn follows the clock and wraps.

## Build and install

Needs JDK 17, Android SDK platform 34, and build-tools 34.0.0, same as the upstream launcher.
The first run clones the fork into `custom/fork`.

```bash
python3 -m venv tools/venv && tools/venv/bin/pip install -r tools/requirements.txt
custom/scripts/build.sh
TV_HOST=192.168.1.50 custom/scripts/build.sh --install
```

`--install` uses the repo's `tools/tv.py`. Set `FORK` if the wallpaper-video checkout already
exists somewhere else:

```bash
FORK=/path/to/cleanyourtv custom/scripts/build.sh
```

## Push the theme

Sends `theme/` only. The launcher must already be the video build.

```bash
TV_HOST=192.168.1.50 custom/scripts/push-theme.sh
```

Edit `theme/config.json` to change the dock apps, the column count, or
`wallpaper_video_rotation_minutes`, then push again.

## Change a clip

1. Put a new H.264 720p file in `theme/` and add its name to `wallpaper_videos`.
2. Keep `wallpaper.mp4` as a copy of the first clip. The launcher uses it when the list is empty.
3. Run `push-theme.sh`.

`sources/` holds the longer originals. Re-encode before adding one to `theme/`:

```bash
ffmpeg -i "custom/sources/your-clip.mp4" -an \
  -vf "scale=1280:720:flags=lanczos,fps=30,format=yuv420p" \
  -c:v libx264 -profile:v main -level 3.1 -preset slow -crf 22 \
  -movflags +faststart custom/theme/live-4.mp4
```
