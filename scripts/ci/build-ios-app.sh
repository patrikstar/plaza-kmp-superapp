#!/usr/bin/env bash
# Builds one iOS app for the simulator, unsigned — the same thing a developer's ⌘B does
# (the "Compile Kotlin Framework" build phase calls Gradle).
#
# Usage: scripts/ci/build-ios-app.sh <scheme> <configuration> [derived-data-dir]
#   scheme:        PlazaCompose | PlazaSwiftUI
#   configuration: Debug | Release
#   env PLAZA_BUILD_NUMBER: CFBundleVersion (optional, default 1 — like a local build)
#
# - generic simulator destination: no specific simulator device needed;
# - ARCHS=arm64: Kotlin builds only iosSimulatorArm64 (no Intel simulator slice);
# - CODE_SIGNING_ALLOWED=NO: no Apple Developer account needed for simulator builds;
# - MARKETING_VERSION / CURRENT_PROJECT_VERSION: the same version and build number as Android (ADR-015).
#   Build settings on the command line override the project and xcconfig values.
set -euo pipefail

scheme="${1:?scheme required}"
configuration="${2:?configuration required}"
derived_data="${3:-build/DerivedData}"
build_number="${PLAZA_BUILD_NUMBER:-1}"
version="$(sed -n 's/^plaza\.version=//p' gradle.properties)"
[ -n "$version" ] || { echo "error: plaza.version not found in gradle.properties" >&2; exit 1; }
echo "Building $scheme $configuration: version $version, build $build_number"

xcodebuild build -quiet \
  -project iosApp/Plaza/Plaza.xcodeproj \
  -scheme "$scheme" \
  -configuration "$configuration" \
  -destination 'generic/platform=iOS Simulator' \
  -derivedDataPath "$derived_data" \
  ARCHS=arm64 \
  CODE_SIGNING_ALLOWED=NO \
  MARKETING_VERSION="$version" \
  CURRENT_PROJECT_VERSION="$build_number"
