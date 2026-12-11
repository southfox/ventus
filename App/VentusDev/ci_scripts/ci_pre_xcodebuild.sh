#!/bin/sh
set -eu
[ "${CI_XCODEBUILD_ACTION:-}" = "archive" ] || exit 0
STAMP="$(TZ=America/Argentina/Buenos_Aires date +%Y%m%d%H%M%S)"
cd "$CI_PRIMARY_REPOSITORY_PATH/App"
grep -l "<key>CFBundleVersion</key>" *.plist */Info.plist | while IFS= read -r plist; do
    /usr/libexec/PlistBuddy -c "Set :CFBundleVersion $STAMP" "$plist"
done
echo "Ventus Dev build number set to $STAMP."
