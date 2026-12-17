"""`tools/manage.py set` refuses a package name the launcher could never find an app for.

Four string keys in themes/README.md's Keys table name an installed package: `live_tv_package` (the Live TV
app), `vpn_app` (the app the network pill opens), `game_day` (the add-on that publishes the games) and
`stock_home_redirect` (the stock launcher sent back Home). The table gives all four the plain `string` type,
so value_as() only checks that the value is text, and the launcher then hands the name to PackageManager:

    // Config.java
    private static String string(JSONObject o, String key, String fallback) {
        Object v = o.opt(key);
        return v instanceof String ? ((String) v).trim() : fallback;
    }

    // MainActivity.liveTvIntent()
    Intent i = getPackageManager().getLeanbackLaunchIntentForPackage(liveTvPkg);

    // MainActivity.vpnAppIntent()
    Intent i = getPackageManager().getLeanbackLaunchIntentForPackage(vpnApp);
    return i != null ? i : getPackageManager().getLaunchIntentForPackage(vpnApp);

    // GameDay.create()
    ApplicationInfo info = pm.getApplicationInfo(pkg.trim(), PackageManager.GET_META_DATA);

    // HomeKeyService
    Intent home = new Intent(Intent.ACTION_MAIN).addCategory(category).setPackage(config.stockHomeRedirect);

A value that is not a package name - an app's display name like `NordVPN`, a component with its class in it, or a
name with a space - matches no package: the lookup answers null or throws NameNotFoundException, which is caught,
and the Live TV row, the pill, the games panel or the redirect does nothing while set reports the key as written
and the theme as pushed. Nothing on the TV says which key went missing.

Measured on 30b33f18 before this refusal existed, with a theme folder of its own:

    manage.py set vpn_app NordVPN --theme <folder>
    vpn_app = "NordVPN" in <folder>/config.json
    # MainActivity.vpnAppIntent() asks PackageManager for a package called "NordVPN": null, opens Wi-Fi settings

The empty string is the documented off for all four and is kept; ASCII padding is trimmed as Config.string()
trims it; padding with a no-break space is refused, since Java's trim() keeps that character and the lookup
would look up "com.nordvpn.android\u00a0".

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

JAVA = ROOT / "launcher" / "app" / "src" / "main" / "java" / "com" / "gathin" / "tvhome"
NBSP = "\u00a0"

# The four keys that name an installed package, and the value each is documented with.
GOOD = {
    "live_tv_package": ("", "com.google.android.tv", "com.mediatek.tv.oneworld.tvcenter"),
    "vpn_app": ("", "com.nordvpn.android"),
    "game_day": ("", "io.github.justinnewman.gameday"),
    "stock_home_redirect": ("", "com.google.android.apps.tv.launcherx", "com.google.android.tvlauncher"),
}

# Values that are not a package name: display names, a component, a path, spaces, an empty segment.
BAD = ("NordVPN", "Google TV", "Live TV", "com.nordvpn.android/.MainActivity", "com/nordvpn/android",
       "com..nordvpn", ".com.nordvpn", "com.nordvpn.", "nordvpn", "42.nordvpn.android",
       "com.nordvpn.android" + NBSP, "com.nordvpn.android extra", "com.nordvpn.android\u200b")


class ThemeSetCase(unittest.TestCase):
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


class PackageNameKeyTest(ThemeSetCase):

    def test_the_four_keys_are_the_ones_that_name_a_package(self):
        self.assertEqual(manage.PACKAGE_NAME_KEYS,
                         ("live_tv_package", "vpn_app", "game_day", "stock_home_redirect"))
        for key in manage.PACKAGE_NAME_KEYS:
            with self.subTest(key=key):
                item = manage.find(key)
                self.assertIsNotNone(item, f"{key} is not a switch the Keys table lists")
                self.assertEqual(item["type"], "string")

    def test_a_value_that_is_not_a_package_name_refuses_the_whole_edit(self):
        for key in GOOD:
            for value in BAD:
                with self.subTest(key=key, value=value):
                    self.config.unlink(missing_ok=True)
                    self.push.reset_mock()
                    refusal = self.set_key(key, value)
                    self.assertIsNotNone(refusal, f"{key} took {value!r}, which names no package")
                    self.assertIn(key, refusal)
                    self.assertIn("package", refusal)
                    self.assertIn("Nothing was written or pushed", refusal)
                    self.assertIsNone(self.written(), "a refused value must not touch the theme")
                    self.push.assert_not_called()

    def test_the_refusal_quotes_the_value_and_names_the_shape(self):
        refusal = self.set_key("vpn_app", "NordVPN")
        for part in ("vpn_app", "'NordVPN'", "package name", "com.nordvpn.android"):
            with self.subTest(part=part):
                self.assertIn(part, refusal)

    def test_a_refusal_keeps_the_config_the_owner_had(self):
        self.config.write_text('{\n  "columns": 6\n}\n', encoding="utf-8")
        refusal = self.set_key("live_tv_package", "Google TV")
        self.assertIsNotNone(refusal)
        self.assertEqual(self.written(), {"columns": 6})

    def test_the_package_names_the_keys_take_are_written_as_typed(self):
        for key, values in GOOD.items():
            for value in values:
                with self.subTest(key=key, value=value):
                    self.config.unlink(missing_ok=True)
                    self.assertIsNone(self.set_key(key, value), f"{key} took {value!r}, a package name")
                    self.assertEqual(self.written(), {key: value})

    def test_ascii_padding_is_trimmed_as_the_launcher_trims_it(self):
        self.assertIsNone(self.set_key("vpn_app", "  com.nordvpn.android  "))
        self.assertEqual(self.written(), {"vpn_app": "  com.nordvpn.android  "})

    def test_a_quoted_json_string_is_decoded_and_checked(self):
        self.assertIsNone(self.set_key("vpn_app", '"com.nordvpn.android"'))
        self.assertEqual(self.written(), {"vpn_app": "com.nordvpn.android"})
        self.config.unlink()
        self.assertIsNotNone(self.set_key("vpn_app", '"NordVPN"'))

    def test_the_other_string_keys_still_take_their_own_text(self):
        # live_tv_action and input_action are intent actions and a component; live_tv_input_id a tuner id or URI.
        for key, value in (("greeting_name", "Mr. Trịnh"), ("live_tv_action", "android.intent.action.VIEW"),
                           ("input_action", "com.xgimi.action.hdmiPlayer"),
                           ("live_tv_input_id", "content://android.media.tv/channel"),
                           ("source_panel_service", "com.tcl.settings/.ShowWindowService")):
            with self.subTest(key=key):
                self.config.unlink(missing_ok=True)
                self.assertIsNone(self.set_key(key, value), f"{key} is not a package-name key")
                self.assertEqual(self.written(), {key: value})

    def test_every_shipped_value_is_a_package_name(self):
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
            for key in manage.PACKAGE_NAME_KEYS:
                if key not in config:
                    continue
                carrying += 1
                with self.subTest(path=str(path), key=key):
                    self.assertIsNone(manage.package_name_problem(config[key]))
        self.assertGreaterEqual(read, 100, "the walk stopped reading the checkout's config.json files")
        self.assertGreaterEqual(carrying, 100, "the walk found no shipped package-name key")


class LauncherReaderTest(unittest.TestCase):
    """The reader behind each key, read out of the launcher's Java, so the rule cannot drift from it."""

    def test_live_tv_package_is_looked_up_as_a_package(self):
        source = (JAVA / "MainActivity.java").read_text(encoding="utf-8")
        self.assertIn("getLeanbackLaunchIntentForPackage(liveTvPkg)", source)
        self.assertIn("new Intent(liveTvAction).setPackage(liveTvPkg)", source)

    def test_vpn_app_is_looked_up_as_a_package(self):
        source = (JAVA / "MainActivity.java").read_text(encoding="utf-8")
        self.assertIn("getLeanbackLaunchIntentForPackage(vpnApp)", source)
        self.assertIn("getLaunchIntentForPackage(vpnApp)", source)

    def test_game_day_is_looked_up_as_a_package(self):
        source = (JAVA / "GameDay.java").read_text(encoding="utf-8")
        self.assertIn("pm.getApplicationInfo(pkg.trim(), PackageManager.GET_META_DATA)", source)
        self.assertIn("catch (PackageManager.NameNotFoundException e)", source)

    def test_stock_home_redirect_is_looked_up_as_a_package(self):
        source = (JAVA / "HomeKeyService.java").read_text(encoding="utf-8")
        self.assertIn("stockHomePackage = config.stockHomeRedirect;", source)
        self.assertIn(".setPackage(config.stockHomeRedirect);", source)

    def test_config_trims_every_string_with_javas_trim(self):
        source = (JAVA / "Config.java").read_text(encoding="utf-8")
        self.assertIn('return v instanceof String ? ((String) v).trim() : fallback;', source)
        for key in ("live_tv_package", "vpn_app", "game_day", "stock_home_redirect"):
            with self.subTest(key=key):
                self.assertRegex(source, rf'string\(json, "{key}", [A-Za-z]+\)')


if __name__ == "__main__":
    unittest.main()
