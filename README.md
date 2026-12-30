<div align="center">

<img src="docs/assets/icon.png" alt="ClassFlow Icon" width="96" height="96" />

# ClassFlow

**A local-first academic timetable, attendance tracker, and AI study planner for Android & iOS.**

*Built with native Jetpack Compose + AGSL Liquid Glass on Android, and native SwiftUI + WidgetKit + Live Activities on iOS.*

<p>
  <a href="https://github.com/anish0509/ClassFlow/releases">
    <img src="https://img.shields.io/badge/version-1.0.0-0A84FF?style=for-the-badge" alt="Version 1.0.0" />
  </a>
  <a href="android/">
    <img src="https://img.shields.io/badge/Android-Kotlin%20%2B%20Compose-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android Kotlin Compose" />
  </a>
  <a href="ios/">
    <img src="https://img.shields.io/badge/iOS-SwiftUI%20%2B%20WidgetKit-111111?style=for-the-badge&logo=apple&logoColor=white" alt="iOS SwiftUI" />
  </a>
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/License-All%20Rights%20Reserved-64748B?style=for-the-badge" alt="All Rights Reserved" />
  </a>
  <a href="https://github.com/anish0509/ClassFlow/actions/workflows/ci.yml">
    <img src="https://img.shields.io/github/actions/workflow/status/anish0509/ClassFlow/ci.yml?style=for-the-badge&label=CI" alt="CI Status" />
  </a>
</p>

