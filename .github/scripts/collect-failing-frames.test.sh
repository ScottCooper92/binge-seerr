#!/usr/bin/env bash
# Tests for collect-failing-frames.sh, on a synthetic results directory: no render is needed.
set -euo pipefail
here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
failed=0

r="$tmp/results"
mkdir -p "$r/diffs/pkg/Bad" "$r/rendered/pkg/Bad" "$r/rendered/pkg/Good"
touch "$r/rendered/pkg/Bad/a.png" "$r/rendered/pkg/Bad/b.png" "$r/rendered/pkg/Good/c.png"

"$here/collect-failing-frames.sh" "$r" "$tmp/out" >/dev/null
[[ -f "$tmp/out/rendered/pkg/Bad/a.png" && -f "$tmp/out/rendered/pkg/Bad/b.png" ]] || { echo "FAIL: the failing class's frames should be copied"; failed=1; }
[[ ! -e "$tmp/out/rendered/pkg/Good" ]] || { echo "FAIL: a passing class should not be copied"; failed=1; }

touch "$r/diffs/pkg/Bad/a.png"
"$here/collect-failing-frames.sh" "$r" "$tmp/out2" >/dev/null
[[ -f "$tmp/out2/diffs/pkg/Bad/a.png" ]] || { echo "FAIL: a diff the suite did write should be copied"; failed=1; }

"$here/collect-failing-frames.sh" "$tmp/none" "$tmp/out3" | grep -q 'copied 0 files' || { echo "FAIL: no results should copy nothing"; failed=1; }
[[ ! -e "$tmp/out3" ]] || { echo "FAIL: nothing copied should create nothing"; failed=1; }

if [[ "$failed" -eq 0 ]]; then echo "collect-failing-frames: ok"; fi
exit "$failed"
