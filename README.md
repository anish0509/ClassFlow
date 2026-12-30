<div align="center">

<img src="docs/assets/app-icon.png" alt="ClassFlow App Icon" width="88" height="88" />

# ClassFlow

**Local-first academic timetable, smart attendance forecaster, and Flow AI planner.**

<sub>Native Kotlin + Compose &amp; AGSL Glass on Android &nbsp;·&nbsp; Native SwiftUI, WidgetKit &amp; Live Activities on iOS</sub>

<br /><br />

<p>
  <a href="https://github.com/anish0509/ClassFlow/releases/tag/v1.0.0"><img src="https://img.shields.io/badge/release-v1.0.0-0A84FF?style=flat-square" alt="Release v1.0.0" /></a>
  <a href="android/"><img src="https://img.shields.io/badge/Android-API%2026%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android API 26+" /></a>
  <a href="ios/"><img src="https://img.shields.io/badge/iOS-SwiftUI-1F2328?style=flat-square&logo=apple&logoColor=white" alt="iOS SwiftUI" /></a>
  <a href="https://github.com/anish0509/ClassFlow/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/anish0509/ClassFlow/ci.yml?style=flat-square&label=CI" alt="CI Status" /></a>
  <img src="https://img.shields.io/badge/tests-64%2F64%20passing-30D158?style=flat-square" alt="64 of 64 tests passing" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-All%20Rights%20Reserved-6E7681?style=flat-square" alt="All Rights Reserved" /></a>
</p>

<p>
  <a href="https://github.com/anish0509/ClassFlow/releases/download/v1.0.0/ClassFlow-v1.0.0-android.apk"><img src="https://img.shields.io/badge/Download%20APK-Android%20v1.0.0-0A84FF?style=for-the-badge&logo=android&logoColor=white" alt="Download Android APK" /></a>
  &nbsp;
  <a href="https://github.com/anish0509/ClassFlow/releases/download/v1.0.0/ClassFlow-v1.0.0-ios-simulator.app.zip"><img src="https://img.shields.io/badge/Download%20App-iOS%20Simulator-1F2328?style=for-the-badge&logo=apple&logoColor=white" alt="Download iOS Simulator App" /></a>
</p>

<p>
  <sub>
    <a href="#overview">Overview</a> &nbsp;·&nbsp;
    <a href="#preview">Preview</a> &nbsp;·&nbsp;
    <a href="#key-features">Features</a> &nbsp;·&nbsp;
    <a href="#flow-ai">Flow AI</a> &nbsp;·&nbsp;
    <a href="#architecture">Architecture</a> &nbsp;·&nbsp;
    <a href="#building--running">Build &amp; Run</a> &nbsp;·&nbsp;
    <a href="#faq">FAQ</a> &nbsp;·&nbsp;
    <a href="https://github.com/anish0509/ClassFlow/releases/tag/v1.0.0">Release Notes</a>
  </sub>
</p>

</div>

<img src="docs/assets/divider.svg" alt="" width="100%" />

## Overview

**ClassFlow** brings crisp **Liquid Glass** ergonomics and strict **local-first privacy** to university schedule management. Everything — semesters, classes, attendance logs, tasks, exams, holidays, and syllabus progress — stays on your device in **Room / SQLite**, with zero accounts, zero ads, and zero cloud tracking.

On Android, custom **AGSL RuntimeShaders** (`API 33+`) with smooth `RenderEffect` fallbacks drive optical refraction, edge blur, and spring-physics menus. On iOS, native **SwiftUI**, **SQLite3**, **WidgetKit**, and **ActivityKit** power Dynamic Island countdowns and matching Liquid Glass chrome across phones and tablets.

---

## Preview

<div align="center">
  <img src="docs/assets/preview.gif" alt="ClassFlow Preview — Today, Week Schedule, Course Details, Flow AI, Widgets, and Settings" width="96%" />
  <br />
  <sub>
    Full resolution:
    <a href="docs/screenshots/today.png">Today</a> ·
    <a href="docs/screenshots/week.png">Week Schedule</a> ·
    <a href="docs/screenshots/course-details.png">Course Details</a> ·
    <a href="docs/screenshots/flow-ai.png">Flow AI</a> ·
    <a href="docs/screenshots/widgets.png">Widgets</a> ·
    <a href="docs/screenshots/settings.png">Settings</a>
  </sub>
</div>

<img src="docs/assets/divider.svg" alt="" width="100%" />

## Key Features

### Schedule & Attendance

> **Fluid Timetables** — Switch cleanly between 1-Day, 3-Day, Week, and Month views scoped to your active semester. Skip academic holidays, add extra classes, cancel lectures, or shift any slot in a single tap.
>
> **Smart Attendance Forecaster** — Log `Present`, `Absent`, or `Cancelled` lectures against per-course target goals (`60%–100%`). Progress rings instantly calculate how many classes you can safely skip or need consecutively to recover.

### Live Controls & Planning

