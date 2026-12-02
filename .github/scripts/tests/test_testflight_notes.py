import importlib.util
import unittest
from pathlib import Path

spec = importlib.util.spec_from_file_location(
    "testflight_notes", Path(__file__).resolve().parent.parent / "testflight-notes.py"
)
notes = importlib.util.module_from_spec(spec)
spec.loader.exec_module(notes)

ISSUE_BODY = """<img width="1180" height="408" alt="Screenshot" src="https://github.com/user-attachments/assets/e47e7aa6" />

## Summary
Remove the **Forecast insight** section from the `extra large` widget.

![map](https://github.com/user-attachments/assets/abc123)

## To do
- [ ] Fix the [layout](https://example.com/doc)
- [x] Add tests
<!-- hidden -->
---
"""


class TicketTextTests(unittest.TestCase):
    def test_converts_markdown_to_plain_text_and_collects_images(self):
        text, images = notes.ticket_text(ISSUE_BODY)
        self.assertEqual(images, [
            "https://github.com/user-attachments/assets/e47e7aa6",
            "https://github.com/user-attachments/assets/abc123",
        ])
        self.assertIn("Summary:", text)
        self.assertIn("Remove the Forecast insight section from the extra large widget.", text)
        self.assertIn("- Fix the layout", text)
        self.assertIn("- Add tests", text)
        self.assertNotIn("<img", text)
        self.assertNotIn("hidden", text)
        self.assertNotIn("\n\n\n", text)

    def test_detail_lines_respects_budget_and_lists_images(self):
        lines = notes.detail_lines(ISSUE_BODY, 30)
        self.assertLessEqual(len(lines[0]), 30)
        self.assertTrue(lines[0].endswith("…"))
        self.assertIn("Images:", lines)
        self.assertIn("- https://github.com/user-attachments/assets/abc123", lines)

    def test_pr_sections_keep_only_summary_and_release_notes(self):
        body = "## Summary\n\nFixes #50\n\n### Changes\n- Grid fix\n\n## Type of change\n- [x] Bug fix\n\n## Testing\n- [x] swift test\n\n## Release notes\n\nGrid rows line up again.\n"
        sections = notes.pr_sections(body)
        self.assertIn("Fixes #50", sections)
        self.assertIn("- Grid fix", sections)
        self.assertIn("Grid rows line up again.", sections)
        self.assertNotIn("Type of change", sections)
        self.assertNotIn("swift test", sections)
        self.assertEqual(notes.pr_sections("No headings here"), "")

    def test_empty_body(self):
        self.assertEqual(notes.ticket_text(None), ("", []))
        self.assertEqual(notes.detail_lines("", 100), [])

    def test_bare_references(self):
        found = notes.BARE_REFERENCE.findall("Fix warnings. #139 and #140, not owner/repo#5 or abc#7")
        self.assertEqual(found, ["139", "140"])

    def test_plain_characters_drop_emoji(self):
        text = "Checks end with ⚠️ and ✅, then ❌ 🚀 done.\nArrow → dash – dots … ≥ ñ é"
        self.assertEqual(
            notes.plain_characters(text),
            "Checks end with and , then done.\nArrow → dash – dots … ≥ ñ é",
        )


if __name__ == "__main__":
    unittest.main()
