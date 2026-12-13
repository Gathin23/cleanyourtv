# Living-room video home — implement on your TV

This folder is a **reference setup**: rotating **720p H.264** clips behind Home, a **one-row dock** (8 columns),
**recent-app sort**, **glass focus rim**, **app library grid**, **smooth clip transitions**, and an **idle clock**
that can keep **live video** behind the time. It is **not** the stock launcher in `launcher/`.
It builds on the [wallpaper-video fork](https://github.com/dev-bhaskar8/cleanyourtv/tree/wallpaper-video) plus
`custom/overlay/`.

Upstream themes under `themes/` only need `tools/theme.sh` and the **stock** APK. **Video wallpaper and the
extra UI here need this custom APK** once; after that, most day-to-day changes are **theme-only** (like
`themes/aurora/`).

---

## Two ways to change the look

| What you change | Rebuild APK? | Command |
|-----------------|-------------|---------|
| Dock apps, columns, colours, rotation minutes, `dock_band`, clips list | No | `push-theme.sh` |
| Java (library UI, hero alignment, dock drawing, video player) | Yes | `build.sh` |
| New launcher feature upstream does not have | Yes (fork or PR) | See [SHOWCASE.md](../SHOWCASE.md) |

**Theme keys** work like any other theme: see [themes/README.md](../themes/README.md). This setup’s
`theme/config.json` is a worked example (video keys + single row + no dock pill).

---

## Prerequisites

Same as the main repo ([README.md](../README.md)):

1. **Android TV or Google TV** with wireless or network ADB (not Fire TV without sideload path, not Tizen/webOS).
2. **JDK 17**, Android SDK **platform 34**, build-tools **34.0.0** (only if you build the APK).
3. Python venv from the repo root:

```bash
python3 -m venv tools/venv
tools/venv/bin/pip install -r tools/requirements.txt
```

4. On the TV: enable **Developer options** → **Wireless debugging** (or **Network debugging**), pair if asked,
   note the TV IP. Use a placeholder in docs: `TV_HOST=192.168.1.50`.

5. Install the reference **Clean Your TV** launcher from this repo’s normal flow first, or go straight to this
   APK if you only want this home screen.

---

## First-time install (APK + theme)

From the **repo root** (not only `custom/`):

```bash
# 1) Build custom APK (clones fork into custom/fork on first run)
custom/scripts/build.sh

# 2) Install on TV (replace IP)
TV_HOST=192.168.1.50 custom/scripts/build.sh --install

# 3) Push theme (clips + config.json)
TV_HOST=192.168.1.50 custom/scripts/push-theme.sh
```

Outputs:

- `custom/build/launcher.apk` — last release build
- `custom/fork/` — wallpaper-video checkout with overlay applied (gitignored)

Existing fork elsewhere:

```bash
FORK=/path/to/wallpaper-video-checkout custom/scripts/build.sh --install
```

---

## Theme-only updates (no rebuild)

Edit `custom/theme/config.json` and/or swap files in `custom/theme/`, then:

```bash
TV_HOST=192.168.1.50 custom/scripts/push-theme.sh
```

Home restarts and reads the new overlay. Launcher **settings on the TV** (columns, motion) override theme
until you **Follow theme** or push again (same as upstream `theme.sh`).

### Files in `custom/theme/`

| File | Role |
|------|------|
| `config.json` | All layout and behaviour keys (required) |
| `wallpaper.jpg` | Still frame and fallback if video fails |
| `wallpaper.mp4` | Primary loop; keep a copy of the **first** clip in `wallpaper_videos` |
| `live-*.mp4` | Extra clips; names must appear in `wallpaper_videos` |

### Video keys (need video launcher)

| Key | Meaning |
|-----|---------|
| `wallpaper_video: true` | Play video behind Home |
| `wallpaper_videos` | MP4 **filenames** in the same folder (playlist) |
| `wallpaper_video_rotation_minutes` | Wall-clock switch between clips (each loops until its slot ends). Theme value **≥ 2**; player enforces a 2-minute minimum. |

Stock `tools/theme.sh` in **main** pushes `wallpaper.mp4` only. This project’s overlay `theme.sh` also pushes
every name in `wallpaper_videos`.

### Clip changes (custom APK)

When the wall clock moves to the next clip, the launcher:

1. **Freezes** the current frame in a full-screen hold layer.
2. Waits briefly for the decoder to release (~800 ms).
3. Starts the next file, then **crossfades** (~550 ms) from the hold layer to the new video.

The still `wallpaper.jpg` is **not** shown between clips (only on first launch or if every clip fails).
Tune fade/hold only in `custom/overlay/.../WallpaperVideo.java` (`CROSSFADE_MS`, `DECODER_SETTLE_MS`).

### Idle clock + video (custom APK)

| Key | Meaning |
|-----|---------|
| `home_idle_clock_minutes` | Minutes on Home with no input → drifting clock screensaver (`0` = off) |
| `clock_wallpaper: true` | Theme picture or video behind the clock |
| `clock_wallpaper_dim` | 0–100 black overlay on that background |
| `clock_glow` | Coloured ambient glow (`false` = plain black if no wallpaper) |

With **`wallpaper_video: true`** and **`clock_wallpaper: true`**, the screensaver plays the **same MP4 playlist**
and wall-clock slot as Home, with the clock on top. Leaving Home pauses Home’s player; the clock starts its own
player after a short decoder delay (**~800 ms**). The clock path does **not** stack `wallpaper.jpg` on top of video.

Applies to **idle clock** (`ClockActivity`, `home_idle_clock_minutes`) and the system **ClockDream** screensaver
(`settings put secure screensaver_components com.gathin.tvhome/.ClockDream`). On a weak stick, if video stutters,
raise `home_idle_clock_minutes` or turn off `wallpaper_video` for the saver only (not supported in theme — use a
rebuild or static `clock_wallpaper`).

### Recent apps on the home row (custom APK)

| Key | Meaning |
|-----|---------|
| `home_recent_slots` | **`> 0`:** sort the row by **last opened** (library and home launches). **Not** a maximum number of tiles — you can scroll for more apps. **`0`:** default sort. |

The numeric value is only an on/off flag in this overlay; `8` in the reference config matches `columns: 8` but does not cap icons.

### Encode clips for weak sticks (1080p FHD)

4K or HEVC often falls back to the still. Target **1280×720**, H.264 Main, no audio:

```bash
ffmpeg -i "custom/sources/your-clip.mp4" -an \
  -vf "scale=1280:720:flags=lanczos,fps=30,format=yuv420p" \
  -c:v libx264 -profile:v main -level 3.1 -preset slow -crf 22 \
  -movflags +faststart custom/theme/live-my-clip.mp4
```

Then add `"live-my-clip.mp4"` to `wallpaper_videos`, copy it to `wallpaper.mp4` if it should be first, run
`push-theme.sh`.

Large clips beyond the three in git may stay **local only** (see `.gitignore`); `config.json` can still list their
filenames as long as the files exist in `custom/theme/` when you push to the TV.

### Layout keys used here (also in normal themes)

| Key | This setup |
|-----|------------|
| `columns` | `8` |
| `single_row` | `true` — one horizontal row; scroll right for more apps |
| `rows_below_dock` | `0` |
| `dock_title` | `true` — hero name fixed over first column |
| `dock_band` / `dock_band_all` | `false` — no frosted pill behind row |
| `dock_glass` | `true` — matters if you turn `dock_band` back on |
| `glass_style` | `"rim"` — light gray focus ring |
| `app_library` | `true` — grid library |
| `library_button` | `true` — top-bar icon opens library |
| `home_idle_clock_minutes` | `2` — idle clock (see above) |
| `clock_wallpaper` / `clock_wallpaper_dim` | live video + 50% dim on saver |

Copy `themes/default/config.json` or `themes/dock-glass/config.json` as a baseline; merge video keys from
`custom/theme/config.json`.

---

## Make your own theme folder (like `themes/foo/`)

1. Copy the folder:

```bash
cp -R custom/theme ~/my-tv-theme
```

2. Edit `~/my-tv-theme/config.json` (`dock_apps` = package names you use).
3. Replace wallpapers/clips (respect encode notes above).
4. Push with the **fork’s** theme script after `apply.sh`:

```bash
TV_HOST=192.168.1.50 custom/scripts/apply.sh
TV_HOST=192.168.1.50 custom/fork/tools/theme.sh ~/my-tv-theme
```

Or keep using `push-theme.sh` by pointing `custom/theme` at your content (symlink or copy).

**Do not** commit TV IPs, Wi-Fi SSIDs, or account emails in `config.json` or screenshots.

---

## What the overlay changes (rebuild required)

| Area | Files under `custom/overlay/` |
|------|----------------------------------|
| Multi-clip video, hold-frame, crossfade | `WallpaperVideo.java`, `Config.java` |
| Idle clock + video background | `ClockScene.java`, `ClockActivity.java`, `ClockDream.java`, `ClockRefresh.java` |
| Push all `wallpaper_videos` | `tools/theme.sh` |
| Recent sort, single-row layout, hero title | `MainActivity.java`, `AppAdapter.java` |
| 1px black outline on hero, header clock/date, tile names | `StrokeTextView.java`, `StrokeTextClock.java`, `res/layout/activity_main.xml`, `item_app.xml` |
| App library grid + colours | `AppLibraryDialog.java` |
| Dock band / glass | `DockDecoration.java`, `GlassView.java`, drawables |
| Version identity | `launcher/app/build.gradle` |

`custom/scripts/apply.sh` copies `overlay/` onto `custom/fork/` before every build.

---

## Give this to an AI agent (Claude, Cursor, etc.)

1. Open the repo with **`custom/`** present.
2. Paste the contents of **[PROMPT.md](PROMPT.md)** into the chat.
3. Say what you want (e.g. “8 columns”, “new clip every 5 minutes”, “dock band on”, “library text colours”).

Rules for agents:

| Task | Where to work |
|------|----------------|
| Dock apps, colours, rotation, most layout | `custom/theme/config.json` only → `push-theme.sh` |
| Launcher behaviour / UI | `custom/overlay/` only → `build.sh` |
| Upstream `launcher/` or `PROMPT.md` safety rules | Do not change without maintainer (see [AGENTS.md](../AGENTS.md)) |

Agents should **not** commit `custom/fork/`, `custom/build/`, `custom/sources/`, or TV backups.

---

## Troubleshooting

| Symptom | Check |
|---------|--------|
| Black background, static JPG only | Clip codec/resolution; re-encode 720p H.264; `wallpaper_video: true` |
| Brief still image (e.g. `wallpaper.jpg`) between clips | Old APK without hold/crossfade — reinstall latest `build.sh --install` |
| Idle clock shows JPG only, no video | Install **v46+** (`3.6-video31`); `clock_wallpaper` + `wallpaper_video` true; rebuild — older builds drew `wallpaper.jpg` over video |
| System ClockDream still static | Same APK; overlay `ClockDream.java` must be installed; set screensaver to `com.gathin.tvhome/.ClockDream` |
| Theme ignored | JSON must be an **object**; run `push-theme.sh` again |
| Old launcher behaviour | Reinstall APK: `build.sh --install`; check `versionName` in overlay `build.gradle` |
| Clip missing on TV | Name in `wallpaper_videos` must match file on disk; push logs “missing …” |
| Only a few apps on home row | Reinstall APK with recent-sort fix; scroll right for more; `home_recent_slots` does not cap count |

More: [docs/TROUBLESHOOTING.md](../docs/TROUBLESHOOTING.md).

---

## Contributing upstream

- **Theme-only** look that fits existing keys → new folder under `themes/` ([docs/workflows/theme.md](../docs/workflows/theme.md)).
- **Video wallpaper** in the main repo → discuss on the [SHOWCASE](https://github.com/Gathin23/cleanyourtv/blob/main/SHOWCASE.md) / wallpaper-video fork first.
- **This overlay** is a personal reference; cherry-pick pieces via PR only when they match project rules in [AGENTS.md](../AGENTS.md).