
import argparse
import importlib.util
import os
import re
import sys
import urllib.error
from pathlib import Path

PROTECTED_BRANCHES = {"dev", "master", "main"}
SKIP_TOKEN = "[no-pr]"
BRANCH_ISSUE = re.compile(r"^(\d+)[-_]")
COMMIT_ISSUE = re.compile(r"#(\d+)\b")
FIXED_ISSUE = re.compile(r"^\s*Fixed:?\s*#(\d+)\b", re.IGNORECASE)
TEMPLATE = Path(__file__).resolve().parents[1] / "pull_request_template.md"

TYPES = ["Bug fix", "Feature", "Refactor / cleanup", "Website (Firebase Hosting)", "Build / release"]
PLATFORMS = ["iOS / iPadOS", "App Clip", "Widgets", "watchOS", "macOS", "tvOS / visionOS", "Android", "Website"]
APPLE_ALL = {"iOS / iPadOS", "macOS", "watchOS", "tvOS / visionOS"}
LABEL_PLATFORMS = {
    "ios": {"iOS / iPadOS"},
    "macos": {"macOS"},
    "watchos": {"watchOS"},
    "tvos": {"tvOS / visionOS"},
    "visionos": {"tvOS / visionOS"},
    "android": {"Android"},
    "website": {"Website"},
}
BUILD_JOBS = re.compile(r"^Build (iOS|macOS|tvOS|visionOS|watchOS)$")


