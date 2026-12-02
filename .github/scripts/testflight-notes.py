import argparse
import importlib.util
import os
import re
import subprocess
import unicodedata
from pathlib import Path

MAX_LENGTH = 4000
DETAILS_BUDGET = 3000
PR_MERGE = re.compile(r"^Merge pull request #(\d+) from (\S+)")
HTML_IMAGE = re.compile(r"<img\b[^>]*?src=[\"']([^\"']+)[\"'][^>]*>", re.IGNORECASE)
MARKDOWN_IMAGE = re.compile(r"!\[[^\]]*\]\(([^)\s]+)[^)]*\)")
MARKDOWN_LINK = re.compile(r"\[([^\]]+)\]\([^)]+\)")
HTML_TAG = re.compile(r"<[^>]+>")
BARE_REFERENCE = re.compile(r"(?<![\w/])#(\d+)\b")
NOTE_SECTIONS = ("Summary", "Release notes")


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


def ticket_text(markdown):
    images = HTML_IMAGE.findall(markdown or "") + MARKDOWN_IMAGE.findall(markdown or "")
    text = HTML_IMAGE.sub("", markdown or "")
    text = MARKDOWN_IMAGE.sub("", text)
    text = MARKDOWN_LINK.sub(r"\1", text)
    text = HTML_TAG.sub("", text)
    lines = []
    for raw in text.splitlines():
        line = raw.rstrip()
        stripped = line.strip()
        if stripped.startswith("<!--") or stripped == "---":
            continue
        heading = re.match(r"^#{1,6}\s+(.*)$", stripped)
        if heading:
            line = heading.group(1).strip() + ":"
        line = re.sub(r"^(\s*)[-*]\s+\[[ xX]\]\s*", r"\1- ", line)
        line = re.sub(r"(\*\*|__|`)", "", line)
        if not line.strip() and (not lines or not lines[-1].strip()):
            continue
        lines.append(line)
    return "\n".join(lines).strip(), list(dict.fromkeys(images))


def plain_characters(text):
    kept = []
    for character in text:
        code = ord(character)
        if code > 0xFFFF or 0xFE00 <= code <= 0xFE0F or code in (0x200D, 0x20E3):
            continue
        if unicodedata.category(character) in ("So", "Cs", "Co", "Cn"):
            continue
        kept.append(character)
    lines = [re.sub(r"[ \t]{2,}", " ", line).rstrip() for line in "".join(kept).splitlines()]
    return "\n".join(lines)


def pr_sections(markdown, names=NOTE_SECTIONS):
    wanted = {name.lower() for name in names}
    kept, keep = [], False
    for line in (markdown or "").splitlines():
        heading = re.match(r"^##\s+(.+?)\s*$", line)
        if heading:
            keep = heading.group(1).strip().lower() in wanted
        if keep:
            kept.append(line)
    return "\n".join(kept).strip()


def detail_lines(markdown, budget):
    text, images = ticket_text(markdown)
    lines = []
    if text:
        if len(text) > budget:
            text = text[: max(0, budget - 1)].rstrip() + "…"
        lines += [text]
    if images:
        lines.append("Images:")
        lines += [f"- {url}" for url in images]
    return lines


def issue_lines(helpers, repo, numbers, budget):
    lines = []
    share = budget // max(1, len(numbers))
    for number in numbers:
        try:
            issue = helpers.request("GET", f"/repos/{repo}/issues/{number}")
        except Exception:
            lines += [f"Fixes #{number}", ""]
            continue
        if "pull_request" in issue:
            continue
        lines.append(f"Fixes #{number}: {shorten(issue['title'])}")
        lines += detail_lines(issue.get("body"), share)
        lines.append("")
    return lines


def pull_request_lines(repo, sha, subject, body):
    helpers = github_helpers()
    if helpers:
        try:
            pull = helpers.pull_request_for_commit(repo, sha)
        except Exception:
            pull = None
        if pull:
            lines = [f"PR #{pull['number']}: {shorten(pull['title'])}", ""]
            sections = pr_sections(pull.get("body"))
            if sections:
                return lines + detail_lines(sections, DETAILS_BUDGET) + [""]
            numbers = list(dict.fromkeys(
                helpers.linked_issues(repo, pull)
                + [int(number) for number in BARE_REFERENCE.findall(pull.get("title") or "") if int(number) != pull["number"]]
            ))
            if numbers:
                lines += issue_lines(helpers, repo, numbers, DETAILS_BUDGET)
            else:
                lines += detail_lines(pull.get("body"), DETAILS_BUDGET) + [""]
            return [line for line in lines]
    match = PR_MERGE.match(subject)
    if match:
        title = body.splitlines()[0].strip() if body.strip() else match.group(2)
        return [f"PR #{match.group(1)}: {shorten(title)}"]
    return []


def commit_lines(repo, sha, subject, body):
    parents = git("rev-list", "--parents", "-n", "1", sha).split()[1:]
    lines = [f"Commit {sha[:7]}: {shorten(subject)}"]
    helpers = github_helpers()
    if helpers:
        numbers = sorted({int(number) for number in BARE_REFERENCE.findall(f"{subject}\n{body}")})
        if numbers:
            return lines + [""] + issue_lines(helpers, repo, numbers, DETAILS_BUDGET)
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
        lines += commit_lines(args.repo, args.sha, subject, body)

    while len(lines) > 1 and not lines[-1].strip():
        lines.pop()

    text = plain_characters("\n".join(lines)).strip() + "\n"
    if len(text) > MAX_LENGTH:
        text = text[: MAX_LENGTH - 2].rstrip() + "…\n"
    output = Path(args.output)
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(text, encoding="utf-8")
    print(text)


if __name__ == "__main__":
    main()
