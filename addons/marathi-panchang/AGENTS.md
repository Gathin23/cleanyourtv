# AGENTS.md: Marathi Panchang

For any AI assistant (Claude Code, Codex, Gemini CLI, Cursor, Copilot and others) asked to install,
build or change this add-on. The [repository's AGENTS.md](../../AGENTS.md) still applies: its safety
rules come first.

## First: let the person choose their festivals

Before you change a file, build, or touch the TV, ask the person which festivals they want announced.
Do not choose for them, and wait for their answer.

1. Offer the picker page, [`holidays/picker.html`](holidays/picker.html). Open it in their browser, or
   give them its path. If you can show pages yourself, show this one. Each festival has three choices:
   - `week`: a countdown on the TV from 7 days before, and the name on the day
   - `day`: the name on the day, and a place in the list of what comes next
   - `off`: never shown, even when it is a bank holiday
2. If they can't open a page, list the festivals from `holidays/holidays.json` in the chat, with the
   suggested choice for each, and ask what to change. "Keep the suggestions" is a full answer.
3. They press **Copy my choices** and paste the result to you. Save it as `holidays/picks.json`. It is
   in `.gitignore`: it holds one person's choices, so never commit it.
4. Read the week-ahead and hidden festivals back to them in one or two lines before going on.

Skip this only when `holidays/picks.json` already exists and the request is not about festivals, or when
the person has told you not to ask. Someone working on the code for a pull request, not setting up a
TV, needs no picks.

## Then build and install

```sh
python3 holidays/make.py
./gradlew --no-daemon testReleaseUnitTest lintRelease assembleRelease
```

Run both in this folder; on Windows use `python` and `gradlew.bat`. The [README](README.md#install) has
the steps for the TV. Before you change the TV's screensaver, read the old value and give it to the
person, so it can be put back:

```sh
settings get secure screensaver_components
```

Ask which city to use as well. The app starts with Mumbai; the City button on its own screen changes it.

## What is where

| Path | What it is |
|---|---|
| `holidays/holidays.json` | The festivals, dates, Sankashti moonrises, Ekadashis and bank holidays. Change dates here. |
| `holidays/make.py` | Writes the two generated files below. Run it after any change to the dates or picks. |
| `holidays/picker.html` | The picker page. Its data line is generated; the rest is edited by hand. |
| `app/src/main/assets/marathi.txt` | The file the app reads. Generated: never edit it by hand. |
| `Scene.java` | Decides what the screen says at a given moment. No Android in it, so it is unit tested. |
| `WarliView.java` | Draws the scene. |
| `Holidays.java`, `Marathi.java` | Reads the festival file; Marathi names, digits and clock. |
| `Astro.java`, `Panchang.java`, `MonthSpan.java` | The astronomy, from the [Panchang add-on](../hindu-calendar/). |

## Rules

- Never guess a date. Take it from a published Marathi calendar or the state's official holiday list,
  check it against a second source, and say which you used.
- `bank` holds officially announced days only. Maharashtra announces each year's list the December before.
- `picks.json` never changes the suggestions in `holidays.json`. Before opening a pull request, move
  `picks.json` aside and run `make.py`, so that the shipped file carries the suggestions.
- Keep the app free of permissions, and light enough for a TV with 1 GB of RAM.
- To check a date on the TV, open the scene for it (dates and times are the chosen default city's):
  `am start -n io.github.abhaymhatre.marathipanchang/.PanchangActivity --es preview 2027-04-07T08:30`
