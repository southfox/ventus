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
