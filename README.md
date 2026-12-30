<div align="center">

<img src="docs/assets/hero-banner.svg" alt="ClassFlow — Local-first academic timetable, smart attendance forecaster, and Flow AI planner for Android & iOS" width="100%" />

<br />

<p>
  <a href="https://github.com/anish0509/ClassFlow/releases/tag/v1.0.0">
    <img src="https://img.shields.io/badge/Release-v1.0.0-0A84FF?style=for-the-badge" alt="Release v1.0.0" />
  </a>
  <a href="android/">
    <img src="https://img.shields.io/badge/Android-Kotlin%20%2B%20Compose-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android Kotlin Compose" />
  </a>
  <a href="ios/">
    <img src="https://img.shields.io/badge/iOS-SwiftUI%20%2B%20WidgetKit-111111?style=for-the-badge&logo=apple&logoColor=white" alt="iOS SwiftUI" />
  </a>
  <a href="https://github.com/anish0509/ClassFlow/actions/workflows/ci.yml">
    <img src="https://img.shields.io/github/actions/workflow/status/anish0509/ClassFlow/ci.yml?style=for-the-badge&label=CI" alt="CI Status" />
  </a>
  <img src="https://img.shields.io/badge/Tests-64%2F64%20passing-30D158?style=for-the-badge" alt="Tests 64 of 64 passing" />
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/License-All%20Rights%20Reserved-64748B?style=for-the-badge" alt="All Rights Reserved" />
  </a>
</p>

<p>
  <a href="https://github.com/anish0509/ClassFlow/releases/download/v1.0.0/ClassFlow-v1.0.0-android.apk"><strong>⬇ Download Android APK (v1.0.0)</strong></a>
  &nbsp;•&nbsp;
  <a href="https://github.com/anish0509/ClassFlow/releases/download/v1.0.0/ClassFlow-v1.0.0-ios-simulator.app.zip"><strong>⬇ Download iOS Simulator App</strong></a>
  &nbsp;•&nbsp;
  <a href="https://github.com/anish0509/ClassFlow/releases/tag/v1.0.0"><strong>Release Notes</strong></a>
</p>

<p>
  <a href="#-live-walkthrough">Walkthrough</a> •
  <a href="#-feature-matrix">Features</a> •
  <a href="#-screenshots">Screenshots</a> •
  <a href="#-architecture">Architecture</a> •
  <a href="#-flow-ai-commands">Flow AI</a> •
  <a href="#-building--running">Build &amp; Run</a> •
  <a href="#-faq">FAQ</a>
</p>

</div>

<img src="docs/assets/divider.svg" alt="" width="100%" />

## ✨ Why ClassFlow?

Most student planners lock basic attendance math behind accounts, ads, or sluggish cross-platform web views. **ClassFlow** is built **100% natively on both Android and iOS**, keeps every lecture, log, deadline, and exam **strictly on your device**, and wraps everything in smooth, responsive **Liquid Glass** surfaces.

- **Zero accounts, zero ads, zero telemetry** — Room (SQLite) on Android, native SQLite3 on iOS.
- **Native GPU glass rendering** — Custom AGSL `RuntimeShader` optical refraction (`API 33+`) on Android with smooth `RenderEffect` fallbacks; native SwiftUI materials on iOS.
- **Instant offline assistance** — Query schedules, calculate safe bunks, create tasks, or add holidays with zero API key; optionally bring your own **Gemini 2.5** key for photo/PDF timetable import and revision planning.
- **Always one glance away** — Transparent home widgets, lock-screen attendance buttons, ongoing live countdown notifications, and iOS Dynamic Island Live Activities.

---

## 🎬 Live Walkthrough

<div align="center">
  <img src="docs/assets/walkthrough.gif" alt="ClassFlow interactive walkthrough showcasing Today, Week Schedule, Course Details, Flow AI, Widgets, and Settings" width="92%" />
</div>

---

## 📱 Screenshots

<div align="center">

| Today Timeline | Week Schedule | Course Details & Goal |
| :---: | :---: | :---: |
| <img src="docs/screenshots/today.png" width="225" alt="Today View" /> | <img src="docs/screenshots/week.png" width="225" alt="Week Schedule" /> | <img src="docs/screenshots/course-details.png" width="225" alt="Course Details & Attendance Goal" /> |

