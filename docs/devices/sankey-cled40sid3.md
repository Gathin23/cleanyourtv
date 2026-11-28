# Sankey CLED40SID3 (CVTE PB805, MediaTek MT5863)

One CLED40SID3 reported Android 7.0 (API 24), a 32-bit ARM userspace,
approximately 1 GB of RAM, and build `NRD90M eng.builde.20200813.201058`.
It used `com.cvte.tv.launcher/.AppActivity` as the factory Home.
Keep the CVTE launcher enabled. See [the older CVTE PB801 report](mtek-mk32cs1nb.md)
for a similar board and [the Android 7 troubleshooting guidance](../TROUBLESHOOTING.md)
for the upstream launcher requirements.

## Native TV activity

Android's TV input list exposed HDMI 1, 2 and 3 as HW4, HW5 and HW6.
Those are framework hardware identifiers. Their equivalence to CVTE source
numbers and picture and sound on the three ports were not verified.
No AV port was verified.

The observed CVTE firmware opens its native TV screen with this intent:

```text
am start -a android.intent.action.MAIN -c android.intent.category.TV_HOME -p com.cvte.tv.androidsetting --ez isLauncherGoToTv true
```

The intent opened `com.cvte.tv.androidsetting/.TvSettingActivity` on the
reported set. It enters the factory TV screen, where the factory source menu
controls source and tuner selection. ATV/DTV reception and channel scanning
were not tested. No channel settings or existing tuning data were changed.

## Local build and recovery

The upstream launcher requires Android 8.0 or later. A separate local API 24
build with core-library desugaring and guarded Android 8 APIs was installed for
this test. It opened as a standalone activity first, then as Home. Home and
ADB returned after reboot while the CVTE launcher remained enabled.

On the reported set, check the Home component before making changes:

```text
adb shell cmd package resolve-activity --brief --user 0 -a android.intent.action.MAIN -c android.intent.category.HOME
```

If the local build needs to be reverted on this model, select the originally
recorded CVTE component and run the same resolution check again:

```text
adb shell cmd package set-home-activity --user 0 com.cvte.tv.launcher/.AppActivity
```

ADB navigation used injected keys. Physical remote edge navigation and
playback from HDMI and coaxial remained outside this check. See
[restoring your TV](../restore.md) for the general recovery workflow.
