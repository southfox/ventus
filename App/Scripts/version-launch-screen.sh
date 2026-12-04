#!/bin/sh
set -eu

PLIST="${TARGET_BUILD_DIR}/${INFOPLIST_PATH}"
RESOURCES="${TARGET_BUILD_DIR}/${UNLOCALIZED_RESOURCES_FOLDER_PATH}/Base.lproj"
BASE="VentusLaunchScreen"

[ -e "${RESOURCES}/${BASE}.nib" ] || exit 0

VERSION=$(/usr/libexec/PlistBuddy -c "Print :CFBundleShortVersionString" "$PLIST")
NAME="${BASE}-$(printf '%s' "$VERSION" | tr -c 'A-Za-z0-9' '-')"

find "$RESOURCES" -maxdepth 1 -name "${BASE}-*.nib" ! -name "${NAME}.nib" -exec rm -rf {} +
rm -rf "${RESOURCES}/${NAME}.nib"
cp -R "${RESOURCES}/${BASE}.nib" "${RESOURCES}/${NAME}.nib"
/usr/libexec/PlistBuddy -c "Set :UILaunchStoryboardName ${NAME}" "$PLIST"
echo "Launch screen: ${NAME}"