| Flow AI Planner | Home Screen Widgets | Settings & Backups |
| :---: | :---: | :---: |
| <img src="docs/screenshots/flow-ai.png" width="225" alt="Flow AI Assistant" /> | <img src="docs/screenshots/widgets.png" width="225" alt="Home Screen Widgets" /> | <img src="docs/screenshots/settings.png" width="225" alt="Settings" /> |

</div>

<img src="docs/assets/divider.svg" alt="" width="100%" />

## 📊 Feature Matrix

| Capability | Android (`android/`) | iOS (`ios/`) |
| :--- | :---: | :---: |
| Active-semester scoping & multi-semester switching | ✅ | ✅ |
| 1-Day / 3-Day / Week / Month schedule views | ✅ | ✅ |
| Academic holidays, extra classes, slot shifting & cancellation | ✅ | ✅ |
| Attendance goals (`60%–100%`) + safe bunk / recovery math | ✅ | ✅ |
| Tasks (priorities, overdue alerts, inline completion) & Exams | ✅ | ✅ |
| Lock-screen quick actions (`Present` / `Absent` / `Cancelled`) | ✅ | ✅ |
| Live ongoing-class countdown | ✅ Notification Chronometer | ✅ Dynamic Island / Live Activity |
| Transparent Home Widgets (Classes & Pending Tasks) | ✅ Jetpack Glance | ✅ WidgetKit |
| Flow AI offline command parser + BYOK Gemini 2.5 | ✅ | ✅ |
| Timetable screenshot / PDF import & syllabus revision plans | ✅ | ✅ |
| QR code sharing & screenshot scanning | ✅ ML Kit / ZXing | ✅ VisionKit / CoreImage |
| `.json` / `.cf1` backups, auto-backup & `.ics` calendar export | ✅ | ✅ |
| Responsive tablet & compact phone layouts | ✅ | ✅ |

---

## 🧠 Architecture

<div align="center">
  <img src="docs/assets/architecture-flow.svg" alt="ClassFlow Local-First Data and AI Architecture Flow" width="100%" />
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
| **Tests** | **34** JUnit tests (`backup`, `AI`, `notifications`, `responsive`, `revision planner`) | **30** XCTest tests (`DatabaseTests` + `FlowAiTests`) + XCUITest targets |

<details>
<summary><strong>📂 Repository Structure</strong></summary>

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
│   ├── assets/                        # Animated SVG banners, divider, walkthrough GIF & icon
│   └── screenshots/                   # Verified v1.0.0 screenshots
├── .github/                           # Issue/PR templates & GitHub Actions CI
├── CHANGELOG.md
├── CONTRIBUTING.md
├── LICENSE                            # All Rights Reserved
├── SECURITY.md
├── THIRD_PARTY_LICENSES.md
└── README.md
```

</details>

<img src="docs/assets/divider.svg" alt="" width="100%" />

## 🤖 Flow AI Commands

Flow AI works immediately offline — and unlocks natural multi-turn reasoning, image/PDF timetable extraction, and study plan generation once you add your own key in **Settings → Flow AI & Gemini** (get a free key at [Google AI Studio](https://aistudio.google.com/app/apikey)).

| Goal | Example Prompt |
| :--- | :--- |
| Daily overview | `"Daily briefing"` or `"What's my schedule today?"` |
| Attendance & bunks | `"Which courses are below 75%?"` · `"How many CS-201 classes can I skip?"` |
| Manage semesters | `"Create new semester sem 7 and switch to it"` |
| Add classes / tasks | `"Add task Lab Report 3 for PHYS-110 due tomorrow high priority"` |
| Schedule exams & breaks | `"Add Midterm Exam for MATH-204 on 2027-01-12 at 10:00 in Hall C"` · `"Add holiday New Year Day on 2027-01-01"` |
| Import timetable photo | Attach a timetable screenshot and ask `"Extract and import these classes into sem 7"` |

> Batch and destructive operations always display an interactive **confirmation preview card** before modifying your database.

---

## 📦 Building & Running

### Android

**Prerequisites:** Android Studio Ladybug+ (or JDK 17 + Android SDK Platform 35, `minSdk 26`).

```bash
cd android

