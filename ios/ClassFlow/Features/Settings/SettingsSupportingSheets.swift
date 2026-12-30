import SwiftUI
import UniformTypeIdentifiers
#if canImport(UIKit)
import UIKit
#endif


// MARK: - Supporting Sheets & Presenters

struct ShareItem: Identifiable {
    let id = UUID()
    let items: [Any]
}

#if canImport(UIKit)
struct ShareSheetPresenter: UIViewControllerRepresentable {
    let item: ShareItem

    func makeUIViewController(context: Context) -> UIActivityViewController {
        let controller = UIActivityViewController(activityItems: item.items, applicationActivities: nil)
        controller.completionWithItemsHandler = { _, _, _, _ in
            for element in item.items {
                if let url = element as? URL, url.path.hasPrefix(FileManager.default.temporaryDirectory.path) {
                    try? FileManager.default.removeItem(at: url)
                }
            }
        }
        return controller
    }

    func updateUIViewController(_ uiViewController: UIActivityViewController, context: Context) {}
}
#else
struct ShareSheetPresenter: View {
    let item: ShareItem
    @Environment(\.dismiss) private var dismiss
    @State private var didCleanUp = false

    var body: some View {
        VStack(spacing: 16) {
            Text("Export Ready")
                .font(.headline)
            if let url = item.items.first as? URL {
                ShareLink(item: url) {
                    Label("Share \(url.lastPathComponent)", systemImage: "square.and.arrow.up")
                }
            } else if let text = item.items.first as? String {
                ShareLink(item: text) {
                    Label("Share Export Text", systemImage: "square.and.arrow.up")
                }
            }
            Button("Done") {
                cleanupTempFiles()
                dismiss()
            }
            .buttonStyle(.borderedProminent)
        }
        .padding(24)
        .frame(minWidth: 280)
        .onDisappear {
            cleanupTempFiles()
        }
    }

    private func cleanupTempFiles() {
        guard !didCleanUp else { return }
        didCleanUp = true
        for element in item.items {
            if let url = element as? URL, url.path.hasPrefix(FileManager.default.temporaryDirectory.path) {
                try? FileManager.default.removeItem(at: url)
            }
        }
    }
}
#endif

struct SemestersManageSheet: View {
    @ObservedObject var store = TimetableStore.shared
    @Environment(\.dismiss) private var dismiss
    @State private var showingAddSemester = false
    @State private var editingSemester: SemesterItem? = nil
    @State private var semesterPendingDelete: SemesterItem? = nil

    var body: some View {
        NavigationStack {
            List {
                if store.semesters.isEmpty {
                    Section {
                        Text("No semesters created yet.")
                            .foregroundColor(.secondary)
                    }
                } else {
                    Section("Semesters") {
                        ForEach(store.semesters) { sem in
                            Button {
                                editingSemester = sem
                            } label: {
                                HStack(spacing: 12) {
                                    Image(systemName: sem.isActive ? "checkmark.circle.fill" : "calendar")
                                        .foregroundColor(sem.isActive ? .blue : .secondary)
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(sem.name)
                                            .font(.system(size: 15, weight: .semibold))
                                            .foregroundColor(.primary)
                                        Text("\(sem.startDate) – \(sem.endDate)")
                                            .font(.system(size: 12, design: .monospaced))
                                            .foregroundColor(.secondary)
                                    }
                                    Spacer()
                                    if sem.isActive {
                                        Text("ACTIVE")
                                            .font(.system(size: 10, weight: .bold))
                                            .foregroundColor(.blue)
                                            .padding(.horizontal, 8)
                                            .padding(.vertical, 3)
                                            .background(Capsule().fill(Color.blue.opacity(0.15)))
                                    }
                                }
                            }
                            .swipeActions(edge: .trailing) {
                                Button(role: .destructive) {
                                    semesterPendingDelete = sem
                                } label: {
                                    Label("Delete", systemImage: "trash")
                                }
                            }
                        }
                    }
                }
            }
            .navigationTitle("Manage Semesters")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Done") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button {
                        showingAddSemester = true
                    } label: {
                        Image(systemName: "plus")
                    }
                    .accessibilityLabel("Add semester")
                }
            }
            .sheet(isPresented: $showingAddSemester) {
                AddSemesterDialog()
            }
            .sheet(item: $editingSemester) { sem in
                AddSemesterDialog(editingSemester: sem)
            }
            .deleteConfirmationAlert(
                item: $semesterPendingDelete,
                title: { _ in "Delete Semester?" },
                message: { sem in "Permanently remove \"\(sem.name)\" and its semester assignment? Any linked courses, sessions, and records may be removed." },
                onDelete: { store.deleteSemester(id: $0.id) }
            )
        }
    }
}

