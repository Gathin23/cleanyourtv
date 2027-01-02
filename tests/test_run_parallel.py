"""The parallel suite runner (#5220): it must find every test file, run each
one on its own, and read back how many tests that file ran - a file that
runs no tests has to fail the run, not pass silently.

Run from the repository root: python3 -m unittest discover -s tests -v
"""
import tempfile
import unittest
from pathlib import Path

import run_parallel


class RunParallelTest(unittest.TestCase):
    def test_it_finds_only_test_files_in_name_order(self):
        with tempfile.TemporaryDirectory() as tmp:
            for name in ("test_b.py", "test_a.py", "helper.py", "run_parallel.py"):
                Path(tmp, name).write_text("", encoding="utf-8")
            found = [path.name for path in run_parallel.test_files(tmp)]
        self.assertEqual(found, ["test_a.py", "test_b.py"])

    def test_each_file_gets_its_own_discover_command(self):
        command = run_parallel.command_for("tests/test_agents_md.py", python="python3")
        self.assertEqual(command, ["python3", "-m", "unittest", "discover",
                                   "-s", "tests", "-p", "test_agents_md.py"])

    def test_it_reads_the_ran_count_back(self):
        self.assertEqual(run_parallel.ran_count("Ran 28 tests in 3.409s\n\nOK\n"), 28)
        self.assertEqual(run_parallel.ran_count("Ran 1 test in 0.001s\n\nOK\n"), 1)
        self.assertEqual(run_parallel.ran_count("Ran 0 tests in 0.000s\n\nOK\n"), 0)
        self.assertIsNone(run_parallel.ran_count("ImportError: no module named x\n"))


if __name__ == "__main__":
    unittest.main()
