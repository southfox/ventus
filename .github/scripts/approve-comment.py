import argparse
import importlib.util
import os
import sys
import urllib.error
from pathlib import Path

COMMANDS = {"/approve", "👍", ":+1:", ":thumbsup:"}


def helpers():
    path = Path(__file__).with_name("post-comments.py")
    spec = importlib.util.spec_from_file_location("post_comments", path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def is_command(body):
    text = (body or "").strip().replace("️", "")
    for skin in ("🏻", "🏼", "🏽", "🏾", "🏿"):
        text = text.replace(skin, "")
    return text.lower() in COMMANDS


def should_approve(body, login, association, owner, is_pull_request):
    return bool(is_pull_request) and login == owner and association == "OWNER" and is_command(body)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--repo", required=True)
    parser.add_argument("--pr", type=int, required=True)
    parser.add_argument("--comment-id", type=int, required=True)
    parser.add_argument("--login", required=True)
    parser.add_argument("--association", required=True)
    parser.add_argument("--owner", required=True)
    args = parser.parse_args()
    body = os.environ.get("COMMENT_BODY", "")

    approved = should_approve(body, args.login, args.association, args.owner, True)
    if approved:
        api = helpers()
        pull = api.request("GET", f"/repos/{args.repo}/pulls/{args.pr}")
        if pull.get("state") != "open":
            approved = False
            print(f"#{args.pr}: not open, nothing to approve")
        else:
            try:
                api.request("POST", f"/repos/{args.repo}/pulls/{args.pr}/reviews", {
                    "commit_id": pull["head"]["sha"],
                    "event": "APPROVE",
                    "body": f"Approved by the repository owner's comment ({args.login}).",
                })
            except urllib.error.HTTPError as error:
                print(
                    f"::error title=Approve by comment::GitHub refused the approval ({error.code}). "
                    "Turn on Settings → Actions → General → \"Allow GitHub Actions to create and approve pull requests\"."
                )
                write_output(False)
                sys.exit(1)
            api.request("POST", f"/repos/{args.repo}/issues/comments/{args.comment_id}/reactions", {"content": "+1"})
            print(f"#{args.pr}: approved at {pull['head']['sha'][:7]}")
    else:
        print(f"#{args.pr}: comment is not an approval from the owner")

    write_output(approved)


def write_output(approved):
    output = os.environ.get("GITHUB_OUTPUT")
    if output:
        with open(output, "a") as handle:
            handle.write(f"approved={'true' if approved else 'false'}\n")


if __name__ == "__main__":
    main()
