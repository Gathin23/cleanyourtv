"""`tools/manage.py set race_calendar` refuses a race or session the launcher would leave out.

themes/README.md gives `race_calendar` as a list of races and points a theme author at
`tools/race_calendar.py`, but the key's row states no shape for an entry and the value is a plain `list` to
set, so anything JSON's list check accepts was written into the theme and pushed. The reader is
Config.raceCalendar():

    JSONObject r = list.optJSONObject(i);
    JSONArray sessions = r == null ? null : r.optJSONArray("sessions");
    if (sessions == null) continue;
    ...
    String name = s.optString("name", "").trim();
    try {
        if (!name.isEmpty()) parsed.add(new RaceWeekend.Session(name, java.time.Instant.parse(s.optString("start", ""))));
    } catch (java.time.format.DateTimeParseException ignored) {
    }
    ...
    if (!parsed.isEmpty()) races.add(...)

which drops a race that is not an object or has no sessions array, a session that is not an object, has an
empty name or a start Instant.parse() throws on, and a race left with no parsed session. Nothing on the TV
says which weekend went missing, so the panel simply never opens for it while set reported the calendar as
written and pushed it.

Run from the repository root: python3 -m unittest discover -s tests -v
"""
import json
import sys
import tempfile
import unittest
from pathlib import Path
from unittest import mock

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))
import manage  # noqa: E402

CONFIG_JAVA = ROOT / "launcher" / "app" / "src" / "main" / "java" / "com" / "gathin" / "tvhome" / "Config.java"

# A race as tools/race_calendar.py writes it, with a sprint-session name the panel answers.
GOOD = [
    {"round": 18, "name": "United States Grand Prix", "place": "Austin",
     "sessions": [{"name": "FP1", "start": "2026-10-23T17:30:00Z"},
                  {"name": "QUALIFYING", "start": "2026-10-24T21:00:00Z"},
                  {"name": "RACE", "start": "2026-10-25T19:00:00Z"}]},
]


