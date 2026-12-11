#!/bin/sh
set -eu

defaults write com.apple.dt.Xcode IDESkipMacroFingerprintValidation -bool YES
defaults write com.apple.dt.Xcode IDESkipPackagePluginFingerprintValidatation -bool YES

"$CI_PRIMARY_REPOSITORY_PATH/App/Scripts/generate-projects.sh"

PROJECT="$CI_PRIMARY_REPOSITORY_PATH/App/Ventus.xcodeproj/project.pbxproj"
sed -i '' \
    -e 's/CODE_SIGN_STYLE = Manual;/CODE_SIGN_STYLE = Automatic;/' \
    -e '/PROVISIONING_PROFILE_SPECIFIER\[sdk=/d' \
    -e '/CODE_SIGN_IDENTITY\[sdk=/d' \
    -e '/PROVISIONING_PROFILE_SPECIFIER = ".*";/d' \
    "$PROJECT"
echo "Switched the cloned project to automatic signing for Xcode Cloud."
