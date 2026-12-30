# Changelog

All notable changes to **ClassFlow** are documented here.

## [1.0.0] — 2026-12-30

### Added
- **Cross-Platform Local-First Core (Android & iOS):** Semester-scoped courses, recurring class sessions, extra classes, slot shifting, cancellations, academic holidays, tasks with priorities & due times, exams, and syllabus unit checklists backed by Room (Android) and native SQLite3 (iOS).
- **Liquid Glass UI System:** Custom AGSL RuntimeShaders (`glass_material`, refraction, specular rim, press ripple) on Android with `RenderEffect` fallbacks and native SwiftUI glass surfaces on iOS; full Light & Dark mode support and responsive Android layouts (`Small`, `Compact`, `Medium`, `Expanded`).
- **Smart Attendance & Forecasting:** Per-course attendance targets (`60%–100%`), animated progress rings, safe-bunk and consecutive-attendance recovery calculations, and lock-screen notification quick actions (`Present`, `Absent`, `Cancelled`).
- **Live Class Countdowns & Widgets:** Persistent ongoing-class countdown notification on Android, Dynamic Island / Lock Screen Live Activities on iOS (`ActivityKit`), and transparent Today's Classes + Pending Tasks widgets (Jetpack Glance & WidgetKit).
- **Flow AI Hybrid Study Planner:** Offline command orchestrator for schedule queries, attendance math, tasks, exams, semesters, and holidays — plus optional Bring-Your-Own-Key (BYOK) Gemini `2.5` integration (`Flash`, `Flash-Lite`, `Pro`) with Android Keystore AES-256-GCM / iOS Keychain storage, photo/PDF timetable import previews, and free-slot revision planning.
- **Portable Backups & Sharing:** QR code & QR screenshot import (ML Kit / ZXing on Android, VisionKit on iOS), `.json` / `.cf1` archive import/export with auto-backup mirroring, and RFC 5545 `.ics` calendar export.
- **Glass Onboarding (Android):** 5-page adaptive Light/Dark frosted glass onboarding featuring live mini schedule and attendance forecast previews, replacing the legacy 7-step first-launch tutorial cards.

### Refined & Organized
- Compact `98.dp` uniform task, exam, and class cards (`32.dp` corners) with flush inline checkboxes, `HIGH` / `OVERDUE` status badges, and balanced typography.
- Floating frosted `TaskActionDialog` context menu on Schedule (1-Day, 3-Day, Week, Month views) and clean left time gutter.
- Backdrop-free `+` quick-add speed-dial menu with aspect-safe hold-and-drag button physics (`GlassButtonMotion`) and crisp frosted Settings search bar with frame-accurate `WindowInsets.ime` Gboard tracking.
- Settings **Flow AI & Gemini** opens **Gemini API Setup** directly; Flow AI chat omits the redundant connected banner.
- Reorganized Android & iOS folders, packages, files, and internal symbols (`schedule`, `courses`, `coursedetail`, `flowai`, `holidays`, `deadlines`, `Glass*`, `NativeGlassControls`, `ClassFlowState`, `ClassFlowTheme`), deduplicated & sorted imports, and refreshed Pro Max–framed documentation screenshots.

### Verified
- Android: `testDebugUnitTest assembleRelease` (**34/34** unit tests passing, `lintVitalRelease`, R8 minified).
- iOS: `xcodebuild -only-testing:ClassFlowTests test` (**30/30** tests passing).
