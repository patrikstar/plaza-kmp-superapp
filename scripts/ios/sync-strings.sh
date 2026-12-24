#!/usr/bin/env bash
# Puts the strings of the SwiftUI code into Localizable.xcstrings, as Xcode does after ⌘B: new keys are added, unused
# ones removed. Build first (scripts/ci/build-ios-app.sh PlazaSwiftUI Debug): the compiler lists the strings it saw.
#
# Usage: scripts/ios/sync-strings.sh [derived-data-dir]
set -euo pipefail

cd "$(dirname "$0")/../.."
derived_data="${1:-build/DerivedData}"
objects="$derived_data/Build/Intermediates.noindex/Plaza.build/Debug-iphonesimulator/PlazaSwiftUI.build"

arguments=()
while IFS= read -r file; do
  arguments+=(--stringsdata "$file")
done < <(find "$objects" -name '*.stringsdata' 2>/dev/null)
[ "${#arguments[@]}" -gt 0 ] || { echo "error: no .stringsdata in $objects; build PlazaSwiftUI first" >&2; exit 1; }

xcrun xcstringstool sync iosApp/Plaza/PlazaSwiftUI/Localizable.xcstrings "${arguments[@]}"