> **Lock-Screen Actions & Dynamic Island** — Mark attendance straight from class notification buttons and follow the active lecture with an ongoing countdown notification on Android or a Dynamic Island Live Activity on iOS.
>
> **Tasks, Exams & Home Widgets** — Track priority deadlines with overdue alerts and inline completion alongside exam room badges. Pin minimalist **Jetpack Glance** (Android) and **WidgetKit** (iOS) widgets for today's classes and pending tasks.

### Native Craft & Privacy

> **Liquid Glass on Both Platforms** — Custom AGSL lens refraction, progressive top-bar blur, and spring-physics navigation bars on Android; adaptive SwiftUI materials with matched Light and Dark themes on iOS. Responsive on compact phones and tablets alike.
>
> **Portable & Strictly Local** — Share or restore timetables via QR codes, screenshot scanning (ML Kit / ZXing on Android, VisionKit on iOS), `.json`, compact `.cf1` auto-backups, and RFC 5545 `.ics` calendar exports.

---

## Flow AI

> **Offline by default, Gemini when you want it.** A deterministic on-device command parser handles schedule queries, attendance math, and quick edits with no API key required. Add your own key from [Google AI Studio](https://aistudio.google.com/app/apikey) in **Settings → Flow AI & Gemini** (`gemini-2.5-flash`, `gemini-2.5-flash-lite`, or `gemini-2.5-pro`) for timetable photo/PDF extraction, structured syllabus checklists, and revision scheduling into free gaps. Batch and destructive changes always wait for confirmation via an interactive preview card.

| Task | Example Prompt |
| :--- | :--- |
| Daily overview | `"Daily briefing"` · `"What's my schedule today?"` |
| Attendance math | `"Which courses are below 75%?"` · `"How many CS-201 classes can I skip?"` |
| Semesters & holidays | `"Create semester sem 7 and switch to it"` · `"Add holiday New Year Day on 2027-01-01"` |
| Tasks & exams | `"Add task Lab Report 3 for PHYS-110 due tomorrow high priority"` |
| Photo / PDF import | Attach a timetable screenshot and ask `"Extract and import these classes into sem 7"` |

<img src="docs/assets/divider.svg" alt="" width="100%" />

## Architecture

<div align="center">
  <img src="docs/assets/architecture-flow.svg" alt="ClassFlow Local-First Architecture Flow" width="100%" />
</div>

<br />

| Layer | Android (`android/`) | iOS (`ios/`) |
| :--- | :--- | :--- |
| **Language & UI** | Kotlin 1.9, Jetpack Compose (BOM `2024.10.01`), Material 3 | Swift 5 (Xcode) / Swift 6 (SwiftPM Preview), SwiftUI |
| **Graphics & Glass** | Custom AGSL Shaders (`glass_material`, `rect_refraction`, `rounded_rect_sdf`, specular/ripple), RenderEffect, Haze `0.6.0` | SwiftUI Materials, `GlassSurfaceModifier` & `NativeGlassControls` |
| **Persistence** | Room `2.6.1` (SQLite), SharedPreferences, Keystore (`AES-256-GCM`) | Native `SQLite3` engine + typed DAOs (`TimetableDatabase`), Keychain |
| **DI & State** | Hilt `2.50`, Kotlin Coroutines & `StateFlow` | `ObservableObject` stores (`TimetableStore`, `ThemeManager`) |
| **AI & Scanning** | Direct Gemini REST client, ML Kit Barcode, ZXing | URLSession Gemini client, `VisionKit`, `CoreImage`, `PDFKit` |
| **Widgets & Live UI** | Jetpack Glance `1.0.0`, Notification actions & chronometer | `WidgetKit`, `ActivityKit` (Dynamic Island & Lock Screen), `UserNotifications` |
| **Verification** | **34** JUnit tests (`backup`, `AI`, `notifications`, `responsive`, `revision planner`) | **30** XCTest tests (`DatabaseTests`, `FlowAiTests`) + XCUITest targets |

<details>
<summary><strong>Repository Structure</strong></summary>

```text
ClassFlow/
├── android/
│   ├── app/src/main/
│   │   ├── assets/agsl/               # AGSL material, blur, ripple & refraction shaders
│   │   ├── java/com/anish18/classflow/
│   │   │   ├── core/
│   │   │   │   ├── ai/                # Offline & Gemini hybrid Flow AI orchestrators
│   │   │   │   ├── alarm/             # Reminder alarms, quick actions & live countdown
│   │   │   │   ├── auth/              # Android Keystore AES-256-GCM key encryption
│   │   │   │   ├── data/              # Room DAOs, models, repositories & revision planner
│   │   │   │   ├── designsystem/      # Glass shaders, menus, sheets, cards & responsive layout
│   │   │   │   ├── sync/              # .cf1 auto-backup, canonical checksums & compression
│   │   │   │   └── widgets/           # Jetpack Glance Classes & Tasks home widgets
│   │   │   └── features/              # home, schedule, courses, coursedetail, flowai, holidays,
│   │   │                              # deadlines, onboarding, settings, help, about
│   │   └── res/                       # Drawables, widget layouts & adaptive launcher icons
│   └── app/src/test/                  # 34 JUnit unit tests
├── ios/
│   ├── ClassFlow/
│   │   ├── App/                       # App entry point & tab navigation shell
│   │   ├── Core/                      # SQLite3 DAOs, models, DesignSystem, Services & Backup
│   │   └── Features/                  # Home, Schedule, Courses, FlowAI, Sheets, Settings
│   ├── ClassFlowWidget/               # WidgetKit extensions & Dynamic Island Live Activity
│   ├── MacPreview/                    # macOS SwiftPM preview host (ClassFlowPreview)
│   └── Tests/                         # 30 XCTest unit tests + UI test suites
├── docs/
│   ├── assets/                        # App icon, preview carousel GIF, architecture SVG & divider
│   └── screenshots/                   # Full-resolution v1.0.0 screenshots
├── .github/                           # Issue/PR templates & GitHub Actions CI
├── CHANGELOG.md
├── CONTRIBUTING.md
├── LICENSE                            # All Rights Reserved
├── SECURITY.md
├── THIRD_PARTY_LICENSES.md
└── README.md
```

</details>

---

## Building & Running

### Android

Requires Android Studio Ladybug+ (or JDK 17 + Android SDK Platform 35, `minSdk 26`).

```bash
cd android

# Run all 34 unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug

# Build minified release APK (uses signing config from local.properties when set)
./gradlew assembleRelease
```

### iOS & macOS Preview

Requires Xcode (`IPHONEOS_DEPLOYMENT_TARGET = 26.0`, Apple Silicon Mac) for iOS targets, or Swift 6 / macOS 15+ for the desktop preview.

```bash
# macOS Swift 6 Preview build
swift build --package-path ios --product ClassFlowPreview

# iOS Simulator build & test bundle
xcodebuild -project ios/ClassFlow.xcodeproj \
  -scheme ClassFlow \
  -destination 'generic/platform=iOS Simulator' \
  CODE_SIGNING_ALLOWED=NO \
  build-for-testing
```

---

## FAQ

<details>
<summary>Does ClassFlow require an account or internet connection?</summary>
<br />
No. Timetable management, attendance forecasting, tasks, exams, reminders, widgets, backups, and offline Flow AI commands all work completely offline with zero account creation.
</details>

<details>
<summary>Where is my Gemini API key stored?</summary>
<br />
Only on your device, encrypted via <strong>Android Keystore (AES-256-GCM)</strong> or the <strong>iOS Keychain</strong>. Keys are excluded from <code>.cf1</code> backups, <code>.json</code> exports, and QR codes. See <a href="SECURITY.md">SECURITY.md</a> for details.
</details>

<details>
<summary>How do I install the iOS Simulator release build?</summary>
<br />
Extract <code>ClassFlow-v1.0.0-ios-simulator.app.zip</code>, then drag <code>ClassFlow.app</code> onto a booted iOS Simulator (or run <code>xcrun simctl install booted ClassFlow.app</code>). To install on a physical iPhone, open <code>ios/ClassFlow.xcodeproj</code> in Xcode and sign with your own Apple Developer team.
</details>

<details>
<summary>Why does Android warn when sideloading the v1.0.0 APK?</summary>
<br />
The published <code>v1.0.0</code> APK is signed with a local debug keystore rather than a Google Play release certificate. Build from source with your own keystore for production distribution.
</details>

---

## Documentation & License

- [SECURITY.md](SECURITY.md) — local-first privacy architecture and API key handling.
- [CHANGELOG.md](CHANGELOG.md) — `v1.0.0` release notes and changes.
- [CONTRIBUTING.md](CONTRIBUTING.md) — issue templates and contribution guidelines.
- [LICENSE](LICENSE) — Copyright © 2026 **Anish Kumar**. **All Rights Reserved.** Source code is available for viewing only; no permission is granted to copy, modify, redistribute, or sell ClassFlow without prior written permission. Third-party notices remain in [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md).

<img src="docs/assets/divider.svg" alt="" width="100%" />

<div align="center">

<sub>Built by <strong>Anish Kumar</strong></sub>

<br />

[![GitHub](https://img.shields.io/badge/GitHub-anish0509-181717?style=flat-square&logo=github)](https://github.com/anish0509)
[![LinkedIn](https://img.shields.io/badge/LinkedIn-Anish%20Kumar-0A66C2?style=flat-square&logo=linkedin)](https://www.linkedin.com/in/anish-kumar-94331a324)
[![Instagram](https://img.shields.io/badge/Instagram-%40anish.___18__-E4405F?style=flat-square&logo=instagram&logoColor=white)](https://www.instagram.com/anish.___18__)
[![Email](https://img.shields.io/badge/Email-anish.kmr0509%40gmail.com-EA4335?style=flat-square&logo=gmail&logoColor=white)](mailto:anish.kmr0509@gmail.com)

</div>
