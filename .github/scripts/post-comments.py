import argparse
import json
import os
import re
import sys
import urllib.error
import urllib.request

API = "https://api.github.com"
ISSUE_REFERENCE = re.compile(r"\b(?:close[sd]?|fix(?:e[sd])?|resolve[sd]?)\s*:?\s+#(\d+)", re.IGNORECASE)


def request(method, path, body=None):
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(API + path, data=data, method=method, headers={
        "Authorization": f"Bearer {os.environ['GH_TOKEN']}",
        "Accept": "application/vnd.github+json",
        "X-GitHub-Api-Version": "2022-11-28",
    })
    with urllib.request.urlopen(req) as response:
        payload = response.read()
        return json.loads(payload) if payload else None


def pull_request_for_commit(repo, sha):
    pulls = request("GET", f"/repos/{repo}/commits/{sha}/pulls") or []
    merged = [pull for pull in pulls if pull.get("merged_at")]
    return (merged or pulls or [None])[0]


def linked_issues(repo, pull):
    numbers = {int(number) for number in ISSUE_REFERENCE.findall(pull.get("body") or "")}
    issues = []
    for number in sorted(numbers):
        try:
            issue = request("GET", f"/repos/{repo}/issues/{number}")
        except urllib.error.HTTPError:
            continue
        if "pull_request" not in issue:
            issues.append(number)
    return issues


def upsert_comment(repo, number, marker, body):
    tag = f"<!-- ventus:{marker} -->"
    text = f"{tag}\n{body}"
    page = 1
    while True:
        comments = request("GET", f"/repos/{repo}/issues/{number}/comments?per_page=100&page={page}") or []
        for comment in comments:
            if comment.get("body", "").startswith(tag):
                request("PATCH", f"/repos/{repo}/issues/comments/{comment['id']}", {"body": text})
                return "updated"
        if len(comments) < 100:
            break
        page += 1
    request("POST", f"/repos/{repo}/issues/{number}/comments", {"body": text})
    return "created"


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--repo", required=True)
    parser.add_argument("--marker", required=True)
    parser.add_argument("--body-file", required=True)
    parser.add_argument("--pr", type=int)
    parser.add_argument("--sha")
    parser.add_argument("--skip-pr", action="store_true")
    args = parser.parse_args()

    body = open(args.body_file, encoding="utf-8").read()
    if args.pr:
        pull = request("GET", f"/repos/{args.repo}/pulls/{args.pr}")
    elif args.sha:
        pull = pull_request_for_commit(args.repo, args.sha)
    else:
        sys.exit("Pass --pr or --sha")

    if not pull:
        print("No pull request found; nothing to comment on.")
        return

    targets = [] if args.skip_pr else [pull["number"]]
    targets += linked_issues(args.repo, pull)
    for number in targets:
        try:
            result = upsert_comment(args.repo, number, args.marker, body)
            print(f"#{number}: comment {result}")
        except urllib.error.HTTPError as error:
            print(f"#{number}: could not comment ({error.code})")


if __name__ == "__main__":
    main()
