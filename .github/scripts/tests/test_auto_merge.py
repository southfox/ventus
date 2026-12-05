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


GREEN = [run("Tests / Package tests"), run("Build iOS"), run("Build macOS"), run("Result", status="in_progress")]


class DecideTests(unittest.TestCase):
    def decide(self, pr=None, runs=None, own_ok=True, bases=("dev",), codex=0):
        return auto_merge.decide(pr or pull(), GREEN if runs is None else runs, own_ok, set(bases), codex)

    def test_blocks_when_codex_commented(self):
        action, reason = self.decide(codex=2)
        self.assertEqual(action, "blocked")
        self.assertIn("Codex left 2 review comments", reason)
        self.assertIn("Codex left 1 review comment;", self.decide(codex=1)[1])

    def test_counts_only_codex_bot_feedback(self):
        items = [
            {"user": {"login": "chatgpt-codex-connector[bot]", "type": "Bot"}},
            {"user": {"login": "chatgpt-codex-connector", "type": "Bot"}},
            {"user": {"login": "southfox", "type": "User"}, "body": "@codex review"},
            {"user": {"login": "codexfan", "type": "User"}},
            {"user": {"login": "github-actions[bot]", "type": "Bot"}},
            {"user": None},
        ]
        self.assertEqual(auto_merge.codex_feedback(items), 2)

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

    def test_master_can_be_enabled(self):
        self.assertEqual(self.decide(pull(base={"ref": "master", "repo": REPO}), bases=("dev", "master"))[0], "merge")


class BranchCleanupTests(unittest.TestCase):
    def test_deletes_feature_branch_from_same_repo(self):
        self.assertEqual(auto_merge.branch_to_delete(pull(head={"sha": "abc123", "ref": "map-labels", "repo": REPO})), "map-labels")

    def test_never_deletes_protected_or_fork_branches(self):
        for case in (
            pull(head={"sha": "abc123", "ref": "dev", "repo": REPO}),
            pull(head={"sha": "abc123", "ref": "master", "repo": REPO}),
            pull(head={"sha": "abc123", "ref": "fix", "repo": {"full_name": "someone/ventus"}}),
            pull(head={"sha": "abc123", "ref": "fix", "repo": None}),
            pull(head={"sha": "abc123", "repo": REPO}),
        ):
            self.assertIsNone(auto_merge.branch_to_delete(case), case)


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