def helpers():
    path = Path(__file__).with_name("post-comments.py")
    spec = importlib.util.spec_from_file_location("post_comments", path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def issue_number(branch, messages):
    match = BRANCH_ISSUE.match(branch)
    if match:
        return int(match.group(1))
    for message in messages:
        found = COMMIT_ISSUE.search(message)
        if found:
            return int(found.group(1))
    return None


def issue_references(number, messages):
    fixed, related = [], []
    for message in messages:
        subject = (message.splitlines() or [""])[0]
        if subject.startswith("Merge "):
            continue
        match = FIXED_ISSUE.match(subject)
        if match and int(match.group(1)) not in fixed:
            fixed.append(int(match.group(1)))
        for found in COMMIT_ISSUE.findall(subject):
            if int(found) not in related:
                related.append(int(found))
    if number and number not in related:
        related.insert(0, number)
    return fixed, [found for found in related if found not in fixed]


def platforms_for(paths, labels=()):
    found = set()
    for path in paths:
        if path.startswith("Android/"):
            found.add("Android")
        elif path.startswith("Website/"):
            found.add("Website")
        elif path.startswith("App/VentusClip/"):
            found.add("App Clip")
        elif path.startswith(("App/VentusWidgets/", "App/VentusMacWidgets/", "Sources/VentusWidgets/")) or "/Widget/" in path:
            found.add("Widgets")
        elif path.startswith("App/VentusWatch") or "/WatchOS/" in path:
            found.add("watchOS")
        elif path.startswith("App/VentusMacOS/"):
            found.add("macOS")
        elif path.startswith(("App/VentusTVOS/", "App/VentusVisionOS/")):
            found.add("tvOS / visionOS")
        elif path.startswith("App/Ventus/"):
            found |= {"iOS / iPadOS", "macOS"}
        elif path.startswith("Sources/") or path == "Package.swift":
            found |= APPLE_ALL
    for label in labels:
        found |= LABEL_PLATFORMS.get(label.lower(), set())
    return found


def types_for(paths, issue_type):
    found = set()
    if issue_type == "Bug":
        found.add("Bug fix")
    elif issue_type in ("Task", "Feature"):
        found.add("Feature")
    if any(path.startswith(".github/") or path.startswith("App/ci_scripts/") for path in paths):
        found.add("Build / release")
    if any(path.startswith("Website/") for path in paths):
        found.add("Website (Firebase Hosting)")
    return found


def checklist_for(files):
    paths = [item["filename"] for item in files]
    patches = "\n".join(item.get("patch") or "" for item in files)
    added = [line for line in patches.splitlines() if line.startswith("+")]
    return {
        "SwiftData model changes include a migration (or none)": not any("@Model" in line or "VersionedSchema" in line for line in added),
        "Entitlements, App Group or AASA unchanged (or deployed)": not any(
            path.endswith(".entitlements") or "apple-app-site-association" in path for path in paths
        ),
        "New strings localized (none added)": not any(
            path.endswith(".xcstrings") or (path.startswith("Android/") and path.endswith("strings.xml")) for path in paths
        ),
    }


def boxes(options, checked):
    return "\n".join(f"- [{'x' if option in checked else ' '}] {option}" for option in options)


def block(name, content):
    return f"<!-- ventus:auto-pr:{name} -->\n{content.strip()}\n<!-- /ventus:auto-pr:{name} -->"


def replace_block(body, name, content):
    pattern = re.compile(rf"<!-- ventus:auto-pr:{name} -->.*?<!-- /ventus:auto-pr:{name} -->", re.DOTALL)
    if not pattern.search(body):
        return body
    return pattern.sub(lambda _: block(name, content), body, count=1)


def first_paragraph(text, limit=600):
    for paragraph in re.split(r"\n\s*\n", text or ""):
        stripped = "\n".join(line for line in paragraph.splitlines() if not line.lstrip().startswith("#")).strip()
        if not stripped or stripped.startswith(("#", "<img", "|", "!", "<!--", "- [")):
            continue
        cleaned = re.sub(r"<[^>]+>", "", stripped)
        cleaned = re.sub(r"\*\*(.+?)\*\*", r"\1", " ".join(cleaned.split()))
        if not cleaned:
            continue
        return cleaned if len(cleaned) <= limit else cleaned[: limit - 1].rsplit(" ", 1)[0] + "…"
    return ""


def release_notes(issue, messages):
    body = (issue or {}).get("body") or ""
    section = re.search(r"^#+\s*Release notes\s*\n+(.+?)(?:\n#|\Z)", body, re.MULTILINE | re.DOTALL)
    if section and section.group(1).strip():
        return section.group(1).strip()
    for message in reversed(messages):
        line = re.search(r"^Release notes:\s*(.+)$", message, re.MULTILINE)
        if line:
            return line.group(1).strip()
    return (issue or {}).get("title") or (messages[-1].splitlines()[0] if messages else "")


def summary_for(number, issue, messages, paths):
    lines = []
    fixed, related = issue_references(number, messages)
    lines += [f"Fixes #{found}" for found in fixed]
    if related:
        lines.append("Part of " + ", ".join(f"#{found}" for found in related))
    if fixed or related:
        lines.append("")
    description = first_paragraph((issue or {}).get("body"))
    if description:
        lines += [description, ""]
    subjects = []
    for message in messages:
        subject = message.splitlines()[0].strip()
        if subject and not subject.startswith("Merge ") and subject not in subjects:
            subjects.append(subject)
    if subjects:
        lines += ["### Changes"] + [f"- {subject}" for subject in subjects] + [""]
    folders = sorted({"/".join(path.split("/")[:2]) if "/" in path else path for path in paths})
    if folders:
        shown = ", ".join(f"`{folder}`" for folder in folders[:12])
        more = f" and {len(folders) - 12} more" if len(folders) > 12 else ""
        count = f"{len(paths)} file" + ("" if len(paths) == 1 else "s")
        lines.append(f"Changed: {shown}{more} ({count}).")
    return "\n".join(lines)


def testing_block(results=None):
    if not results:
        return "_CI results appear here when the checks finish._"
    lines = []
    tests = results.get("Tests / Package tests")
    if tests:
        lines.append(f"- [{'x' if tests == 'success' else ' '}] `swift test` passes (CI: {tests})")
    android = [results.get("Android / Unit tests and lint"), results.get("Android / Build debug APK")]
    if any(android):
        ok = all(result == "success" for result in android if result)
        lines.append(
            f"- [{'x' if ok else ' '}] Android: `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` passes "
            f"(CI: {', '.join(result for result in android if result)})"
        )
    builds = sorted((BUILD_JOBS.match(name).group(1), result) for name, result in results.items() if BUILD_JOBS.match(name))
    if builds:
        ok = all(result == "success" for _, result in builds)
        detail = ", ".join(name if result == "success" else f"{name} ({result})" for name, result in builds)
        lines.append(f"- [{'x' if ok else ' '}] Apple builds: {detail}")
    scripts = results.get("Script tests")
    if scripts:
        lines.append(f"- [{'x' if scripts == 'success' else ' '}] CI script tests pass (CI: {scripts})")
    return "\n".join(lines) or "_No platform checks ran for this change._"


def render(template, number, issue, messages, files):
    paths = [item["filename"] for item in files]
    labels = [label["name"] for label in (issue or {}).get("labels", [])]
    issue_type = ((issue or {}).get("type") or {}).get("name")
    body = template
    body = re.sub(r"^Fixes #[ \t]*$", lambda _: block("summary", summary_for(number, issue, messages, paths)), body, count=1, flags=re.MULTILINE)
    body = body.replace(boxes(TYPES, set()), block("type", boxes(TYPES, types_for(paths, issue_type))), 1)
    body = body.replace(boxes(PLATFORMS, set()), block("platforms", boxes(PLATFORMS, platforms_for(paths, labels))), 1)
    body = re.sub(
        r"(## Testing\n)((?:- \[ \] .*\n)+)",
        lambda match: match.group(1) + block("testing", testing_block()) + "\n" + "".join(
            line + "\n" for line in match.group(2).splitlines() if "tested on device" in line.lower()
        ),
        body,
        count=1,
    )
    body = re.sub(r"(## Checklist\n)((?:- \[ \] .*\n?)+)", lambda match: match.group(1) + block("checklist", checklist_block(files)) + "\n", body, count=1)
    body = re.sub(r"(## Release notes\n)\s*$", lambda match: match.group(1) + "\n" + block("release-notes", release_notes(issue, messages)) + "\n", body, count=1)
    return body


def checklist_block(files):
    checks = checklist_for(files)
    return "\n".join(
        f"- [{'x' if checks.get(item, False) else ' '}] {item}"
        for item in [
            "SwiftData model changes include a migration (or none)",
            "Entitlements, App Group or AASA unchanged (or deployed)",
            "Privacy policy still accurate (analytics, location, credentials)",
            "New strings localized (none added)",
        ]
    )


def refresh(body, number, issue, messages, files):
    paths = [item["filename"] for item in files]
    labels = [label["name"] for label in (issue or {}).get("labels", [])]
    issue_type = ((issue or {}).get("type") or {}).get("name")
    body = replace_block(body, "summary", summary_for(number, issue, messages, paths))
    body = replace_block(body, "type", boxes(TYPES, types_for(paths, issue_type)))
    body = replace_block(body, "platforms", boxes(PLATFORMS, platforms_for(paths, labels)))
    body = replace_block(body, "testing", testing_block())
    body = replace_block(body, "checklist", checklist_block(files))
    body = replace_block(body, "release-notes", release_notes(issue, messages))
    return body


def title_for(number, issue, messages):
    if issue and issue.get("title"):
        title = issue["title"].rstrip(".")
        return f"{title}. #{number}"
    return messages[0].splitlines()[0] if messages else "Update"


def compare(api, repo, base, branch):
    payload = api.request("GET", f"/repos/{repo}/compare/{base}...{branch}?per_page=250")
    messages = [commit["commit"]["message"] for commit in payload.get("commits", [])]
    return payload.get("ahead_by", 0), messages, payload.get("files", [])


def load_issue(api, repo, number):
    if not number:
        return None
    try:
        issue = api.request("GET", f"/repos/{repo}/issues/{number}")
    except urllib.error.HTTPError:
        return None
    return None if "pull_request" in issue else issue


def open_command(args):
    api = helpers()
    if args.branch in PROTECTED_BRANCHES:
        print(f"{args.branch}: protected branch, no pull request")
        return
    if SKIP_TOKEN in (args.head_message or ""):
        print(f"{args.branch}: {SKIP_TOKEN} in the last commit, skipped")
        return
    owner = args.repo.split("/")[0]
    existing = api.request("GET", f"/repos/{args.repo}/pulls?state=open&head={owner}:{args.branch}") or []
    ahead, messages, files = compare(api, args.repo, args.base, args.branch)
    if ahead == 0:
        print(f"{args.branch}: no commits ahead of {args.base}")
        return
    number = issue_number(args.branch, messages)
    issue = load_issue(api, args.repo, number)
    if issue is None:
        number = None
    if existing:
        pull = existing[0]
        current = pull.get("body") or ""
        if "<!-- ventus:auto-pr:summary -->" in current:
            body = refresh(current, number, issue, messages, files)
        else:
            body = render(current, number, issue, messages, files)
        if body != current:
            api.request("PATCH", f"/repos/{args.repo}/pulls/{pull['number']}", {"body": body})
            print(f"#{pull['number']}: generated sections updated")
        else:
            print(f"#{pull['number']}: already up to date")
        return
    body = render(TEMPLATE.read_text(encoding="utf-8"), number, issue, messages, files)
    pull = api.request("POST", f"/repos/{args.repo}/pulls", {
        "title": title_for(number, issue, messages),
        "head": args.branch,
        "base": args.base,
        "body": body,
    })
    print(f"#{pull['number']}: opened {pull.get('html_url', '')}")
    if args.fallback_token:
        print("::warning title=Auto PR::Opened with the workflow token, so the PR checks don't start automatically. "
              "Add the AUTO_PR app or token secrets, or push again / re-run the PR workflow.")


def job_results(api, repo, run_id, attempt):
    payload = api.request("GET", f"/repos/{repo}/actions/runs/{run_id}/attempts/{attempt}/jobs?per_page=100")
    results = {}
    for job in payload.get("jobs", []):
        if job["name"] in ("Result", "Auto-merge", "Detect changes"):
            continue
        result = job.get("conclusion") or job.get("status")
        if result != "skipped":
            results[job["name"]] = result
    return results


def testing_command(args):
    api = helpers()
    pull = api.request("GET", f"/repos/{args.repo}/pulls/{args.pr}")
    body = pull.get("body") or ""
    if "<!-- ventus:auto-pr:testing -->" not in body:
        print(f"#{args.pr}: no generated Testing section")
        return
    updated = replace_block(body, "testing", testing_block(job_results(api, args.repo, args.run_id, args.attempt)))
    if updated != body:
        api.request("PATCH", f"/repos/{args.repo}/pulls/{args.pr}", {"body": updated})
        print(f"#{args.pr}: Testing section updated")


def main():
    parser = argparse.ArgumentParser()
    commands = parser.add_subparsers(dest="command", required=True)
    opener = commands.add_parser("open")
    opener.add_argument("--repo", required=True)
    opener.add_argument("--branch", required=True)
    opener.add_argument("--base", default="dev")
    opener.add_argument("--head-message", default=os.environ.get("HEAD_MESSAGE", ""))
    opener.add_argument("--fallback-token", action="store_true")
    tester = commands.add_parser("testing")
    tester.add_argument("--repo", required=True)
    tester.add_argument("--pr", type=int, required=True)
    tester.add_argument("--run-id", required=True)
    tester.add_argument("--attempt", default="1")
    args = parser.parse_args()
    try:
        open_command(args) if args.command == "open" else testing_command(args)
    except urllib.error.HTTPError as error:
        print(f"GitHub API error {error.code}: {error.read().decode(errors='replace')[:300]}")
        sys.exit(1)


if __name__ == "__main__":
    main()
