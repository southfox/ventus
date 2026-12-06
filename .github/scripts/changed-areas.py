import argparse
import importlib.util
import json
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


APPLE_PLATFORMS = {
    "iOS": {"scheme": "VentusIOS", "destination": "generic/platform=iOS Simulator"},
    "macOS": {"scheme": "VentusMacOS", "destination": "generic/platform=macOS"},
    "tvOS": {"scheme": "VentusTVOS", "destination": "generic/platform=tvOS Simulator"},
    "visionOS": {"scheme": "VentusVisionOS", "destination": "generic/platform=visionOS Simulator"},
    "watchOS": {"scheme": "VentusWatchOnly", "destination": "generic/platform=watchOS Simulator"},
}
ALL = set(APPLE_PLATFORMS)
WIDGET_PLATFORMS = {"iOS", "macOS", "watchOS"}
RULES = [
    ("Sources/Ventus/Classes/View/TVOS/", {"tvOS"}),
    ("Sources/Ventus/Classes/View/VisionOS/", {"visionOS"}),
    ("Sources/Ventus/Classes/View/WatchOS/", {"watchOS"}),
    ("Sources/Ventus/Classes/View/Widget/", WIDGET_PLATFORMS),
    ("Sources/VentusWidgets/", WIDGET_PLATFORMS),
    ("Sources/", ALL),
    ("Package.swift", ALL),
    ("Package.resolved", ALL),
    ("App/Ventus.xcodeproj/", ALL),
    ("App/Ventus/AppDelegate.swift", {"iOS", "macOS", "tvOS"}),
    ("App/Ventus/VisionVentusApp.swift", {"visionOS"}),
    ("App/Ventus/WatchOnlyApp.swift", {"watchOS"}),
    ("App/Ventus/", ALL),
    ("App/VentusMacOS/", {"macOS"}),
    ("App/VentusTVOS/", {"tvOS"}),
    ("App/VentusVisionOS", {"visionOS"}),
    ("App/VentusWatch", {"watchOS"}),
    ("App/VentusWidgets/VentusMacWidgets.entitlements", {"macOS"}),
    ("App/VentusWidgets/VentusWidgets.entitlements", {"iOS"}),
    ("App/VentusWidgets/", WIDGET_PLATFORMS),
    ("App/VentusClip/", {"iOS"}),
    ("App/Ventus Extension/", {"watchOS"}),
    ("App/Ventus_App", {"iOS"}),
    ("App/Ventus-iOS.xctestplan", {"iOS"}),
]


def apple_platforms(paths):
    found = set()
    for path in paths:
        for prefix, platforms in RULES:
            if path.startswith(prefix):
                found |= platforms
                break
    return found


def build_matrix(platforms):
    return [dict(platform=name, **APPLE_PLATFORMS[name]) for name in APPLE_PLATFORMS if name in platforms]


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
    parser.add_argument("--files", help="file with one changed path per line")
    args = parser.parse_args()

    if args.files and not args.all:
        files = [line.strip() for line in Path(args.files).read_text(encoding="utf-8").splitlines() if line.strip()]
        areas = classify(files)
        platforms = apple_platforms(files) if areas["apple"] else set()
    elif args.all or not args.pr:
        areas = {"apple": True, "android": True}
        platforms = set(ALL)
        files = []
    else:
        files = changed_files(args.repo, args.pr)
        areas = classify(files)
        platforms = apple_platforms(files) if areas["apple"] else set()

    matrix = build_matrix(platforms)
    names = ", ".join(entry["platform"] for entry in matrix) or "none"
    print(f"{len(files)} changed file(s): apple={areas['apple']} android={areas['android']} builds={names}")
    output = os.environ.get("GITHUB_OUTPUT")
    if output:
        with open(output, "a", encoding="utf-8") as handle:
            for key, value in areas.items():
                handle.write(f"{key}={'true' if value else 'false'}\n")
            handle.write(f"builds={json.dumps(matrix)}\n")
            handle.write(f"has-builds={'true' if matrix else 'false'}\n")


if __name__ == "__main__":
    main()
