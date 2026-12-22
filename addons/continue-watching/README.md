# Continue watching

Continue watching adds a module card and a simple list of in-progress titles published to Android TV's Watch Next table. OK resumes a title through its app; it does not autoplay. It has no telemetry.

![Continue watching on a TV](screenshot.jpg)

## Permissions

- `READ_TV_LISTINGS` — reads Watch Next rows. Grant it with `pm grant` (the install script does this).
- `INTERNET` — loads poster art from the `https` URLs in Watch Next rows; `content://` and `android.resource://` posters stay on the TV and nothing is uploaded. Items with no poster URL show their app icon; a failed download leaves the placeholder.

What it sends where: only GET requests for the poster image URLs supplied by the Watch Next rows (usually the row's own app image host). No account, no API key, no other server, nothing uploaded. `READ_TV_LISTINGS` is read locally.

There is no notification access, no background service, and no launcher edit.

## Build and install

With ADB available:

```bash
TV_HOST=<ip> addons/continue-watching/install.sh
```

To build only, run `gradlew assembleRelease` from `addons/continue-watching`.

Tested on TCL 55QM51L (Google TV 14, SDK 34).

## Limits

Watch Next support depends on what apps publish and on future TV-provider changes. Poster art needs internet access.
