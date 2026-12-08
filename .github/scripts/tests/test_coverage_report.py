import importlib.util
import json
import tempfile
import unittest
from pathlib import Path

SCRIPTS = Path(__file__).resolve().parent.parent
spec = importlib.util.spec_from_file_location("coverage_report", SCRIPTS / "coverage-report.py")
coverage_report = importlib.util.module_from_spec(spec)
spec.loader.exec_module(coverage_report)


class CoverageReportTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = Path(self.tmp.name)

    def tearDown(self):
        self.tmp.cleanup()

    def write(self, relative, text):
        path = self.root / relative
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text)
        return path

    def test_swift_skips_ui_files_and_lists_files_below_100(self):
        self.write("Sources/Ventus/Model.swift", "import Foundation\n")
        self.write("Sources/Ventus/Full.swift", "import Foundation\n")
        self.write("Sources/Ventus/View.swift", "import SwiftUI\n")
        files = [
            {"filename": f"{self.root}/Sources/Ventus/Model.swift", "summary": {"lines": {"covered": 1, "count": 4}}},
            {"filename": f"{self.root}/Sources/Ventus/Full.swift", "summary": {"lines": {"covered": 2, "count": 2}}},
            {"filename": f"{self.root}/Sources/Ventus/View.swift", "summary": {"lines": {"covered": 0, "count": 9}}},
            {"filename": f"{self.root}/.build/checkouts/Dep/Sources/X.swift", "summary": {"lines": {"covered": 0, "count": 5}}},
        ]
        report = self.write("cov.json", json.dumps({"data": [{"files": files}]}))
        rows = coverage_report.swift_rows(report, self.root)
        self.assertEqual(sorted(r[0] for r in rows), ["Sources/Ventus/Full.swift", "Sources/Ventus/Model.swift"])
        text = coverage_report.build(rows, None)
        self.assertIn("**50.0%** of 6 lines covered in 2 files; 1 below 100%", text)
        self.assertIn("| 25.0% | 1/4 | `Sources/Ventus/Model.swift` |", text)
        self.assertNotIn("Full.swift", text)
        self.assertNotIn("### Android", text)

    def test_kotlin_skips_compose_files(self):
        base = "Android/core/src/main/java/org/example"
        self.write(f"{base}/Logic.kt", "package org.example\n")
        self.write(f"{base}/Screen.kt", "import androidx.compose.runtime.Composable\n@Composable fun A() {}\n")
        report = self.write("report.xml", """<report name="x">
<package name="org/example">
<sourcefile name="Logic.kt"><counter type="LINE" missed="3" covered="1"/></sourcefile>
<sourcefile name="Screen.kt"><counter type="LINE" missed="5" covered="0"/></sourcefile>
</package></report>""")
        rows = coverage_report.kotlin_rows(report, self.root)
        self.assertEqual(rows, [(f"{base}/Logic.kt", 1, 4)])
        self.assertIn("### Android", coverage_report.build(None, rows))

    def test_empty_files_count_as_covered(self):
        self.assertEqual(coverage_report.percent(0, 0), 100.0)


if __name__ == "__main__":
    unittest.main()
