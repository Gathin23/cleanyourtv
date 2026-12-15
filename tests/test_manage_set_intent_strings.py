"""`tools/manage.py set` refuses an intent action or component the launcher cannot resolve.

Four string keys in themes/README.md's Keys table are names the launcher builds an Intent out of rather than
text it displays or a package it hands to PackageManager: `live_tv_action` (the action liveTvIntent() sends to
`live_tv_package`), `source_panel_service` (the component openSourcePanel() sets), `source_panel_action` (that
intent's action) and `input_action` (an action, or a component the Inputs row starts instead):

    // MainActivity.liveTvIntent()
    Intent byAction = new Intent(liveTvAction).setPackage(liveTvPkg);
    return getPackageManager().resolveActivity(byAction, 0) != null ? byAction : null;

    // MainActivity.openSourcePanel()
    Intent i = new Intent(action);
    ComponentName c = ComponentName.unflattenFromString(service);
    if (c != null) i.setComponent(c);

    // MainActivity.inputActionIntent()
    ComponentName component = InputSources.isComponent(inputAction)
            ? ComponentName.unflattenFromString(inputAction) : null;
    return component != null ? new Intent().setComponent(component) : new Intent(inputAction);

The table gives all four the plain `string` type, so value_as() only checked that the value is text. `new
Intent(text)` carries the whole string as the action, so a component written into `live_tv_action` (or
`source_panel_action`, or an `input_action` without a slash), a display name like "TCL TV" or a bare word
resolved to nothing - liveTvIntent() answered null and the Live TV row left the Inputs menu, and
openSourcePanel()/openInput() fell back while `set` said the key was written and pushed. And
ComponentName.unflattenFromString() answers null for a component with no package before its '/' or no class
after it, so `source_panel_service` set to a bare package name was dropped from the intent without a word.

The rules come from the launcher rather than a second copy in the tool: an intent action is the dotted name
app_key_target_problem() already requires of an `action:` target, and a component is `package/.Activity` or
`package/full.Class`, which the tests below pin against the Java lines that read both.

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

MAIN_ACTIVITY = ROOT / "launcher/app/src/main/java/com/gathin/tvhome/MainActivity.java"
INPUT_SOURCES = ROOT / "launcher/app/src/main/java/com/gathin/tvhome/InputSources.java"

# The actions the shipped configs and the Keys table's own examples carry.
GOOD_ACTIONS = [
    "android.intent.action.MAIN",
    "android.intent.action.VIEW",
    "android.mtk.intent.action.ACTION_REQUEST_TOP_RESUME",
    "com.xgimi.action.hdmiPlayer",
    "com.xiaomi.mitv.tvplayer.EXTSRC_PLAY",
    "com.hisense.tv.start_inputs",
    "com.tcl.insrc.SHOW_WINDOW",
    "com.toptech.tv.action.INPUT_ACTIVITY",
    "com.coocaa.intent.action.CONTROL_CENTER",
]
# The components the shipped configs and notes carry, with and without the `.Activity` shorthand.
GOOD_COMPONENTS = [
    "com.cvte.tv.globalui/.InputSourceActivity",
    "com.hisense.tv.inputs/com.hisense.tv.InputsUIService",
    "com.sdt.app.skysettings/.entry.activity.QuickSourceActivity",
    "com.xiaomi.mitv.tvplayer/.ExternalSourceActivity",
    "com.foo/com.foo.Outer$Inner",
]
ACTION_KEYS = ("live_tv_action", "source_panel_action")
ALL_KEYS = ("live_tv_action", "source_panel_action", "source_panel_service", "input_action")


class SetTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.theme = Path(self.tmp.name) / "my-theme"
        self.theme.mkdir()
        self.config = self.theme / "config.json"
        # cmd_set ends by pushing the theme with tools/theme.sh; the tests stop before the TV.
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

    def refused(self, key, value, *words):
        self.push.reset_mock()
        refusal = self.set_key(key, value)
        self.assertIsNotNone(refusal, f"{key} {value!r} was written")
        for word in words:
            self.assertIn(word, refusal)
        self.assertIn("Nothing was written or pushed.", refusal)
        self.push.assert_not_called()
        return refusal


class ActionValuesTest(SetTest):
    def test_takes_the_actions_the_shipped_configs_carry(self):
        for key in ACTION_KEYS:
            for value in GOOD_ACTIONS:
                with self.subTest(key=key, value=value):
                    self.config.unlink(missing_ok=True)
                    self.assertIsNone(self.set_key(key, value))
                    self.assertEqual(value, self.written()[key])

    def test_keeps_the_empty_value(self):
        # Empty is the built-in default for all four keys: no action, no component.
        for key in ALL_KEYS:
            for value in ("", '""'):
                with self.subTest(key=key, value=value):
                    self.config.unlink(missing_ok=True)
                    self.assertIsNone(self.set_key(key, value))
                    self.assertEqual("", self.written()[key])

    def test_refuses_a_component_in_an_action_key(self):
        # A component belongs in source_panel_service / input_action; `new Intent(text)` would carry this whole
        # string as the action and no activity answers it.
        for key in ACTION_KEYS:
            with self.subTest(key=key):
                self.config.unlink(missing_ok=True)
                self.refused(key, "com.hisense.tv.inputs/.Panel", "component, not an intent action",
                             "new Intent(text)")
                self.assertIsNone(self.written())

    def test_refuses_a_word_or_display_name_in_an_action_key(self):
        for key in ACTION_KEYS:
            for value in ("TCL TV", "MainActivity", "Hisense Inputs", "youtube"):
                with self.subTest(key=key, value=value):
                    self.config.unlink(missing_ok=True)
                    self.refused(key, value, "not an intent action", "dotted name")
                    self.assertIsNone(self.written())

    def test_a_padded_action_is_judged_as_the_launcher_trims_it(self):
        # Config.string() trims with java.lang.String.trim(), which removes only characters up to U+0020.
        self.assertIsNone(self.set_key("live_tv_action", "  android.intent.action.MAIN  "))
        self.assertEqual("  android.intent.action.MAIN  ", self.written()["live_tv_action"])
        self.config.unlink()
        self.refused("live_tv_action", "android.intent.action.MAIN\u00a0", "not an intent action")


class ComponentValuesTest(SetTest):
    def test_takes_the_components_the_shipped_configs_carry(self):
        for value in GOOD_COMPONENTS:
            with self.subTest(value=value):
                self.config.unlink(missing_ok=True)
                self.assertIsNone(self.set_key("source_panel_service", value))
                self.assertEqual(value, self.written()["source_panel_service"])

    def test_refuses_a_service_with_no_slash(self):
        # A bare package name is the shape a reader copies from live_tv_package; unflattenFromString() answers
        # null for it, so the component is dropped from the intent the panel opens with.
        for value in ("com.hisense.tv.inputs", "Hisense Inputs", "QuickSourceActivity"):
            with self.subTest(value=value):
                self.config.unlink(missing_ok=True)
                self.refused("source_panel_service", value, "has no '/'", "ComponentName.unflattenFromString()",
                             "leaves the component out")
                self.assertIsNone(self.written())

    def test_refuses_a_component_with_an_empty_half(self):
        for value in ("com.hisense.tv.inputs/", "/.Panel", "com.hisense.tv.inputs/.", " / .Panel"):
            with self.subTest(value=value):
                self.config.unlink(missing_ok=True)
                self.refused("source_panel_service", value, "Nothing was written or pushed.")
                self.assertIsNone(self.written())

    def test_refuses_a_component_with_a_second_slash(self):
        self.refused("source_panel_service", "com.hisense.tv.inputs/.Panel/extra", "second '/'",
                     "package/.Activity")
        self.assertIsNone(self.written())

    def test_refuses_a_package_half_that_is_not_a_package_name(self):
        for value in ("Hisense Inputs/.Panel", "com.hisense.tv.inputs /com.hisense.tv.InputsUIService"):
            with self.subTest(value=value):
                self.config.unlink(missing_ok=True)
                self.refused("source_panel_service", value, "Nothing was written or pushed.")
                self.assertIsNone(self.written())

    def test_refuses_a_class_half_with_no_dot(self):
        # `.Activity` is expanded with the package; a bare `Panel` would be a class in no package, which no
        # Android activity is.
        self.refused("source_panel_service", "com.hisense.tv.inputs/Panel", "not a class name", ".Activity")


class InputActionTest(SetTest):
    def test_takes_both_forms_the_keys_row_names(self):
        for value in GOOD_ACTIONS + GOOD_COMPONENTS:
            with self.subTest(value=value):
                self.config.unlink(missing_ok=True)
                self.assertIsNone(self.set_key("input_action", value))
                self.assertEqual(value, self.written()["input_action"])

    def test_refuses_a_word(self):
        self.refused("input_action", "HDMI", "not an intent action")
        self.assertIsNone(self.written())

    def test_refuses_a_component_shape_the_launcher_would_read_as_an_action(self):
        # InputSources.isComponent() needs exactly one slash with text on both sides; anything else goes to
        # new Intent(text) as an action string.
        for value in ("com.tcl.tvinput/.hw.HdmiInputService/HW5", "com.xiaomi.mitv.tvplayer/.ExternalSourceActivity/extra",
                      "com.xiaomi.mitv.tvplayer/", "/.ExternalSourceActivity"):
            with self.subTest(value=value):
                self.config.unlink(missing_ok=True)
                self.refused("input_action", value, "Nothing was written or pushed.")
                self.assertIsNone(self.written())


class ShippedConfigValuesTest(SetTest):
    """Every value the tree ships for these four keys is one the new rules accept."""

    def test_every_shipped_value_is_accepted(self):
        seen = 0
        for pattern in ("examples/*/config.json", "examples/*/theme/config.json", "themes/*/config.json"):
            for path in sorted(ROOT.glob(pattern)):
                data = json.loads(path.read_text(encoding="utf-8"))
                for key in ALL_KEYS:
                    if key not in data:
                        continue
                    with self.subTest(path=str(path), key=key):
                        seen += 1
                        self.config.unlink(missing_ok=True)
                        self.assertIsNone(self.set_key(key, data[key]),
                                          f"{path} ships {key}={data[key]!r}, which set now refuses")
                        self.assertEqual(data[key], self.written()[key])
        self.assertGreaterEqual(seen, 14, "the shipped configs' values for these keys were read")


class ReadersTest(unittest.TestCase):
    """The rules read the launcher's own lines, and the Keys table says what set refuses."""

    def test_the_java_lines_the_rules_copy_are_there(self):
        main = MAIN_ACTIVITY.read_text(encoding="utf-8")
        for line in (
            "Intent byAction = new Intent(liveTvAction).setPackage(liveTvPkg);",
            "return getPackageManager().resolveActivity(byAction, 0) != null ? byAction : null;",
            "Intent i = new Intent(action);",
            "ComponentName c = ComponentName.unflattenFromString(service);",
            "if (c != null) i.setComponent(c);",
            "ComponentName component = InputSources.isComponent(inputAction)",
            "ComponentName.unflattenFromString(inputAction) : null;",
            "return component != null ? new Intent().setComponent(component) : new Intent(inputAction);",
        ):
            with self.subTest(line=line):
                self.assertIn(line, main)
        sources = INPUT_SOURCES.read_text(encoding="utf-8")
        self.assertIn("int slash = inputAction.indexOf('/');", sources)
        self.assertIn("return slash > 0 && slash < inputAction.length() - 1 && "
                      "inputAction.indexOf('/', slash + 1) < 0;", sources)

    def test_the_intent_keys_are_strings_and_their_rows_say_what_set_refuses(self):
        self.assertEqual(set(ALL_KEYS), set(manage.INTENT_KEYS))
        for key in ALL_KEYS:
            item = manage.find(key)
            with self.subTest(key=key):
                self.assertEqual("string", manage.declared_kind(item))
                self.assertIn("manage.py", item["what"])
                self.assertIn("refuses", item["what"])


if __name__ == "__main__":
    unittest.main()
