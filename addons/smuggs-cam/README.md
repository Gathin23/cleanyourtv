# Smuggs Cams

The mountain webcams of Smugglers' Notch Resort (Jeffersonville, Vermont) on your TV: OK on the card
and the live stream fills the screen. The resort's webcam page serves the cameras as YouTube
livestreams, so this app plays those embeds; it scrapes nothing and holds no accounts.

Package `dev.pdwerx.smuggscam`. You see it as **Smuggs Cams**. On cleanyourtv's Home it is also a
module card, **Smuggs** ("Mountain cams", a blue glow), which opens the stream at once.

## Using it

The card opens straight into the mountain camera. **Back** brings up the camera picker
(**Mountain** and **Village**, the two cameras the resort streams); pick one and the picker hides.
**Back** again leaves the app. The card's artwork is the app's banner, a still image: the module-card
contract cannot show a live picture on the tile, so the live view is one press away instead.

The cameras belong to Smugglers' Notch Resort; this app only embeds what their own webcam page
embeds. It is not affiliated with the resort.

## Install

JDK 17 and Android SDK 34, as for the launcher. The `gradlew` scripts reuse the launcher's pinned
Gradle wrapper with this folder as the project.

```bash
cd addons/smuggs-cam && ./gradlew assembleRelease && cd ../..
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py --push \
    addons/smuggs-cam/app/build/outputs/apk/release/app-release.apk /data/local/tmp/addon.apk
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'pm install -r /data/local/tmp/addon.apk; rm -f /data/local/tmp/addon.apk'
```

Then press Home and answer **Show card** if you want the card; Keep hidden leaves an ordinary app
tile. `adb logcat -s TvHomeCards` says why if a card was refused.

## Permissions

- **`INTERNET`**: the only permission the app asks for. It loads the YouTube livestream embeds of the
  resort's cameras in a `WebView` when the app is on screen, and nothing else. No accounts, no
  storage, no telemetry; nothing runs in the background, and the player pauses with the app.

## Tested on

- Not yet: this scaffold still needs a run on a real TV (and its real `screenshot.jpg` above).
