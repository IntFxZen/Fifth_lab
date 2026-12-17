#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
if [[ "${1:-}" != "--skip-gradle" ]]; then
    ./gradlew :composeApp:linkDebugFrameworkIosSimulatorArm64
fi
app_dir="$PWD/iosApp/build/NetworkAnalyzer.app"
framework_dir="$PWD/composeApp/build/bin/iosSimulatorArm64/debugFramework"
mkdir -p "$app_dir"
cp iosApp/Info.plist "$app_dir/Info.plist"
xcrun --sdk iphonesimulator clang -target arm64-apple-ios15.0-simulator \
    -isysroot "$(xcrun --sdk iphonesimulator --show-sdk-path)" -fobjc-arc \
    -F "$framework_dir" iosApp/main.m -o "$app_dir/NetworkAnalyzer" \
    -framework Shared -framework UIKit -framework Foundation -framework Metal \
    -framework QuartzCore -framework CoreText -framework CoreGraphics -framework ImageIO \
    -framework Security -framework UniformTypeIdentifiers -lc++ -lz -lsqlite3 -liconv
codesign --force --sign - "$app_dir"
echo "$app_dir"
