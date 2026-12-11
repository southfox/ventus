
import importlib.util
import unittest
from pathlib import Path

SCRIPTS = Path(__file__).resolve().parent.parent
spec = importlib.util.spec_from_file_location("auto_pr", SCRIPTS / "auto-pr.py")
auto_pr = importlib.util.module_from_spec(spec)
spec.loader.exec_module(auto_pr)

TEMPLATE = (SCRIPTS.parent / "pull_request_template.md").read_text(encoding="utf-8")
ISSUE = {
    "title": "macOS: tapping the widget doesn't reopen Ventus",
    "body": "## Problem\nOn macOS, after closing the window, tapping a **widget** does nothing.\n\n## Release notes\nThe widget reopens Ventus on Mac.",
    "labels": [{"name": "macOS"}],
    "type": {"name": "Bug"},
}
FILES = [
    {"filename": "App/Ventus/AppDelegate.swift", "patch": "+    func applicationShouldHandleReopen"},
    {"filename": ".github/scripts/auto-pr.py", "patch": "+import re"},
]
MESSAGES = ["Reopen the window from the widget. #190", "Merge branch 'dev' into 190-macos", "Keep the window after closing"]


class IssueNumberTests(unittest.TestCase):
    def test_branch_prefix_wins(self):
        self.assertEqual(auto_pr.issue_number("190-macos-widget", ["Fix #12"]), 190)
        self.assertEqual(auto_pr.issue_number("144_persist", []), 144)

    def test_falls_back_to_commit_messages(self):
        self.assertEqual(auto_pr.issue_number("graph-work", ["Tidy", "Graph colours #192"]), 192)
        self.assertIsNone(auto_pr.issue_number("graph-work", ["Tidy"]))


class IssueReferenceTests(unittest.TestCase):
    def test_only_fixed_commits_close_issues(self):
        messages = ["#235 Ventus Guide", "Fixed: #276 Wear OS account", "#235 Review fixes", "Merge branch 'dev' into x #9"]
        self.assertEqual(auto_pr.issue_references(235, messages), ([276], [235]))

    def test_every_fixed_ticket_is_listed(self):
        messages = ["Fixed: #106 Wear OS app", "Fixed: #107 Tiles", "fixed #108 TV"]
        self.assertEqual(auto_pr.issue_references(106, messages), ([106, 107, 108], []))

    def test_partial_work_on_several_tickets(self):
        messages = ["#281 Data sources", "#283 Website link", "#284 ventus.ar"]
        fixed, related = auto_pr.issue_references(281, messages)
        self.assertEqual(fixed, [])
        self.assertEqual(related, [281, 283, 284])
        summary = auto_pr.summary_for(281, None, messages, [])
        self.assertIn("Part of #281, #283, #284", summary)
        self.assertNotIn("Fixes", summary)

    def test_fixed_and_partial_together(self):
        summary = auto_pr.summary_for(235, None, ["#235 Guide", "Fixed: #283 Website link"], [])
        self.assertIn("Fixes #283", summary)
        self.assertIn("Part of #235", summary)
        self.assertNotIn("Fixes #235", summary)


class DetectionTests(unittest.TestCase):
    def test_platforms_from_paths_and_labels(self):
        found = auto_pr.platforms_for(["Android/app/x.kt", "App/VentusMacOS/Info.plist", "Website/public/index.html"], ["watchOS"])
        self.assertEqual(found, {"Android", "macOS", "Website", "watchOS"})
        self.assertEqual(auto_pr.platforms_for(["Sources/Ventus/Classes/Model/Forecast.swift"]), auto_pr.APPLE_ALL)
        self.assertIn("Widgets", auto_pr.platforms_for(["Sources/Ventus/Classes/View/Widget/Row.swift"]))
        self.assertEqual(auto_pr.platforms_for([".github/workflows/ios-pr.yml"]), set())

    def test_types_from_issue_and_paths(self):
        self.assertEqual(auto_pr.types_for([".github/x.yml"], "Bug"), {"Bug fix", "Build / release"})
        self.assertEqual(auto_pr.types_for(["Website/a.html"], "Task"), {"Feature", "Website (Firebase Hosting)"})

    def test_checklist_detects_models_entitlements_and_strings(self):
        clean = auto_pr.checklist_for(FILES)
        self.assertTrue(all(clean.values()))
        risky = auto_pr.checklist_for([
            {"filename": "Sources/M.swift", "patch": "+@Model final class Cache {}"},
            {"filename": "App/Ventus_App.entitlements"},
            {"filename": "Android/app/src/main/res/values/strings.xml"},
        ])
        self.assertFalse(any(risky.values()))


