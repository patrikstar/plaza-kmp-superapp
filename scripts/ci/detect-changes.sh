#!/usr/bin/env bash
# Decides which Checks jobs a PR needs, from the list of changed files (one path per line on stdin).
# Writes `android=true|false`, `ios=true|false` and `server=true|false` to $GITHUB_OUTPUT (or stdout when run locally).
#
#   docs, Markdown, brand sources      -> nothing
#   app/android/**                     -> Android only
#   iosApp/** (Swift, Xcode, assets)   -> iOS only
#   server/**, compose.yaml            -> server only
#   anything else (shared Kotlin, Gradle, tokens, CI) -> all  (safe default for unknown paths)
#
# Try locally:  git diff --name-only origin/main | scripts/ci/detect-changes.sh
set -euo pipefail

android=false
ios=false
server=false

while IFS= read -r file; do
  [ -z "$file" ] && continue
  case "$file" in
    docs/* | *.md | design/brand/* | LICENSE | .gitignore | .editorconfig | .gitattributes) ;;
    app/android/*) android=true ;;
    iosApp/*) ios=true ;;
    server/* | compose.yaml) server=true ;;
    *) android=true; ios=true; server=true ;;
  esac
done

out="${GITHUB_OUTPUT:-/dev/stdout}"
{
  echo "android=$android"
  echo "ios=$ios"
  echo "server=$server"
} >> "$out"
echo "Android checks: $android, iOS checks: $ios, server checks: $server"
