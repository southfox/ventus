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
    def decide(self, pr=None, runs=None, own_ok=True, bases=("dev",)):
        return auto_merge.decide(pr or pull(), GREEN if runs is None else runs, own_ok, set(bases))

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
