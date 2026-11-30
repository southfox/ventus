#!/bin/sh
set -eu

[ "${CI_XCODEBUILD_ACTION:-}" = "archive" ] || exit 0
[ "${CI_XCODEBUILD_EXIT_CODE:-1}" = "0" ] || exit 0
[ -n "${GITHUB_TOKEN:-}" ] || { echo "GITHUB_TOKEN is not set; skipping GitHub comments."; exit 0; }

cd "$CI_PRIMARY_REPOSITORY_PATH"
VERSION="$(/usr/libexec/PlistBuddy -c 'Print :CFBundleShortVersionString' App/Ventus_App-Info.plist)"
case "${CI_PRODUCT_PLATFORM:-}" in
    iOS) PLATFORM="iOS (with watchOS, App Clip and widgets)" ;;
    *) PLATFORM="${CI_PRODUCT_PLATFORM:-unknown}" ;;
esac

GH_TOKEN="$GITHUB_TOKEN" /usr/bin/python3 .github/scripts/post-comments.py \
    --repo "${GITHUB_REPOSITORY:-southfox/ventus}" \
    --sha "$CI_COMMIT" \
    --marker "testflight-$CI_BUILD_NUMBER" \
    --title "✈️ TestFlight $VERSION ($CI_BUILD_NUMBER) from Xcode Cloud" \
    --row "$PLATFORM" "Archived; uploading to TestFlight (testers get it once Apple finishes processing)" \
    || echo "Could not post GitHub comments; the build itself is not affected."
