"""tools/subset_font.py: an outline that lost a piece must never compare equal to the original.

`--verify-outlines` exists so a font swap can be proved to move nothing on screen. Its first version
compared two recordings with `zip`, which stops at the shorter side: a glyph that lost its last
contour, or emptied out while keeping its cmap entry and advance width, differed from the original
but produced a worst deviation of zero, and the check said OK. A quadratic point added or removed
inside a contour, a changed `None` sentinel, and a component's glyph name or transform were skipped
by the same loop for the same reason - `isinstance(p, tuple)` was false for them.

@SaviorOneZero reported it on #3156 with a nine-case matrix; this file pins that matrix. The nine
cases below were false passes before the comparator walked every sequence to its own end, and the
controls are the ones that must keep their answers: identical glyphs still match, a half-unit shift
is still inside the tolerance, and a real displacement, a changed operation, a changed argument
count, a changed advance or a missing codepoint still fail.

Run from the repository root: python3 -m unittest discover -s tests -v
"""

import hashlib
import importlib.util
import io
import sys
import unittest
from contextlib import redirect_stderr
from pathlib import Path
from unittest import mock

ROOT = Path(__file__).resolve().parents[1]
spec = importlib.util.spec_from_file_location("cyt_subset_font", ROOT / "tools" / "subset_font.py")
assert spec is not None and spec.loader is not None
subset_font = importlib.util.module_from_spec(spec)
spec.loader.exec_module(subset_font)

INF = float("inf")
MOVE = "moveTo"
LINE = "lineTo"
QUAD = "qCurveTo"
COMPONENT = "addComponent"


def recordings(*ops):
    return list(ops)


class StructuralChangeTest(unittest.TestCase):
    """Each of these compiled to "identical" before, which is the bug."""

    def assertStructurallyDifferent(self, a, b):
        self.assertEqual(subset_font.outline_delta(a, b), INF)
        self.assertEqual(subset_font.outline_delta(b, a), INF)

    def assertFailsTheCheck(self, a, b):
        """A transform element is a coordinate: measured in units, and well past the tolerance."""
        for first, second in ((a, b), (b, a)):
            delta = subset_font.outline_delta(first, second)
            self.assertGreater(delta, subset_font.TOLERANCE, f"{delta} would pass")

    def test_a_lost_contour_is_not_equal(self):
        self.assertStructurallyDifferent(
            recordings((MOVE, ((0, 0),)), (LINE, ((10, 0),))),
            recordings((MOVE, ((0, 0),))),
        )

    def test_an_extra_contour_is_not_equal(self):
        self.assertStructurallyDifferent(
            recordings((MOVE, ((0, 0),))),
            recordings((MOVE, ((0, 0),)), (LINE, ((10, 0),))),
        )

    def test_an_emptied_outline_is_not_equal(self):
        self.assertStructurallyDifferent(recordings(), recordings((MOVE, ((0, 0),))))

    def test_a_lost_quadratic_point_is_not_equal(self):
        # the last point, which is the one `zip` never reached; a point lost in the middle was
        # already caught, because the following point then compared against the wrong one
        self.assertStructurallyDifferent(
            recordings((QUAD, ((0, 0), (5, 5), (10, 0)))),
            recordings((QUAD, ((0, 0), (5, 5)))),
        )

    def test_an_added_quadratic_point_is_not_equal(self):
        self.assertStructurallyDifferent(
            recordings((QUAD, ((0, 0), (5, 5)))),
            recordings((QUAD, ((0, 0), (5, 5), (10, 0)))),
        )

    def test_a_changed_none_sentinel_is_not_equal(self):
        self.assertStructurallyDifferent(
            recordings((QUAD, ((0, 0), None))),
            recordings((QUAD, ((0, 0), (5, 5)))),
        )

    def test_a_changed_component_name_is_not_equal(self):
        self.assertStructurallyDifferent(
            recordings((COMPONENT, ("A", (1, 0, 0, 1, 0, 0)))),
            recordings((COMPONENT, ("B", (1, 0, 0, 1, 0, 0)))),
        )

    def test_a_moved_component_is_not_equal(self):
        self.assertFailsTheCheck(
            recordings((COMPONENT, ("A", (1, 0, 0, 1, 0, 0)))),
            recordings((COMPONENT, ("A", (1, 0, 0, 1, 100, 0)))),
        )

    def test_a_rescaled_component_is_not_equal(self):
        self.assertFailsTheCheck(
            recordings((COMPONENT, ("A", (1, 0, 0, 1, 0, 0)))),
            recordings((COMPONENT, ("A", (2, 0, 0, 1, 0, 0)))),
        )


