"""--frame-time: a TV that never logs injected keys. No TV or network is used."""
import unittest
from unittest import mock

from tools import bench


COMPONENT = "com.gathin.tvhome/.MainActivity"
PACKAGE = "com.gathin.tvhome"
OTHER = "com.android.tv.settings/.MainSettings"
HEADER = "Flags,IntendedVsync,SyncQueued,FrameCompleted"


def row(intended_ms, completed_ms):
    return f"0,{intended_ms * 1_000_000},0,{completed_ms * 1_000_000},"


def dump(*rows):
    return ("Uptime: 3000 Realtime: 3000\nTotal frames rendered: 3\nJanky frames: 1\n---PROFILEDATA---\n"
            + HEADER + ",\n" + "\n".join(rows) + "\n---PROFILEDATA---\n")


class FrameTimeTest(unittest.TestCase):
    def key(self, stats, **kwargs):
        answers = {f"dumpsys gfxinfo {PACKAGE} reset": "Uptime: 1000 Realtime: 1000\n",
                   "input keyevent 22": "", f"dumpsys gfxinfo {PACKAGE} framestats": stats,
                   "logcat -d -b main -t 2000 | grep injectKeyEvent": ""}
        tv = mock.Mock()
        tv.package_of.return_value = PACKAGE
        tv.home_component.return_value = COMPONENT
        tv.shell.side_effect = lambda command, *, retry=False: answers[command]
        with mock.patch.object(bench.time, "sleep"):
            return bench.measure_key(tv, 22, **kwargs)

    def test_a_slow_input_command_is_lost_without_the_flag_and_measured_with_it(self):
        # The key took effect 480 ms after the reset: far more than the 150 ms an answer may take.
        stats = dump(row(1480, 1500), row(1497, 1516), row(1900, 1920))
        self.assertIsNone(self.key(stats))
        self.assertEqual(self.key(stats, frame_time=True), (20.0, 36.0, 3, 1))

    def test_no_frame_after_the_key_is_not_measured(self):
        self.assertIsNone(self.key(dump(row(500, 520)), frame_time=True))

    def test_return_to_home_uses_am_start(self):
        commands = []

        def shell(command, *, retry=False):
            commands.append(command)
            return "Status: ok\n   TotalTime: 63\n" if "category.HOME" in command else ""

        tv = mock.Mock()
        tv._other_app = OTHER
        tv.shell.side_effect = shell
        with mock.patch.object(bench.time, "sleep"):
            self.assertEqual(bench.return_to_home(tv, COMPONENT, 2, frame_time=True), [63, 63])
        self.assertNotIn("input keyevent 3", commands)


if __name__ == "__main__":
    unittest.main()
