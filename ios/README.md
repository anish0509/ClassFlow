# ClassFlow for iOS (Swift & SwiftUI)

ClassFlow iOS is a modern, native iOS application built using **Swift 5.9 / 6.0** and **SwiftUI** (targeting iOS 16.0+). It delivers feature and visual parity with the ClassFlow Android app, including the signature **Crystalline Liquid Glass** design system, interactive timetable scheduling, attendance tracking rings, and AI-assisted timetable management.

---

## 📱 Features & Design Parity

### 1. Liquid Glass Navigation & Controls
- **Floating Liquid Glass Bottom Bar**: 4-tab bar (`Today`, `Week`, `Classes`, `Settings`) enclosed in an ultra-thin crystalline glass capsule (`.ultraThinMaterial`) with specular chromatic refraction and depth drop shadows.
- **Fluid Sliding Droplet Capsule**: Spring-physics animated active tab selector (`interpolatingSpring(stiffness: 350, damping: 25)`) with touch drag gestures and spring return.
- **Floating Action Button**: Crystalline glass circular button (`+` for adding classes/tasks on Today, Week, and Classes tabs; magnifying glass for Search on Settings tab).
- **Flow AI Button**: Floating sparkle button on the bottom left providing instant access to the Gemini timetable assistant.

### 2. Today Schedule (`HomeView`)
- Date header (`Thursday, 19 November`) with calendar selector.
- 7-day horizontal calendar selector with active indicators.
- Class session glass cards with course accent lines, times, room locations, and attendance badges (`PRESENT`, `UPCOMING`, `CANCELLED`).
- One-tap attendance marking directly from cards.

### 3. Full Week Timetable Grid (`WeekView`)
- Weekly header spanning Monday through Sunday (16–22).
- Hour grid spanning **07:00 to 22:00**.
- Colored course blocks placed with exact start times and durations:
  - `EP-302` Computational Methods (Pink `#E91E63`)
  - `CS-212` Design of Algorithms (Cyan `#00BCD4`)
  - `DS-404` Information Security & Privacy (Coral `#E53935`)
  - `EE-311` Device Electronics (Orange `#F57C00`)
  - `CS-305` Artificial Intelligence (Turquoise `#00BFA5`)
  - `EP-402` Physics Practicum (Purple `#7C4DFF`)

### 4. Classes & Attendance (`ClassesView` & `CourseDetailView`)
- Course cards list with course count badge (`6 Courses`).
- Circular attendance percentage progress rings with color-coded safety thresholds (Green $\ge 75\%$, Orange $50-74\%$, Red $< 50\%$).
- Course detail sheets displaying professor, syllabus, weekly hours, and full attendance history.

### 5. Tasks & Exams (`TasksView`)
- Segmented picker switching between **Tasks** and **Exams**.
- Priority badges (`High`, `Medium`, `Low`), due dates, and completion checkboxes.
- Add Task and Add Course modal sheets with form validation.

### 6. Settings & Experimental Labs (`SettingsView`)
- Notifications, Dark Mode / Light Mode appearance switch.
- Timetable import/export (`QR Code`, `JSON`, `.ics` iCalendar).
- **DEMO & EXPERIMENTAL** segmented panel with 5 labs:
  - `Labs`: Experimental Labs (AGSL shaders & dynamic refraction)
  - `Cloud`: Cloud Synchronization (End-to-end encrypted timetable sync)
  - `Sensors`: Sensor Haptics (Tactile feedback on scroll & drag)
  - `Monitor`: System Health & ProMotion 120Hz refresh rate
  - `Dev`: Developer Diagnostics (Real-time glass frame telemetry)

---

## 🛠 Project Structure

```
ios/
├── ClassFlow.xcodeproj/          # Native Xcode Project
│   ├── project.pbxproj           # Project build settings and file hierarchy
│   └── xcshareddata/             # Shared build schemes (ClassFlow)
├── Package.swift                 # Swift Package Manager manifest
├── README.md                     # Documentation
└── ClassFlow/
    ├── App/
    │   ├── ClassFlowApp.swift    # @main application entry point
    │   └── ContentView.swift     # Main tab navigation & floating glass overlays
    ├── Core/
    │   ├── Models/               # Course, ClassSession, Attendance, Task, Exam, Semester
    │   ├── Services/             # TimetableStore, ThemeManager
    │   └── DesignSystem/         # LiquidGlassModifier, LiquidGlassBottomTabs, AttendanceRing, GlassCard
    ├── Features/
    │   ├── Home/                 # Today view with 7-day strip and class cards
    │   ├── WeekView/             # Weekly 07:00-22:00 timetable grid
    │   ├── Classes/              # Course list and course detail sheet
    │   ├── Tasks/                # Tasks and exams view
    │   ├── Settings/             # Settings and DEMO & EXPERIMENTAL labs
    │   ├── Assistant/            # Flow AI / Gemini assistant view
    │   └── Dialogs/              # Add class and add task modal dialogs
    └── Resources/
        ├── Info.plist            # App configuration and bundle metadata
        └── Assets.xcassets/      # App icons and accent color catalog
```

---

## 🚀 How to Run

### Option 0: Instant Native Mac Window (No iPhone or Xcode Simulator Required!)
Run the desktop preview directly from terminal:
```bash
./ios/run_mac_preview.sh
```
Or double-click `ios/ClassFlowPreview.app` in Finder!
This launches ClassFlow in an interactive desktop window styled with exact iPhone 16 Pro dimensions ($393 \times 852$). You can interact with all 4 bottom tabs, drag the crystalline liquid droplet capsule with spring physics, inspect the 07:00-22:00 week grid, mark attendance, and test the entire app live on your Mac.

### Option 1: Open in Xcode (iOS Simulator)
1. Double-click or run:
   ```bash
   open ios/ClassFlow.xcodeproj
   ```
2. Select an iOS Simulator (e.g., **iPhone 16 Pro** or **iPhone 15**) or a connected physical iOS device.
3. Press **Cmd + R** (Product > Run).

### Option 2: Swift Package Manager in Xcode
1. Open the project via SPM:
   ```bash
   open ios/Package.swift
   ```
2. Xcode will resolve the package and allow running SwiftUI Previews and simulator builds.