class ControlTest(unittest.TestCase):
    """The answers that were already right, and have to stay right."""

    def test_identical_outlines_are_zero(self):
        a = recordings((MOVE, ((0, 0),)), (QUAD, ((0, 0), (5, 5), (10, 0))))
        self.assertEqual(subset_font.outline_delta(a, list(a)), 0.0)

    def test_two_empty_outlines_are_zero(self):
        self.assertEqual(subset_font.outline_delta(recordings(), recordings()), 0.0)

    def test_half_a_unit_is_inside_the_tolerance(self):
        delta = subset_font.outline_delta(
            recordings((MOVE, ((0, 0),)), (LINE, ((10.0, 0),))),
            recordings((MOVE, ((0, 0),)), (LINE, ((10.5, 0),))),
        )
        self.assertEqual(delta, 0.5)
        self.assertLessEqual(delta, subset_font.TOLERANCE)

    def test_a_visible_displacement_is_outside_the_tolerance(self):
        delta = subset_font.outline_delta(
            recordings((LINE, ((10.0, 0),))),
            recordings((LINE, ((11.0, 0),))),
        )
        self.assertEqual(delta, 1.0)
        self.assertGreater(delta, subset_font.TOLERANCE)

    def test_a_whole_number_and_a_float_are_the_same_coordinate(self):
        self.assertEqual(
            subset_font.outline_delta(
                recordings((MOVE, ((0, 0),))), recordings((MOVE, ((0.0, 0.0),)))
            ),
            0.0,
        )

    def test_a_changed_operation_is_structural(self):
        self.assertEqual(
            subset_font.outline_delta(
                recordings((MOVE, ((0, 0),))), recordings((LINE, ((0, 0),)))
            ),
            INF,
        )

    def test_a_changed_point_count_inside_one_operation_is_structural(self):
        self.assertEqual(
            subset_font.outline_delta(
                recordings((LINE, ((0, 0),))), recordings((LINE, ((0, 0), (10, 0))))
            ),
            INF,
        )

    def test_every_element_of_a_transform_is_compared_exactly(self):
        """Only the first two of six were compared at all, and the rest were compared as coordinates.

        A quarter of a unit of scale is not a coordinate rounding error: 0.25 on a 400-unit glyph moves
        it 100 units. So a transform is compared exactly, and this is the case that shows why - a 0.25
        step passed when the coefficients were measured against TOLERANCE.
        """
        base = (1.0, 0.0, 0.0, 1.0, 0.0, 0.0)
        for index in range(6):
            changed = list(base)
            changed[index] += 0.25
            with self.subTest(element=index):
                self.assertEqual(
                    subset_font.outline_delta(
                        recordings((COMPONENT, ("A", base))),
                        recordings((COMPONENT, ("A", tuple(changed)))),
                    ),
                    INF,
                )

    def test_the_check_calls_the_comparator(self):
        """A guard on the caller: the truncating loop must not come back."""
        source = (ROOT / "tools" / "subset_font.py").read_text(encoding="utf-8")
        self.assertIn("outline_delta(pen_a.value, pen_b.value)", source)
        self.assertNotIn("for p, q in zip(points_a, points_b)", source)




