#!/bin/sh
set -eu

if [ "${CI_XCODEBUILD_ACTION:-}" = "archive" ]; then
    cd "$CI_PRIMARY_REPOSITORY_PATH"
    VERSION="$(/usr/libexec/PlistBuddy -c 'Print :CFBundleShortVersionString' App/Ventus_App-Info.plist)"
    STAMP="$(TZ=America/Argentina/Buenos_Aires date +%Y%m%d%H%M%S)"
    ./upload-testflight.swift --version "$VERSION" --build-number "$STAMP" --set-build-number-only
fi
