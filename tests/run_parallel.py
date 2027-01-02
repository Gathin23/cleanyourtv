"""Run the unittest suite one test file per process, several files at a time.

CI used to run `python -m unittest discover -s tests -v`, which walks the
4,000+ tests in this folder one after another in a single process (#5220).
The files are independent, so this runner gives each `tests/test_*.py` its
own `unittest discover` process and keeps `--jobs` of them busy at once.

A file fails the run when its process exits non-zero or when it reports
running no tests at all, so a file that stops being discovered cannot pass
silently. Output from passing files is dropped; a failing file's full
output is printed, then a one-line summary of files, tests and failures.

Run from the repository root, with the same interpreter CI uses:
tools/venv/bin/python tests/run_parallel.py
"""
import argparse
import concurrent.futures
import os
import re
import subprocess
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
TESTS = ROOT / "tests"
RAN = re.compile(r"^Ran (\d+) tests? in ", re.M)


def test_files(tests_dir=TESTS):
    """Every discoverable test file, in name order."""
    return sorted(Path(tests_dir).glob("test_*.py"))


def command_for(path, python=sys.executable):
    """The single-file discover command, run from the repository root."""
    return [python, "-m", "unittest", "discover", "-s", "tests", "-p", Path(path).name]


def ran_count(output):
    """How many tests a discover run reported, or None when it reported none."""
    match = RAN.search(output)
    return int(match.group(1)) if match else None


def run_one(path, python=sys.executable, cwd=ROOT):
    """Run one test file; return (name, returncode, tests run, combined output)."""
    done = subprocess.run(command_for(path, python), cwd=cwd,
                          stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
    return Path(path).name, done.returncode, ran_count(done.stdout), done.stdout


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--jobs", type=int, default=os.cpu_count() or 1,
                        help="test files to run at once (default: one per CPU)")
    args = parser.parse_args(argv)
    files = test_files()
    if not files:
        print("no tests/test_*.py files found", file=sys.stderr)
        return 1
    jobs = max(1, min(args.jobs, len(files)))
    started = time.monotonic()
    failures = []
    total = 0
    with concurrent.futures.ThreadPoolExecutor(max_workers=jobs) as pool:
        for name, code, ran, output in pool.map(run_one, files):
            total += ran or 0
            if code != 0 or not ran:
                failures.append(name)
                print(f"\n===== {name} (exit {code}, ran {ran or 0}) =====\n{output}")
    elapsed = time.monotonic() - started
    print(f"{len(files)} test files, {total} tests, {len(failures)} failing "
          f"({', '.join(failures) if failures else 'none'}) in {elapsed:.1f}s "
          f"with {jobs} jobs")
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
