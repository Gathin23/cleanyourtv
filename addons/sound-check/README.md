# Sound Check

Is the sound late? Are left and right the right way round? Drops of light fall into still black water at night, and
each one rings like a small bell. You answer with the arrows, from the sofa, and are told in plain words what is wrong
with the TV's sound, if anything.

- **Picture and sound together.** Left makes the bell ring earlier, Right later, 10 ms a press and faster while held;
  press OK when it rings as the drop lands. Two rounds, one starting with the sound clearly early and one clearly late,
  in random order. If the two answers are more than 80 ms apart, the result is "not sure".
- **Left and right.** Eight drops fall unseen in the dark: three left, three right, two in the middle, shuffled. Press
  the side you heard, Up for the middle, Down for nothing. Then the water lights up where the drop really fell.
- **The result** is one sentence and one thing to try, and the water shows it: rings that meet, or rings apart.

It is a module card, **Sound Check**, on CleanYourTV's Home, and an ordinary tile on any other. Back leaves a test, and
Back again leaves the app.

- Package: `io.github.betelheize.soundcheck`
- Author: [@Betelheize](https://github.com/Betelheize)

![Sound Check on a Sony TV: a drop of light has landed on the water](screenshot.jpg)

Tested on a Sony XR-65X90K, Google TV 12, through its own speakers. By the TV's own timestamps, in samples of
126 pictures each was shown within 1 ms of its planned moment, and in about 50 bells each left within 2 ms of its own.
In the first 20 seconds or so after opening, some pictures were late or left out (up to 194 in one run); after that the
count stood still.

## What it can and cannot tell you

- It reports **what you perceived**. It has no microphone and does not measure anything.
- It is about sound and picture **made by an app on the TV**. A console or a box on HDMI takes another path and can
  differ.
- Sound takes about 3 ms for each metre to the sofa, and that is part of what you hear.
- It changes no setting of the TV and never the volume. Sound plays only after you start a test, starts softly, and
  stops when you leave the screen.
- **What counts as noticeable** follows [Recommendation ITU-R BT.1359-1](https://www.itu.int/rec/R-REC-BT.1359-1-199811-I/en)
  (1998), *Relative timing of sound and vision for broadcasting*. It gives average thresholds from subjective tests with
  television pictures: a difference is detectable from about 45 ms when the sound is ahead of the picture and from about
  125 ms when it is behind, and no longer acceptable from about 90 ms ahead and 185 ms behind. (It writes sound ahead as
  positive: +45, -125, +90, -185.) The tests used television material and watched announcers' lips; one drop and one bell
  may be easier to judge, so you may notice less than that here.
- **"Together" is not the same moment for everybody.** Those two limits are not centred on zero: their middle is sound
  40 ms *late*. If you set the bell 40 ms late on a faultless TV, its sound looks 40 ms early, so a small "early" says
  more about people than about the TV. That is why Sound Check treats them differently:

| The sound seems | What it says |
|---|---|
| up to 20 ms late, or up to 60 ms early (the 40 above, and 20 to spare) | Together: nothing to change |
| more than 20 and up to 125 ms late | A little late: many people do not notice it; what to try if lips look out of step |
| more than 125 ms late | Late, and what to try |
| more than 60 and up to 85 ms early | A little early: leave it as it is |
| more than 85 ms early (40 + 45) | Early, and what to try |

The same leaning can hide some lateness: a TV that is 150 ms late may show as 110.

| Left and right: your answers | What it says |
|---|---|
| At least 5 of the 6 side drops on their own side | Left and right are where they should be |
| The same, but both middle drops not heard | Each side rings alone, but not both together: perhaps one speaker is wired in reverse |
| All 6 on the other side, and at least one middle drop heard | Left and right are swapped |
| At least 7 of all 8 in the middle | Both sides seem to play the same sound |
| All 3 drops of one side not heard, the other side heard, and that side never pressed | Nothing from that side |
| At least 7 of all 8 not heard | Nothing at all |
| Anything else | Not clear: sit in the middle and try again |

## How the timing works

One audio stream runs through the whole test, silence included. Every strike is fixed at least 0.9 seconds ahead, before
its drop starts to fall: the picture for a moment at which the screen shows a new frame, the bell for the exact frame of
the stream that `AudioTrack.getTimestamp()` says will leave then, plus the shift you chose. If you move the bell while a
drop is falling, that drop still takes it, unless its bell is too close. The drop's place is worked out from the time its
picture will be shown, so a dropped picture cannot move the strike.

Pictures are drawn three frames ahead, or two on a TV with too few picture buffers. The water is
drawn at 720 lines at most and scaled up to the screen; if the graphics chip finishes the pictures too late for their
moment, it is drawn at 540 lines, then 432. If that is still too slow, the result says that its number is rougher.

The water needs a graphics chip with 32-bit floats in fragment shaders, which every OpenGL ES 3 chip has. Older ones,
such as the Mali-450, have only 16-bit there: this is untested, and the picture may be damaged or missing.

If the TV gives no steady timestamps for three seconds, the result says that its number is rougher. If it gives none at
all, there is no verdict: the app then cannot tell the TV's delay from its own.

If you play the bell 150 ms **early** to make the two meet, the TV's sound comes 150 ms **late**.

Each strike writes one line at debug level, with all times in nanoseconds on the same clock:

```bash
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'logcat -d -s SoundCheck:D'
```

- `picture_ns` and `audio_ns` are the plan.
- `shown_ns` is the moment for which the first picture with the landing was drawn, plus whole frames if the graphics chip
  finished it too late. It should be within half a frame of `picture_ns`. In the left and right test it is `none`, since
  no drop is shown.
- `reported_ns` is when the TV says the bell's first frame was presented; `off_us` is that minus the plan, in
  microseconds.
- `timing` is how well the strike was timed: `STEADY`; `UNSTEADY` if the timestamps wavered, the bell was reported more
  than 15 ms from its plan or the landing was shown more than 15 ms late; `GUESSED` without timestamps. An OK counts only for the best there is to be had.
- `late_pictures` counts, since the app was opened, pictures that were left out or finished too late to be shown on time.

All of this ends where the app hands its picture over. What the panel and its picture processing add after that is not in
the log; it is part of what you see, and so of the result.

## Permissions

None. No network access (no `INTERNET` permission) and no microphone: nothing is recorded and nothing leaves the TV. No
background service: it runs only while its screen is showing. While a test runs it takes the audio focus, which pauses
music from another app, and gives it back.

## Build and install

JDK 17 and Android SDK 34, as for the launcher. From the repo root, build, install and open it in one go:

```bash
TV_HOST=<tv ip> addons/sound-check/build-and-install.sh
```

On Windows: `addons\sound-check\build-and-install.ps1 -TvHost <tv ip>`. No JDK? Build in Docker with
`tools/docker-build.sh addons/sound-check`, then install with `SKIP_BUILD=1` (or `-SkipBuild`).

Or by hand, as for any add-on:

```bash
cd addons/sound-check && ./gradlew assembleRelease && cd ../..
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py --push addons/sound-check/app/build/outputs/apk/release/app-release.apk /data/local/tmp/addon.apk
TV_HOST=<tv ip> tools/venv/bin/python -I tools/tv.py 'pm install -r /data/local/tmp/addon.apk; rm -f /data/local/tmp/addon.apk'
```

The logic is in plain classes with tests: `./gradlew testReleaseUnitTest`.

## Undo

```bash
TV_HOST=<tv ip> addons/sound-check/build-and-install.sh --uninstall
```

## Change it

- Every word: `res/values/strings.xml`. Where the words stand: `Page.java`.
- The water, the sky, the drop and the rings: `res/raw/water.frag`; how they move: `Light.java`.
- The two bells: `Bell.java`. The rules of the results: `LipSync.java`, `Rounds.java` and `Sides.java`.
- When a strike may be planned and trusted: `Timing.java`. Whether pictures keep up: `Pace.java`.
