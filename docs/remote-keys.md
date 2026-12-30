# Remote Hotkeys Guide

When you disable the stock launcher on Android TV or Google TV, dedicated remote buttons (YouTube, Prime Video, Google Play, Disney+, gear/Settings, Live TV, Input, etc.) often stop responding because the firmware routes them to the stock launcher.

CleanYourTV restores those buttons with optional accessibility helpers (`HomeKeyService` and `InputKeyService`) and the `app_keys` / `settings_key_keycodes` / `settings_key_scancodes` settings in `launcher/app/src/main/res/values/config.xml`. A theme's `config.json` can carry `app_keys` and `settings_key_keycodes` as well; `settings_key_scancodes` it cannot, because `HomeKeyService` reads that array straight from `config.xml` (it is not in `Config.java` at all), so a theme that sets it is ignored without a word.

## 1. Check which buttons the firmware handles

Before changing anything, inspect the TV's global key routing:

```bash
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'dumpsys window policy'
```

Look under `mKeyMapping={...}`:

- Keys mapped to the stock launcher (for example `com.google.android.apps.tv.launcherx`) stop working once it is disabled.
- Keys mapped to a vendor receiver (for example `com.hisense.tv.smartsense` or `com.mediatek.tv.service`) may keep working or silently do nothing depending on the app.
- Keys absent from `mKeyMapping` (such as `KEYCODE_INFO` / `165`) pass straight to the foreground app.

## 2. Capture exact keycodes and scancodes from your real remote

Press each button on the **real remote** (never rely on injected keys) while watching WindowManager or `getevent`:

**Option A — `logcat` (shows Android keycode and Linux scancode):**

```bash
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'logcat -T 1 -v time -s WindowManager:D | grep interceptKeyTq'
```

If video decoding or vendor services spam the ring buffer, stream `logcat` from your computer to a file and press each button one second apart, noting the order.

**Option B — `getevent` (for keys `logcat` never prints):**

```bash
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'getevent -t'
```

On an `EV_KEY` line (`0001 XXXX 00000001`), convert the hex code `XXXX` to decimal (for example `01ea` = `490`).

## 3. Map the buttons

Add entries to `launcher/app/src/main/res/values/config.xml` (or a theme's `config.json` — see [themes/README.md](../themes/README.md#keys)):

```xml
<integer-array name="settings_key_keycodes">
    <item>83</item>
</integer-array>

<string-array name="app_keys" translatable="false">
    <item>scan:469:com.google.android.youtube.tv</item>
    <item>scan:468:com.amazon.amazonvideo.livingroom</item>
    <item>scan:466:com.android.vending</item>
</string-array>
```

Tips:

- Prefer **`scan:<scancode>:<target>`** when multiple buttons share one Android keycode (common on Sony BRAVIA, Hisense/Toshiba, and TCL remotes). Scancode entries take priority over keycode entries.
- Supported targets include a package name, `package/.Activity`, `input:<input id>`, `guide:<package>`, `action:<intent action>`, the word `inputs` (opens the Inputs menu, for a source button whose key Android does not map, e.g. `scan:365:inputs`), or built-in action words (`back`, `home`, `recents`, `mute`, `sleep`, `screensaver`, `settings`, `wifi`, `library`, `ignore`, `notifications`).
- Prefix with `hold:` for a long press (500 ms), or `front:` for what a tap does while that app is already in front (`HOME_KEY_SERVICE=1`).

## 4. Choose the right helper service (and keep volume repeat working)

Reinstall with the helper you need:

```bash
TV_HOST=<tv ip> HOME_KEY_SERVICE=1 launcher/build-and-install.sh
```

- **`HOME_KEY_SERVICE=1`**: handles `app_keys`, `settings_key_keycodes`, `settings_key_scancodes`, `KEYCODE_SETTINGS` (always, with or without those lists), `KEYCODE_ALL_APPS`, and `front:` / `hold:` entries.
- **`INPUT_KEY_SERVICE=1`**: additionally handles `KEYCODE_TV`, `KEYCODE_TV_INPUT`, and `input_key_keycodes`.
- **Volume repeat trade-off**: on some Android TV / Google TV firmware, enabling an accessibility key helper stops held Volume Up/Down from repeating (moving one step per press). On some boards (for example Hisense/Toshiba `songshan` Android 11), binding **only `HomeKeyService`** can handle `app_keys` without enabling `InputKeyService` — always verify held Volume Up on your real remote. See [TROUBLESHOOTING.md](TROUBLESHOOTING.md) for board-specific notes.

## 5. Keep helpers alive across standby and reboots

Some firmware kills third-party apps on standby (for example Hisense STR standby) or stops helpers from binding at boot:

- Add `<bool name="restore_key_services">true</bool>` in `config.xml` (or `"restore_key_services": true` in a theme) and install with `RESTORE_KEY_SERVICES=1` so Home re-enables helpers that were killed.
- On Hisense sets with Launch Management, add `BOOT_LISTING=1` at build time so the launcher appears in Self-launched applications.
- Remember: `am force-stop com.gathin.tvhome` switches accessibility helpers off on Android. Restart Home via `tools/theme.sh` or enable the helper again afterwards.

## 6. Verify on the real remote

1. Confirm the helper is both **enabled and bound**:
   ```bash
   TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'dumpsys accessibility'
   ```
   Look for `com.gathin.tvhome/.HomeKeyService` (or `.InputKeyService`) under both `Enabled services` and `Bound services`.
2. Press every mapped button on the **real remote** (injected ADB keys bypass accessibility helpers).
3. Test holding **Volume Up** for 2 seconds to confirm repeat behavior.
4. Close ADB debugging when finished (`tools/adb-closed.py <tv ip>`).
