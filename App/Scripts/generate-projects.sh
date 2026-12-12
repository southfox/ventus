#!/bin/sh
set -eu

VERSION=2.49.0
SHA256=ae5598b33a19ad1e23e775d6648f97375c3529c970905f489358a21055b65e53
APP_DIR="$(cd "$(dirname "$0")/.." && pwd)"
CACHE="${XCODEGEN_CACHE:-$HOME/Library/Caches/ventus-xcodegen}/$VERSION"

if command -v xcodegen >/dev/null 2>&1 && xcodegen --version | grep -q "$VERSION"; then
    XCODEGEN=xcodegen
else
    XCODEGEN="$CACHE/xcodegen/bin/xcodegen"
    if [ ! -x "$XCODEGEN" ]; then
        mkdir -p "$CACHE"
        curl -sSfL -o "$CACHE/xcodegen.zip" "https://github.com/yonaskolb/XcodeGen/releases/download/$VERSION/xcodegen.zip"
        echo "$SHA256  $CACHE/xcodegen.zip" | shasum -a 256 -c - >/dev/null
        unzip -q -o "$CACHE/xcodegen.zip" -d "$CACHE"
        rm "$CACHE/xcodegen.zip"
    fi
fi

ROOT_DIR="$(cd "$APP_DIR/.." && pwd)"
if [ -z "${CI:-}" ] && git -C "$ROOT_DIR" rev-parse --git-dir >/dev/null 2>&1 \
    && [ -z "$(git -C "$ROOT_DIR" config --get core.hooksPath || true)" ] \
    && [ -d "$ROOT_DIR/.githooks" ]; then
    git -C "$ROOT_DIR" config core.hooksPath .githooks
    echo "Turned on .githooks: the Xcode projects are regenerated after pull, checkout and rebase."
fi

(cd "$APP_DIR" && "$XCODEGEN" generate --spec project.yml --quiet)
(cd "$APP_DIR/VentusDev" && "$XCODEGEN" generate --spec project.yml --quiet)
echo "Generated App/Ventus.xcodeproj and App/VentusDev/VentusDev.xcodeproj with XcodeGen $VERSION."
