#!/usr/bin/env python3
"""Tests for people-popularity-breakpoints.py. Run: python3 -I .github/scripts/people-popularity-breakpoints.test.py"""

import gzip
import importlib.util
import json
import os
import tempfile
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location("ppb", os.path.join(HERE, "people-popularity-breakpoints.py"))
ppb = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ppb)


def export(rows, gz=True):
    f = tempfile.NamedTemporaryFile("wb", suffix=".json.gz" if gz else ".json", delete=False)
    f.close()
    opener = gzip.open if gz else open
    with opener(f.name, "wt", encoding="utf-8") as out:
        for row in rows:
            out.write(json.dumps(row) + "\n")
    return f.name


class ReadScores(unittest.TestCase):
    def test_skips_adult_zero_and_missing(self):
        path = export([
            {"adult": False, "popularity": 2.0},
            {"adult": True, "popularity": 9.0},
            {"adult": False, "popularity": 0},
            {"adult": False},
            {"adult": False, "popularity": 1.0},
        ])
        self.assertEqual(ppb.read_scores(path), [1.0, 2.0])

    def test_reads_plain_and_gzip(self):
        rows = [{"adult": False, "popularity": 1.0}]
        self.assertEqual(ppb.read_scores(export(rows, gz=False)), [1.0])
        self.assertEqual(ppb.read_scores(export(rows, gz=True)), [1.0])


class Breakpoints(unittest.TestCase):
    def test_quantiles_of_a_known_ramp(self):
        scores = [i / 10000 for i in range(1, 10001)]  # 0.0001 .. 1.0
        got = ppb.breakpoints(scores)
        self.assertEqual(got["p50"], 0.5001)
        self.assertEqual(got["p90"], 0.9001)
        self.assertEqual(got["p9999"], 1.0)

    def test_check_accepts_a_sound_set(self):
        good = {"p50": 0.03, "p90": 0.15, "p99": 0.6, "p999": 1.8, "p9999": 4.2}
        self.assertEqual(ppb.check(good, None, 3.0), [])
        self.assertEqual(ppb.check(good, {"p50": 0.04, "p99": 0.5}, 3.0), [])

    def test_check_rejects_flat_or_unordered(self):
        flat = {"p50": 0.1, "p90": 0.1, "p99": 0.6, "p999": 1.8, "p9999": 4.2}
        self.assertTrue(ppb.check(flat, None, 3.0))
        zero = {"p50": 0, "p90": 0.1, "p99": 0.6, "p999": 1.8, "p9999": 4.2}
        self.assertTrue(ppb.check(zero, None, 3.0))

    def test_check_rejects_a_big_jump_either_way(self):
        good = {"p50": 0.03, "p90": 0.15, "p99": 0.6, "p999": 1.8, "p9999": 4.2}
        self.assertTrue(ppb.check(good, {"p99": 0.1}, 3.0))
        self.assertTrue(ppb.check(good, {"p99": 6.0}, 3.0))


class Main(unittest.TestCase):
    def test_refuses_a_small_export(self):
        path = export([{"adult": False, "popularity": 1.0}])
        self.assertEqual(ppb.main([path]), 1)


if __name__ == "__main__":
    unittest.main()
