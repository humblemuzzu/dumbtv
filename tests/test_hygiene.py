"""Guardrails so offline tests stay fast and never reintroduce wall-clock sleeps."""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[1]
TESTS = ROOT / "tests"
SLEEPING_SCRIPTS = tuple(
    p.name for p in sorted((ROOT / "scripts").glob("*.sh")) + [ROOT / "launcher" / "install.sh"]
    if re.search(r"(?m)^\s*(?:[^#\n]*\s)?sleep\b", p.read_text())
)


class TestHygieneTest(unittest.TestCase):
    def test_tests_running_sleeping_scripts_skip_real_sleep(self):
        # Every test invoking a script that calls `sleep` must shim sleep via fast_path()
        # (or a local sleep shim), never stall CI on wall-clock sleeps.
        for path in sorted(TESTS.glob("test_*.py")):
            if path.name in ("test_hygiene.py", "test_start_home.py"):
                continue
            text = path.read_text()
            if not any(s in text for s in SLEEPING_SCRIPTS):
                continue
            if "test_lib.py" == path.name or "fast_path" in text or "bin_dir / 'sleep'" in text:
                continue
            # Only flag tests that invoke scripts via bash subprocesses (not pure static readers).
            if "subprocess.run" in text and "fast_path" not in text:
                # Scripts without sleeps in the exercised path (e.g. debloat.sh --no-reboot,
                # configure.sh, all.sh stubs) are skipped; only flag direct sleeping-script runners.
                used = [s for s in SLEEPING_SCRIPTS if f'"{s}"' in text or f"'{s}'" in text or f"/{s}" in text]
                if any(s not in ("lib.sh", "home.sh") for s in used):
                    self.fail(f"{path.name} runs {used} without fast_path() — add PATH=fast_path(...)")

    def test_no_long_python_sleeps_in_test_helpers(self):
        for path in sorted(TESTS.glob("*.py")):
            if path.name == "test_hygiene.py":
                continue
            for m in re.finditer(r"time\.sleep\(\s*([0-9.]+)\s*\)", path.read_text()):
                self.assertLess(float(m.group(1)), 1.0,
                                f"{path.name} has time.sleep({m.group(1)}) >= 1s; keep fake polling fast")


if __name__ == "__main__":
    unittest.main()
