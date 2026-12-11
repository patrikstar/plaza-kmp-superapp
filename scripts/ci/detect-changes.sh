#!/usr/bin/env bash
# Decides which Checks jobs a PR needs, from the list of changed files (one path per line on stdin).
# Writes `android=true|false` and `ios=true|false` to $GITHUB_OUTPUT (or stdout when run locally).
#
#   docs, Markdown, brand sources      -> nothing
#   app/android/**                     -> Android only
#   iosApp/** (Swift, Xcode, assets)   -> iOS only
#   anything else (shared Kotlin, Gradle, tokens, CI) -> both  (safe default for unknown paths)
#
# Try locally:  git diff --name-only origin/main | scripts/ci/detect-changes.sh
set -euo pipefail

android=false
ios=false

while IFS= read -r file; do
  [ -z "$file" ] && continue
  case "$file" in
    docs/* | *.md | design/brand/* | LICENSE | .gitignore | .editorconfig | .gitattributes) ;;
    app/android/*) android=true ;;
    iosApp/*) ios=true ;;
    *) android=true; ios=true ;;
  esac
done

out="${GITHUB_OUTPUT:-/dev/stdout}"
{
  echo "android=$android"
  echo "ios=$ios"
} >> "$out"
echo "Android checks: $android, iOS checks: $ios"
