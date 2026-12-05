
import argparse
import json
import math
import os
import subprocess
import tempfile
import sys
import time
import urllib.error
import urllib.request
from datetime import datetime, timezone
from pathlib import Path

API = "https://api.windguru.cz/v1"
SPOTS = [209155, 64141, 43, 49192, 208805, 30616, 68535, 208849, 27, 501000]
MIN_WEIGHT = 0.01
DEFAULT_CUTOFF = 36
REFERENCE_MODEL = "gfs"
VERSION = 1
PROJECT = "ventus-52c5b"
PARAMETER = "windguru_fine_tune"


def get(path, key=None):
    headers = {"Accept": "application/json", "User-Agent": "ventus-fine-tune"}
    if key:
        headers["Authorization"] = f"Bearer {key}"
    request = urllib.request.Request(API + path, headers=headers)
    with urllib.request.urlopen(request, timeout=30) as response:
        return json.load(response)


def parse_time(value):
    return datetime.fromisoformat(value.replace("Z", "+00:00"))


def snapshot(mix, spot, fetched_at):
    return {
        "spot": spot,
        "fetched_at": fetched_at,
        "mix_models": [
            {
                "model": item.get("model"),
                "model_name": item.get("model_name"),
                "run": item.get("run"),
                "resolution_km": item.get("resolution_km"),
                "weight": item.get("weight"),
                "weights": item.get("weights"),
            }
            for item in mix.get("mix_models", [])
        ],
    }


def collect(arguments):
    key = os.environ.get("WINDGURU_API_KEY")
    if not key:
        sys.exit("Set WINDGURU_API_KEY")
    folder = Path(arguments.out)
    folder.mkdir(parents=True, exist_ok=True)
    models = get("/models")
    (folder / "models.json").write_text(json.dumps(models.get("models", []), indent=1), encoding="utf-8")
    stamp = datetime.now(timezone.utc).strftime("%Y%m%dT%H%MZ")
    for spot in arguments.spots or SPOTS:
        try:
            mix = get(f"/forecast/spot/{spot}/mix?weights=1&hours=48&vars=WINDSPD", key)
        except urllib.error.HTTPError as error:
            print(f"{spot}: {error.code}")
            continue
        data = snapshot(mix, spot, stamp)
        (folder / f"mix-{spot}-{stamp}.json").write_text(json.dumps(data, indent=1), encoding="utf-8")
        print(spot, " ".join(f"{m['model']}:{m['weight']}" for m in data["mix_models"]))
        time.sleep(2.5)


def observations(snapshots):
    rows = []
    for data in snapshots:
        models = [m for m in data["mix_models"] if m.get("run") and m.get("resolution_km")]
        if len(models) < 2:
            continue
        newest = max(parse_time(m["run"]) for m in models)
        ages = {m["model"]: round((newest - parse_time(m["run"])).total_seconds() / 3600) for m in models}
        hourly = [m.get("weights") for m in models]
        if all(isinstance(series, list) and series for series in hourly):
            columns = {tuple(series[index] for series in hourly) for index in range(min(len(series) for series in hourly))}
        else:
            columns = {tuple(m.get("weight") or 0 for m in models)}
        for column in columns:
            group = [
                (m["model"], ages[m["model"]], float(weight), float(m["resolution_km"]))
                for m, weight in zip(models, column)
                if weight and weight > 0
            ]
            if len(group) >= 2:
                total = sum(weight for _, _, weight, _ in group)
                rows.append([(n, a, w / total, r) for n, a, w, r in group])
    return rows


def age_factor(age, scale, cutoff):
    if cutoff is not None and age >= cutoff:
        return 0.0
    return 1.0 / (1.0 + age / scale)


def preferences(rows, scale):
    sums = {}
    for group in rows:
        live = [(n, a, w, r) for n, a, w, r in group if w >= MIN_WEIGHT]
        if len(live) < 2 or not any(n == REFERENCE_MODEL for n, *_ in live):
            continue
        reference = next((w * r / age_factor(a, scale, None)) for n, a, w, r in live if n == REFERENCE_MODEL)
        for n, a, w, r in live:
            value = math.log((w * r / age_factor(a, scale, None)) / reference)
            total = sums.setdefault(n, [0.0, 0.0])
            total[0] += value * w
            total[1] += w
    return {n: math.exp(total / count) for n, (total, count) in sums.items() if count}


def predict(group, preference, scale, cutoff):
    weights = {n: preference.get(n, 1.0) * age_factor(a, scale, cutoff) / r for n, a, _, r in group}
    total = sum(weights.values()) or 1
    return {n: value / total for n, value in weights.items()}


