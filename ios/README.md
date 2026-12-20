# ClassFlow for iOS (Swift & SwiftUI)

ClassFlow iOS is a local-first academic timetable, attendance tracker, task/exam manager, and Flow AI study planner built with native **SwiftUI**, **SQLite3**, **WidgetKit**, and **ActivityKit** targeting **iOS 26.0+** (with a macOS 15+ SwiftPM preview target).

---

## Features

- **Liquid Glass Navigation & Controls**: Floating glass tab bar (`Today`, `Week`, `Classes`, `Settings`), contextual `+` / Search orb, and adaptive Light/Dark appearance using native iOS 26 `.glassEffect` with fallback styling.
- **Today Schedule (`HomeView`)**: Daily chronological timeline with 7-day strip, holiday indicators, shifted classes, and quick attendance marking.
- **Calendar Views (`WeekView` & `MonthViewGrid`)**: 1-Day, 3-Day, Week (24-hour overlap-lane grid), and Month views with class shifting and task/exam markers.
- **Courses & Attendance (`ClassesView` & `CourseDetailView`)**: Attendance rings, per-course target goals (`60%–100%`), safe bunk/required-class forecasting, attachments, syllabus unit checklists, and revision planning.
- **Tasks & Exams (inline on `HomeView` & `CourseDetailView`)**: Due tasks and exams appear directly on the daily timeline and per-course detail views, matching Android (with `classflow://tasks` routing to Home).
- **Flow AI (`FlowAiView`)**: Offline deterministic assistant plus optional Bring-Your-Own-Key Gemini REST integration (key stored in iOS Keychain) with confirmation gating for destructive/batch actions.
- **Widgets & Live Activities (`ClassFlowWidget`)**: Home/Lock Screen widgets for Today's Classes and Pending Tasks (App Group timeline snapshots) and Dynamic Island ongoing-class countdowns.
- **Local Backups & Calendar Export**: Unified `.json` / `.cf1` (gzip + SHA-256 checksum) backups, rotating local auto-backups (`AutoBackupManager`), QR import/export, and RFC 5545 `.ics` export. Strictly local-first — no cloud accounts, no analytics, and no LAN sync server.

---

## Project Structure

```text
ios/
├── ClassFlow.xcodeproj/          # Native Xcode project (iOS 26.0, App + Widget + Tests)
├── Package.swift                 # SwiftPM manifest (macOS 15+ preview / iOS 26+)
├── MacPreview/                   # Desktop SwiftUI preview host (ClassFlowPreview)
├── ClassFlow/
│   ├── App/                      # ClassFlowApp, ContentView
│   ├── Core/
│   │   ├── Database/             # SQLite3 engine, schema, typed DAOs, TimetableDatabase
│   │   ├── DesignSystem/         # CFTheme, LiquidGlassModifier, tabs, cards, menus
│   │   ├── Models/               # Semester, Course, ClassSession, Attendance, Task, Exam, Holiday, SyllabusTopic
│   │   └── Services/             # TimetableStore, AutoBackupManager, NotificationManager, LiveClassActivityManager, WidgetSnapshotStore, ThemeManager, NavigationCoordinator
│   ├── Features/                 # Home, WeekView, Classes, Tasks, Assistant, Dialogs, Settings
│   └── Resources/                # Info.plist, ClassFlow.entitlements, PrivacyInfo.xcprivacy, Assets.xcassets
├── ClassFlowWidget/              # WidgetKit extension, Live Activity, PrivacyInfo.xcprivacy
└── Tests/
    ├── ClassFlowTests/           # Database, backup, notification, and store unit tests
    └── ClassFlowUITests/         # XCUITest suites
```

---

## Building & Running

### Xcode (iOS Simulator or Device)
Open `ios/ClassFlow.xcodeproj`, select the **ClassFlow** scheme, and run on an iOS 26+ simulator or device.

```bash
xcodebuild -project ios/ClassFlow.xcodeproj \
  -scheme ClassFlow \
  -destination 'generic/platform=iOS Simulator' \
  CODE_SIGNING_ALLOWED=NO \
  build-for-testing
```

### macOS SwiftPM Preview
```bash
swift build --package-path ios --product ClassFlowPreview
./ios/run_mac_preview.sh
```