struct HolidaysListSheet: View {
    @ObservedObject var store = TimetableStore.shared
    @Environment(\.dismiss) private var dismiss
    @State private var showingAddHoliday = false
    @State private var editingHoliday: HolidayItem? = nil
    @State private var holidayPendingDelete: HolidayItem? = nil

    var body: some View {
        NavigationStack {
            List {
                if store.holidays.isEmpty {
                    Section {
                        VStack(spacing: 8) {
                            Image(systemName: "sun.max")
                                .font(.system(size: 32))
                                .foregroundColor(.secondary)
                            Text("No Academic Holidays")
                                .font(.headline)
                            Text("Add holidays to exclude vacation dates from class notifications and Today/Week schedules.")
                                .font(.caption)
                                .foregroundColor(.secondary)
                                .multilineTextAlignment(.center)
                        }
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 20)
                    }
                } else {
                    Section("Scheduled Holidays") {
                        ForEach(store.holidays.sorted { $0.date < $1.date }) { holiday in
                            Button {
                                editingHoliday = holiday
                            } label: {
                                HStack(spacing: 12) {
                                    Image(systemName: "sun.max.fill")
                                        .foregroundColor(.green)
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(holiday.reason)
                                            .font(.system(size: 15, weight: .semibold))
                                            .foregroundColor(.primary)
                                        Text(holiday.date)
                                            .font(.system(size: 12, design: .monospaced))
                                            .foregroundColor(.secondary)
                                    }
                                    Spacer()
                                    if holiday.isAcademic {
                                        Text("Academic")
                                            .font(.system(size: 10, weight: .bold))
                                            .foregroundColor(.green)
                                            .padding(.horizontal, 8)
                                            .padding(.vertical, 3)
                                            .background(Capsule().fill(Color.green.opacity(0.16)))
                                    }
                                }
                            }
                            .swipeActions(edge: .trailing) {
                                Button(role: .destructive) {
                                    holidayPendingDelete = holiday
                                } label: {
                                    Label("Delete", systemImage: "trash")
                                }
                            }
                        }
                    }
                }
            }
            .navigationTitle("Academic Holidays")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Done") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button {
                        showingAddHoliday = true
                    } label: {
                        Image(systemName: "plus")
                    }
                    .accessibilityLabel("Add holiday")
                }
            }
            .sheet(isPresented: $showingAddHoliday) {
                AddHolidayDialog()
            }
            .sheet(item: $editingHoliday) { holiday in
                AddHolidayDialog(editingHoliday: holiday)
            }
            .deleteConfirmationAlert(
                item: $holidayPendingDelete,
                title: { _ in "Delete Holiday?" },
                message: { holiday in "Remove \"\(holiday.reason)\" (\(holiday.date)) from Academic Holidays?" },
                onDelete: { store.deleteHoliday(id: $0.id) }
            )
        }
    }
}

private struct HelpGuideItem: Identifiable {
    let id = UUID()
    let question: String
    let answer: String
}

private struct HelpGuideSection: Identifiable {
    let id: String
    let icon: String
    let tint: Color
    let title: String
    let subtitle: String
    let items: [HelpGuideItem]
}

