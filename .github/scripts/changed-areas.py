import argparse
import importlib.util
import os
from pathlib import Path

NOT_APPLE_PREFIXES = ("Android/", "Website/", ".github/", "docs/")
NOT_APPLE_SUFFIXES = (".md",)


def classify(paths):
    android = any(path.startswith("Android/") for path in paths)
    apple = any(
        not path.startswith(NOT_APPLE_PREFIXES) and not path.endswith(NOT_APPLE_SUFFIXES)
        for path in paths
    )
    return {"apple": apple, "android": android}


def changed_files(repo, number):
    path = Path(__file__).with_name("post-comments.py")
    spec = importlib.util.spec_from_file_location("post_comments", path)
    api = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(api)
    files, page = [], 1
    while True:
        batch = api.request("GET", f"/repos/{repo}/pulls/{number}/files?per_page=100&page={page}") or []
        for item in batch:
            files.append(item["filename"])
            if item.get("previous_filename"):
                files.append(item["previous_filename"])
        if len(batch) < 100:
            return files
        page += 1


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--repo")
    parser.add_argument("--pr", type=int)
    parser.add_argument("--all", action="store_true")
    args = parser.parse_args()

    if args.all or not args.pr:
        areas = {"apple": True, "android": True}
        files = []
    else:
        files = changed_files(args.repo, args.pr)
        areas = classify(files)

    print(f"{len(files)} changed file(s): apple={areas['apple']} android={areas['android']}")
    output = os.environ.get("GITHUB_OUTPUT")
    if output:
        with open(output, "a", encoding="utf-8") as handle:
            for key, value in areas.items():
                handle.write(f"{key}={'true' if value else 'false'}\n")


if __name__ == "__main__":
    main()