class SetRaceCalendarTest(unittest.TestCase):
    """A theme folder of its own, and `set` driven the way main() does before anything reaches the TV."""

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.theme = Path(self.tmp.name) / "my-theme"
        self.theme.mkdir()
        self.config = self.theme / "config.json"
        patcher = mock.patch.object(manage, "run")
        self.push = patcher.start()
        self.push.return_value = 0
        self.addCleanup(patcher.stop)

    def set_key(self, key, value):
        """Runs set the way main() does; returns the refusal text, or None when the value was written."""
        try:
            with mock.patch("sys.stdout"):
                manage.cmd_set(key, value, str(self.theme))
        except SystemExit as stop:
            return str(stop.code)
        return None

    def written(self):
        return json.loads(self.config.read_text(encoding="utf-8")) if self.config.is_file() else None

    def refused(self, calendar):
        self.config.unlink(missing_ok=True)
        self.push.reset_mock()
        refusal = self.set_key("race_calendar", json.dumps(calendar))
        self.assertIsNotNone(refusal, f"race_calendar took {calendar!r}, which Config.raceCalendar() drops")
        self.assertIn("race_calendar", refusal)
        self.assertIn("Config.raceCalendar()", refusal)
        self.assertIn("Nothing was written or pushed", refusal)
        self.assertIsNone(self.written(), "a refused calendar must not touch the theme")
        self.push.assert_not_called()
        return refusal

    def test_a_calendar_the_script_writes_is_kept_as_typed(self):
        self.assertIsNone(self.set_key("race_calendar", json.dumps(GOOD)))
        self.assertEqual(self.written(), {"race_calendar": GOOD})
        self.push.assert_called_once()

    def test_fractional_seconds_and_an_offset_are_still_read(self):
        # Instant.parse() reads a fraction on every release, and a numeric offset on newer ones (it throws
        # on Android 8, the minSdk), so neither is refused here.
        for start in ("2026-10-23T17:30:00.500Z", "2026-10-23T17:30:00+02:00"):
            with self.subTest(start=start):
                calendar = [{"round": 1, "name": "Example Grand Prix", "place": "Exampleville",
                             "sessions": [{"name": "RACE", "start": start}]}]
                self.config.unlink(missing_ok=True)
                self.assertIsNone(self.set_key("race_calendar", json.dumps(calendar)), start)
                self.assertEqual(self.written(), {"race_calendar": calendar})

    def test_a_race_that_is_not_an_object_is_refused(self):
        for entry in ("a race", 7, None, ["RACE"]):
            with self.subTest(entry=entry):
                self.assertIn("race 1", self.refused([entry]))

    def test_a_race_without_a_sessions_array_is_refused(self):
        for race in ({"round": 1, "name": "Example Grand Prix", "place": "Exampleville"},
                     {"round": 1, "name": "Example Grand Prix", "sessions": {"name": "RACE"}},
                     {"round": 1, "name": "Example Grand Prix", "sessions": None}):
            with self.subTest(race=race):
                self.assertIn("sessions", self.refused([race]))

    def test_an_empty_sessions_array_is_refused(self):
        refusal = self.refused([{"round": 1, "name": "Example Grand Prix", "sessions": []}])
        self.assertIn("no session", refusal)

    def test_a_session_that_is_not_an_object_is_refused(self):
        for session in ("RACE", 7, None, ["RACE"]):
            with self.subTest(session=session):
                refusal = self.refused([{"round": 1, "name": "Example Grand Prix", "sessions": [session]}])
                self.assertIn("session 1", refusal)

    def test_a_session_with_no_name_is_refused(self):
        for session in ({"start": "2026-10-23T17:30:00Z"},
                        {"name": "", "start": "2026-10-23T17:30:00Z"},
                        {"name": "  \t", "start": "2026-10-23T17:30:00Z"},
                        {"name": None, "start": "2026-10-23T17:30:00Z"}):
            with self.subTest(session=session):
                refusal = self.refused([{"round": 1, "name": "Example Grand Prix", "sessions": [session]}])
                self.assertIn("no name", refusal)

    def test_a_start_instant_parse_throws_on_is_refused(self):
        for start in ("2026-10-23 17:30:00", "", "2026-10-23T17:30:00", "tomorrow", "20261023T173000Z",
                      " 2026-10-23T17:30:00Z", "2026-13-02T00:00:00Z", "2026-02-30T00:00:00Z",
                      "2026-10-23T25:00:00Z", "2026-10-23T17:60:00Z", 20261023):
            with self.subTest(start=start):
                session = {"name": "RACE", "start": start}
                refusal = self.refused([{"round": 1, "name": "Example Grand Prix", "sessions": [session]}])
                self.assertIn("session 1", refusal)

    def test_the_refusal_names_the_entry_it_would_drop(self):
        calendar = [GOOD[0], {"round": 2, "name": "Second Grand Prix",
                              "sessions": [{"name": "FP1", "start": "2026-10-30T17:30:00Z"},
                                           {"name": "RACE", "start": "2026-11-01 19:00"}]}]
        refusal = self.refused(calendar)
        self.assertIn("race 2", refusal)
        self.assertIn("session 2", refusal)
        self.assertIn(repr("RACE"), refusal)

    def test_the_rule_is_the_one_config_race_calendar_reads(self):
        # Read out of the launcher's Java, so the refusal cannot drift from the reader it stands for.
        source = CONFIG_JAVA.read_text(encoding="utf-8")
        start = source.index("private static List<RaceWeekend.Race> raceCalendar(")
        end = source.index("private static void syncThemeChoices(", start)
        body = source[start:end]
        for line in ('JSONObject r = list.optJSONObject(i);',
                     'JSONArray sessions = r == null ? null : r.optJSONArray("sessions");',
                     'if (sessions == null) continue;',
                     'JSONObject s = sessions.optJSONObject(j);',
                     'if (s == null) continue;',
                     'String name = s.optString("name", "").trim();',
                     'if (!name.isEmpty()) parsed.add(new RaceWeekend.Session(name, '
                     'java.time.Instant.parse(s.optString("start", ""))));',
                     'if (!parsed.isEmpty()) races.add('):
            with self.subTest(line=line):
                self.assertIn(line, body)
        self.assertIsNone(manage.race_calendar_problem(GOOD))
        self.assertIsNotNone(manage.race_calendar_problem([{"round": 1}]))

    def test_every_shipped_config_stays_writable(self):
        files = sorted(ROOT.glob("themes/*/config.json")) + sorted(ROOT.glob("examples/*/config.json")) \
            + sorted(ROOT.glob("examples/*/theme/config.json"))
        read = carrying = 0
        for path in files:
            try:
                config = json.loads(path.read_text(encoding="utf-8-sig"))
            except ValueError:
                continue
            if not isinstance(config, dict):
                continue
            read += 1
            if "race_calendar" not in config:
                continue
            carrying += 1
            with self.subTest(path=str(path)):
                self.assertIsNone(manage.race_calendar_problem(config["race_calendar"]))
        self.assertGreaterEqual(read, 100, "the walk stopped reading the checkout's config.json files")
        self.assertGreaterEqual(carrying, 0)


if __name__ == "__main__":
    unittest.main()
