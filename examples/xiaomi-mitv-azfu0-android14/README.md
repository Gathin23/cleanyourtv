# Xiaomi Mi Box 5 MAX (MiTV-AZFU0) on HyperOS TV 3 (OS3.0.2.0.UZFAABX, Android 14)

Companion to `debloat.txt` here. It is a box, not a TV: no tuner, no Live TV package, and the China
build ships without Google Play and Play Services. The OS3 sibling is
[`../xiaomi-mitv-mftr0-android14/`](../xiaomi-mitv-mftr0-android14/); the Home mechanism, the Hyper
screensaver and the AOSP ad-services modules are the same, the package names below are this unit's own.

Everything here was done over network ADB on one unit on 2026-11-30, and re-read after a reboot.

## Home: install as `com.ts.launcher`, then take the two stock launchers away

`cmd package set-home-activity` and `cmd role add-role-holder` both answer `Success` on this build and
change nothing: HOME is decided by a package-name allowlist, as on the other China-firmware Xiaomi sets.
Here `set-home-activity` even left `android/com.android.internal.app.ResolverActivity` as the default, so
Home opened the chooser until the stock launchers were gone. The sequence that works, in this order:

```shell
cd launcher
./gradlew assembleRelease -PlauncherApplicationId=com.ts.launcher
# push app/build/outputs/apk/release/app-release.apk and install it, e.g.
#   tools/tv.py 'pm install -r /data/local/tmp/tvhome.apk'
# its HOME component is com.ts.launcher/com.gathin.tvhome.MainActivity
cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
pm disable-user --user 0 com.mitv.tvhome
pm disable-user --user 0 com.oversea.aslauncher
sync                       # let the state land before rebooting
```

This unit had five HOME candidates: `com.mitv.tvhome` (PatchWall), `com.oversea.aslauncher` (a second
stock launcher), the new `com.ts.launcher`, plus `com.android.tv.settings/.system.FallbackHome` and
`com.xiaomi.mitv.settings/.entry.FallbackHome`. After the two stock launchers went, HOME resolved to
`com.ts.launcher/com.gathin.tvhome.MainActivity` and stayed there across reboots. Disable them one at a
time, after the new launcher has been started once and drawn: they are the only thing that can come up
if it does not.

The same APK under its default `com.gathin.tvhome` is not what this firmware's allowlist expects.

## Cold boot: the first app query can return only Home itself

On this build Home is created before PackageManager has finished scanning, so the launcher's first
LEANBACK query returns **one** activity - Home itself - instead of the twelve installed ones. The grid
then stayed empty: after a reboot the screen showed a single Settings tile (the `library_apps` entry)
and nothing else, while `am force-stop com.ts.launcher` followed by HOME brought every app back.

The launcher retries now: while the query returns at most one activity, and within the first four
minutes after `onCreate`, it re-queries every three seconds and rebuilds the grid when the count grows.
Verified on this unit: `onResume leanback=1` at boot, `12` a few seconds later, grid drawn. With an
older build the workaround is the same forced restart:

```shell
am force-stop com.ts.launcher
input keyevent KEYCODE_HOME
```

A second, unrelated trap that looks like the same thing: the launcher caches the order you moved tiles
into, so a dock slot can be filled by a grid app while the app you pinned there is missing. That is not
the boot race - `pm clear com.ts.launcher` drops the saved order and the dock comes back as configured.
Do that once after changing `dock_apps` on a running install.

## The dock used here

`launcher/app/src/main/res/values/config.xml`, no other change:

```xml
<string-array name="dock_apps">
    <item>blbl.cat3399</item>              <!-- Bilibili (BBLL) -->
    <item>org.smarttube.stable</item>      <!-- SmartTube -->
    <item>com.netease.cloudmusic.tv</item> <!-- NetEase Cloud Music -->
    <item>com.xiaomi.mitv.settings</item>  <!-- Settings -->
    <item>com.ts.filebridge</item>         <!-- File manager bridge, below -->
</string-array>
<integer name="columns">5</integer>
<string-array name="app_labels">
    <item>com.xiaomi.mitv.settings=设置</item>
</string-array>
<string-array name="library_apps" translatable="false">
    <item>com.xiaomi.mitv.settings</item>
</string-array>
```

Two entries are needed because of how the box labels its apps: `com.xiaomi.mitv.settings` has a plain
`LAUNCHER` activity and no Leanback one, so it is added through `library_apps` and named in
`app_labels`; the media explorer below has no launcher category at all.

## No file manager: a 30-line bridge to 高清播放器

This firmware has no DocumentsUI and no file-manager app. The closest thing is
`com.xiaomi.mitv.mediaexplorer` ("高清播放器"): it browses `设备/视频/图片/音乐/文档`, local storage and USB
drives, but its entry `com.xiaomi.mitv.mediaexplorer/.NewScraperMainEntryActivity` declares
`MAIN` with no category, so no launcher can list it. A small bridge APK with the applicationId
`com.ts.filebridge` adds the missing Leanback entry and starts that activity:

```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    package="com.ts.filebridge">
    <queries>
        <package android:name="com.xiaomi.mitv.mediaexplorer" />
    </queries>
    <application android:label="文件管理" android:icon="@drawable/ic_folder" android:theme="@android:style/Theme.NoDisplay">
        <activity android:name=".BridgeActivity" android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
                <category android:name="android.intent.category.LEANBACK_LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
```

`BridgeActivity.onCreate` calls `startActivity` with the explicit `ComponentName` and then `finish()`.
The `<queries>` element is what makes Android 11+ resolve that package at all; without it the bridge
opens nothing. If you have a real file manager APK, install that instead and drop this one.

## What did not appear

- **No Inputs pill.** The top bar shows only Wi-Fi and Settings on this box, and the Inputs pill never
  appeared in any screenshot. There is no tuner and no TV input behind it, so there was nothing to map.
- **No Google Play.** Installing apps afterwards means `adb install` or the launcher's own App library;
  the App Store package is off in `debloat.txt`.
- **No Wireless debugging.** Network ADB on 5555 is what `USB debugging` opens here. Closing it with
  `settings put global adb_enabled 0` dropped adbd at once, and
  `python tools/adb-closed.py <tv ip>` reported `5555 is closed`; revoke the authorisations afterwards
  and switch the Developer-options toggle off, as `PROMPT.md` asks.
