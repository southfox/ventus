
import importlib.util
import unittest
from pathlib import Path

SCRIPTS = Path(__file__).resolve().parent.parent
spec = importlib.util.spec_from_file_location("windguru_fine_tune", SCRIPTS / "windguru-fine-tune.py")
tune = importlib.util.module_from_spec(spec)
spec.loader.exec_module(tune)

BARILOCHE = {
    "spot": 209155,
    "mix_models": [
        {"model": "ifs", "run": "2026-12-02T06:00:00Z", "resolution_km": 9, "weight": 0.299},
        {"model": "wrfarg", "run": "2026-12-02T06:00:00Z", "resolution_km": 12, "weight": 0.224},
        {"model": "gfs", "run": "2026-12-02T06:00:00Z", "resolution_km": 13, "weight": 0.207},
        {"model": "icon", "run": "2026-12-02T06:00:00Z", "resolution_km": 13, "weight": 0.186},
        {"model": "gdps", "run": "2026-12-02T00:00:00Z", "resolution_km": 15, "weight": 0.084},
        {"model": "swrfar", "run": "2026-12-01T00:00:00Z", "resolution_km": 3.3, "weight": 0},
    ],
}


class FineTuneTests(unittest.TestCase):
    def test_observations_use_age_from_newest_run(self):
        rows = tune.observations([BARILOCHE])
        ages = {name: age for name, age, _, _ in rows[0]}
        self.assertEqual(ages["gfs"], 0)
        self.assertEqual(ages["gdps"], 6)
        self.assertEqual(ages["swrfar"], 30)

    def test_age_factor(self):
        self.assertEqual(tune.age_factor(0, 12, 30), 1)
        self.assertAlmostEqual(tune.age_factor(12, 12, 30), 0.5)
        self.assertEqual(tune.age_factor(30, 12, 30), 0)

    def test_fit_reproduces_the_mix(self):
        rows = tune.observations([BARILOCHE])
        preference, scale, cutoff, error = tune.fit(rows, 12)
        self.assertEqual(scale, 12)
        self.assertEqual(cutoff, 30)
        self.assertLess(error, 0.005)
        self.assertAlmostEqual(preference["gfs"], 1)
        self.assertAlmostEqual(preference["icon"], 0.898, places=2)

    def test_snapshot_keeps_only_weights(self):
        data = tune.snapshot({"forecasts": [1, 2], "mix_models": [{"model": "gfs", "run": "x", "resolution_km": 13, "weight": 1, "weights": [1]}]}, 1, "t")
        self.assertNotIn("forecasts", data)
        self.assertEqual(set(data["mix_models"][0]), {"model", "model_name", "run", "resolution_km", "weight"})


if __name__ == "__main__":
    unittest.main()
