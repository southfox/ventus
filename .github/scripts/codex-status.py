import argparse
import importlib.util
import json
import os
import re
from pathlib import Path

CONTEXT = "Codex review"
STATE = re.compile(r"codex-review-state:v1 (\{.*?\})\s*(?:-->|$)", re.MULTILINE)
RECEIPT = "codex-review-receipt:v1"
RECEIPT_COMMIT = re.compile(r"Reviewed commit:\**\s*`([0-9a-f]{7,40})`")
CLEAN = "Didn't find any major issues"
OFF = "Codex review is turned off"


def helpers():
    path = Path(__file__).with_name("post-comments.py")
    spec = importlib.util.spec_from_file_location("post_comments", path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def is_codex(user):
    login = ((user or {}).get("login") or "").lower()
    return "codex" in login and ((user or {}).get("type") == "Bot" or login.endswith("[bot]"))


def review_states(comments):
    states = []
    for comment in comments:
        if not is_codex(comment.get("user")):
            continue
        for raw in STATE.findall(comment.get("body") or ""):
            try:
                review = json.loads(raw).get("code_review") or {}
            except json.JSONDecodeError:
                continue
            if review.get("commit_sha"):
                states.append(review)
    return states


def as_comment(review):
    at = review.get("submitted_at")
    return {"user": review.get("user"), "body": review.get("body"), "created_at": at, "updated_at": at}


def paged(api, path):
    items = []
    page = 1
    while True:
        batch = api.request("GET", f"{path}?per_page=100&page={page}") or []
        items += batch
        if len(batch) < 100:
            return items
        page += 1


def codex_items(api, repo, number):
    reviews = paged(api, f"/repos/{repo}/pulls/{number}/reviews")
    return paged(api, f"/repos/{repo}/issues/{number}/comments") + [as_comment(r) for r in reviews]


def latest_receipt(head_sha, comments):
    latest = None
    for comment in sorted(comments, key=lambda c: c.get("updated_at") or c.get("created_at") or ""):
        body = comment.get("body") or ""
        if not is_codex(comment.get("user")) or RECEIPT not in body:
            continue
        match = RECEIPT_COMMIT.search(body)
        if match and head_sha.startswith(match.group(1)):
            latest = CLEAN in body
    return latest


def enabled():
    return os.environ.get("CODEX_REVIEW", "").strip().lower() != "off"


def decide(head_sha, comments):
    short = head_sha[:7]
    receipt = latest_receipt(head_sha, comments)
    if receipt is True:
        return "success", f"No major issues found in {short}"
    if receipt is False:
        return "failure", f"Codex has findings on {short}; see its review comments"
    for review in reversed(review_states(comments)):
        if review.get("commit_sha") != head_sha or review.get("status") != "completed":
            continue
        if review.get("has_any_findings"):
            return "failure", f"Codex has findings on {short}; see its review comments"
        return "success", f"No major issues found in {short}"
    return "pending", f"Waiting for Codex to review {short}"


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--repo", required=True)
    parser.add_argument("--pr", required=True, type=int)
    args = parser.parse_args()
    api = helpers()
    pull = api.request("GET", f"/repos/{args.repo}/pulls/{args.pr}")
    if pull.get("state") != "open":
        print(f"#{args.pr}: not open")
        return
    head = pull["head"]["sha"]
    if enabled():
        state, description = decide(head, codex_items(api, args.repo, args.pr))
    else:
        state, description = "success", OFF
    api.request("POST", f"/repos/{args.repo}/statuses/{head}", {
        "state": state,
        "context": CONTEXT,
        "description": description[:140],
        "target_url": pull.get("html_url"),
    })
    print(f"#{args.pr} {head[:7]}: {state} - {description}")


if __name__ == "__main__":
    main()
