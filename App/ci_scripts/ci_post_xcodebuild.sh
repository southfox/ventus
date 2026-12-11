#!/bin/sh
set -eu

[ "${CI_XCODEBUILD_ACTION:-}" = "archive" ] || exit 0
[ "${CI_XCODEBUILD_EXIT_CODE:-1}" = "0" ] || exit 0

cd "$CI_PRIMARY_REPOSITORY_PATH"
REPOSITORY="${GITHUB_REPOSITORY:-forescoop/ventus}"
VERSION="$(/usr/libexec/PlistBuddy -c 'Print :CFBundleShortVersionString' App/Ventus_App-Info.plist)"
BUILD="$(/usr/libexec/PlistBuddy -c 'Print :CFBundleVersion' App/Ventus_App-Info.plist)"
case "${CI_PRODUCT_PLATFORM:-}" in
    iOS) PLATFORM="iOS (with watchOS, App Clip and widgets)" ;;
    xrOS|visionOS) PLATFORM="visionOS" ;;
    *) PLATFORM="${CI_PRODUCT_PLATFORM:-unknown}" ;;
esac

GH_TOKEN="${GITHUB_TOKEN:-}" /usr/bin/python3 .github/scripts/testflight-notes.py \
    --repo "$REPOSITORY" \
    --sha "$CI_COMMIT" \
    --version "$VERSION" \
    --build "$BUILD" \
    --platform "$PLATFORM" \
    --output App/TestFlight/WhatToTest.en-US.txt \
    || echo "Could not write TestFlight notes; the build itself is not affected."

[ -n "${GITHUB_TOKEN:-}" ] || { echo "GITHUB_TOKEN is not set; skipping GitHub comments."; exit 0; }

GH_TOKEN="$GITHUB_TOKEN" /usr/bin/python3 .github/scripts/post-comments.py \
    --repo "$REPOSITORY" \
    --sha "$CI_COMMIT" \
    --marker "testflight-$BUILD" \
    --title "✈️ TestFlight $VERSION ($BUILD) from Xcode Cloud" \
    --row "$PLATFORM" "Archived; uploading to TestFlight (testers get it once Apple finishes processing)" \
    || echo "Could not post GitHub comments; the build itself is not affected."
