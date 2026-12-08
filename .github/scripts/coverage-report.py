import argparse
import json
import re
import xml.etree.ElementTree as ET
from pathlib import Path

MARKER = "<!-- ventus-coverage-report -->"
UI_SWIFT = re.compile(r"^\s*import\s+(SwiftUI|WidgetKit|Charts|MapKit|UIKit|AppKit)\b", re.M)
ENTRY_POINTS = {
    "Sources/Ventus/Classes/Service/ForecastAlertMacBackgroundRefresh.swift",
    "Sources/Ventus/Classes/Service/NetworkConnectionMonitor.swift",
    "Sources/Ventus/Classes/Service/ReadForecastInsightIntent.swift",
    "Sources/Ventus/Classes/Service/VentusSpotlightIndexer.swift",
    "Android/app/src/main/java/org/forescoop/ventus/VentusApplication.kt",
    "Android/app/src/main/java/org/forescoop/ventus/util/LocationTracker.kt",
    "Android/wear/src/main/java/org/forescoop/ventus/wear/WearActivity.kt",
}
UI_KOTLIN = re.compile(r"@Composable|^import androidx\.(compose|glance|wear\.compose|wear\.tiles|wear\.protolayout)\.", re.M)


def is_ui(path, text):
    pattern = UI_SWIFT if path.suffix == ".swift" else UI_KOTLIN
    return bool(pattern.search(text))


def logic_file(root, relative):
    if str(relative) in ENTRY_POINTS:
        return False
    path = root / relative
    if not path.is_file():
        return False
    return not is_ui(path, path.read_text(encoding="utf-8", errors="ignore"))


def swift_rows(report, root):
    data = json.loads(Path(report).read_text())
    rows = []
    for entry in data["data"][0]["files"]:
        name = entry["filename"]
        if "/Sources/" not in name or "/.build/" in name:
            continue
        relative = "Sources/" + name.split("/Sources/", 1)[1]
        if not logic_file(root, relative):
            continue
        lines = entry["summary"]["lines"]
        rows.append((relative, lines["covered"], lines["count"]))
    return rows


def kotlin_rows(report, root):
    rows = []
    tree = ET.parse(report)
    sources = {}
    for module in ("core", "app", "wear"):
        base = root / "Android" / module / "src" / "main" / "java"
        if base.is_dir():
            for path in base.rglob("*.kt"):
                sources.setdefault(str(path.relative_to(base)), path.relative_to(root))
    for package in tree.getroot().iter("package"):
        for source in package.iter("sourcefile"):
            key = f"{package.get('name')}/{source.get('name')}"
            relative = sources.get(key)
            if relative is None or not logic_file(root, relative):
                continue
            counter = next((c for c in source.findall("counter") if c.get("type") == "LINE"), None)
            if counter is None:
                continue
            covered = int(counter.get("covered"))
            total = covered + int(counter.get("missed"))
            rows.append((str(relative), covered, total))
    return rows


def percent(covered, total):
    return 100.0 if total == 0 else covered * 100.0 / total


def section(title, rows):
    covered = sum(r[1] for r in rows)
    total = sum(r[2] for r in rows)
    below = sorted((r for r in rows if r[2] and r[1] < r[2]), key=lambda r: (percent(r[1], r[2]), r[0]))
    out = [f"### {title}", "", f"Non-UI files: **{percent(covered, total):.1f}%** of {total} lines covered in {len(rows)} files; {len(below)} below 100%.", ""]
    if below:
        out += ["<details><summary>Files below 100%</summary>", "", "| Coverage | Lines | File |", "| ---: | ---: | --- |"]
        out += [f"| {percent(c, t):.1f}% | {c}/{t} | `{name}` |" for name, c, t in below]
        out += ["", "</details>", ""]
    return out


def build(swift, kotlin):
    lines = [MARKER, "## Test coverage", "", "Covers files that aren't SwiftUI or Compose UI, nor app entry points (#328).", ""]
    if swift is not None:
        lines += section("Swift", swift)
    if kotlin is not None:
        lines += section("Android", kotlin)
    return "\n".join(lines).rstrip() + "\n"


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--swift")
    parser.add_argument("--kotlin", action="append", default=[])
    parser.add_argument("--root", default=".")
    parser.add_argument("--output", required=True)
    args = parser.parse_args()
    root = Path(args.root).resolve()
    swift = swift_rows(args.swift, root) if args.swift and Path(args.swift).is_file() else None
    reports = [k for k in args.kotlin if Path(k).is_file()]
    kotlin = [row for k in reports for row in kotlin_rows(k, root)] if reports else None
    Path(args.output).write_text(build(swift, kotlin))


if __name__ == "__main__":
    main()
