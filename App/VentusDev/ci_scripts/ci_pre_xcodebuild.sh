#!/bin/sh
set -eu
[ "${CI_XCODEBUILD_ACTION:-}" = "archive" ] && [ -n "${CI_BUILD_NUMBER:-}" ] || exit 0
cd "$CI_PRIMARY_REPOSITORY_PATH/App"
grep -l "<key>CFBundleVersion</key>" *.plist */Info.plist | while IFS= read -r plist; do
    /usr/libexec/PlistBuddy -c "Set :CFBundleVersion $CI_BUILD_NUMBER" "$plist"
done
echo "Ventus Dev build number set to $CI_BUILD_NUMBER."
