import importlib.util
import unittest
from pathlib import Path

SCRIPTS = Path(__file__).resolve().parent.parent


def load(name, filename):
    spec = importlib.util.spec_from_file_location(name, SCRIPTS / filename)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


auto_merge = load("auto_merge", "auto-merge.py")
post_comments = load("post_comments", "post-comments.py")

REPO = {"full_name": "southfox/ventus"}


def pull(**overrides):
    value = {
        "number": 90,
        "state": "open",
        "merged": False,
        "draft": False,
        "mergeable": True,
        "mergeable_state": "clean",
        "labels": [],
        "body": "Fixes #54",
        "base": {"ref": "dev", "repo": REPO},
        "head": {"sha": "abc123", "repo": REPO},
    }
    value.update(overrides)
    return value


def run(name, status="completed", conclusion="success"):
    return {"name": name, "status": status, "conclusion": conclusion if status == "completed" else None}


GREEN = [run("Tests / Package tests"), run("Build iOS"), run("Build macOS"), run("Result"), run("Auto-merge", status="in_progress")]


class DecideTests(unittest.TestCase):
    def decide(self, pr=None, runs=None, own_ok=True, bases=("dev",), codex=("success", "ok"), blockers=()):
        return auto_merge.decide(pr or pull(), GREEN if runs is None else runs, own_ok, set(bases), codex, blockers)

    def test_blocks_when_codex_has_findings_on_the_head(self):
        action, reason = self.decide(codex=("failure", "Codex has findings on abc1234"))
        self.assertEqual(action, "blocked")
        self.assertIn("Codex has findings", reason)

    def test_waits_for_codex_to_review_the_head(self):
        self.assertEqual(self.decide(codex=("pending", "Waiting for Codex to review abc1234")), ("wait", "Waiting for Codex to review abc1234"))

    def test_failed_checks_win_over_waiting_for_codex(self):
        action, _ = self.decide(runs=GREEN + [run("Build iOS", conclusion="failure")], codex=("pending", "x"))
        self.assertEqual(action, "blocked")

    def test_waits_for_the_pr_result_job(self):
        runs = [r for r in GREEN if r["name"] != "Result"] + [run("Result", status="in_progress")]
        self.assertEqual(self.decide(runs=runs), ("wait", "waiting for: Result"))

    def test_blocks_when_the_pr_result_job_failed(self):
        runs = [r for r in GREEN if r["name"] != "Result"] + [run("Result", conclusion="failure")]
        action, reason = self.decide(runs=runs)
        self.assertEqual(action, "blocked")
        self.assertIn("Result", reason)

    def test_blocks_on_changes_requested(self):
        self.assertEqual(self.decide(blockers=["southfox"]), ("blocked", "changes requested by southfox"))

    def test_latest_review_per_person_counts(self):
        reviews = [
            {"user": {"login": "a"}, "state": "CHANGES_REQUESTED"},
            {"user": {"login": "a"}, "state": "APPROVED"},
            {"user": {"login": "b"}, "state": "CHANGES_REQUESTED"},
            {"user": {"login": "b"}, "state": "COMMENTED"},
            {"user": {"login": "chatgpt-codex-connector[bot]"}, "state": "COMMENTED"},
        ]
        self.assertEqual(auto_merge.changes_requested(reviews), ["b"])

    def test_merges_when_everything_passed(self):
        self.assertEqual(self.decide()[0], "merge")

    def test_skips_when_own_workflow_failed(self):
        self.assertEqual(self.decide(own_ok=False), ("skip", "this workflow did not pass"))

    def test_blocks_on_failed_build(self):
        action, reason = self.decide(runs=GREEN + [run("Build tvOS", conclusion="failure")])
        self.assertEqual(action, "blocked")
        self.assertIn("Build tvOS", reason)

    def test_blocks_on_cancelled_or_timed_out_jobs(self):
        for conclusion in ("cancelled", "timed_out", "action_required"):
            self.assertEqual(self.decide(runs=[run("Build iOS", conclusion=conclusion)])[0], "blocked")

    def test_waits_for_other_workflows(self):
        action, reason = self.decide(runs=GREEN + [run("Unit tests and lint", status="in_progress")])
        self.assertEqual(action, "wait")
        self.assertIn("Unit tests and lint", reason)

    def test_ignores_code_scanning_and_merger_jobs(self):
        runs = GREEN + [
            run("Analyze (swift)", status="in_progress"),
            run("CodeQL", conclusion="neutral"),
            run("github-advanced-security", status="queued"),
            run("Auto-merge", status="in_progress"),
        ]
        self.assertEqual(self.decide(runs=runs)[0], "merge")

    def test_skipped_and_neutral_checks_pass(self):
        runs = [run("Build iOS", conclusion="skipped"), run("Lint", conclusion="neutral")]
        self.assertEqual(self.decide(runs=runs)[0], "merge")

    def test_blocks_on_conflicts(self):
        self.assertEqual(self.decide(pull(mergeable=False, mergeable_state="dirty"))[0], "blocked")

    def test_waits_while_mergeability_unknown(self):
        self.assertEqual(self.decide(pull(mergeable=None, mergeable_state="unknown"))[0], "wait")

    def test_skips_drafts_forks_labels_and_other_bases(self):
        cases = [
            pull(draft=True),
            pull(base={"ref": "master", "repo": REPO}),
            pull(head={"sha": "abc123", "repo": {"full_name": "someone/ventus"}}),
            pull(head={"sha": "abc123", "repo": None}),
            pull(labels=[{"name": "no-automerge"}]),
            pull(state="closed"),
            pull(merged=True),
        ]
        for case in cases:
            self.assertEqual(self.decide(case)[0], "skip", case)

    def test_master_waits_for_an_approval(self):
        action, reason = self.decide(pull(base={"ref": "master", "repo": REPO}), bases=("dev", "master"))
        self.assertEqual(action, "wait")
        self.assertIn("/approve", reason)

    def test_master_merges_once_approved(self):
        pr = pull(base={"ref": "master", "repo": REPO})
        self.assertEqual(auto_merge.decide(pr, GREEN, True, {"dev", "master"}, ("success", "ok"), (), True)[0], "merge")

    def test_master_does_not_wait_for_codex(self):
        pr = pull(base={"ref": "master", "repo": REPO})
        self.assertEqual(auto_merge.decide(pr, GREEN, True, {"dev", "master"}, ("pending", "waiting for Codex"), (), True)[0], "merge")

    def test_master_still_needs_green_checks_after_approval(self):
        pr = pull(base={"ref": "master", "repo": REPO})
        runs = GREEN + [run("Build tvOS", conclusion="failure")]
        self.assertEqual(auto_merge.decide(pr, runs, True, {"dev", "master"}, ("success", "ok"), (), True)[0], "blocked")
        self.assertEqual(auto_merge.decide(pr, GREEN + [run("Build tvOS", status="in_progress")], True, {"dev", "master"}, ("success", "ok"), (), True)[0], "wait")

    def test_dev_does_not_need_an_approval(self):
        self.assertEqual(self.decide(bases=("dev", "master"))[0], "merge")

    def test_only_the_owner_command_approval_on_the_current_head_counts(self):
        bot = {"login": "github-actions[bot]"}
        body = "Approved by the repository owner's comment (southfox)."
        good = {"user": bot, "state": "APPROVED", "commit_id": "abc", "body": body}
        self.assertTrue(auto_merge.approved([good], "abc"))
        self.assertFalse(auto_merge.approved([good], "def"))
        self.assertFalse(auto_merge.approved([{"user": {"login": "collaborator"}, "state": "APPROVED", "commit_id": "abc", "body": body}], "abc"))
        self.assertFalse(auto_merge.approved([dict(good, body="LGTM")], "abc"))
        self.assertFalse(auto_merge.approved([good, dict(good, state="DISMISSED")], "abc"))
        self.assertTrue(auto_merge.approved([dict(good, state="DISMISSED"), good], "abc"))
        self.assertTrue(auto_merge.approved([good, {"user": bot, "state": "COMMENTED", "commit_id": "abc"}], "abc"))
        self.assertFalse(auto_merge.approved([], "abc"))


