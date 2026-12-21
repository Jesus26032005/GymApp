import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from publish_release import build_row, parse_notes, version_code

SHA = "c" * 64
URL = "https://github.com/o/r/releases/download/v1.2.3/gymapp-1.2.3.apk"


class PublishReleaseTest(unittest.TestCase):
    def test_version_code_matches_gradle(self):
        self.assertEqual(version_code("0.0.1"), 1)
        self.assertEqual(version_code("0.1.0"), 100)
        self.assertEqual(version_code("1.2.3"), 10203)
        for bad in ["1.2", "v1.2.3", "1.2.3-beta1", "1.100.0", "1.0.100"]:
            with self.assertRaises(ValueError, msg=bad):
                version_code(bad)

    def test_mandatory_mark_is_detected_and_removed(self):
        text, mandatory = parse_notes("Arreglos de sincronización\n[Obligatoria]\n• Otra cosa\n")
        self.assertTrue(mandatory)
        self.assertEqual(text, "Arreglos de sincronización\n• Otra cosa")
        self.assertEqual(parse_notes("Solo novedades"), ("Solo novedades", False))

    def test_minimum_supported_is_kept_unless_mandatory(self):
        self.assertEqual(build_row("1.2.3", URL, SHA, "x", False, 100)["min_supported_code"], 100)
        self.assertEqual(build_row("1.2.3", URL, SHA, "x", False, None)["min_supported_code"], 1)
        self.assertEqual(build_row("1.2.3", URL, SHA, "x", True, 100)["min_supported_code"], 10203)
        self.assertIsNone(build_row("1.2.3", URL, SHA, "", False, None)["changelog_es"])

    def test_rejects_http_and_bad_hashes(self):
        with self.assertRaises(ValueError):
            build_row("1.2.3", "http://x/a.apk", SHA, "", False, None)
        with self.assertRaises(ValueError):
            build_row("1.2.3", URL, SHA.upper(), "", False, None)


if __name__ == "__main__":
    unittest.main()
