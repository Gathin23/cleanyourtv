# Smuggs Cams

The mountain webcams of Smugglers' Notch Resort (Jeffersonville, Vermont) on your TV: OK on the card
and the camera opens in the TV's own YouTube app, which plays the resort's livestream with the TV's
own player. The resort's webcam page serves the cameras as YouTube livestreams; this app asks the
YouTube app to open them and scrapes nothing itself.

Package `dev.pdwerx.smuggscam`. You see it as **Smuggs Cams**. On cleanyourtv's Home it is also a
module card, **Smuggs** ("Mountain cams", a blue glow), which opens the mountain camera at once.

## Using it

The card opens a two-button screen: **Mountain** and **Village**, the two cameras the resort
streams. OK opens that camera in the YouTube app; Back from YouTube returns here, and Back again
leaves the app. The card's artwork is the app's banner, a still image: the module-card contract
cannot show a live picture on the tile, so the live view is one press away instead.

A WebView embed was tried first, but YouTube refuses live embeds in an Android TV WebView with
player error 153 whatever the user agent says, so the app defers to the YouTube app - on a TV that
is the better player anyway.

The cameras belong to Smugglers' Notch Resort; this app only links what their own webcam page links.
It is not affiliated with the resort.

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

- **None.** The app asks for no permissions: it only hands a URL to the installed YouTube app, which
  does the streaming. Nothing runs in the background, and nothing is stored.

## Tested on

- TCL Smart TV Pro (G08, Google TV 14): the card prompt, the card, the camera picker, and both
  cameras opening in the YouTube app.