class RenderTests(unittest.TestCase):
    def setUp(self):
        self.body = auto_pr.render(TEMPLATE, 190, ISSUE, MESSAGES, FILES)

    def test_fills_summary_type_platforms_and_release_notes(self):
        self.assertIn("Part of #190", self.body)
        self.assertNotIn("Fixes #190", self.body)
        self.assertIn("tapping a widget does nothing", self.body)
        self.assertIn("- Reopen the window from the widget. #190", self.body)
        self.assertNotIn("Merge branch", self.body)
        self.assertIn("- [x] Bug fix", self.body)
        self.assertIn("- [x] Build / release", self.body)
        self.assertIn("- [x] macOS", self.body)
        self.assertIn("- [x] iOS / iPadOS", self.body)
        self.assertIn("- [ ] Android", self.body)
        self.assertIn("The widget reopens Ventus on Mac.", self.body)

    def test_keeps_device_testing_lines_for_me(self):
        self.assertIn("- [ ] Tested on device / simulator:", self.body)
        self.assertIn("<!-- ventus:auto-pr:testing -->", self.body)

    def test_title_follows_the_convention(self):
        self.assertEqual(auto_pr.title_for(190, ISSUE, MESSAGES), "macOS: tapping the widget doesn't reopen Ventus. #190")
        self.assertEqual(auto_pr.title_for(None, None, ["Tidy up\n\nmore"]), "Tidy up")

    def test_refresh_keeps_my_edits_outside_the_markers(self):
        edited = self.body.replace("- [ ] Tested on device / simulator:", "- [x] Tested on device / simulator: iPhone (mine)")
        self.assertNotEqual(edited, self.body)
        refreshed = auto_pr.refresh(edited, 190, ISSUE, MESSAGES + ["Also fix the Dock click"], FILES)
        self.assertIn("Tested on device / simulator: iPhone (mine)", refreshed)
        self.assertIn("- Also fix the Dock click", refreshed)
        self.assertEqual(refreshed.count("<!-- ventus:auto-pr:summary -->"), 1)

    def test_refresh_updates_every_generated_section(self):
        tested = auto_pr.replace_block(self.body, "testing", auto_pr.testing_block({"Script tests": "success"}))
        files = FILES + [{"filename": "Sources/Ventus/Resources/Localizable.xcstrings", "patch": "+x"}]
        issue = dict(ISSUE, body="Short.\n\n## Release notes\nNew notes.", type={"name": "Task"})
        refreshed = auto_pr.refresh(tested, 190, issue, MESSAGES, files)
        self.assertIn("CI results appear here", refreshed)
        self.assertNotIn("CI script tests pass", refreshed)
        self.assertIn("- [ ] New strings localized (none added)", refreshed)
        self.assertIn("New notes.", refreshed)
        self.assertNotIn("The widget reopens Ventus on Mac.", refreshed)
        self.assertIn("- [x] Feature", refreshed)
        self.assertIn("- [x] Widgets", auto_pr.refresh(tested, 190, issue, MESSAGES, files + [{"filename": "Sources/Ventus/Classes/View/Widget/Row.swift"}]))

    def test_refresh_without_markers_changes_nothing(self):
        self.assertEqual(auto_pr.refresh("Hand written", 190, ISSUE, MESSAGES, FILES), "Hand written")


class FakeApi:
    def __init__(self, pulls):
        self.pulls = pulls
        self.patched = None

    def request(self, method, path, data=None):
        if method == "GET" and "/pulls?" in path:
            return self.pulls
        if method == "GET" and "/compare/" in path:
            return {"ahead_by": 1, "commits": [{"commit": {"message": m}} for m in MESSAGES], "files": FILES}
        if method == "GET" and "/issues/" in path:
            return ISSUE
        if method == "PATCH":
            self.patched = data["body"]
            return {}
        raise AssertionError(f"unexpected {method} {path}")


class OpenCommandTests(unittest.TestCase):
    def run_open(self, pulls):
        api = FakeApi(pulls)
        original = auto_pr.helpers
        auto_pr.helpers = lambda: api
        try:
            args = type("Args", (), {"repo": "forescoop/ventus", "branch": "190_widget-reopen", "base": "dev", "head_message": "", "fallback_token": False})
            auto_pr.open_command(args)
        finally:
            auto_pr.helpers = original
        return api

    def test_fills_a_pull_request_opened_from_the_website(self):
        api = self.run_open([{"number": 7, "body": "Reopen the window\n" + TEMPLATE}])
        self.assertIn("<!-- ventus:auto-pr:summary -->", api.patched)
        self.assertIn("Part of #190", api.patched)
        self.assertIn("- [x] macOS", api.patched)

    def test_refreshes_a_generated_pull_request(self):
        body = auto_pr.render(TEMPLATE, 190, ISSUE, MESSAGES[:1], FILES[:1])
        api = self.run_open([{"number": 7, "body": body}])
        self.assertIn("- Keep the window after closing", api.patched)


class TestingBlockTests(unittest.TestCase):
    def test_marks_ci_results(self):
        block = auto_pr.testing_block({
            "Tests / Package tests": "success",
            "Android / Unit tests and lint": "success",
            "Android / Build debug APK": "failure",
            "Build iOS": "success",
            "Build macOS": "failure",
            "Script tests": "success",
        })
        self.assertIn("- [x] `swift test` passes", block)
        self.assertIn("- [ ] Android:", block)
        self.assertIn("- [ ] Apple builds: iOS, macOS (failure)", block)
        self.assertIn("- [x] CI script tests pass", block)

    def test_waits_for_results(self):
        self.assertIn("CI results appear here", auto_pr.testing_block())


if __name__ == "__main__":
    unittest.main()
