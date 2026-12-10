#!/usr/bin/env bash
# Gathers the rendered images of the failing screenshot frames, so a red shard uploads something to look at.
#
# The suite names a diff image for a failing frame and creates its directory, but writes no PNG there (#3087).
# The rendered image is written for every frame of a run, which is about 1350 PNGs on a full run, so uploading
# all of them is too much. A directory under `diffs/` marks a class with a failure: this copies that class's
# rendered images, and any diff PNG the suite did write, into <out dir>, keeping the relative paths.
#
# Usage: collect-failing-frames.sh <results dir> <out dir>
# <results dir> is `…/testDebugScreenshotsDefaultTestSuite/results`, with `diffs/` and `rendered/` under it.
# It prints how many files it copied, and exits 0 when there is nothing to copy.
set -euo pipefail

results="${1:?results dir}"
out="${2:?out dir}"
diffs="$results/diffs"
rendered="$results/rendered"
copied=0

if [[ -d "$diffs" ]]; then
  while IFS= read -r dir; do
    rel="${dir#"$diffs"/}"
    [[ "$dir" == "$diffs" ]] && continue
    for src in "$dir" "$rendered/$rel"; do
      [[ -d "$src" ]] || continue
      kind="rendered"
      [[ "$src" == "$dir" ]] && kind="diffs"
      while IFS= read -r png; do
        dest="$out/$kind/$rel"
        mkdir -p "$dest"
        cp "$png" "$dest/"
        copied=$((copied + 1))
      done < <(find "$src" -maxdepth 1 -type f -name '*.png' | sort)
    done
  done < <(find "$diffs" -mindepth 1 -type d | sort)
fi

echo "copied $copied files to $out"
