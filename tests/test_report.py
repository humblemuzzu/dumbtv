"""report/ against two pretend Fire TVs set up from one checkout (#242): each keeps its own
settings snapshot, and restore.sh puts back the values of the TV it runs on.

Run: python3 -m unittest discover -s tests -v
"""
import json
import os
from pathlib import Path
import subprocess
import tempfile
import unittest

from tests._fast import FakeAdbServer, fast_path
from tests.fake_tv import handle as fake_tv_handle

ROOT = Path(__file__).resolve().parents[1]

TVS = {
    "first": {"model": "AFTSSS", "serial": "G070VM1111111111", "android_id": "aaaa1111", "scale": "1.5"},
    "second": {"model": "AFTMM", "serial": "G070VM2222222222", "android_id": "bbbb2222", "scale": "0.75"},
}


class ReportTest(unittest.TestCase):
    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory()
        self.tmp = Path(self._tmp.name)
        self.report = self.tmp / "report"
        self._run = 0
        (self.tmp / "dumbtv.conf").write_text("")

    def tearDown(self):
        self._tmp.cleanup()

    def run_script(self, script, tv, *flags):
        spec = TVS[tv]
        state_path = self.tmp / f"{tv}.json"
        if not state_path.exists():
            state = {
                "packages": {"com.amazon.tv.acr": {"system": True, "enabled": True}},
                "props": {"ro.product.model": spec["model"], "ro.serialno": spec["serial"]},
                "settings": {"secure/android_id": spec["android_id"],
                             "global/window_animation_scale": spec["scale"]},
            }
        else:
            state = json.loads(state_path.read_text())
        self._run += 1
        with FakeAdbServer(self.tmp, lambda a: fake_tv_handle(a, state, lambda _: None),
                           name=f"adb-{self._run}") as adb:
            env = dict(os.environ, ADB=adb, ADB_SERIAL="test-tv:5555",
                       CONF=str(self.tmp / "dumbtv.conf"),
                       REPORT=str(self.report), BOOT_SECONDS="0", PM_WRITE_SECONDS="0", PATH=fast_path())
            result = subprocess.run(["bash", str(ROOT / "scripts" / script), *flags],
                                    env=env, capture_output=True, text=True, timeout=120)
        state_path.write_text(json.dumps(state))
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        return result.stdout + result.stderr, state

    def snapshots(self):
        return {p.parent.name: p.read_text() for p in self.report.glob("*/settings-before-secure.txt")}

    def test_each_tv_gets_its_own_snapshot(self):
        self.run_script("preflight.sh", "first")
        output, _ = self.run_script("preflight.sh", "second")
        self.assertNotIn("already exists", output)
        snapshots = self.snapshots()
        self.assertEqual(len(snapshots), 2, snapshots)
        first = next(text for name, text in snapshots.items() if name.startswith("AFTSSS-"))
        second = next(text for name, text in snapshots.items() if name.startswith("AFTMM-"))
        self.assertIn("android_id=aaaa1111", first)
        self.assertIn("android_id=bbbb2222", second)

    def test_the_folder_name_does_not_carry_the_serial(self):
        self.run_script("preflight.sh", "first")
        names = [p.name for p in self.report.iterdir()]
        self.assertEqual(len(names), 1)
        self.assertNotIn(TVS["first"]["serial"], names[0])

    def test_restore_puts_back_the_values_of_the_tv_it_runs_on(self):
        self.run_script("preflight.sh", "first")
        self.run_script("preflight.sh", "second")
        state = self.tmp / "second.json"
        tightened = json.loads(state.read_text())
        tightened["settings"]["global/window_animation_scale"] = "0.5"
        state.write_text(json.dumps(tightened))
        _, after = self.run_script("restore.sh", "second", "-y")
        self.assertEqual(after["settings"]["global/window_animation_scale"], "0.75")

    def flat_snapshot(self, android_id):
        self.report.mkdir()
        (self.report / "settings-before-secure.txt").write_text(f"android_id={android_id}\nkept=1\n")
        (self.report / "settings-before-global.txt").write_text("window_animation_scale=1.5\n")
        (self.report / "debloat.txt").write_text("com.amazon.tv.acr\tdisabled\n")

    def test_an_older_snapshot_moves_into_the_folder_of_the_tv_it_was_taken_on(self):
        self.flat_snapshot("aaaa1111")
        output, _ = self.run_script("preflight.sh", "first")
        self.assertIn("already exists", output)
        self.assertFalse((self.report / "settings-before-secure.txt").exists())
        (name, text), = self.snapshots().items()
        self.assertTrue(name.startswith("AFTSSS-"))
        self.assertIn("kept=1", text)
        self.assertTrue((self.report / name / "debloat.txt").exists())

    def test_an_older_snapshot_of_another_tv_is_left_for_that_tv(self):
        self.flat_snapshot("aaaa1111")
        output, _ = self.run_script("preflight.sh", "second")
        self.assertIn("another TV", output)
        self.assertTrue((self.report / "settings-before-secure.txt").exists())
        (name, text), = self.snapshots().items()
        self.assertTrue(name.startswith("AFTMM-"))
        self.assertIn("android_id=bbbb2222", text)
        self.assertNotIn("kept=1", text)


if __name__ == "__main__":
    unittest.main()