def error_of(rows, preference, scale, cutoff):
    worst = 0.0
    for group in rows:
        predicted = predict(group, preference, scale, cutoff)
        worst = max([worst] + [abs(predicted[n] - w) for n, _, w, _ in group])
    return worst


def fit(rows, fixed_scale=None):
    cutoff = DEFAULT_CUTOFF
    best = None
    for tenth in ([int(fixed_scale * 10)] if fixed_scale else range(40, 400)):
        scale = tenth / 10
        preference = preferences(rows, scale)
        error = error_of(rows, preference, scale, cutoff)
        if best is None or error < best[0]:
            best = (error, scale, preference)
    error, scale, preference = best
    return preference, scale, cutoff, error


def build(arguments):
    folder = Path(arguments.input)
    catalogue = json.loads((folder / "models.json").read_text(encoding="utf-8"))
    snapshots = [json.loads(path.read_text(encoding="utf-8")) for path in sorted(folder.glob("mix-*.json"))]
    rows = observations(snapshots)
    preference, scale, cutoff, error = fit(rows, arguments.scale)
    models = []
    for item in catalogue:
        models.append({
            "id": item.get("id"),
            "model": item.get("model"),
            "name": item.get("name") or item.get("model_name") or item.get("model"),
            "resolutionKm": item.get("resolution_km"),
            "periodHours": item.get("period_h"),
            "preference": round(preference.get(item.get("model"), 1.0), 3),
        })
    output = {
        "version": arguments.version,
        "source": "Windguru WG Mix default settings",
        "generatedAt": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
        "ageScaleHours": scale,
        "cutoffHours": cutoff,
        "models": sorted(models, key=lambda model: (model["id"] is None, model["id"])),
    }
    Path(arguments.out).write_text(json.dumps(output, indent=1, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"{len(rows)} observations, {len(models)} models, max error {error:.3f}")
    print("preference", {k: round(v, 3) for k, v in preference.items() if abs(v - 1) > 0.005})
    print("age scale", scale, "cutoff", cutoff)


def published_version(template):
    value = template.get("parameters", {}).get(PARAMETER, {}).get("defaultValue", {}).get("value")
    try:
        return json.loads(value).get("version", 0) if value else 0
    except ValueError:
        return 0


def publish(arguments):
    fine_tune = json.loads(Path(arguments.input).read_text(encoding="utf-8"))
    if fine_tune.get("version", 0) <= 0 or not fine_tune.get("models"):
        sys.exit("invalid fine-tune: needs a positive version and models")
    value = json.dumps(fine_tune, separators=(",", ":"), ensure_ascii=False)
    if arguments.print:
        print(value)
        return
    with tempfile.TemporaryDirectory() as folder:
        folder = Path(folder)
        current = folder / "current.json"
        subprocess.run(["firebase", "remoteconfig:get", "--project", arguments.project, "-o", str(current)], check=True, stdout=subprocess.DEVNULL)
        template = json.loads(current.read_text(encoding="utf-8") or "{}")
        live = published_version(template)
        if fine_tune["version"] <= live and not arguments.force:
            sys.exit(f"version {fine_tune['version']} is not newer than the published version {live}")
        template = {key: template[key] for key in ("conditions", "parameters", "parameterGroups") if key in template}
        template.setdefault("parameters", {})[PARAMETER] = {
            "defaultValue": {"value": value},
            "description": "Windguru WG Mix fine-tune weights (same format as WindguruFineTune.json, newer version wins)",
            "valueType": "JSON",
        }
        (folder / "template.json").write_text(json.dumps(template), encoding="utf-8")
        (folder / "firebase.json").write_text(json.dumps({"remoteconfig": {"template": "template.json"}}), encoding="utf-8")
        subprocess.run(["firebase", "deploy", "--only", "remoteconfig", "--project", arguments.project], check=True, cwd=folder)
    print(f"published {PARAMETER} version {fine_tune['version']} ({len(fine_tune['models'])} models), was {live}")


def main():
    parser = argparse.ArgumentParser()
    commands = parser.add_subparsers(dest="command", required=True)
    collector = commands.add_parser("collect")
    collector.add_argument("--out", required=True)
    collector.add_argument("--spots", type=int, nargs="*")
    builder = commands.add_parser("build")
    builder.add_argument("--input", required=True)
    builder.add_argument("--out", required=True)
    builder.add_argument("--version", type=int, default=VERSION)
    builder.add_argument("--scale", type=float)
    publisher = commands.add_parser("publish")
    publisher.add_argument("--input", required=True)
    publisher.add_argument("--project", default=PROJECT)
    publisher.add_argument("--print", action="store_true")
    publisher.add_argument("--force", action="store_true")
    arguments = parser.parse_args()
    {"collect": collect, "build": build, "publish": publish}[arguments.command](arguments)


if __name__ == "__main__":
    main()
