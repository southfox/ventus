import importlib.util
import json
import unittest
from pathlib import Path

SCRIPTS = Path(__file__).resolve().parent.parent
spec = importlib.util.spec_from_file_location("codex_status", SCRIPTS / "codex-status.py")
codex_status = importlib.util.module_from_spec(spec)
spec.loader.exec_module(codex_status)

BOT = {"login": "chatgpt-codex-connector[bot]", "type": "Bot"}
HEAD = "68fabf0c5a9d00855dfbd2f713e744621b87c91c"
OLD = "fa512cee9a0c3d072c75fc80b7a8fe25db36a653"


def state(sha, findings, status="completed"):
    review = {"commit_sha": sha, "has_any_findings": findings, "has_unresolved_findings": findings, "status": status}
    payload = {"code_review": review, "security_review": {"commit_sha": None}}
    return {"user": BOT, "body": f"<!-- codex-pull-request-review-summary -->\n<!-- codex-review-state:v1 {json.dumps(payload)} -->\nSummary"}


def receipt(sha, clean=True, at="2026-12-06T18:00:00Z"):
    verdict = "Didn't find any major issues. Chef's kiss." if clean else "Here are some automated review suggestions."
    return {"user": BOT, "created_at": at, "updated_at": at, "body": f"<!-- codex-review-receipt:v1 -->\nCodex Review: {verdict}\n\n**Reviewed commit:** `{sha[:10]}`"}


class SwitchTests(unittest.TestCase):
    def test_enabled_unless_turned_off(self):
        from unittest import mock
        for value, expected in (("", True), ("on", True), ("off", False), (" OFF ", False)):
            with mock.patch.dict("os.environ", {"CODEX_REVIEW": value}):
                self.assertEqual(codex_status.enabled(), expected, value)

    def test_unset_means_enabled(self):
        from unittest import mock
        with mock.patch.dict("os.environ", {}, clear=True):
            self.assertTrue(codex_status.enabled())


class AutoMergeSwitchTests(unittest.TestCase):
    def test_turned_off_counts_as_reviewed(self):
        from unittest import mock
        spec = importlib.util.spec_from_file_location("auto_merge", SCRIPTS / "auto-merge.py")
        auto_merge = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(auto_merge)
        with mock.patch.dict("os.environ", {"CODEX_REVIEW": "off"}):
            self.assertEqual(auto_merge.codex_review(None, "o/r", {"head": {"sha": HEAD}, "number": 1}), ("success", codex_status.OFF))


class DecideTests(unittest.TestCase):
    def test_green_when_head_has_no_findings(self):
        self.assertEqual(codex_status.decide(HEAD, [state(HEAD, False)])[0], "success")

    def test_red_when_head_has_findings(self):
        result, description = codex_status.decide(HEAD, [state(HEAD, True)])
        self.assertEqual(result, "failure")
        self.assertIn("68fabf0", description)

    def test_pending_until_the_latest_commit_is_reviewed(self):
        self.assertEqual(codex_status.decide(HEAD, [state(OLD, False)])[0], "pending")
        self.assertEqual(codex_status.decide(HEAD, [])[0], "pending")
        self.assertEqual(codex_status.decide(HEAD, [state(HEAD, None, status="in_progress")])[0], "pending")

    def test_latest_state_for_the_head_wins(self):
        self.assertEqual(codex_status.decide(HEAD, [state(HEAD, True), state(HEAD, False)])[0], "success")

    def test_ignores_states_written_by_people(self):
        fake = dict(state(HEAD, False), user={"login": "someone", "type": "User"})
        self.assertEqual(codex_status.decide(HEAD, [fake])[0], "pending")

    def test_ignores_broken_json(self):
        broken = {"user": BOT, "body": "<!-- codex-review-state:v1 {not json} -->"}
        self.assertEqual(codex_status.decide(HEAD, [broken])[0], "pending")


if __name__ == "__main__":
    unittest.main()


class ReceiptTests(unittest.TestCase):
    def test_clean_receipt_for_head_wins_over_pr_wide_findings(self):
        comments = [state(HEAD, True), receipt(HEAD)]
        self.assertEqual(codex_status.decide(HEAD, comments)[0], "success")

    def test_clean_receipt_for_an_older_commit_does_not_count(self):
        comments = [receipt(OLD), state(HEAD, True)]
        self.assertEqual(codex_status.decide(HEAD, comments)[0], "failure")

    def test_receipt_with_suggestions_is_a_failure(self):
        self.assertEqual(codex_status.decide(HEAD, [receipt(HEAD, clean=False)])[0], "failure")

    def test_newer_receipt_with_findings_overrides_an_older_clean_one(self):
        comments = [receipt(HEAD, at="2026-12-06T18:00:00Z"), receipt(HEAD, clean=False, at="2026-12-06T18:05:00Z")]
        self.assertEqual(codex_status.decide(HEAD, comments)[0], "failure")

    def test_newer_clean_receipt_overrides_older_findings(self):
        comments = [receipt(HEAD, clean=False, at="2026-12-06T18:00:00Z"), receipt(HEAD, at="2026-12-06T18:05:00Z")]
        self.assertEqual(codex_status.decide(HEAD, comments)[0], "success")

    def test_latest_is_chosen_by_time_not_list_order(self):
        comments = [receipt(HEAD, clean=False, at="2026-12-06T18:05:00Z"), receipt(HEAD, at="2026-12-06T18:00:00Z")]
        self.assertEqual(codex_status.decide(HEAD, comments)[0], "failure")

    def test_receipt_written_by_a_person_is_ignored(self):
        fake = dict(receipt(HEAD), user={"login": "someone", "type": "User"})
        self.assertEqual(codex_status.decide(HEAD, [state(HEAD, True), fake])[0], "failure")


class ReviewReceiptTests(unittest.TestCase):
    def review(self, sha, at):
        body = f"<!-- codex-review-receipt:v1 -->\n### Codex Review\nHere are some automated review suggestions for this pull request.\n\n**Reviewed commit:** `{sha[:10]}`"
        return {"user": BOT, "body": body, "submitted_at": at, "commit_id": sha, "state": "COMMENTED"}

    def test_findings_posted_as_a_review_override_an_older_clean_comment(self):
        items = [receipt(HEAD, at="2026-12-06T18:00:00Z"), codex_status.as_comment(self.review(HEAD, "2026-12-06T18:05:00Z"))]
        self.assertEqual(codex_status.decide(HEAD, items)[0], "failure")

    def test_clean_comment_after_a_findings_review_is_green(self):
        items = [codex_status.as_comment(self.review(HEAD, "2026-12-06T18:00:00Z")), receipt(HEAD, at="2026-12-06T18:05:00Z")]
        self.assertEqual(codex_status.decide(HEAD, items)[0], "success")

    def test_codex_items_reads_comments_and_reviews(self):
        class Api:
            def request(self, method, path):
                if "/reviews" in path:
                    return [ReviewReceiptTests.review(None, HEAD, "2026-12-06T18:05:00Z")]
                return [receipt(HEAD, at="2026-12-06T18:00:00Z")]
        items = codex_status.codex_items(Api(), "o/r", 1)
        self.assertEqual(len(items), 2)
        self.assertEqual(codex_status.decide(HEAD, items)[0], "failure")

