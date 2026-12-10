# RockTek G2 Next (RT-G2 Next, Google TV 14)

Tested on one RockTek G2 Next, reported as `RT-G2 Next`, with Google TV 14 (SDK 34),
firmware `URO4.260304.046.15466781`, and built-in Ethernet on 2026-12-08.
This was a single session with reboot checks. The [RockTek G2 list](../rocktek-g2/debloat.txt)
covers the older RT-G2 on a different firmware.

## What is in this folder

| File | Purpose |
|---|---|
| `debloat.txt` | Draft of the six default disables, with five owner-selected media apps commented out |
| `tv.json` | Model and firmware notes for the generated TV tables |

## Home selection

The reference launcher installed and started successfully. Android recorded
`com.gathin.tvhome` as the Home role holder and `com.gathin.tvhome/.MainActivity`
as the preferred HOME activity for user 0. The HOME query returned these candidates:

| Component | Priority |
|---|---:|
| `com.google.android.apps.tv.launcherx/.home.HomeActivity` | 2 |
| `com.google.android.tungsten.setupwraith/.RecoveryActivity` | 1 |
| `com.gathin.tvhome/.MainActivity` | 0 |
| `com.android.tv.settings/.system.FallbackHome` | -1000 |

With the redirect paused, an injected Home press brought Google TV to the foreground
in the system Home task. Android 14 checks the candidates' priorities before consulting the
saved preferred activity. The setup wizard is also ahead of CleanYourTV in this query.
[Android 14 intent resolution](https://github.com/aosp-mirror/platform_frameworks_base/blob/android-14.0.0_r1/services/core/java/com/android/server/pm/ResolveIntentHelper.java)

## Working alternative

Keep Google TV Home and the setup wizard enabled. Run the installer from the
repository root with `HOME_KEY_SERVICE=1` to enable the Home accessibility service.

```bash
TV_HOST=<tv ip> STOCK_LAUNCHER=none HOME_KEY_SERVICE=1 launcher/build-and-install.sh
```

Save the following `config.json` in a local theme folder. Apply the theme with
`TV_HOST=<tv ip> tools/theme.sh <theme folder>`.

```json
{
  "stock_home_redirect": "com.google.android.apps.tv.launcherx",
  "key_filter": false
}
```

HomeKeyService observes the Google TV Home window and brings CleanYourTV forward.
With key filtering off, Android continues to handle remote key events. After a
reboot, the service was bound, CleanYourTV came to the foreground, and Home returned
to it. The owner reported that the initial physical remote checks worked, including
app shortcuts, held volume and the Assistant command “Open YouTube”. Turning off
CleanYourTV's Home service in Accessibility makes Home open Google TV again.

The query for `com.google.global_button.ACTION_LAUNCH_APP` returned one receiver
for user 0, in Google TV Home. The same package handles Google TV result links
such as `https://tv.google.com/show/`. The remote checks were performed with Google TV enabled.

## Package observations

The six active entries and five commented media apps were all disabled for user 0
on the tested unit. All eleven disables held after reboot.

- Google Feedback (`com.google.android.feedback`) and TV Feedback Consent
  (`com.android.tv.feedbackconsent`).
- Android 14 ad and personalization services (`com.android.adservices.api`,
  `com.android.ondevicepersonalization.services` and `com.android.federatedcompute.services`).
- The partner app auto-install stub (`android.autoinstalls.config.google.gtvpai`).
- Five media apps chosen by the owner.

These are observations from one session. A reusable list needs several days of
normal use.

After working on the box, follow the [debugging shutdown steps](../../PROMPT.md)
and verify port 5555 with `tools/adb-closed.py <tv ip>`.