struct HelpSheetView: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.colorScheme) private var colorScheme
    @State private var searchQuery: String = ""
    @State private var expandedSectionID: String? = "getting_started"

    private let sections: [HelpGuideSection] = [
        HelpGuideSection(
            id: "getting_started",
            icon: "sparkles",
            tint: .cyan,
            title: "Getting Started & Quick Add",
            subtitle: "Semesters, courses & Liquid Glass add menu",
            items: [
                HelpGuideItem(
                    question: "How do I add a class, course, task, exam, holiday, or semester?",
                    answer: "Tap the floating + button on the right of the tab bar — or press, hold, and slide across the Liquid Glass Quick Add menu — to create a Class Session, Course, Task / Assignment, Exam / Test, Holiday, or Semester."
                ),
                HelpGuideItem(
                    question: "How does multi-semester switching work?",
                    answer: "Open Settings -> Current Semester and tap the right-side semester pill (such as Semester 5) to switch active semesters, create a new semester, or open Manage Semesters. Only your active semester is shown on Home, Schedule, Courses, and Home Screen widgets."
                ),
                HelpGuideItem(
                    question: "Is my data stored privately on my device?",
                    answer: "Yes. All courses, schedules, attendance logs, tasks, exams, holidays, and file attachments are saved 100% locally in SQLite on your iPhone with no account, cloud sync, or tracking."
                )
            ]
        ),
        HelpGuideSection(
            id: "home_cards",
            icon: "calendar.day.timeline.left",
            tint: .green,
            title: "Home Screen & Split-Time Cards",
            subtitle: "Day swiping, attendance marking & class shifting",
            items: [
                HelpGuideItem(
                    question: "How do I move between days on the Home screen?",
                    answer: "Tap any day pill in the top 7-day strip or swipe left/right on the schedule to browse previous and upcoming dates. Tap the top-right Today button whenever viewing another date to return to today."
                ),
                HelpGuideItem(
                    question: "How do Split-Time cards and the [Mark] pill work?",
                    answer: "Each card places start time, end time, and duration (or LIVE / DUE / EXAM) to the left of the glowing stripe, with course details and status badge on the right. Tap the [Mark] pill on any class to mark Present, Absent, Shift, Cancel, or Reset Attendance. Cancelled classes never count against your attendance percentage."
                ),
                HelpGuideItem(
                    question: "What does Shift Class do?",
                    answer: "If a single lecture moves to a different date, time, or classroom, choose [Mark] -> Shift Class to reschedule just that occurrence without editing your recurring weekly timetable. You can restore the original slot anytime from the shifted card."
                )
            ]
        ),
        HelpGuideSection(
            id: "tasks_exams",
            icon: "checklist",
            tint: .orange,
            title: "Tasks & Exams on Home and Schedule",
            subtitle: "Inline deadlines, overdue alerts & delete confirmations",
            items: [
                HelpGuideItem(
                    question: "Where do Tasks and Exams appear?",
                    answer: "Timed tasks and exams appear directly inside the Home timeline and 24-hour Schedule / Month grids sorted chronologically. Overdue pending tasks and anytime tasks also appear in dedicated sections on Home."
                ),
                HelpGuideItem(
                    question: "How do I complete, edit, or safely delete a Task or Exam?",
                    answer: "Tap the circular checkbox beside a task title to toggle completion immediately, or use its [Mark] / [Done] menu pill on Home (or tap the block in Schedule / Month) to mark Done, Edit, jump to the linked Course, or Delete (always confirmed with a prompt)."
                )
            ]
        ),
        HelpGuideSection(
            id: "schedule_views",
            icon: "calendar",
            tint: .purple,
            title: "Week, 3-Day, 1-Day & Month Views",
            subtitle: "24-hour timetable grid, view switcher & tap actions",
            items: [
                HelpGuideItem(
                    question: "How do I switch between 1 Day, 3 Days, Week, and Month?",
                    answer: "Tap the View Mode pill at the top right of the Schedule tab to switch between 1 Day, 3 Days, Week, and Month grids. Swipe left or right to jump across weeks, days, or months, or tap any day header/cell to focus on 1-Day view."
                ),
                HelpGuideItem(
                    question: "How do I interact with blocks on the 24-hour grid?",
                    answer: "Timed classes, tasks, and exams scale smoothly across all 24 hours with automatic side-by-side lanes for overlaps. Tap any class block to mark Present/Absent/Shift/Cancel or open its Course Details, or tap a task/exam block or untimed chip to complete, edit, or delete."
                )
            ]
        ),
        HelpGuideSection(
            id: "courses_bunk",
            icon: "chart.pie.fill",
            tint: .mint,
            title: "My Courses, Target Goal & Safe Bunk",
            subtitle: "Animated rings, per-course goal menu, schedule & files",
            items: [
                HelpGuideItem(
                    question: "How do Safe +N, On Target, and Attend N badges work?",
                    answer: "Each course card features a live animated attendance ring and health pill computed against that course's target: 'Safe +N' shows how many upcoming classes you can skip safely, 'On Target' means skipping the next one drops you below target, and 'Attend N' calculates the consecutive classes required to recover."
                ),
                HelpGuideItem(
                    question: "How do I adjust a course's attendance goal?",
                    answer: "Open any course card from My Courses and use the Target Goal menu (60%–100%) inside the Attendance Status card to see the Bunk Calculator and percentage ring update live."
                ),
                HelpGuideItem(
                    question: "What else can I manage inside Course Details?",
                    answer: "View Attended / Missed / Held totals, add/edit/delete recurring Weekly Schedule slots, track course-linked Tasks and Upcoming Exams, attach and share PDFs, images, or files in Notes & Attachments, call or email the professor, or edit/delete the course (with delete confirmation alerts)."
                )
            ]
        ),
        HelpGuideSection(
            id: "flow_ai",
            icon: "brain.head.profile",
            tint: Color(red: 0.62, green: 0.35, blue: 0.95),
            title: "Flow AI & Gemini Keychain Setup",
            subtitle: "Offline schedule Q&A, smart actions & BYOK Gemini",
            items: [
                HelpGuideItem(
                    question: "What can Flow AI do offline vs. with a Gemini key?",
                    answer: "Offline with no setup, Flow AI answers questions about today's or tomorrow's classes, next lecture, free breaks, attendance/bunk math, tasks, and exams—and can create tasks, mark attendance, or add holidays. Adding your own Gemini API key (via the Key button in Flow AI or Settings -> Flow AI & Gemini) enables multi-turn planning with Gemini 2.5 Flash, Pro, or Flash-Lite. Destructive or batch actions always show a confirmation card before making changes."
                ),
                HelpGuideItem(
                    question: "How is my Gemini API key stored?",
                    answer: "Your Gemini API key is stored encrypted inside the iOS Keychain on your device and is never included in SQLite or .cf1 backups. You can test the connection or remove the stored key anytime from Gemini API Setup."
                )
            ]
        ),
        HelpGuideSection(
            id: "notifications_holidays",
            icon: "bell.badge.fill",
            tint: .red,
            title: "Notifications & Academic Holidays",
            subtitle: "Class, task & exam reminders and holidays",
            items: [
                HelpGuideItem(
                    question: "How do class reminders handle holidays and cancelled slots?",
                    answer: "Configure Class Reminders (5m, 10m, 15m, 30m, or 60m lead time), Task Deadlines (with custom lead time), and Exam Reminders in Settings -> Notifications. Academic Holidays suspend scheduled classes and reminders on that date without wiping any existing attendance logs or shifted-class records."
                )
            ]
        ),
        HelpGuideSection(
            id: "widgets_backups",
            icon: "square.grid.2x2.fill",
            tint: .blue,
            title: "Liquid Glass Widgets, Backups & Safety",
            subtitle: "Widgets, .cf1 / .ics export, appearance & alerts",
            items: [
                HelpGuideItem(
                    question: "How do I add ClassFlow Home or Lock Screen widgets?",
                    answer: "Touch and hold your iPhone Home Screen -> Edit -> Add Widget -> ClassFlow to add Liquid Glass Today's Classes or Pending Tasks widgets in Small, Medium, Large, and Lock Screen sizes."
                ),
                HelpGuideItem(
                    question: "How do backups, calendar exports, and delete protections work?",
                    answer: "In Settings, use Share Timetable (.cf1 / JSON), Import Timetable, Auto-Backup (.cf1), Export Calendar (.ics), or Clear All Data. Every destructive action across Today, Week, Month, Course Details, Settings, and Flow AI asks for confirmation before executing."
                )
            ]
        )
    ]

    private var filteredSections: [HelpGuideSection] {
        let q = searchQuery.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        guard !q.isEmpty else { return sections }
        return sections.compactMap { section in
            if section.title.lowercased().contains(q) || section.subtitle.lowercased().contains(q) {
                return section
            }
            let matching = section.items.filter {
                $0.question.lowercased().contains(q) || $0.answer.lowercased().contains(q)
            }
            guard !matching.isEmpty else { return nil }
            return HelpGuideSection(
                id: section.id,
                icon: section.icon,
                tint: section.tint,
                title: section.title,
                subtitle: section.subtitle,
                items: matching
            )
        }
    }

    var body: some View {
        NavigationStack {
            ScrollView(showsIndicators: false) {
                VStack(alignment: .leading, spacing: 14) {
                    // 1. Live Search
                    HStack(spacing: 8) {
                        Image(systemName: "magnifyingglass")
                            .font(.system(size: 14, weight: .semibold))
                            .foregroundColor(.secondary)
                        TextField("Search guide topics...", text: $searchQuery)
                            .font(.system(size: 14))
                            .autocorrectionDisabled()
                        if !searchQuery.isEmpty {
                            Button {
                                searchQuery = ""
                            } label: {
                                Image(systemName: "xmark.circle.fill")
                                    .foregroundColor(.secondary)
                            }
                            .buttonStyle(.plain)
                            .accessibilityLabel("Clear help search")
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 12)
                    .liquidGlass(cornerRadius: 999, specularAlpha: 0.22, shadowRadius: 10)

                    // 2. Accordion Guide Sections
                    ForEach(filteredSections) { section in
                        let isSearching = !searchQuery.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
                        let isExpanded = isSearching || expandedSectionID == section.id

                        HelpAccordionSectionCard(
                            section: section,
                            isExpanded: isExpanded,
                            autoExpandItems: isSearching
                        ) {
                            ThemeManager.shared.triggerHaptic()
                            withAnimation(.spring(response: 0.34, dampingFraction: 0.82)) {
                                expandedSectionID = (expandedSectionID == section.id) ? nil : section.id
                            }
                        }
                    }
                }
                .padding(16)
            }
            .background(CFTheme.screenBackground(colorScheme).ignoresSafeArea())
            .navigationTitle("Help & User Guide")
            #if os(iOS)
            .navigationBarTitleDisplayMode(.inline)
            #endif
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { dismiss() }
                }
            }
        }
    }
}

