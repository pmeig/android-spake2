#!/usr/bin/env bash
# Sends library/build/central-staging to the Central Portal as ONE bundle, to be checked and released
# by hand on central.sonatype.com (USER_MANAGED: nothing becomes public by this script).
# Env: CENTRAL_USERNAME and CENTRAL_PASSWORD (a user token of the portal). `--dry-run` only builds the zip.
set -euo pipefail
root=$(cd "$(dirname "$0")/.." && pwd)
staging="$root/library/build/central-staging"
bundle="$root/library/build/central-bundle.zip"
[ -d "$staging/io/github/pmeig/android-spake2" ] || { echo "nothing staged: run the publish task first" >&2; exit 1; }

rm -f "$bundle"
find "$staging" -name 'maven-metadata.xml*' -delete
# A zip made by the JDK: the runners need no zip tool.
jar --create --no-manifest --file "$bundle" -C "$staging" io
echo "bundle: $bundle"
[ "${1:-}" != --dry-run ] || exit 0

: "${CENTRAL_USERNAME:?}" "${CENTRAL_PASSWORD:?}"
files=$(cd "$staging" && find io -type f -name '*.aar')
[ -f "$staging/$files.asc" ] || { echo "the bundle is not signed" >&2; exit 1; }
# The token goes through stdin, never on a command line.
token=$(printf '%s:%s' "$CENTRAL_USERNAME" "$CENTRAL_PASSWORD" | base64 -w0)
printf 'Authorization: Bearer %s' "$token" | curl -fsS -H @- -F "bundle=@$bundle" \
  "https://central.sonatype.com/api/v1/publisher/upload?publishingType=USER_MANAGED"
echo