class FakeAPI:
    def __init__(self, issues, failing=()):
        self.issues = issues
        self.failing = set(failing)
        self.calls = []

    def request(self, method, path, body=None):
        self.calls.append((method, path, body))
        number = int(path.split("/issues/")[1].split("/")[0])
        if method == "GET":
            if number not in self.issues:
                raise auto_merge.urllib.error.HTTPError(path, 404, "Not Found", None, None)
            return self.issues[number]
        if method == "PATCH" and number in self.failing:
            raise auto_merge.urllib.error.HTTPError(path, 403, "Forbidden", None, None)
        return {}


class CloseIssuesTests(unittest.TestCase):
    def test_closes_open_linked_issues_with_a_comment(self):
        api = FakeAPI({190: {"state": "open"}})
        closed, failed = auto_merge.close_issues(api, "southfox/ventus", [190], pull(number=191))
        self.assertEqual((closed, failed), ([190], []))
        self.assertIn(("PATCH", "/repos/southfox/ventus/issues/190", {"state": "closed", "state_reason": "completed"}), api.calls)
        comment = next(body for method, path, body in api.calls if method == "POST")
        self.assertIn("#191", comment["body"])

    def test_skips_closed_missing_and_pull_request_numbers(self):
        api = FakeAPI({34: {"state": "closed"}, 187: {"state": "open", "pull_request": {}}})
        self.assertEqual(auto_merge.close_issues(api, "southfox/ventus", [34, 187, 999], pull()), ([], []))
        self.assertFalse([call for call in api.calls if call[0] != "GET"])

    def test_reports_issues_that_could_not_be_closed(self):
        api = FakeAPI({50: {"state": "open"}, 192: {"state": "open"}}, failing=[50])
        self.assertEqual(auto_merge.close_issues(api, "southfox/ventus", [50, 192], pull()), ([192], [50]))


class IssueReferenceTests(unittest.TestCase):
    def test_closing_keywords(self):
        body = "Fixes #54\nCloses #53, resolves: #51\nfixed #7\nRefs #99\nsee #12"
        found = sorted(int(number) for number in post_comments.ISSUE_REFERENCE.findall(body))
        self.assertEqual(found, [7, 51, 53, 54])


class WorkflowChangeTests(unittest.TestCase):
    def test_detects_workflow_changes(self):
        self.assertTrue(auto_merge.changes_workflows([".github/workflows/ios-pr.yml", "README.md"]))
        self.assertFalse(auto_merge.changes_workflows([".github/scripts/auto-merge.py", "Sources/A.swift"]))


if __name__ == "__main__":
    unittest.main()
