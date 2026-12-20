# Third-Party Licenses & Notices

ClassFlow itself is distributed under the [MIT License](LICENSE). This file documents third-party libraries and referenced/ported implementation components used in the repository.

> **Maintainer Note:** Where source comments indicate code adapted from external reference projects without an embedded copyright header or license file in git history, confirm exact upstream author names, repository URLs, and full license texts before publishing release binaries.

## Android Open-Source Dependencies (Apache License 2.0 unless noted)

- **AndroidX & Jetpack Compose / Material 3 / Room / Glance / Hilt** — Apache License 2.0
- **Kotlin Standard Library & Coroutines** — Apache License 2.0
- **Google Gson** (`com.google.code.gson:gson`) — Apache License 2.0
- **Google Generative AI SDK for Android** (`com.google.ai.client.generativeai:generativeai`) — Apache License 2.0
- **ZXing** (`com.google.zxing:core`) — Apache License 2.0
- **Google ML Kit Barcode Scanning / Play Services Code Scanner** — Google ML Kit Terms of Service (proprietary redistributable binaries)
- **Haze** (`dev.chrisbanes.haze:haze`) — Apache License 2.0
- **Inter Font Family** (`android/app/src/main/res/font/inter_*.ttf`) — SIL Open Font License 1.1 (verify font license inclusion if redistributing standalone)

## Ported / Adapted Design System Components (Android)

Source comments in `android/app/src/main/java/com/anish18/classflow/core/designsystem/` reference concepts and presets ported or adapted from:

- **Liquid Glass bottom sheet & AGSL shader patterns** (referenced in `LiquidDialog.kt` as `Liquid GlassAGSL-master`).
- **Glass color model & settings presets** (referenced in `Ios27GlassEffects.kt` as `liquid_glass_color_model.dart` and `liquid_glass_settings.dart`).
- **Backdrop / layer-capture rendering utilities** (`core/designsystem/glass/backdrop/`, `core/designsystem/glass/engine/`, `core/designsystem/glass/menu/`).

Before shipping public releases, add each upstream project's verbatim copyright line, repository URL, and required license text above.

## iOS Platform Dependencies

The iOS app (`ios/`) uses only Apple system frameworks (`SwiftUI`, `SQLite3`, `WidgetKit`, `ActivityKit`, `UserNotifications`, `VisionKit`, `PDFKit`, `CoreImage`, `Security`, `CryptoKit`, `Compression`, `zlib`) and has zero external Swift Package or CocoaPods dependencies.
