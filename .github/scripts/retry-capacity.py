
import argparse
import importlib.util
import os
import time
from pathlib import Path

MAX_ATTEMPTS = 4
CAPACITY_MARKERS = (
    "not acquired by runner",
    "no runner",
    "waiting for a runner",
    "runner of type hosted",
)
FAILED = {"failure", "cancelled", "timed_out", "startup_failure"}


def helpers():
    path = Path(__file__).with_name("post-comments.py")
    spec = importlib.util.spec_from_file_location("post_comments", path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def is_capacity(messages):
    text = " ".join(messages).lower()
    return any(marker in text for marker in CAPACITY_MARKERS)


def decide(attempt, failed_jobs):
    if not failed_jobs:
        return "skip", "no failed jobs"
    real = [name for name, messages in failed_jobs if not is_capacity(messages)]
    if real:
        return "skip", "real failures: " + ", ".join(sorted(real))
    if attempt >= MAX_ATTEMPTS:
        return "give-up", f"still no macOS runner after {MAX_ATTEMPTS - 1} retries"
    return "retry", f"no runner for: {', '.join(sorted(name for name, _ in failed_jobs))}"


def wait_minutes(attempt):
    return 5 * attempt


def failed_jobs(api, repo, run_id, attempt):
    payload = api.request("GET", f"/repos/{repo}/actions/runs/{run_id}/attempts/{attempt}/jobs?per_page=100")
    jobs = []
    for job in payload.get("jobs", []):
        if job.get("conclusion") not in FAILED:
            continue
        try:
            annotations = api.request("GET", f"/repos/{repo}/check-runs/{job['id']}/annotations") or []
        except Exception:
            annotations = []
        messages = [note.get("message", "") for note in annotations if note.get("annotation_level") == "failure"]
        jobs.append((job["name"], messages))
    return jobs


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--repo", required=True)
    parser.add_argument("--run-id", required=True)
    parser.add_argument("--attempt", type=int, required=True)
    parser.add_argument("--no-wait", action="store_true")
    args = parser.parse_args()

    api = helpers()
    action, reason = decide(args.attempt, failed_jobs(api, args.repo, args.run_id, args.attempt))
    print(f"run {args.run_id} attempt {args.attempt}: {action} ({reason})")
    if action == "give-up":
        print(f"::warning title=Runner capacity::{reason}; re-run it by hand later.")
        return
    if action != "retry":
        return
    minutes = wait_minutes(args.attempt)
    if not args.no_wait:
        print(f"Waiting {minutes} minutes before retry {args.attempt} of {MAX_ATTEMPTS - 1}")
        time.sleep(minutes * 60)
    api.request("POST", f"/repos/{args.repo}/actions/runs/{args.run_id}/rerun-failed-jobs")
    print(f"::notice title=Runner capacity::Retry {args.attempt} of {MAX_ATTEMPTS - 1} started ({reason}).")
    summary = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary:
        with open(summary, "a", encoding="utf-8") as handle:
            handle.write(f"Retry {args.attempt} of {MAX_ATTEMPTS - 1} started after {minutes} minutes: {reason}.\n")


if __name__ == "__main__":
    main()
