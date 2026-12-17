"""Verify Android resource coverage and formatting contracts without an emulator."""
from pathlib import Path
import re
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]


class LocaleTests(unittest.TestCase):
    def test_complete_resources_and_format_arguments(self):
        locales = []
        for directory in ("values", "values-cs"):
            elements = ET.parse(ROOT / "android/res" / directory / "strings.xml").getroot()
            values = {item.attrib["name"]: item.text or "" for item in elements}
            self.assertEqual(len(values), len(elements), "Duplicate resource key")
            self.assertTrue(all(values.values()), "Empty translation")
            locales.append(values)
        en, cs = locales
        self.assertEqual(en.keys(), cs.keys())
        for key in en:
            self.assertEqual(re.findall(r"%\d+\$[.\d]*[sdf]", en[key]),
                             re.findall(r"%\d+\$[.\d]*[sdf]", cs[key]), key)
        for file in (ROOT / "android/src").rglob("*.java"):
            source = file.read_text()
            for key in re.findall(r"R\.string\.(\w+)", source):
                self.assertIn(key, en, str(file))
            literals = re.findall(r'"(?:\\.|[^"\\])*"', source)
            for value in literals:
                self.assertFalse(re.search("[áčďéěíňóřšťúůýž]", value, re.I),
                                 f"Hardcoded translated text in {file.name}")


if __name__ == "__main__":
    unittest.main()