private struct HelpAccordionSectionCard: View {
    @Environment(\.colorScheme) private var colorScheme
    let section: HelpGuideSection
    let isExpanded: Bool
    let autoExpandItems: Bool
    let onToggle: () -> Void

    var body: some View {
        VStack(spacing: 0) {
            Button(action: onToggle) {
                HStack(spacing: 12) {
                    Circle()
                        .fill(section.tint.opacity(colorScheme == .dark ? 0.18 : 0.14))
                        .frame(width: 36, height: 36)
                        .overlay(
                            Circle()
                                .strokeBorder(section.tint.opacity(0.32), lineWidth: 0.7)
                        )
                        .overlay {
                            Image(systemName: section.icon)
                                .font(.system(size: 15, weight: .semibold))
                                .foregroundColor(section.tint)
                        }

                    VStack(alignment: .leading, spacing: 2) {
                        Text(section.title)
                            .font(.system(size: 15, weight: .bold))
                            .foregroundColor(.primary)
                        Text(section.subtitle)
                            .font(.system(size: 11.5))
                            .foregroundColor(.secondary)
                    }

                    Spacer()

                    Image(systemName: "chevron.right")
                        .font(.system(size: 12.5, weight: .semibold))
                        .foregroundColor(.secondary)
                        .rotationEffect(.degrees(isExpanded ? 90 : 0))
                }
                .padding(.horizontal, 14)
                .padding(.vertical, 13)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .suppressFocusRing()

            if isExpanded {
                Divider()
                    .padding(.horizontal, 14)

                VStack(spacing: 0) {
                    ForEach(Array(section.items.enumerated()), id: \.element.id) { idx, item in
                        HelpAccordionQuestionRow(item: item, forceOpen: autoExpandItems)
                        if idx < section.items.count - 1 {
                            Divider()
                                .padding(.horizontal, 14)
                        }
                    }
                }
            }
        }
        .liquidGlass(cornerRadius: 22, specularAlpha: isExpanded ? 0.28 : 0.20, shadowRadius: 8)
    }
}

private struct HelpAccordionQuestionRow: View {
    let item: HelpGuideItem
    let forceOpen: Bool
    @State private var isOpen: Bool = false

