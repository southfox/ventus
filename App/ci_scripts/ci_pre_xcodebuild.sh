#!/bin/sh
set -eu

if [ "${CI_XCODEBUILD_ACTION:-}" = "archive" ] && [ -n "${CI_BUILD_NUMBER:-}" ]; then
    cd "$CI_PRIMARY_REPOSITORY_PATH"
    VERSION="$(/usr/libexec/PlistBuddy -c 'Print :CFBundleShortVersionString' App/Ventus_App-Info.plist)"
    ./upload-testflight.swift --version "$VERSION" --build-number "$CI_BUILD_NUMBER" --set-build-number-only
fi
