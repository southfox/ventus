import argparse
import importlib.util
import os
import re
import subprocess
from pathlib import Path

MAX_LENGTH = 4000
PR_MERGE = re.compile(r"^Merge pull request #(\d+) from (\S+)")


def git(*arguments):
    result = subprocess.run(["git", *arguments], capture_output=True, text=True)
    return result.stdout.strip() if result.returncode == 0 else ""


def github_helpers():
    if not os.environ.get("GH_TOKEN"):
        return None
    path = Path(__file__).with_name("post-comments.py")
    spec = importlib.util.spec_from_file_location("post_comments", path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def shorten(text, limit=160):
    text = " ".join(text.split())
    return text if len(text) <= limit else text[: limit - 1].rstrip() + "…"


def pull_request_lines(repo, sha, subject, body):
    helpers = github_helpers()
    if helpers:
        try:
            pull = helpers.pull_request_for_commit(repo, sha)
        except Exception:
            pull = None
        if pull:
            lines = [f"PR #{pull['number']}: {shorten(pull['title'])}"]
            for number in helpers.linked_issues(repo, pull):
                try:
                    issue = helpers.request("GET", f"/repos/{repo}/issues/{number}")
                    lines.append(f"Fixes #{number}: {shorten(issue['title'])}")
                except Exception:
                    lines.append(f"Fixes #{number}")
            return lines
    match = PR_MERGE.match(subject)
    if match:
        title = body.splitlines()[0].strip() if body.strip() else match.group(2)
        return [f"PR #{match.group(1)}: {shorten(title)}"]
    return []


def commit_lines(sha, subject, body):
    parents = git("rev-list", "--parents", "-n", "1", sha).split()[1:]
    lines = [f"Commit {sha[:7]}: {shorten(subject)}"]
    if len(parents) > 1:
        merged = git("log", "--format=%h %s", "--no-merges", "-n", "6", f"{parents[0]}..{parents[1]}")
        entries = [line for line in merged.splitlines() if line.strip()]
        if entries:
            lines.append("Includes:")
            lines += [f"- {shorten(entry, 120)}" for entry in entries[:5]]
            if len(entries) > 5:
                lines.append("- …")
    else:
        details = [line.strip() for line in body.splitlines() if line.strip()][:3]
        lines += [shorten(line, 200) for line in details]
    return lines


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--repo", required=True)
    parser.add_argument("--sha", required=True)
    parser.add_argument("--version", required=True)
    parser.add_argument("--build", required=True)
    parser.add_argument("--platform", required=True)
    parser.add_argument("--output", required=True)
    args = parser.parse_args()

    subject = git("log", "-1", "--format=%s", args.sha)
    body = git("log", "-1", "--format=%b", args.sha)

    lines = [f"Ventus {args.version} ({args.build}) for {args.platform}", ""]
    pull_lines = pull_request_lines(args.repo, args.sha, subject, body)
    if pull_lines:
        lines += pull_lines
        lines.append(f"Merge commit {args.sha[:7]}")
    else:
        lines += commit_lines(args.sha, subject, body)

    text = "\n".join(lines).strip() + "\n"
    if len(text) > MAX_LENGTH:
        text = text[: MAX_LENGTH - 2].rstrip() + "…\n"
    output = Path(args.output)
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(text, encoding="utf-8")
    print(text)


if __name__ == "__main__":
    main()
