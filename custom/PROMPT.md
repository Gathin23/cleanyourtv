# Agent prompt — custom living-room video launcher

Copy everything below the line into Claude, Cursor, or another coding agent. Point it at this repository.
Replace `<tv ip>` with the user’s TV address when running ADB commands (use `192.168.1.50` in docs only).

---

You are working on the **custom living-room setup** in `custom/`, not the stock `launcher/` tree alone.

## What this is

- **Base:** [wallpaper-video](https://github.com/dev-bhaskar8/cleanyourtv/tree/wallpaper-video) fork, checked out to `custom/fork/` by `custom/scripts/apply.sh`.
- **Patches:** `custom/overlay/` copied on top of that fork before each build.
- **Theme:** `custom/theme/` — `config.json`, `wallpaper.jpg`, `wallpaper.mp4`, and files listed in `wallpaper_videos`.
- **Build:** `custom/scripts/build.sh` → `custom/build/launcher.apk`.
- **Theme push:** `custom/scripts/push-theme.sh` (needs video APK installed).

Read **[custom/GUIDE.md](GUIDE.md)** for the full human guide.

## Rules

1. **Theme changes** (dock apps, columns, colours, clip list, rotation minutes, idle clock, dock flags): edit only
   `custom/theme/config.json` and files in `custom/theme/`. Do **not** rebuild unless the user asks. Tell them to run:
   `TV_HOST=<tv ip> custom/scripts/push-theme.sh`
2. **Launcher / Java / UI / video logic:** edit only under `custom/overlay/`. Then run
   `custom/scripts/build.sh` and, if they want it on the TV,
   `TV_HOST=<tv ip> custom/scripts/build.sh --install`.
3. **Never** edit `custom/fork/` directly — it is regenerated; overlay is the source of truth.
4. **Never** commit `custom/fork/`, `custom/build/`, `custom/sources/`, backups, screenshots with IPs, or ADB keys.
5. **Do not** change upstream `PROMPT.md`, `tools/disable.sh` safety lists, or `launcher/` unless the user explicitly wants an upstream PR; follow [AGENTS.md](../AGENTS.md).
6. TV cleaning/debloat: if asked, use main repo [PROMPT.md](../PROMPT.md) and `tools/` — separate from this custom home screen task.

## Commands (from repo root)

```bash
# Python tools (once)
python3 -m venv tools/venv && tools/venv/bin/pip install -r tools/requirements.txt

# Apply overlay + build APK
custom/scripts/build.sh

# Install APK
TV_HOST=<tv ip> custom/scripts/build.sh --install

# Push theme only
TV_HOST=<tv ip> custom/scripts/push-theme.sh

# Screenshot (optional)
TV_HOST=<tv ip> tools/venv/bin/python tools/tv.py --screenshot shots/home.png
```

## Theme contract

- Keys are documented in [themes/README.md](../themes/README.md).
- **Video:** `wallpaper_video`, `wallpaper_videos`, `wallpaper_video_rotation_minutes` (overlay enforces **minimum 2 minutes** per clip in code).
- **Idle clock:** `home_idle_clock_minutes` opens `ClockActivity`; with `clock_wallpaper: true` and `wallpaper_video: true`, the **same MP4 playlist** plays behind the drifting clock (`clock_wallpaper_dim` dims it). Theme-only keys; behaviour needs the custom APK.
- **Recent row:** `home_recent_slots` **> 0** enables **sort by last opened** on the home row (not a max tile count). `0` keeps default order. Needs overlay APK.
- Clips should be **H.264 720p**, muted; weak devices fail on 4K/HEVC and show `wallpaper.jpg`.
- `wallpaper.mp4` should match the **first** entry in `wallpaper_videos` when using rotation.
- Overlay `tools/theme.sh` pushes each file named in `wallpaper_videos`.

## Video behaviour (custom APK)

| Feature | Implementation |
|---------|------------------|
| Multi-clip rotation | Wall-clock slots in `WallpaperVideo.java`; survives Home leave / reboot |
| Clip change | Hold last frame → decoder swap (~800 ms) → **~550 ms crossfade** to new clip; **no** still JPG flash between clips |
| First start / total decode failure | Falls back to `wallpaper.jpg` via `WallpaperPlayer` |
| Idle screensaver | `ClockScene` + `WallpaperVideo` (no still `WallpaperPlayer` on clock); `ClockActivity` + `ClockDream` |
| Readable labels | `StrokeTextView` / `StrokeTextClock` — hero name, header clock/date, tile names |

## Overlay map (where to edit)

| Goal | Files |
|------|--------|
| Clip rotation, hold-frame, crossfade | `overlay/launcher/.../WallpaperVideo.java` |
| Video list / rotation minutes | `overlay/launcher/.../Config.java` |
| Idle clock + live video BG | `ClockScene.java`, `ClockActivity.java`, `ClockDream.java`, `ClockRefresh.java` |
| Text outline (1px black) | `StrokeTextView.java`, `StrokeTextClock.java`, `res/layout/activity_main.xml`, `item_app.xml` |
| Theme push for multiple MP4s | `overlay/tools/theme.sh` |
| Home row, recent sort, hero title | `overlay/launcher/.../MainActivity.java`, `AppAdapter.java` |
| App library UI | `overlay/launcher/.../AppLibraryDialog.java` |
| Dock glass / band | `overlay/launcher/.../DockDecoration.java`, `GlassView.java`, `res/drawable/glass_*.xml` |
| Version bump for install-over | `overlay/launcher/app/build.gradle` (`versionCode` / `versionName`) |

## Reference config (starting point)

See `custom/theme/config.json`: `columns: 8`, `single_row: true`, `dock_band: false`, `dock_title: true`,
`wallpaper_video: true`, six clips, **2-minute** rotation, `home_recent_slots: 8` (recent sort),
`clock_wallpaper: true`, `home_idle_clock_minutes: 2`, `app_library: true`, `glass_style: "rim"`.

## When the user says…

| Request | Action |
|---------|--------|
| “Change dock apps / columns / colours / rotation / idle clock” | `config.json` + `push-theme.sh` |
| “Add a new live wallpaper” | Encode 720p H.264 into `custom/theme/`, update `wallpaper_videos`, push |
| “Flash / JPG between clips” | `WallpaperVideo.java` hold + crossfade; rebuild |
| “Clock screensaver should keep video” | `ClockScene.java` / `WallpaperVideo` on clock; rebuild |
| “Fix alignment / library / dock look” | Overlay Java/drawables + rebuild |
| “Make it like theme X” | Merge keys from `themes/X/config.json` into `custom/theme/config.json`; push; rebuild only if X needs newer launcher features |

Ask before disabling streaming apps, voice, or updaters on a real TV debloat job. For this custom launcher task, debloat is usually out of scope.

Confirm on TV with screenshots after visual changes when ADB is available.