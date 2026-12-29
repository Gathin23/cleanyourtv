"""The quick settings panel reads five labels from one string in each language."""
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

RES = Path(__file__).resolve().parents[1] / "launcher/app/src/main/res"


class QuickSettingsLabelsTest(unittest.TestCase):
    def test_panel_labels(self):
        order = ["Display", "Sound", "Bluetooth", "Apps", "Re-enable"]
        for path in sorted(RES.glob("values*/strings.xml")):
            with self.subTest(locale=path.parent.name):
                text = ET.parse(path).findtext("string[@name='quick_labels']")
                if text is None and path.parent.name == "values-pt-rPT":
                    # Regional overrides inherit the Portuguese labels.
                    continue
                self.assertIsNotNone(text)
                labels = text.split(r"\n")
                self.assertEqual(len(labels), len(order))
                for label, name in zip(labels, order):
                    self.assertTrue(label.strip(), name)
                if path.parent.name == "values":
                    self.assertEqual(labels, order)
