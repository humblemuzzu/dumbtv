#!/usr/bin/env python3
"""Run every offline script test in parallel across CPU cores.

Usage: python3 tests/run.py [-v]
"""
from concurrent.futures import ThreadPoolExecutor, as_completed
import os
import sys
import time
import unittest


def iter_cases(suite):
    for item in suite:
        if isinstance(item, unittest.TestSuite):
            yield from iter_cases(item)
        else:
            yield item


def run_case(case):
    res = unittest.TestResult()
    t0 = time.monotonic()
    case.run(res)
    return case, res, time.monotonic() - t0


def main():
    verbose = "-v" in sys.argv[1:]
    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    sys.path.insert(0, root)
    cases = list(iter_cases(unittest.TestLoader().discover(os.path.join(root, "tests"), top_level_dir=root)))
    # Start the heaviest fake-TV suites first (LPT scheduling) so they never sit in the tail.
    heavy = ("test_report", "test_restore", "test_debloat", "test_verify", "test_dnsfilter", "test_appui")
    cases.sort(key=lambda c: next((i for i, h in enumerate(heavy) if h in c.id()), len(heavy)))
    workers = min(len(cases) or 1, os.cpu_count() or 4)
    budget = float(os.environ.get("DUMBTV_TEST_MAX_S", "20"))
    t0 = time.monotonic()
    failures, errors = [], []
    with ThreadPoolExecutor(max_workers=workers) as pool:
        futures = [pool.submit(run_case, c) for c in cases]
        for fut in as_completed(futures):
            case, res, dt = fut.result()
            if res.failures or res.errors:
                failures.extend(res.failures)
                errors.extend(res.errors)
                status = "ERROR" if res.errors else "FAIL"
            elif dt > budget:
                failures.append((case, f"Test took {dt:.2f}s (budget {budget:.0f}s); use fast_path() / FakeAdbServer"))
                status = "SLOW"
            else:
                status = "ok"
            if verbose or status != "ok":
                print(f"{case.id()} ... {status} ({dt:.2f}s)", flush=True)
    elapsed = time.monotonic() - t0
    for kind, items in (("ERROR", errors), ("FAIL", failures)):
        for test, tb in items:
            print(f"\n======================================================================\n{kind}: {test}\n----------------------------------------------------------------------\n{tb}", file=sys.stderr)
    print(f"\nRan {len(cases)} tests in {elapsed:.2f}s ({workers} workers)", file=sys.stderr)
    if failures or errors:
        print(f"FAILED (failures={len(failures)}, errors={len(errors)})", file=sys.stderr)
        return 1
    print("OK", file=sys.stderr)
    return 0


if __name__ == "__main__":
    sys.exit(main())
