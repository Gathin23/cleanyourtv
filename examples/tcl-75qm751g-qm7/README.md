# TCL 75QM751G (QM7, 2024, US)

One debloat list of its own, `debloat.txt` in this folder: the same G08 board and AU14 build the
QM6K list covers, with the Smart TV Pro unit's notes folded in. The full multi-unit story — the
second 55QM751G unit, the 65QM7K units, the setupwraith Wi-Fi trap and the Cast receiver that
runs but stops advertising — lives in
[docs/devices/tcl-qm7-75qm751g.md](../../docs/devices/tcl-qm7-75qm751g.md).

`com.tcl.autopair` (Bluetooth remote pairing) and `com.tcl.suspension` (the input/source menu)
are deliberately left enabled, so the remote's Input button works on its own.

`config.json` maps the remote's gear button (keycode 83), the TV button and the Netflix,
YouTube, Prime Video and Apple TV app buttons, and hides `com.tcl.tv` (TCL's promo layer, whose
disabling exposes Google's feed) from the app grid. Push it with:

```sh
TV_HOST=<tv ip> tools/theme.sh examples/tcl-75qm751g-qm7
```
