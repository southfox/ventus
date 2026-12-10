import importlib.util
import tempfile
import unittest
from pathlib import Path

SCRIPT = Path(__file__).resolve().parent.parent / "build-dev.py"
spec = importlib.util.spec_from_file_location("build_dev", SCRIPT)
build_dev = importlib.util.module_from_spec(spec)
spec.loader.exec_module(build_dev)


class BuildDevTests(unittest.TestCase):
    def test_the_real_site_builds_as_a_development_copy(self):
        with tempfile.TemporaryDirectory() as folder:
            output = build_dev.build(output=Path(folder) / "dev-public")
            pages = list(output.rglob("*.html"))
            self.assertTrue(pages)
            for page in pages:
                self.assertEqual(page.read_text().count('class="dev-banner"'), 1, page)
            self.assertFalse((output / ".well-known").exists())
            self.assertEqual((output / "robots.txt").read_text(), "User-agent: *\nDisallow: /\n")
            self.assertIn(".dev-banner", (output / "styles.css").read_text())
            self.assertNotIn("dev-banner", (build_dev.PUBLIC / "index.html").read_text())


if __name__ == "__main__":
    unittest.main()
