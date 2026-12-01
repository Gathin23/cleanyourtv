# CLAUDE.md

This is a personal fork of [Gathin23/cleanyourtv](https://github.com/Gathin23/cleanyourtv), worked on by Niels
(UHHHHHHHHHHHHHH) and Dennie (Dennie615). It is not a staging area for upstream: nothing here is meant to go back as a
pull request, and upstream's contribution process (AGENTS.md's "Before opening a PR", the maintainer bot, the
one-topic rules) does not apply.

## Branches

- `main` mirrors upstream. Only ever sync it from Gathin23/cleanyourtv; never commit fork work to it.
- `release` is the fork's trunk and its default branch. Niels decides what lands there. An agent never pushes to
  `release` and never merges into it: work goes on its own branch (`niels/...`, `dennie-...`) and ends in a pull
  request into `release`, which Niels merges.
- Upstream changes reach `release` by syncing `main`, then a pull request from `main` into `release`.

## Releases and the updater

Every push to `release` runs `.github/workflows/release.yml`: it builds the launcher with
`-PversionCode=1000+<run number>`, checks that the APK carries the TVs' certificate (SHA-256 `bf9999261c...`), and
publishes it as the GitHub release `build-<n>`. The key is the repository secret `RELEASE_KEYSTORE_B64`, the same
key the local Docker build uses (volume `cleanyourtv-gradle`), so local builds and CI builds update each other.

On the TV, `Updater` checks once a day when Home appears and in Launcher settings' Updates row, downloads the APK
and hands it to Android's installer. This TV has no device owner, so Android always asks to confirm. Its Install
button ignores keys injected over adb: a person has to press it on the remote.

## Building and installing

- Build: `tools/docker-build.sh` (APK at `launcher/app/build/outputs/apk/release/app-release.apk`).
- Update a TV that already has the launcher: wake it first, then install and bring Home back.
  ```bash
  adb shell input keyevent WAKEUP
  adb install -r launcher/app/build/outputs/apk/release/app-release.apk
  adb shell am start -n com.gathin.tvhome/.MainActivity
  ```
  An install while the screensaver runs stops the launcher, which ends the screensaver, and the TV then goes to
  sleep on the screen timeout. Prefer this over `launcher/build-and-install.sh` for updates: its forced
  `cmd package compile` leaves Home black for minutes on a slow TV.
- First install on a TV: `SKIP_BUILD=1 STOCK_LAUNCHER=none INPUT_KEY_SERVICE=1 TV_HOST=<tv ip>
  launcher/build-and-install.sh`, then `adb shell appops set com.gathin.tvhome REQUEST_INSTALL_PACKAGES allow` so
  the updater can install.

## Niels's TV

Xiaomi MiTV-MSSP3 (Android 9, PI.4663, 1.8 GB); its address is in the untracked `CLAUDE.local.md`. Its debloat set, launcher install and
remote buttons are in `examples/xiaomi-mitv-mssp3-android9/` (`debloat-pi4663-nl.txt`, README "NL unit"). Its own
theme keys are `nl-unit.json`; store themes for the on-TV Theme screen with
`THEME_LIBRARY=1 THEME_EXTRA=examples/xiaomi-mitv-mssp3-android9/nl-unit.json TV_HOST=<tv ip> tools/theme.sh themes/<name>`.
The meme sounds of the mlg theme live in the gitignored `work/mlg/fx/` and in Niels's private backup, never in git.

## Where the fork differs from upstream

The launcher reaches the network (only `Updater.java`), reads the TV's audio for the music visualizer, keeps
several themes on the TV with a Theme screen, plays theme sound and sprite effects (`fx/`), and has a Visualizer
tile. Upstream tests that encode the opposite are adjusted where the fork deliberately differs (for example
`tests/test_launcher_no_network.py` lets `Updater.java` through); a few still fail on `release` and are known.

## Still upstream's rules

When an agent changes what is installed or disabled on a TV, upstream's safety rules in `AGENTS.md` ("Cleaning a TV:
the rules that are not negotiable") and `PROMPT.md` still hold: back up first, never disable Android's core
packages, never start a factory package, and ask before touching anything the household uses.
