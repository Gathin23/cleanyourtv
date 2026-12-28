# Thomson 65QG7C14 and 65MG7C15

Two Thomson sets on the same board and build. `debloat.txt` is the list; its header says how the units differ.
The notes below are from the 65MG7C15, which runs the launcher from this repo as Home. The 65QG7C14 keeps the
Google TV home and needs none of this.

## Remote buttons with the launcher as Home

With the Google TV home disabled, these buttons did nothing:

| Button | Keycode |
|---|---|
| Input | 178 `KEYCODE_TV_INPUT` |
| Settings / dashboard | 83 `KEYCODE_NOTIFICATION` (scancode 240, shared with other buttons) |
| YouTube | 190 `KEYCODE_BUTTON_3` |
| Netflix | 191 `KEYCODE_BUTTON_4` |
| Prime Video | 195 `KEYCODE_BUTTON_8` |
| Disney+ | 193 `KEYCODE_BUTTON_6` |

`config.json` maps them, and sets the Live TV app for the Inputs menu. Input needs no entry: the helper always
answers it. Install the launcher with both key helpers, then push the config:

```sh
INPUT_KEY_SERVICE=1 HOME_KEY_SERVICE=1 TV_HOST=<tv ip> launcher/build-and-install.sh
TV_HOST=<tv ip> tools/theme.sh examples/thomson-65qg7c14
```

The buttons were checked with the real remote; Disney+ was checked with another app, as Disney+ is not installed there.

## Volume

With both helpers on, a held volume button moves one step. `consume_volume_keys` did not change that.
`volume_pauses_filter`, set in `config.json`, helps: tap volume once, then hold it within 4 seconds and it ramps.
