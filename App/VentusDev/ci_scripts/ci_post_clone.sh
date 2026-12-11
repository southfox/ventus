#!/bin/sh
set -eu
defaults write com.apple.dt.Xcode IDESkipMacroFingerprintValidation -bool YES
defaults write com.apple.dt.Xcode IDESkipPackagePluginFingerprintValidatation -bool YES

"$CI_PRIMARY_REPOSITORY_PATH/App/Scripts/generate-projects.sh"
