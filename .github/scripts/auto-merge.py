import argparse
import importlib.util
import re
import sys
import time
import urllib.error
from pathlib import Path

MERGER_JOBS = {"Auto-merge", "Update the Codex review status", "Merge when green"}
IGNORED_CHECKS = re.compile(r"^(CodeQL|Analyze \(.*\)|github-advanced-security|Code scanning.*)$")
PASSING = {"success", "skipped", "neutral"}
OPT_OUT_LABEL = "no-automerge"
APPROVAL_BASES = {"master"}
APPROVER = "github-actions[bot]"
APPROVAL_BODY = "Approved by the repository owner's comment"
WORKFLOW_PATH = ".github/workflows/"


def helpers():
    path = Path(__file__).with_name("post-comments.py")
    spec = importlib.util.spec_from_file_location("post_comments", path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def blocking_checks(check_runs):
    pending, failed = [], []
    for run in check_runs:
        name = run.get("name", "")
        if name in MERGER_JOBS or IGNORED_CHECKS.match(name):
            continue
        if run.get("status") != "completed":
            pending.append(name)
        elif run.get("conclusion") not in PASSING:
            failed.append(name)
    return sorted(set(pending)), sorted(set(failed))


def changes_workflows(paths):
    return any(path.startswith(WORKFLOW_PATH) for path in paths)


def changed_paths(api, repo, number):
    paths, page = [], 1
    while True:
        batch = api.request("GET", f"/repos/{repo}/pulls/{number}/files?per_page=100&page={page}") or []
        for item in batch:
            paths.append(item["filename"])
            if item.get("previous_filename"):
                paths.append(item["previous_filename"])
        if len(batch) < 100:
            return paths
        page += 1


def codex_status():
    path = Path(__file__).with_name("codex-status.py")
    spec = importlib.util.spec_from_file_location("codex_status", path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def paged(api, path):
    items, page = [], 1
    while True:
        batch = api.request("GET", f"{path}?per_page=100&page={page}") or []
        items += batch
        if len(batch) < 100:
            return items
        page += 1


def codex_review(api, repo, pull):
    status = codex_status()
    return status.decide(pull["head"]["sha"], status.codex_items(api, repo, pull["number"]))


def latest_reviews(reviews):
    latest = {}
    for review in reviews:
        login = (review.get("user") or {}).get("login")
        if login and review.get("state") in ("APPROVED", "CHANGES_REQUESTED", "DISMISSED"):
            latest[login] = review["state"]
    return latest


def changes_requested(reviews):
    return sorted(login for login, state in latest_reviews(reviews).items() if state == "CHANGES_REQUESTED")


def approved(reviews, head_sha):
    latest = None
    for review in reviews:
        if (review.get("user") or {}).get("login") == APPROVER and review.get("state") in ("APPROVED", "CHANGES_REQUESTED", "DISMISSED"):
            latest = review
    return (
        latest is not None
        and latest.get("state") == "APPROVED"
        and latest.get("commit_id") == head_sha
        and (latest.get("body") or "").startswith(APPROVAL_BODY)
    )


def decide(pull, check_runs, own_ok, bases, codex=("success", ""), blockers=(), has_approval=False):
    if not own_ok:
        return "skip", "this workflow did not pass"
    if pull.get("merged"):
        return "skip", "already merged"
    if pull.get("state") != "open":
        return "skip", "pull request is not open"
    if pull.get("draft"):
        return "skip", "pull request is a draft"
    if pull["base"]["ref"] not in bases:
        return "skip", f"base branch {pull['base']['ref']} is not auto-merged"
    if pull["head"]["repo"] is None or pull["head"]["repo"]["full_name"] != pull["base"]["repo"]["full_name"]:
        return "skip", "pull request comes from a fork"
    if any(label.get("name") == OPT_OUT_LABEL for label in pull.get("labels", [])):
        return "skip", f"labelled {OPT_OUT_LABEL}"
    needs_approval = pull["base"]["ref"] in APPROVAL_BASES
    if needs_approval:
        codex = ("success", "")
    pending, failed = blocking_checks(check_runs)
    if failed:
        return "blocked", "checks did not pass: " + ", ".join(failed)
    codex_state, codex_reason = codex
    if codex_state == "failure":
        return "blocked", codex_reason
    if blockers:
        return "blocked", "changes requested by " + ", ".join(blockers)
    if pending:
        return "wait", "waiting for: " + ", ".join(pending)
    if needs_approval and not has_approval:
        return "wait", "waiting for the owner's /approve"
    if codex_state != "success":
        return "wait", codex_reason
    if pull.get("mergeable") is False or pull.get("mergeable_state") == "dirty":
        return "blocked", "merge conflicts with " + pull["base"]["ref"]
    if pull.get("mergeable") is None:
        return "wait", "GitHub has not computed mergeability yet"
    if needs_approval:
        return "merge", "all checks passed, the owner approved it and there are no conflicts"
    return "merge", "all checks passed, Codex found no major issues and there are no conflicts"


def close_issues(api, repo, numbers, pull):
    closed, failed = [], []
    for number in numbers:
        try:
            issue = api.request("GET", f"/repos/{repo}/issues/{number}")
        except urllib.error.HTTPError:
            continue
        if "pull_request" in issue or issue.get("state") != "open":
            continue
        try:
            api.request("POST", f"/repos/{repo}/issues/{number}/comments", {
                "body": f"Fixed in #{pull['number']}, merged into `{pull['base']['ref']}` by auto-merge.",
            })
            api.request("PATCH", f"/repos/{repo}/issues/{number}", {"state": "closed", "state_reason": "completed"})
            closed.append(number)
        except urllib.error.HTTPError as error:
            print(f"Could not close #{number} ({error.code})")
            failed.append(number)
    return closed, failed


def check_runs_for(api, repo, sha):
    runs, page = [], 1
    while True:
        payload = api.request("GET", f"/repos/{repo}/commits/{sha}/check-runs?per_page=100&page={page}")
        batch = payload.get("check_runs", [])
        runs += batch
        if len(batch) < 100:
            return runs
        page += 1


def load_pull(api, repo, number, attempts=6, delay=5):
    pull = api.request("GET", f"/repos/{repo}/pulls/{number}")
    for _ in range(attempts):
        if pull.get("mergeable") is not None or pull.get("state") != "open":
            break
        time.sleep(delay)
        pull = api.request("GET", f"/repos/{repo}/pulls/{number}")
    return pull


def report(api, repo, pull, title, lines):
    body = "\n".join([f"### {title}", ""] + lines) + "\n"
    try:
        api.upsert_comment(repo, pull["number"], "auto-merge", lambda previous: body)
    except urllib.error.HTTPError as error:
        print(f"Could not comment on #{pull['number']} ({error.code})")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--repo", required=True)
    parser.add_argument("--pr", type=int, required=True)
    parser.add_argument("--own-result", required=True, choices=["success", "failure"])
    parser.add_argument("--base", action="append", default=[])
    parser.add_argument("--method", default="merge", choices=["merge", "squash", "rebase"])
    args = parser.parse_args()
    bases = set(args.base or ["dev"])

    api = helpers()
    pull = load_pull(api, args.repo, args.pr)
    runs = check_runs_for(api, args.repo, pull["head"]["sha"])
    reviews = paged(api, f"/repos/{args.repo}/pulls/{args.pr}/reviews")
    action, reason = decide(pull, runs, args.own_result == "success", bases, codex_review(api, args.repo, pull), changes_requested(reviews), approved(reviews, pull["head"]["sha"]))
    print(f"#{args.pr}: {action} ({reason})")

    if action == "blocked":
        report(api, args.repo, pull, "⛔ Not merged automatically", [f"Reason: {reason}."])
        return
    if action != "merge":
        return
    if changes_workflows(changed_paths(api, args.repo, args.pr)):
        print(f"#{args.pr}: changes CI workflows, left for a manual merge")
        report(api, args.repo, pull, "✋ Ready, merge by hand", [
            "All checks passed, but this pull request changes `.github/workflows/`.",
            "GitHub doesn't let the workflow token merge workflow changes, so merge it by hand.",
        ])
        return

    try:
        api.request("PUT", f"/repos/{args.repo}/pulls/{args.pr}/merge", {
            "merge_method": args.method,
            "sha": pull["head"]["sha"],
        })
    except urllib.error.HTTPError as error:
        message = error.read().decode(errors="replace")[:300]
        latest = api.request("GET", f"/repos/{args.repo}/pulls/{args.pr}")
        if latest.get("merged"):
            print(f"#{args.pr}: already merged by another workflow")
            return
        report(api, args.repo, pull, "⛔ Not merged automatically", [f"GitHub refused the merge ({error.code}): {message}"])
        sys.exit(1)

    linked = api.linked_issues(args.repo, pull)
    closed, failed = close_issues(api, args.repo, linked, pull)
    lines = [f"Merged into `{pull['base']['ref']}`: {reason}."]
    if closed:
        lines.append("Closed " + ", ".join(f"#{number}" for number in closed) + ".")
    if failed:
        lines.append("Could not close " + ", ".join(f"#{number}" for number in failed) + "; close them by hand.")
    report(api, args.repo, pull, "✅ Merged automatically", lines)
    print(f"#{args.pr}: merged; closed issues {closed}")


if __name__ == "__main__":
    main()