# Run all 34 unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug

# Build minified release APK (uses signing config from local.properties if set)
./gradlew assembleRelease
```

### iOS & macOS Preview

**Prerequisites:** Xcode (`IPHONEOS_DEPLOYMENT_TARGET = 26.0`, Apple Silicon Mac) for iOS targets, or Swift 6 / macOS 15+ for the desktop preview.

```bash
# macOS Swift 6 Preview build
swift build --package-path ios --product ClassFlowPreview

# iOS Simulator build & unit tests
xcodebuild -project ios/ClassFlow.xcodeproj \
  -scheme ClassFlow \
  -destination 'generic/platform=iOS Simulator' \
  CODE_SIGNING_ALLOWED=NO \
  build-for-testing
```

---

## ❓ FAQ

<details>
<summary><strong>Does ClassFlow require an internet connection or account?</strong></summary>
<br />
No. Everything — timetable management, attendance math, tasks, exams, reminders, widgets, backups, and offline Flow AI commands — works completely offline with zero account creation.
</details>

<details>
<summary><strong>Where is my Gemini API key stored?</strong></summary>
<br />
Only on your device, encrypted via <strong>Android Keystore (AES-256-GCM)</strong> or the <strong>iOS Keychain</strong>. Keys are excluded from <code>.cf1</code> backups, <code>.json</code> exports, and QR codes. See <a href="SECURITY.md">SECURITY.md</a> for full details.
</details>

<details>
<summary><strong>How do I install the iOS Simulator release build?</strong></summary>
<br />
Download and extract <code>ClassFlow-v1.0.0-ios-simulator.app.zip</code>, then drag <code>ClassFlow.app</code> onto a booted iOS Simulator (or run <code>xcrun simctl install booted ClassFlow.app</code>). To install on a physical iPhone, open <code>ios/ClassFlow.xcodeproj</code> in Xcode and sign with your own Apple Developer team.
</details>

<details>
<summary><strong>Why is the Android release APK flagged during sideloading?</strong></summary>
<br />
The published <code>v1.0.0</code> APK is signed with a local debug keystore rather than a Google Play release certificate. Build from source with your own keystore for production distribution.
</details>

---

## 🔒 Security, Changelog & License

- **Security & Privacy:** See [SECURITY.md](SECURITY.md) — zero developer servers, zero analytics, local encryption.
- **Changelog:** See [CHANGELOG.md](CHANGELOG.md) for the full `v1.0.0` release summary.
- **Contributing:** See [CONTRIBUTING.md](CONTRIBUTING.md) for issue templates and PR guidelines.
- **License:** Copyright © 2026 **Anish Kumar**. **All Rights Reserved.** See [LICENSE](LICENSE) for full terms — source code is available for viewing only, and no permission is granted to copy, modify, redistribute, or sell ClassFlow without prior written permission. Third-party library and component notices remain listed in [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md).

<img src="docs/assets/divider.svg" alt="" width="100%" />

<div align="center">

<img src="docs/assets/icon.png" alt="ClassFlow Icon" width="52" height="52" />

**Built by Anish Kumar**

[![GitHub](https://img.shields.io/badge/GitHub-anish0509-181717?style=for-the-badge&logo=github)](https://github.com/anish0509)
[![LinkedIn](https://img.shields.io/badge/LinkedIn-Anish%20Kumar-0A66C2?style=for-the-badge&logo=linkedin)](https://www.linkedin.com/in/anish-kumar-94331a324)
[![Instagram](https://img.shields.io/badge/Instagram-%40anish.___18__-E4405F?style=for-the-badge&logo=instagram&logoColor=white)](https://www.instagram.com/anish.___18__)
[![Email](https://img.shields.io/badge/Email-anish.kmr0509%40gmail.com-EA4335?style=for-the-badge&logo=gmail&logoColor=white)](mailto:anish.kmr0509@gmail.com)

<br />

<sub>If you like ClassFlow, consider giving the repo a ⭐ on GitHub!</sub>

</div>
