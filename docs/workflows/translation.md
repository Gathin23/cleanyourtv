# Workflow: Add or fix a launcher translation

**When to use this:** a new launcher language, or strings missing from existing ones.

1. Create `launcher/app/src/main/res/values-<qualifier>/strings.xml` and translate every string in
   `launcher/app/src/main/res/values/strings.xml`, skipping the ones marked `translatable="false"`. Keep
   placeholders (`%1$s`, `%d`) and XML escapes intact: `tests/test_string_format_arguments.py` reads every
   locale string against the English one, and a specifier that moved or changed letter
   (`%1$d` written `%1$s` for a count) is an `IllegalFormatConversionException` on the line that draws the
   row, on a TV set to that language and nowhere else - the row never appears and the build stays green.
   The folder suffix is the qualifier Android reads:
   `de` for a language, `zh-rCN` for a language with a region, or the BCP-47 form the tree also uses,
   `b+sr+Latn`, for a language with a script (`values-sr-Latn` is not a folder it reads).
2. A language may also need one of the other files `values/` carries. Add it only when `values/` has the
   same file, and only the names that file defines: `tests/test_translation_recipe_files.py` holds both.
   - `bools.xml`: `date_single_line` false when the language's weekday and month names do not fit on one
     line (`values-de`, `values-el`, `values-es`, `values-b+es+419`, `values-ast`, `values-pt`, `values-ru`,
     `values-sl`, `values-uk` and `values-hu` set it), and `rtl_app_grid`/`rtl_menu_bar` true for a right-to-left language
     (`values-iw`).
   - `fonts.xml`: point `font_body`, `font_regular` and the other `font_*` at the system families when the
     bundled Outfit has no glyphs for the language's letters (`values-vi`, #833).
   - `preview_actions.xml`: Translate `home_previews` for the Recommendations menu and row headings.
     Current folders (`values-ar`, `values-ast`, `values-b+es+419`, `values-b+sr+Latn`, `values-bn`,
     `values-ca`, `values-cs`, `values-da`, `values-de`, `values-el`, `values-es`, `values-fi`,
     `values-fr`, `values-hu`, `values-in`, `values-it`, `values-iw`, `values-ja`, `values-ko`,
     `values-nb`, `values-nl`, `values-pl`, `values-pt`, `values-pt-rPT`, `values-ru`, `values-sk`,
     `values-sl`, `values-sv`, `values-th`, `values-tr`, `values-uk`, `values-uz`, `values-vi`,
     `values-zh-rCN`, `values-zh-rTW`).
   - `lunar.xml`: the lunar date format, the leap-month wording and the stem and branch names, for a
     language that names them itself (`values-zh-rCN`, `values-zh-rTW`, `values-vi`, `values-ko`). Keep
     `lunar_stems` at ten items and `lunar_branches` at twelve: `Lunar.java` indexes both by position,
     so a short list crashes the launcher on a TV running that language and nothing anywhere else.
3. Add the locale to `launcher/app/src/main/res/xml/locales_config.xml`, in the tag form: a language
   folder that is not registered there cannot be chosen for the launcher alone on Android 13+.
4. Add the language to the Languages list in `docs/launcher.md`, in the name that list uses, and the same
   name to the `NAMES` table in `tests/test_locales_registered.py`. That table is the only map from the
   qualifier Android reads (`sr-Latn`) to the English name the page uses ("Serbian (Latin)"), so
   `test_the_name_table_covers_every_folder` stays red until both are there: "a language has no English name
   in this test's table". Step 3's `locales_config.xml` entry does not satisfy it.
5. To fix a missing string in existing locales, add it to every `values-*` folder you can, in the same order as
   the default `strings.xml`. A missing string falls back to English (`launcher/app/lint.xml`), but a new switch
   needs its strings in every locale. The other direction counts too: a string you rename or delete in
   `launcher/app/src/main/res/values/strings.xml` has to be renamed or deleted in every locale along with
   it, because a name the default no longer has is read by nothing -
   `tests/test_string_format_arguments.py` names it once per folder, so renaming one key reds every
   locale folder whose file still carries the old name - one failure per folder, not one in total.
6. Moving hard-coded text into resources is welcome; do not bundle unrelated build changes with it.
7. Check the size gate before you push. A language's strings ship in the release APK, and that APK has to
   stay under 655,360 B (640 KB): `launcher/app/build/outputs/apk/release/app-release.apk`, measured with
   `stat -c %s` on Linux or `stat -f %z` on macOS, and checked by the "Launcher build and unit tests" job
   on every pull request. `README.md` quotes the launcher at about 609 KB, so a full language can be the
   difference between green and a failed build. A language that does not fit is a maintainer decision, not
   something to land by dropping strings ([#1271](https://github.com/Gathin23/cleanyourtv/issues/1271)).
8. Build the launcher, set the TV's language (Android 13+: `tools/tv.py 'cmd locale set-app-locales com.gathin.tvhome --locales <tag>'`)
   and attach a screenshot. Right-to-left languages mirror the layout like Hebrew; `tests/test_hebrew_resources.py`
   checks that `layout-iw` keeps every view.
9. The language count moves with the folder. Six front pages state it in the card's alt text and in the
   `| **N languages** |` row - `README.md`, `README.nl.md`, `README.de.md`, `README.uk.md`,
   `README.tr.md` and `README.hu.md` - and `tools/readme_stats.py`'s `STATS` carries it for the
   pictures, so a language added without them leaves those pages and the card claiming the old number.
   Six more state it in that row alone, in digits: `README.he.md`, `README.pt-BR.md`, `README.uz.md`,
   `README.fr.md`, `README.es.md` and `README.el.md`. None of the six carries the
   generated brand block or the card, so `tools/gen_tables.py` does not write them at all, and nothing else
   read them: a language added without moving those rows left the Hebrew and Portuguese front pages
   offering one fewer language than the launcher ships, with the suite green, and the Uzbek page - whose row
   says `til`, not the Turkish `dil` that check already knew - was outside the check too.
   `tests/test_readme_language_count.py` reads the row on all twelve.
   `tests/test_gen_tables_translated_counts.py` fails on the translated page in the meantime ('355 tv-modellen ·
   97 merken · 30 talen · ' != '… 29 talen · '). Run `python3 tools/gen_tables.py` after adding the folder: it
   moves the number in the pages it writes and in `STATS`, prints that `docs/stats.png` and `docs/card.jpg` have
   to be redrawn with the font (`--font Fredoka.ttf`), and its `--check` - what CI's "README tables" job runs -
   exits 1 until they agree.

Then run the tests with the checkout's venv: `tools/venv/bin/python -m unittest discover -s tests -v`.
[`README.md`'s by-hand block](../../README.md) builds it, and it is where `tools/requirements.txt` puts the
`adb_shell` the suite imports - under the system `python3` those checks skip and the run still says OK. The
picture, card and wallpaper checks need Pillow as well: `tools/requirements-perf.txt` adds it, and without it
they are reported as skips, not failures.
