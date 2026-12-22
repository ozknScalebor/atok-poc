#!/usr/bin/env bash
# Turns Gatling's console report into Markdown for the GitHub Actions job summary.
# Usage: summary.sh gatling.log users
set -euo pipefail
LOG="$1"; USERS="${2:-?}"
echo "## Load test: ${USERS} simulated field users"
echo
echo '```'
awk '/---- Global Information/{p=1} p&&/^={10,}/{exit} p{print}' "$LOG" | grep -v '^=*$' || true
echo '```'
echo
echo "### Service level objectives"
grep -E '^\[(OK|KO)\]' "$LOG" | sed 's/^\[OK\]/- ✅/; s/^\[KO\]/- ❌/' || echo "- no SLO lines found"