class WeightSelectionTest(unittest.TestCase):
    """Every declared weight gets verified, not just the two extremes.

    `res/font/outfit*.xml` asks for 200, 300, 400 and 500. Checking only 200 and 500 left 300 and 400
    unexamined, so an outline or advance that moved *only* at one of the skipped weights returned OK.
    """

    def setUp(self):
        import tempfile
        self.dir = tempfile.mkdtemp()
        self._saved = subset_font.FONT_DIR
        subset_font.FONT_DIR = self.dir

    def tearDown(self):
        subset_font.FONT_DIR = self._saved
        import shutil
        shutil.rmtree(self.dir, ignore_errors=True)

    def write_family(self, weights, name="outfit_light"):
        from pathlib import Path as P
        body = "".join(
            f'  <font android:fontStyle="normal" android:fontWeight="{w}" android:font="@font/outfit" />\n'
            for w in weights
        )
        (P(self.dir) / f"{name}.xml").write_text(
            '<font-family xmlns:android="http://schemas.android.com/apk/res/android">\n' + body + "</font-family>\n",
            encoding="utf-8",
        )

    def test_every_declared_weight_is_kept(self):
        self.write_family([200, 300, 400, 500])
        self.assertEqual(subset_font.declared_weight_set(), {200, 300, 400, 500})

    def test_the_range_is_still_the_extremes(self):
        self.write_family([200, 300, 400, 500])
        self.assertEqual(subset_font.declared_weights(), (200, 500))

    def test_several_families_are_unioned(self):
        self.write_family([200, 300], name="outfit_light")
        self.write_family([400, 500], name="outfit_medium")
        self.assertEqual(subset_font.declared_weight_set(), {200, 300, 400, 500})

    def test_a_newly_declared_weight_is_verified_too(self):
        self.write_family([200, 350, 500])
        self.assertEqual(sorted(subset_font.declared_weight_set() | {subset_font.DEFAULT_WEIGHT}),
                         [100, 200, 350, 500])

    def test_no_family_is_refused_rather_than_guessed(self):
        with self.assertRaises(SystemExit):
            subset_font.declared_weight_set()

    def test_the_check_verifies_the_whole_set(self):
        source = (ROOT / "tools" / "subset_font.py").read_text(encoding="utf-8")
        self.assertIn("weights = sorted(declared_weight_set() | {int(DEFAULT_WEIGHT)})", source)


class CommandLineTest(unittest.TestCase):
    """A flag has to do what its own help says: `--verify-outlines` alone rewrote the font instead."""

    FONT = ROOT / "launcher/app/src/main/res/font/outfit.ttf"

    def restore(self, original):
        """Put the tracked font back if a failing run rewrote it."""
        if self.FONT.read_bytes() != original:
            self.FONT.write_bytes(original)

    def test_verify_outlines_alone_is_refused_and_writes_nothing(self):
        # The defect: this printed a rewrite (86,320 -> 85,424 B) and exited 0, and the flag's own help says
        # it compares outlines - a run that reads like a verification pass while replacing a shipped binary.
        original = self.FONT.read_bytes()
        self.addCleanup(self.restore, original)
        stderr = io.StringIO()
        with mock.patch.object(sys, "argv", ["subset_font.py", "--verify-outlines"]), \
                redirect_stderr(stderr):
            with self.assertRaises(SystemExit) as caught:
                subset_font.main()
        self.assertEqual(caught.exception.code, 2, stderr.getvalue())
        self.assertIn("needs --check", stderr.getvalue())
        self.assertEqual(hashlib.sha256(original).hexdigest(),
                         hashlib.sha256(self.FONT.read_bytes()).hexdigest(),
                         "--verify-outlines may not rewrite the committed font")

    def test_from_with_check_is_refused_and_writes_nothing(self):
        # The defect: `--check --from /nonexistent.ttf` printed the same OK and exit 0 as `--check`,
        # because check() only ever reads the pinned original. A face named on the command line was
        # dropped without a word; a typo in its path could not be seen at all.
        original = self.FONT.read_bytes()
        self.addCleanup(self.restore, original)
        stderr = io.StringIO()
        with mock.patch.object(sys, "argv",
                               ["subset_font.py", "--check", "--from", "/nonexistent.ttf"]), \
                redirect_stderr(stderr):
            with self.assertRaises(SystemExit) as caught:
                subset_font.main()
        self.assertEqual(caught.exception.code, 2, stderr.getvalue())
        self.assertIn("--from", stderr.getvalue())
        self.assertIn("/nonexistent.ttf", stderr.getvalue())
        self.assertIn("outfit-original.ttf", stderr.getvalue())
        self.assertEqual(hashlib.sha256(original).hexdigest(),
                         hashlib.sha256(self.FONT.read_bytes()).hexdigest(),
                         "--check may not rewrite the committed font")


if __name__ == "__main__":
    unittest.main()
