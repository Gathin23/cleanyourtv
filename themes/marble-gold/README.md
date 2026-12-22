# Marble and gold

White marble with gold veins, dark text and gold focus. The launcher's text is white, so this theme
comes with a patch that recolours it for a light background: text, pills, dock edge, focus ring,
App library and menus.

| File | What it is |
|---|---|
| `config.json`, `wallpaper.jpg` | The theme |
| [`launcher-colours.patch`](launcher-colours.patch) | Launcher colours for a light background (14 files) |
| [`make_wallpaper.py`](make_wallpaper.py) | Draws the wallpaper in code; change the seed or the colours for your own marble |

## Use it

From the root of the checkout, apply the patch, build and install the launcher the way
[`docs/launcher.md`](../../docs/launcher.md) describes, then push the theme:

```bash
git apply themes/marble-gold/launcher-colours.patch
TV_HOST=192.168.1.50 tools/theme.sh themes/marble-gold
```

On Windows the last line is
`powershell -ExecutionPolicy Bypass -File tools\theme.ps1 -TvHost 192.168.1.50 themes\marble-gold`.

To go back, run `git apply -R themes/marble-gold/launcher-colours.patch`, install the launcher again
and push another theme.

## Good to know

- Without the patch the text stays white and is hard to read on the marble.
- With the patch, the dark themes are hard to read: the text is dark for all of them.
- The launcher's own settings screen and the clock screensaver keep their dark look.
- The patch was made against commit `2e51b29`; a later launcher may need it adjusted.
- Used on a Toptech TV (HiSilicon Hi3751V352E, Android 12, 1 GB of RAM, 1280x720) with a dock of its own
  in `config.json`; this version leaves the dock to the launcher. The blank tiles in the screenshot cover
  personal apps.
