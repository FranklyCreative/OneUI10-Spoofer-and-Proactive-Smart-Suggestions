#!/bin/bash
# Build signed release APK(s) via Gradle (full, play, or all).
# Usage: ./build.sh [full|play|all]
set -euo pipefail
cd "$(dirname "$0")"

TARGET="${1:-full}"
VC=$(sed -n 's/^[[:space:]]*versionCode[[:space:]]*=[[:space:]]*\([0-9][0-9]*\).*/\1/p' app/build.gradle.kts | head -1)
VN=$(sed -n 's/^[[:space:]]*versionName[[:space:]]*=[[:space:]]*"\([^"]*\)".*/\1/p' app/build.gradle.kts | head -1)
echo "Building Features Unlocker v${VN:-unknown} (versionCode ${VC:-unknown}) [target: $TARGET]"

case "$TARGET" in
  full)
    ./gradlew :app:assembleFullRelease
    ;;
  play)
    ./gradlew :app:assemblePlayRelease
    ;;
  all)
    ./gradlew :app:assembleFullRelease :app:assemblePlayRelease
    ;;
  *)
    echo "Usage: $0 [full|play|all]" >&2
    exit 1
    ;;
esac

echo "Built APK(s):"
find app/build/outputs/apk -name '*.apk' -type f | sort
