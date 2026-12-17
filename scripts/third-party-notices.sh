#!/usr/bin/env bash
# Writes the licences of the crates linked into the native library (needs cargo and node).
#   bash scripts/third-party-notices.sh            rewrites the committed file
#   bash scripts/third-party-notices.sh --check    fails when it is stale
set -euo pipefail
cd "$(dirname "$0")/.."
file=library/src/main/notices/META-INF/android-spake2/THIRD-PARTY-NOTICES.txt
generated=$(cargo metadata --locked --format-version 1 --manifest-path rust/Cargo.toml \
  --filter-platform aarch64-linux-android | node scripts/notices.js)
if [ "${1:-}" = --check ]
then
  printf '%s\n' "$generated" | diff -u "$file" - || { echo "stale notices: run scripts/third-party-notices.sh" >&2; exit 1; }
else
  mkdir -p "$(dirname "$file")"
  printf '%s\n' "$generated" > "$file"
  cp LICENSE "$(dirname "$file")/LICENSE"
fi