    private var expanded: Bool { forceOpen || isOpen }

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Button {
                ThemeManager.shared.triggerHaptic()
                withAnimation(.spring(response: 0.28, dampingFraction: 0.84)) {
                    isOpen.toggle()
                }
            } label: {
                HStack(alignment: .top, spacing: 10) {
                    Text(item.question)
                        .font(.system(size: 13.5, weight: .semibold))
                        .foregroundColor(.primary)
                        .multilineTextAlignment(.leading)
                    Spacer()
                    Image(systemName: "chevron.right")
                        .font(.system(size: 11, weight: .semibold))
                        .foregroundColor(expanded ? .blue : .secondary)
                        .rotationEffect(.degrees(expanded ? 90 : 0))
                        .padding(.top, 3)
                }
                .padding(.horizontal, 14)
                .padding(.vertical, 11)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .suppressFocusRing()

            if expanded {
                Text(item.answer)
                    .font(.system(size: 12.5))
                    .foregroundColor(.secondary)
                    .lineSpacing(3)
                    .padding(.horizontal, 14)
                    .padding(.bottom, 12)
            }
        }
    }
}

struct SettingsMenuPillLabel: View {
    let title: String
    let tint: Color

    var body: some View {
        HStack(spacing: 4) {
            Text(title)
                .font(.system(size: 14, weight: .semibold))
                .lineLimit(1)
            Image(systemName: "chevron.up.chevron.down")
                .font(.system(size: 11, weight: .semibold))
        }
        .foregroundColor(tint)
        .padding(.horizontal, 10)
        .padding(.vertical, 5)
        .background(Capsule().fill(tint.opacity(0.14)))
    }
}
