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
            changed_areas.classify(["Sources/VentusProviders/VentusProviders.swift"]),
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


class PlatformTests(unittest.TestCase):
    def platforms(self, *paths):
        return changed_areas.apple_platforms(list(paths))

    def test_shared_code_builds_everything(self):
        self.assertEqual(self.platforms("Sources/VentusProviders/VentusProviders.swift"), changed_areas.ALL)
        self.assertEqual(self.platforms("App/Ventus.xcodeproj/project.pbxproj"), changed_areas.ALL)
        self.assertEqual(self.platforms("App/project.yml"), changed_areas.ALL)
        self.assertEqual(self.platforms("App/xcodegen/common.yml"), changed_areas.ALL)
        self.assertEqual(self.platforms("App/Scripts/generate-projects.sh"), changed_areas.ALL)
        self.assertEqual(self.platforms("Package.resolved"), changed_areas.ALL)

    def test_platform_folders_build_only_their_platform(self):
        self.assertEqual(self.platforms("App/VentusMacOS/Info.plist"), {"macOS"})
        self.assertEqual(self.platforms("App/VentusTVOS/Info.plist"), {"tvOS"})
        self.assertEqual(self.platforms("App/VentusVisionOS.entitlements"), {"visionOS"})
        self.assertEqual(self.platforms("App/VentusWatchOnly/Info.plist"), {"watchOS"})
        self.assertEqual(self.platforms("App/Ventus/VisionVentusApp.swift"), {"visionOS"})
        self.assertEqual(self.platforms("App/Ventus/AppDelegate.swift"), {"iOS", "macOS", "tvOS"})

    def test_widgets_build_their_hosts(self):
        self.assertEqual(self.platforms("Sources/VentusWidgets/ForecastWidgetProvider.swift"), {"iOS", "macOS", "watchOS"})
        self.assertEqual(self.platforms("App/VentusWidgets/VentusMacWidgets.entitlements"), {"macOS"})

    def test_ventus_dev_project_builds_nothing(self):
        self.assertEqual(self.platforms("App/VentusDev/VentusDev.xcodeproj/project.pbxproj"), set())
        self.assertEqual(self.platforms("App/VentusDev/project.yml"), set())

    def test_non_app_files_build_nothing(self):
        self.assertEqual(self.platforms("README.md", "Android/app/build.gradle", "Website/public/index.html", ".github/x.yml", "Tests/VentusTests/A.swift"), set())

    def test_matrix_keeps_a_stable_order(self):
        matrix = changed_areas.build_matrix({"watchOS", "iOS"})
        self.assertEqual([entry["platform"] for entry in matrix], ["iOS", "watchOS"])
        self.assertEqual(matrix[0]["scheme"], "VentusIOS")
        self.assertEqual(changed_areas.build_matrix(set()), [])


if __name__ == "__main__":
    unittest.main()


class FilesArgumentTests(unittest.TestCase):
    def run_main(self, paths):
        import os
        import sys
        import tempfile
        with tempfile.TemporaryDirectory() as tmp:
            listing = Path(tmp, "changed.txt")
            listing.write_text("\n".join(paths) + "\n", encoding="utf-8")
            output = Path(tmp, "out")
            argv, env = sys.argv, os.environ.get("GITHUB_OUTPUT")
            sys.argv = ["changed-areas.py", "--files", str(listing)]
            os.environ["GITHUB_OUTPUT"] = str(output)
            try:
                changed_areas.main()
            finally:
                sys.argv = argv
                if env is None:
                    os.environ.pop("GITHUB_OUTPUT")
                else:
                    os.environ["GITHUB_OUTPUT"] = env
            return dict(line.split("=", 1) for line in output.read_text(encoding="utf-8").splitlines())

    def test_android_push_skips_apple(self):
        out = self.run_main(["Android/wear/src/main/java/org/forescoop/ventus/wear/WearSnapshot.kt"])
        self.assertEqual((out["apple"], out["android"]), ("false", "true"))

    def test_swift_push_runs_apple(self):
        out = self.run_main(["Sources/VentusProviders/VentusProviders.swift", ""])
        self.assertEqual(out["apple"], "true")
        self.assertEqual(out["has-builds"], "true")
