# Contributing to ClassFlow

Thanks for helping improve **ClassFlow** across Android and iOS!

## Development Setup

### Android (`android/`)
- **JDK:** 17
- **Android SDK:** Compile & Target SDK 35 (`minSdk 26`)
- Verify changes before opening a PR:
  ```bash
  cd android
  ./gradlew testDebugUnitTest lintDebug assembleDebug
  ```

### iOS (`ios/`)
- **Xcode:** Xcode with iOS 26+ SDK (`IPHONEOS_DEPLOYMENT_TARGET = 26.0`, no external SPM/CocoaPods dependencies)
- Verify changes compile cleanly:
  ```bash
  xcodebuild -project ios/ClassFlow.xcodeproj \
    -scheme ClassFlow \
    -destination 'generic/platform=iOS Simulator' \
    CODE_SIGNING_ALLOWED=NO \
    build
  ```

## Guidelines

1. **Maintain cross-platform parity** where practical — user-facing UI conventions, defaults, and backup formats (`.cf1`, `.json`, `.ics`) should stay compatible between `android/` and `ios/`. ClassFlow is strictly local-first (no cloud accounts and no LAN Sync server).
2. **Preserve Liquid Glass visual quality** in both Light and Dark themes (`API 33+` AGSL path and pre-33 `RenderEffect` fallbacks on Android).
3. **Never commit secrets or machine-specific config** (`local.properties`, `.jks`, API keys, `.DS_Store`, build outputs).
4. Keep commits focused with clear messages (e.g. `fix(android): ...`, `feat(ios): ...`, `docs: ...`) and attach before/after screenshots for UI changes.
