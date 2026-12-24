# Sony Bravia catch-up tiles

Four tiles in the launcher grid - **BBC iPlayer**, **ITVX**, **Channel 4** and **Channel 5** - that open
the firmware's own catch-up portals in one press. On YouView-era Sony BRAVIA sets the broadcaster apps are
not store apps at all: they live inside the firmware's HbbTV / YouView portal, reachable only through an
intent the stock UI sends. This little app is a stub: each tile is a trampoline activity that fires that
validated intent and finishes, so it adds no surface of its own and the portals keep their full remote and
subtitle support.

It is the companion to the Sony BRAVIA KD-55XE9005 examples set (separate pull request), which disables
the stock launcher and the Sony Select store tiles; these tiles put the catch-up rows back without either.

## Caveat: older Sony Android TVs only

The intent contract below was validated on one set: a **Sony BRAVIA KD-55XE9005 (BRAVIA 4K GB,
BRAVIA_ATV2_EU) on Android 9**, firmware `PTT1.190515.001.S54`. The portal intent and its service codes
(`iplayer`, `itv`, `demand5`, `c4`) are firmware plumbing on those YouView-era sets; **nothing here works
on other models, brands or firmware generations**, and on a set without the portal the tiles simply do
nothing. Treat this folder as a personal tile for that era of Sony Bravia, not a general add-on.

## Build and install

Its own Gradle project; the `gradlew` here hands the build to the repository's pinned Gradle, so:

    cd addons/sony-bravia-catchup
    ./gradlew --no-daemon assembleRelease        # gradlew.bat in a Command Prompt

Install with `adb install -r app/build/outputs/apk/release/app-release.apk` (wireless debugging on the TV,
`adb connect <tv ip>:5555`), and undo with `adb uninstall local.catchuptiles`.

## Permissions

None. The manifest declares no permissions and the app holds no network access: it only starts an intent
and finishes. No background services, no boot receiver, no analytics.

## Notes

- The tiles are ordinary launcher tiles: hold OK to move or remove them like any app.
- Each activity declares `android:banner`, the landscape artwork the launcher draws on a tile and samples
  the focus glow from. The artwork was lifted from the firmware's own YouView logo sheet
  (`res/drawable/yvcplogos_v10.png` inside `/system/priv-app/YouView/YouView.apk`), cropped and centred on
  brand-colour canvases - the Channel 5 tile carries the My5 mark, the C5 catch-up service the portal
  launches.
- `minSdk` 26 matches the tested set; `targetSdk` 34 follows the repository's add-on convention. The app
  declares no permissions and starts no services, so the higher target asks for nothing more than a plain
  Android TV gives it.