#!/bin/sh
set -eu

if [ "${CI_XCODEBUILD_ACTION:-}" = "archive" ] && [ -n "${CI_BUILD_NUMBER:-}" ]; then
    cd "$CI_PRIMARY_REPOSITORY_PATH"
    ./upload-testflight.swift --build-number "$CI_BUILD_NUMBER" --set-build-number-only
fi
