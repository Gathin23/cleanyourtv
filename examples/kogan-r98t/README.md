# Kogan R98T

The Australian 24-inch 12V set identifies itself as Changhong AI PONT, product DVB86KG, on the
MediaTek mt5867 / osaka board. This unit ran Google TV 14 (Android 14, API 34) on build
`UKNV.261015.001`. The [AIWA AI PONT SA](../aiwa-ai-pont-sa/) shares the board family and has a
different product code and firmware build.

The list was tested on one TV in a single session. The active entries and the owner-selected
optional entries all stayed disabled after reboot. Wi-Fi reconnected, YouTube played, and the
physical Home, Input, Settings, and app buttons tested worked. Holding Volume Up still repeated.
The Inputs menu listed HDMI 1, HDMI 2, AV/Composite, and Live TV. HDMI 1 brought the Google TV
passthrough player to the foreground. Live TV brought the MediaTek TV app to the foreground.
Both paths returned to CleanYourTV with Home. The TV returned empty screenshots while the source
players were active, so the switches were checked using the foreground activities.

From the repository root, after taking the backup in [PROMPT.md](../../PROMPT.md):

```bash
TV_HOST=<tv ip> tools/disable.sh examples/kogan-r98t/debloat.txt
TV_HOST=<tv ip> tools/restore.sh examples/kogan-r98t/debloat.txt com.google.android.apps.tv.launcherx
```

## Home and inputs

Android assigned CleanYourTV the Home role, but the Home key still opened Google TV. The tested
configuration kept the stock launcher enabled and used CleanYourTV's Home accessibility helper
with `stock_home_redirect`. The saved Wi-Fi network belonged to
`com.google.android.tungsten.setupwraith`, so that package stayed enabled too.

```bash
TV_HOST=<tv ip> STOCK_LAUNCHER=none HOME_KEY_SERVICE=1 launcher/build-and-install.sh
TV_HOST=<tv ip> tools/theme.sh examples/kogan-r98t
```

On Windows, use `launcher\build-and-install.ps1 -StockLauncher none -HomeKeyService` and
`tools\theme.ps1` with the same TV address and example folder.

The included config exposes the Live TV app in the grid. It opens
`com.mediatek.wwtv.tvcenter/.nav.TurnkeyUiMainActivity`. HDMI 1 opened
`com.google.android.tv.inputplayer/.player.PassthroughPlayerActivity`.

## Close debugging

USB debugging also opened network ADB on port 5555 on this unit. When finished, revoke the USB
debugging authorizations and switch USB debugging off in Developer options. Leave Wireless
debugging off and switch off Network/ADB debugging if your firmware has a separate toggle.
Reboot, then run `python3 tools/adb-closed.py <tv ip> 5555`. A refused connection confirms the
port is closed.
