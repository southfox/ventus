
import importlib.util
import unittest
from pathlib import Path

SCRIPTS = Path(__file__).resolve().parent.parent
spec = importlib.util.spec_from_file_location("retry_capacity", SCRIPTS / "retry-capacity.py")
retry = importlib.util.module_from_spec(spec)
spec.loader.exec_module(retry)

NO_RUNNER = ["The job was not acquired by Runner of type hosted even after multiple attempts"]


class DecideTests(unittest.TestCase):
    def test_retries_when_only_capacity_failed(self):
        action, reason = retry.decide(1, [("Build iOS", NO_RUNNER), ("Build macOS", NO_RUNNER)])
        self.assertEqual(action, "retry")
        self.assertIn("Build iOS", reason)

    def test_never_retries_real_failures(self):
        action, reason = retry.decide(1, [("Build iOS", NO_RUNNER), ("Tests / Package tests", ["Process completed with exit code 1."])])
        self.assertEqual(action, "skip")
        self.assertIn("Tests / Package tests", reason)

    def test_failure_without_annotations_is_not_capacity(self):
        self.assertEqual(retry.decide(1, [("Build iOS", [])])[0], "skip")

    def test_stops_after_three_retries(self):
        self.assertEqual(retry.decide(3, [("Build iOS", NO_RUNNER)])[0], "retry")
        self.assertEqual(retry.decide(4, [("Build iOS", NO_RUNNER)])[0], "give-up")

    def test_nothing_failed(self):
        self.assertEqual(retry.decide(1, [])[0], "skip")

    def test_wait_grows(self):
        self.assertEqual([retry.wait_minutes(attempt) for attempt in (1, 2, 3)], [5, 10, 15])


if __name__ == "__main__":
    unittest.main()
