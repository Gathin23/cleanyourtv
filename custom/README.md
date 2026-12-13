# Living-room stick (video home)

Reference home screen: **rotating 720p video wallpapers**, **8-column single row**, **recent-app sort**, **rim focus**,
**app library grid**, **idle clock with live video**. Built on the
[wallpaper-video fork](https://github.com/dev-bhaskar8/cleanyourtv/tree/wallpaper-video) plus `overlay/`.
Upstream `launcher/` stays the stock app; this folder is optional.

## Docs

| Doc | For |
|-----|-----|
| **[GUIDE.md](GUIDE.md)** | Humans: install, theme-only vs rebuild, clips, idle clock, troubleshooting |
| **[PROMPT.md](PROMPT.md)** | Paste into Claude/Cursor to change theme or overlay safely |

## Layout

| Path | What it is |
|------|------------|
| `theme/` | `config.json`, still, `wallpaper.mp4`, and `wallpaper_videos` clips |
| `overlay/` | Patches applied onto the fork before build |
| `scripts/` | `apply.sh`, `build.sh`, `push-theme.sh` |
| `sources/` | Original long/4K clips (gitignored); re-encode before `theme/` |
| `build/` | Last APK output (gitignored) |
| `fork/` | Cloned wallpaper-video tree (gitignored) |

## Quick start

```bash
python3 -m venv tools/venv && tools/venv/bin/pip install -r tools/requirements.txt
custom/scripts/build.sh
TV_HOST=192.168.1.50 custom/scripts/build.sh --install
TV_HOST=192.168.1.50 custom/scripts/push-theme.sh
```

**Theme only** (no APK rebuild): edit `theme/config.json` → `push-theme.sh`.

## Overlay (summary)

| File | Why |
|------|-----|
| `WallpaperVideo.java` | Multi-clip playback; wall-clock rotation; **hold-frame + crossfade** between clips |
| `ClockScene.java` / `ClockActivity.java` / `ClockDream.java` | Screensaver **live video** (no JPG layer on clock); same playlist as Home |
| `StrokeTextView.java` / `StrokeTextClock.java` | **1px black** outline on hero name, header clock/date, tile labels |
| `Config.java` | `wallpaper_videos`, rotation minutes (min 2 in player) |
| `MainActivity.java` / `AppAdapter.java` | Single-row layout; **recent sort** when `home_recent_slots` > 0 |
| `AppLibraryDialog.java` | Grid library UI |
| `DockDecoration.java` / `GlassView.java` | Dock band / focus ring |
| `tools/theme.sh` | Pushes every `wallpaper_videos` file |
| `build.gradle` | Version for install-over (see file for current `versionName`) |

Clips: **H.264 720p**. 4K/HEVC on a stick often stays on `wallpaper.jpg`.

Encode example and full key list: **[GUIDE.md](GUIDE.md)**.