#!/usr/bin/env python3
"""Percentile breakpoints of TMDB person popularity, from TMDB's daily person-ID export.

Reads the export (newline-delimited JSON, optionally gzipped) and prints one line of JSON, the
Remote Config value for `people_popularity_breakpoints`:

    {"p90":0.16,"p95":0.26,"p99":0.64,"p999":1.84,"p9999":4.26}

The app compares a person's popularity against these to find the top 10%, 5%, 1%, 0.1% or 0.01%. TMDB publishes no scale for
the number, so the scale is read from the data. Most people sit near zero (about a seventh score
exactly zero), so the breakpoints are over everyone with a score above zero, adults excluded, and
the top tiers are the ones that mean something.

Refuses to print when the export looks wrong, so a bad file cannot publish. With --previous, also
refuses when a breakpoint moved more than --max-ratio times since the published value.
"""

import argparse
import gzip
import json
import sys

# The quantile for each key; the keys are plain identifiers so they work as JSON names in the app.
KEYS = {"p90": 0.9, "p95": 0.95, "p99": 0.99, "p999": 0.999, "p9999": 0.9999}

MIN_PEOPLE = 1_000_000


def read_scores(path):
    opener = gzip.open if path.endswith(".gz") else open
    scores = []
    with opener(path, "rt", encoding="utf-8") as f:
        for line in f:
            line = line.strip()
            if not line:
                continue
            row = json.loads(line)
            popularity = row.get("popularity")
            if row.get("adult") or not isinstance(popularity, (int, float)) or popularity <= 0:
                continue
            scores.append(float(popularity))
    scores.sort()
    return scores


def percentile(sorted_scores, key):
    index = min(len(sorted_scores) - 1, int(len(sorted_scores) * KEYS[key]))
    return sorted_scores[index]


def breakpoints(sorted_scores):
    return {key: round(percentile(sorted_scores, key), 4) for key in KEYS}


def check(new, previous, max_ratio):
    """Returns a list of problems; empty means fine to publish."""
    problems = []
    values = [new[key] for key in KEYS]
    if any(v <= 0 for v in values):
        problems.append("a breakpoint is not above zero")
    if values != sorted(values) or len(set(values)) != len(values):
        problems.append("breakpoints are not strictly increasing")
    for key, old in (previous or {}).items():
        if key in new and old > 0 and not (1 / max_ratio <= new[key] / old <= max_ratio):
            problems.append(f"{key} moved from {old} to {new[key]}, more than {max_ratio}x")
    return problems


def main(argv):
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("export", help="person_ids_*.json or .json.gz")
    parser.add_argument("--previous", help="JSON of the currently published breakpoints")
    parser.add_argument("--max-ratio", type=float, default=3.0)
    parser.add_argument("--min-people", type=int, default=MIN_PEOPLE)
    args = parser.parse_args(argv)

    scores = read_scores(args.export)
    if len(scores) < args.min_people:
        print(f"only {len(scores)} people with a score, expected at least {args.min_people}", file=sys.stderr)
        return 1
    new = breakpoints(scores)
    previous = json.loads(args.previous) if args.previous else None
    problems = check(new, previous, args.max_ratio)
    if problems:
        for problem in problems:
            print(f"refusing to publish: {problem}", file=sys.stderr)
        return 1
    print(json.dumps(new, separators=(",", ":")))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
