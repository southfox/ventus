import importlib.util
import shutil
import tempfile
import unittest
from datetime import date
from pathlib import Path

SCRIPTS = Path(__file__).resolve().parent.parent
spec = importlib.util.spec_from_file_location("stamp_build", SCRIPTS / "stamp-build.py")
stamp_build = importlib.util.module_from_spec(spec)
spec.loader.exec_module(stamp_build)

SHA = "84f0f1a0123456789abcdef0123456789abcdef0"
DAY = date(2026, 12, 10)


class StampBuildTests(unittest.TestCase):
    def test_dates_follow_each_language(self):
        self.assertEqual(stamp_build.formatted(DAY, "en"), "December 10, 2026")
        self.assertEqual(stamp_build.formatted(DAY, "de"), "10. Dezember 2026")
        self.assertEqual(stamp_build.formatted(DAY, "es"), "10 de diciembre de 2026")
        self.assertEqual(stamp_build.formatted(DAY, "fr"), "10 décembre 2026")
        self.assertEqual(stamp_build.formatted(DAY, "pt-BR"), "10 de dezembro de 2026")

    def test_every_about_page_gets_the_commit_and_date(self):
        with tempfile.TemporaryDirectory() as folder:
            public = Path(folder) / "public"
            shutil.copytree(stamp_build.PUBLIC, public, ignore=shutil.ignore_patterns(".well-known"))
            self.assertEqual(stamp_build.main([SHA, DAY.isoformat(), str(public)]), 0)
            pages = sorted(public.glob("**/about/index.html"))
            self.assertEqual(len(pages), 5)
            for page in pages:
                text = page.read_text()
                self.assertIn(f'href="https://github.com/forescoop/ventus/commit/{SHA}">84f0f1a</a>', text)
                self.assertIn('datetime="2026-12-10"', text)
                self.assertNotIn("—</time>", text)
            self.assertIn(">10 de diciembre de 2026</time>", (public / "es/about/index.html").read_text())

    def test_rejects_something_that_isnt_a_commit(self):
        self.assertEqual(stamp_build.main(["main; rm -rf /", DAY.isoformat(), "/nonexistent"]), 1)


if __name__ == "__main__":
    unittest.main()
