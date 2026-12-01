import importlib.util
import unittest
from pathlib import Path

spec = importlib.util.spec_from_file_location(
    "changed_areas", Path(__file__).resolve().parent.parent / "changed-areas.py"
)
changed_areas = importlib.util.module_from_spec(spec)
spec.loader.exec_module(changed_areas)


class ClassifyTests(unittest.TestCase):
    def test_swift_only(self):
        self.assertEqual(
            changed_areas.classify(["Sources/Ventus/Classes/Model/Forecast.swift"]),
            {"apple": True, "android": False},
        )

    def test_android_only(self):
        self.assertEqual(
            changed_areas.classify(["Android/app/src/main/java/org/forescoop/ventus/MainActivity.kt"]),
            {"apple": False, "android": True},
        )

    def test_both(self):
        self.assertEqual(
            changed_areas.classify(["Android/build.gradle.kts", "App/VentusMacOS/Base.lproj/Main.storyboard"]),
            {"apple": True, "android": True},
        )

    def test_neither_for_ci_docs_and_website(self):
        paths = [
            ".github/workflows/ios-pr.yml",
            ".github/scripts/auto-merge.py",
            "Website/public/index.html",
            "docs/ventus-icon.png",
            "README.md",
            "Android/README.md",
        ]
        self.assertEqual(changed_areas.classify(paths), {"apple": False, "android": True})
        self.assertEqual(changed_areas.classify(paths[:-1]), {"apple": False, "android": False})

    def test_project_files_count_as_apple(self):
        for path in ("App/Ventus.xcodeproj/project.pbxproj", "Package.swift", "Tests/VentusTests/PrecipitationTests.swift", "upload-testflight.swift"):
            self.assertTrue(changed_areas.classify([path])["apple"], path)

    def test_empty(self):
        self.assertEqual(changed_areas.classify([]), {"apple": False, "android": False})


if __name__ == "__main__":
    unittest.main()
