#!/bin/bash
set -e
cd "$(dirname "$0")"

killall ClassFlowPreview 2>/dev/null || true

echo "Compiling ClassFlow Mac Preview..."
swift build -c debug --product ClassFlowPreview

mkdir -p ClassFlowPreview.app/Contents/MacOS
cp .build/out/Products/Debug/ClassFlowPreview ClassFlowPreview.app/Contents/MacOS/
chmod +x ClassFlowPreview.app/Contents/MacOS/ClassFlowPreview

# Sign bundle with ad-hoc signature so macOS LaunchServices approves it
codesign --force --deep --sign - ClassFlowPreview.app

echo "Opening ClassFlow Preview Window..."
open -n ClassFlowPreview.app