[Features](#-key-features) • [Screenshots](#-screenshots) • [Architecture](#-tech-stack--architecture) • [Build & Run](#-building--running) • [Contributing](CONTRIBUTING.md)

</div>

---

## ✨ Overview

**ClassFlow** brings iOS-grade **Liquid Glass** ergonomics and strict **local-first privacy** to university schedule management. Everything — semesters, classes, attendance logs, tasks, exams, holidays, and syllabus progress — lives locally on your device in **Room / SQLite**, with zero accounts, zero ads, and zero cloud tracking.

On Android, custom **AGSL RuntimeShaders** (`API 33+`) with smooth `RenderEffect` fallbacks drive optical lens refraction, specular highlights, and fluid spring menus. On iOS, native **SwiftUI**, **SQLite3**, **WidgetKit**, and **ActivityKit** power interactive Dynamic Island live countdowns and matching Liquid Glass chrome.

---

## 📱 Screenshots

<div align="center">

| Today View | Week Timetable | Course Details & Goal Menu |
| :---: | :---: | :---: |
| <img src="docs/screenshots/today.png" width="215" alt="Today View" /> | <img src="docs/screenshots/week.png" width="215" alt="Week Timetable" /> | <img src="docs/screenshots/course-details.png" width="215" alt="Course Details & Attendance Goal" /> |

| Flow AI Assistant | Home Widgets Preview | Settings |
| :---: | :---: | :---: |
| <img src="docs/screenshots/flow-ai.png" width="215" alt="Flow AI Assistant" /> | <img src="docs/screenshots/widgets.png" width="215" alt="Home Screen Widgets" /> | <img src="docs/screenshots/settings.png" width="215" alt="Settings" /> |

</div>

---

## 🚀 Key Features

- **Liquid Glass UI System**: Native AGSL lens refraction, progressive top-bar edge blur, spring-physics bottom bar tabs & search/add orbs on Android; adaptive `.liquidGlass` chrome and matching Dark/Light theme switching on iOS.
- **Timetable, Holidays & Class Shifting**: Active-semester scoping, 1-Day / 3-Day / Week / Month views, academic holiday skipping, extra classes, class cancellation, and one-tap slot shifting.
- **Smart Attendance & Safe Bunk Forecasting**: Track `Present`, `Absent`, `Cancelled`, or unmarked lectures with per-course target goals (`60%–100%`), animated progress rings, and instant *"can miss X classes"* or *"attend next Y consecutive classes"* calculations.
- **Lock-Screen & Live Class Actions**:
  - Mark **Present**, **Absent**, or **Cancelled** directly from class notification action buttons.
  - Persistent **Live Ongoing-Class Countdown** (Android ongoing chronometer notification & iOS **Live Activity / Dynamic Island**).
- **Flow AI & Syllabus Planner**:
  - Works **offline** via a deterministic local command orchestrator for schedule queries, attendance stats, and quick actions.
  - Optional **Bring-Your-Own-Key (BYOK) Gemini** integration (`gemini-2.5-flash`, `gemini-2.5-flash-lite`, `gemini-2.5-pro`) to extract timetables from screenshots/PDFs, generate structured **Syllabus Unit/Topic Checklists**, and auto-schedule revision blocks into free timetable gaps.
- **Transparent Home Widgets**: Minimalist Jetpack Glance (Android) and WidgetKit (iOS) widgets for Today's Classes and Pending Tasks, with quick attendance/task callbacks on Android and App Group timeline snapshots on iOS.
- **Portable Backups & Calendar Export**:
  - Share or import schedules via **QR Code**, **QR Screenshot scanning** (ML Kit / ZXing on Android, VisionKit on iOS), `.json`, or compact `.cf1` archives.
  - Optional **Auto-Backup (`.cf1`)** folder mirroring and RFC 5545 **`.ics` Calendar Export**.

---

## 🛠️ Tech Stack & Architecture

| Layer | Android (`android/`) | iOS (`ios/`) |
| :--- | :--- | :--- |
| **Language & UI** | Kotlin 1.9, Jetpack Compose (BOM `2024.10.01`), Material 3 | Swift 5 (Xcode) / Swift 6 (SwiftPM Preview), SwiftUI |
| **Graphics & Glass** | Custom AGSL Shaders (`glass_material`, `rect_refraction`, `rounded_rect_sdf`, specular/ripple), RenderEffect, Haze `0.6.0` | SwiftUI Materials, custom `GlassSurfaceModifier` & `NativeGlassControls` |
| **Persistence** | Room `2.6.1` (SQLite), SharedPreferences, Android Keystore (`AES-GCM`) | Native `SQLite3` engine + typed DAOs (`TimetableDatabase`), Keychain |
| **DI & State** | Hilt `2.50`, Kotlin Coroutines & `StateFlow` | `ObservableObject` stores (`TimetableStore`, `ThemeManager`) |
| **AI & Scanning** | Google Generative AI SDK (`0.9.0`), ML Kit Barcode, ZXing | URLSession Gemini client, `VisionKit`, `CoreImage`, `PDFKit` |
| **Widgets & Live UI** | Jetpack Glance `1.0.0`, Notification actions & chronometer | `WidgetKit`, `ActivityKit` (Dynamic Island & Lock Screen), `UserNotifications` |
| **Backups & Privacy** | `.cf1` / Unified JSON backup, SAF mirror, RFC 5545 `.ics` | `.cf1` / Unified JSON backup, `PrivacyInfo.xcprivacy`, RFC 5545 `.ics` |

<details>
<summary><strong>📂 Repository Layout</strong></summary>

```text
ClassFlow/
├── android/
│   ├── app/src/main/
│   │   ├── assets/agsl/               # AGSL material, blur, ripple & refraction shaders
│   │   ├── java/com/anish18/classflow/
│   │   │   ├── core/
│   │   │   │   ├── ai/                # Deterministic & Gemini hybrid Flow AI orchestrators
│   │   │   │   ├── alarm/             # Reminder alarms, notification actions, live countdown
│   │   │   │   ├── auth/              # Android Keystore AES-256-GCM Gemini API key encryption
│   │   │   │   ├── data/              # Room DAOs, models, repositories & revision planner
│   │   │   │   ├── designsystem/      # Liquid Glass shaders, menus, dialogs & controls
│   │   │   │   ├── sync/              # .cf1 auto-backup, canonical checksums & compression
│   │   │   │   └── widgets/           # Jetpack Glance Classes & Tasks home widgets
│   │   │   └── features/              # Home, Schedule, Courses, CourseDetail, FlowAI, Holidays, Deadlines, Settings, Help, About
│   │   └── res/                       # Drawables, widget layouts & adaptive launcher icons
│   └── app/src/test/                  # JUnit unit tests (backup, AI, notifications, revision planner, core helpers)
├── ios/
│   ├── ClassFlow/
│   │   ├── App/                       # App entry point & tab navigation shell
│   │   ├── Core/                      # SQLite3 DAOs, models, DesignSystem, Auto-Backup, Notifications & Live Activities
│   │   └── Features/                  # Home, Schedule, Courses, FlowAI, Sheets, Settings
│   ├── ClassFlowWidget/               # WidgetKit timeline extensions & Dynamic Island Live Activity
│   ├── MacPreview/                    # macOS SwiftPM preview host (ClassFlowPreview)
│   └── Tests/                         # XCTest database, store & UI test suites
├── docs/
│   ├── assets/                        # README launcher artwork
│   └── screenshots/                   # Verified v1.0.0 screenshots
├── .github/                           # Issue/PR templates & GitHub Actions CI
├── CONTRIBUTING.md
├── LICENSE
└── README.md
```

</details>

---

## 📦 Building & Running

### Android

**Prerequisites:** Android Studio Ladybug+ (or JDK 17 + Android SDK Platform 35, `minSdk 26`).

```bash
cd android

# Run unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug

# Build & install minified release APK onto a connected device
./gradlew installRelease
```

> Release builds require `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` entries in `android/local.properties` (or matching environment variables); unsigned release builds are disallowed when signing credentials are absent.

### iOS & macOS Preview

**Prerequisites:** Xcode (`IPHONEOS_DEPLOYMENT_TARGET = 26.0`, Apple Silicon Mac) for the iOS targets, or Swift 6 / macOS 15+ for the SwiftPM desktop preview.

1. Open [ios/ClassFlow.xcodeproj](ios/ClassFlow.xcodeproj) in Xcode, select the **ClassFlow** scheme, and run on simulator or device.
2. Or build and test from the command line:

```bash
# macOS Swift 6 Preview build
swift build --package-path ios --product ClassFlowPreview

# iOS Simulator build (app, widget extension & test targets)
xcodebuild -project ios/ClassFlow.xcodeproj \
  -scheme ClassFlow \
  -destination 'generic/platform=iOS Simulator' \
  CODE_SIGNING_ALLOWED=NO \
  build-for-testing
```

### Optional Flow AI Setup

To enable cloud timetable/syllabus parsing and AI study schedule generation, open **Settings → Flow AI & Gemini** inside the app and paste your own key from [Google AI Studio](https://aistudio.google.com/app/apikey). Keys remain local to the device and are excluded from backups and exports.

---

## 🔒 Privacy

ClassFlow does not require sign-in and sends zero analytics or timetable telemetry to developer servers. Timetable, attendance, task, and exam databases remain local on your device unless you explicitly share a backup or query Gemini with your own API key.

---

## 🤝 Contributing & License

Contributions, bug reports, and feature ideas are welcome! Please read [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request.

Copyright © 2026 **Anish Kumar**. **All Rights Reserved.** See [LICENSE](LICENSE) for full terms — source code is available for viewing only, and no permission is granted to copy, modify, redistribute, or sell ClassFlow without prior written permission. See [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md) for third-party library and component notices.

---

<div align="center">

Built by **Anish Kumar**

[![GitHub](https://img.shields.io/badge/GitHub-anish0509-181717?style=flat-square&logo=github)](https://github.com/anish0509)
[![LinkedIn](https://img.shields.io/badge/LinkedIn-Anish%20Kumar-0A66C2?style=flat-square&logo=linkedin)](https://www.linkedin.com/in/anish-kumar-94331a324)
[![Instagram](https://img.shields.io/badge/Instagram-%40anish.___18__-E4405F?style=flat-square&logo=instagram&logoColor=white)](https://www.instagram.com/anish.___18__)
[![Email](https://img.shields.io/badge/Email-anish.kmr0509%40gmail.com-EA4335?style=flat-square&logo=gmail&logoColor=white)](mailto:anish.kmr0509@gmail.com)

</div>
