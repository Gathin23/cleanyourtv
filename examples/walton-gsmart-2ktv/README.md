# WALTON GSMART 2KTV: device notes

Tested on Android TV 14, firmware `UKNV.260911.001` / `16321925`. The owner reports using this package set for about two weeks with no crashes or problems in normal use, including after a reboot.

## Home takeover and recovery

The stock Home activity is `com.google.android.apps.tv.launcherx/.home.HomeActivity`. Install and set the replacement launcher as Home before applying the list; the stock launcher stays enabled until the Home guard confirms the new one. Restore with:

```sh
TV_HOST=<tv ip> tools/restore.sh examples/walton-gsmart-2ktv/debloat.txt com.google.android.apps.tv.launcherx
```

The first-run setup wizard, `com.google.android.tungsten.setupwraith`, owned the saved Wi-Fi profile on this unit. The owner forgot saved networks and rejoined the current one before disabling it. Check Wi-Fi ownership on another unit before applying this list.

## Inputs, casting and remote

The active input services are in `com.mediatek.tvinput`; no package in this list serves `TvInputService`. The TV's Settings handler remains `com.android.tv.settings`. The owner reports the tuner/HDMI and normal remote use still work with this set.

`com.smartdevice.dtv.icast` provides AirPlay and DLNA services; it is disabled by the owner because they do not use AirPlay/iCast. The Google Cast and voice-assistant packages remain enabled, but disabling setupwraith can still cost casting on Google TV. `com.smartdevice.dailyshortcut` receives Android `GLOBAL_BUTTON` events, and `com.smartdevice.myapp` receives the vendor My App key event; the owner disabled both, but the list leaves them commented out so the dedicated remote buttons keep working.

The owner's launcher uses `HomeKeyService` to route the remote Settings button. On this firmware, holding Volume Up while that helper is enabled changes volume one step per press instead of repeating. Enable the helper only if that tradeoff is acceptable.

Gboard is the active on-screen keyboard; `org.liskovsoft.androidtv.rukeyboard` is only the alternate keyboard. The factory-named packages in the list were disabled without launching them; never open them to inspect their screens.
