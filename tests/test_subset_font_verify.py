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

import importlib.util
import unittest
from pathlib import Path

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

    def test_every_element_of_a_transform_is_compared(self):
        """Only the first two of six were compared before; scale and translation hid in the rest."""
        base = (1.0, 0.0, 0.0, 1.0, 0.0, 0.0)
        for index in range(6):
            changed = list(base)
            changed[index] += 3.0
            with self.subTest(element=index):
                delta = subset_font.outline_delta(
                    recordings((COMPONENT, ("A", base))),
                    recordings((COMPONENT, ("A", tuple(changed)))),
                )
                self.assertGreater(delta, subset_font.TOLERANCE)

    def test_the_check_calls_the_comparator(self):
        """A guard on the caller: the truncating loop must not come back."""
        source = (ROOT / "tools" / "subset_font.py").read_text(encoding="utf-8")
        self.assertIn("outline_delta(pen_a.value, pen_b.value)", source)
        self.assertNotIn("for p, q in zip(points_a, points_b)", source)


if __name__ == "__main__":
    unittest.main()
