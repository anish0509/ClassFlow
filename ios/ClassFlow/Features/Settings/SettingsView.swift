import SwiftUI
import UniformTypeIdentifiers
#if canImport(UIKit)
import UIKit
#endif

public struct SettingsView: View {
    @ObservedObject public var store = TimetableStore.shared
    @ObservedObject public var theme = ThemeManager.shared
    @ObservedObject public var nav = NavigationCoordinator.shared
    @ObservedObject public var notificationManager = NotificationManager.shared
    @Environment(\.colorScheme) private var colorScheme

    private enum ActiveFileImporter: Equatable {
        case backupFile
        case backupFolder
    }

    @State private var navigationPath: [SettingsSubpage] = []

    @State private var showingAddSemester = false
    @State private var showingManageSemesters = false
    @State private var showingHolidaysSheet = false
    @State private var showingClearAlert = false
    @State private var resultAlertTitle = "Import Backup"
    @State private var importAlertMessage = ""
    @State private var showingImportResultAlert = false
    @State private var showingHelpSheet = false
    @State private var shareSheetItem: ShareItem? = nil

    @State private var showQR = false
    @State private var scanQR = false
    @State private var showingAutoBackupAlert = false
    @State private var activeFileImporter: ActiveFileImporter? = nil
    @State private var importerTypes: [UTType] = [.json, .plainText, .data]

    private static let backupUTType = UTType(filenameExtension: "cf1") ?? .data
    private static let maxImportBytes = 50 * 1024 * 1024
    private static let autoBackupDateFormatter: DateFormatter = {
        let fmt = DateFormatter()
        fmt.locale = Locale(identifier: "en_US_POSIX")
        fmt.dateFormat = "d MMM, HH:mm"
        return fmt
    }()

    public init() {}

    private var query: String {
        nav.settingsSearchQuery.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
    }

    private var activeSemesterName: String {
        store.activeSemester()?.name ?? "All Semesters"
    }

    private var notificationsStatusSummary: String {
        guard store.notificationsEnabled else { return "Off" }
        return "\(store.classReminderBuffer)m before"
    }

    private var appearanceStatusSummary: String {
        theme.isDarkMode ? "Dark" : "Light"
    }

    public var body: some View {
        NavigationStack(path: $navigationPath) {
            ScrollView(showsIndicators: false) {
                VStack(alignment: .leading, spacing: 22) {
                    if !query.isEmpty {
                        filteredSearchResultsContent
                    } else {
                        academicSection
                        intelligenceSection
                        preferencesSection
                        dataBackupSection
                        supportAboutSection
                    }
                }
                .padding(.horizontal, 16)
                .padding(.top, 4)
                .padding(.bottom, 132)
            }
            .scrollDismissesKeyboard(.interactively)
            .background(CFTheme.screenBackground(colorScheme).ignoresSafeArea())
            .navigationTitle("Settings")
            #if os(iOS)
            .toolbarTitleDisplayMode(.inlineLarge)
            #endif
            .navigationDestination(for: SettingsSubpage.self) { subpage in
                switch subpage {
                case .notifications:
                    NotificationsSettingsView()
                case .appearance:
                    AppearanceSettingsView()
                case .widgets:
                    WidgetsSettingsView()
                case .licenses:
                    LicensesDetailView()
                case .privacy:
                    PrivacyDetailView()
                case .about:
                    AboutSettingsView()
                }
            }
            .sheet(isPresented: $showingAddSemester) {
                AddSemesterDialog()
            }
            .sheet(isPresented: $showingManageSemesters) {
                SemestersManageSheet()
            }
            .sheet(isPresented: $showingHolidaysSheet) {
                HolidaysListSheet()
            }
            .sheet(isPresented: $showingHelpSheet) {
                HelpSheetView()
            }
            .sheet(isPresented: $showQR) { TimetableQRShareView(store: store) }
            .sheet(isPresented: $scanQR) {
                TimetableQRImportView(store: store)
            }
            .fileImporter(
                isPresented: Binding(
                    get: { activeFileImporter != nil },
                    set: { if !$0 { activeFileImporter = nil } }
                ),
                allowedContentTypes: importerTypes,
                allowsMultipleSelection: false
            ) { result in
                let mode = activeFileImporter
                activeFileImporter = nil
                switch mode {
                case .backupFile:
                    handleImportedBackupFile(result)
                case .backupFolder:
                    handlePickedBackupFolder(result)
                case .none:
                    break
                }
            }
            .sheet(item: $shareSheetItem) { item in
                ShareSheetPresenter(item: item)
            }
            .alert("Auto-Backup (.cf1)", isPresented: $showingAutoBackupAlert) {
                Button(store.autoBackupFolderName != nil ? "Change Mirror Folder" : "Choose Mirror Folder") {
                    importerTypes = [.folder]
                    activeFileImporter = .backupFolder
                }
                Button("Back Up Snapshot Now") {
                    let ok = store.runAutoBackupNow()
                    resultAlertTitle = "Auto-Backup (.cf1)"
                    importAlertMessage = ok ? "Saved .cf1 backup snapshot." : (store.lastErrorMessage ?? "Auto-backup failed.")
                    showingImportResultAlert = true
                }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text(autoBackupDialogMessage)
            }
            .alert("Clear All Data?", isPresented: $showingClearAlert) {
                Button("Clear Everything", role: .destructive) {
                    store.clearAllData()
                }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("All semesters, courses, classes, attendance logs, tasks, exams, and holidays will be permanently deleted.")
            }
            .alert(resultAlertTitle, isPresented: $showingImportResultAlert) {
                Button("OK", role: .cancel) {}
            } message: {
                Text(importAlertMessage)
            }
            .onAppear {
                Task {
                    await notificationManager.refreshAuthorizationStatus()
                }
            }
        }
    }

    // MARK: - Main Grouped Sections (Android-parity Layout without Minimum Attendance Goal)

    private var academicSection: some View {
        VStack(alignment: .leading, spacing: 0) {
            SettingsSectionHeader("Academic")
            SettingsGroupCard {
                HStack(spacing: 12) {
                    SettingsIconBadge(systemImage: "folder.fill", color: .blue)

                    Text("Current Semester")
                        .font(.system(size: 16, weight: .medium))
                        .foregroundColor(.primary)
                        .lineLimit(1)

                    Spacer(minLength: 8)

                    Menu {
                        ForEach(store.semesters) { sem in
                            Button {
                                ThemeManager.shared.triggerHaptic()
                                store.setActiveSemester(id: sem.id)
                            } label: {
                                Label(
                                    sem.isActive ? "\(sem.name) (Active)" : sem.name,
                                    systemImage: sem.isActive ? "checkmark" : "calendar"
                                )
                            }
                            .accessibilityIdentifier("semesterMenuOption_\(sem.id)")
                        }
                        Divider()
                        Button {
                            showingAddSemester = true
                        } label: {
                            Label("Add New Semester", systemImage: "plus.circle")
                        }
                        .accessibilityIdentifier("semesterMenuAddNew")

                        if !store.semesters.isEmpty {
                            Button {
                                showingManageSemesters = true
                            } label: {
                                Label("Manage Semesters", systemImage: "slider.horizontal.3")
                            }
                            .accessibilityIdentifier("semesterMenuManage")
                        }
                    } label: {
                        SettingsMenuPillLabel(title: activeSemesterName, tint: .blue)
                    }
                    .accessibilityIdentifier("settingsRowSemester")
                }
                .padding(.horizontal, 14)
                .padding(.vertical, 10)
                .contentShape(Rectangle())

                SettingsDivider()

                SettingsNavigationRow(
                    icon: "folder.badge.plus",
                    iconColor: .teal,
                    title: "Add Semester",
                    accessibilityId: "settingsRowAddSemester"
                ) {
                    ThemeManager.shared.triggerHaptic()
                    showingAddSemester = true
                }

                SettingsDivider()

                SettingsNavigationRow(
                    icon: "sun.max.fill",
                    iconColor: .green,
                    title: "Academic Holidays",
                    statusValue: store.holidays.isEmpty ? "None" : "\(store.holidays.count)",
                    statusColor: store.holidays.isEmpty ? .secondary : .green,
                    accessibilityId: "settingsRowHolidays"
                ) {
                    ThemeManager.shared.triggerHaptic()
                    showingHolidaysSheet = true
                }
            }
        }
    }

    private var intelligenceSection: some View {
        VStack(alignment: .leading, spacing: 0) {
            SettingsSectionHeader("Intelligence")
            SettingsGroupCard {
                SettingsNavigationRow(
                    icon: "sparkles",
                    iconColor: Color(red: 0.62, green: 0.35, blue: 0.95),
                    title: "Flow AI & Gemini",
                    statusValue: (store.geminiApiKey?.isEmpty == false) ? "Key Saved" : "Setup",
                    statusColor: (store.geminiApiKey?.isEmpty == false) ? .green : .purple,
                    accessibilityId: "settingsRowFlowAI"
                ) {
                    ThemeManager.shared.triggerHaptic()
                    nav.showingAiSheet = true
                }
            }
        }
    }

    private var preferencesSection: some View {
        VStack(alignment: .leading, spacing: 0) {
            SettingsSectionHeader("Preferences")
            SettingsGroupCard {
                SettingsNavigationRow(
                    icon: "bell.fill",
                    iconColor: .red,
                    title: "Notifications",
                    statusValue: notificationsStatusSummary,
                    statusColor: store.notificationsEnabled ? .blue : .secondary,
                    accessibilityId: "settingsRowNotifications"
                ) {
                    ThemeManager.shared.triggerHaptic()
                    navigationPath.append(.notifications)
                }

                SettingsDivider()

                SettingsNavigationRow(
                    icon: theme.isDarkMode ? "moon.fill" : "sun.max.fill",
                    iconColor: .indigo,
                    title: "Appearance",
                    statusValue: appearanceStatusSummary,
                    statusColor: .secondary,
                    accessibilityId: "settingsRowAppearance"
                ) {
                    ThemeManager.shared.triggerHaptic()
                    navigationPath.append(.appearance)
                }

                SettingsDivider()

                SettingsNavigationRow(
                    icon: "square.grid.2x2.fill",
                    iconColor: .orange,
                    title: "Widgets",
                    statusValue: "2 Widgets",
                    statusColor: .orange,
                    accessibilityId: "settingsRowWidgets"
                ) {
                    ThemeManager.shared.triggerHaptic()
                    navigationPath.append(.widgets)
                }
            }
        }
    }

    private enum BackupMenu: String {
        case share
        case importTimetable = "import"
    }

    private func backupMenu(_ kind: BackupMenu, searchResult: Bool = false) -> some View {
        let sharing = kind == .share
        let accentColor: Color = sharing ? .blue : .green
        return HStack(spacing: 12) {
            SettingsIconBadge(
                systemImage: sharing ? "square.and.arrow.up.fill" : "square.and.arrow.down.fill",
                color: accentColor
            )

            VStack(alignment: .leading, spacing: 2) {
                Text(sharing ? "Share Timetable" : "Import Timetable")
                    .font(.system(size: 16, weight: .medium))
                    .foregroundColor(.primary)
                    .lineLimit(1)

                if searchResult {
                    Text("Data & Backup")
                        .font(.system(size: 12))
                        .foregroundColor(.secondary)
                        .lineLimit(1)
                }
            }

            Spacer(minLength: 8)

            Menu {
                if sharing {
                    Button("Show QR Code", systemImage: "qrcode") { showQR = true }
                    Button("Share JSON Backup", systemImage: "square.and.arrow.up") { exportJSONShare() }
                    Button("Share .cf1 Archive", systemImage: "archivebox") { exportCF1Share() }
                } else {
                    Button("Scan QR Code", systemImage: "qrcode.viewfinder") { scanQR = true }
                    Button("Import File (.json / .cf1)", systemImage: "folder") {
                        importerTypes = [Self.backupUTType, .json, .plainText, .data]
                        activeFileImporter = .backupFile
                    }
                }
            } label: {
                SettingsMenuPillLabel(
                    title: sharing ? "Share" : "Import",
                    tint: accentColor
                )
            }
            .accessibilityIdentifier(searchResult ? "settingsSearchResult_\(kind.rawValue)" : (sharing ? "settingsRowShare" : "settingsRowImport"))
        }
        .padding(.horizontal, 14)
        .padding(.vertical, searchResult ? 9 : 10)
        .contentShape(Rectangle())
    }

    private var dataBackupSection: some View {
        VStack(alignment: .leading, spacing: 0) {
            SettingsSectionHeader("Data & Backup")
            SettingsGroupCard {
                backupMenu(.share)

                SettingsDivider()

                backupMenu(.importTimetable)

                SettingsDivider()

                HStack(spacing: 12) {
                    Button {
                        ThemeManager.shared.triggerHaptic()
                        showingAutoBackupAlert = true
                    } label: {
                        HStack(spacing: 12) {
                            SettingsIconBadge(systemImage: "externaldrive.badge.timemachine", color: .green)
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Auto-Backup (.cf1)")
                                    .font(.system(size: 16, weight: .medium))
                                    .foregroundColor(.primary)
                                    .lineLimit(1)
                                Text(autoBackupSubtitle)
                                    .font(.system(size: 12))
                                    .foregroundColor(.secondary)
                                    .lineLimit(1)
                            }
                            Spacer(minLength: 8)
                        }
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityIdentifier("settingsRowAutoBackup")

                    Toggle("", isOn: Binding(
                        get: { store.autoBackupEnabled },
                        set: { newValue in
                            ThemeManager.shared.triggerHaptic()
                            store.setAutoBackupEnabled(newValue)
                        }
                    ))
                    .labelsHidden()
                    .tint(.green)
                }
                .padding(.horizontal, 14)
                .padding(.vertical, 10)

                SettingsDivider()

                SettingsNavigationRow(
                    icon: "calendar.badge.plus",
                    iconColor: .orange,
                    title: "Export Calendar (.ics)",
                    showChevron: false,
                    accessibilityId: "settingsRowExportICS"
                ) {
                    ThemeManager.shared.triggerHaptic()
                    exportICSShare()
                }

                SettingsDivider()

                SettingsNavigationRow(
                    icon: "trash.fill",
                    iconColor: .red,
                    title: "Clear All Data",
                    isDestructive: true,
                    showChevron: false,
                    accessibilityId: "settingsRowClearData"
                ) {
                    ThemeManager.shared.triggerHaptic()
                    showingClearAlert = true
                }
            }
        }
    }

    private var supportAboutSection: some View {
        VStack(alignment: .leading, spacing: 0) {
            SettingsSectionHeader("Support & About")
            SettingsGroupCard {
                SettingsNavigationRow(
                    icon: "questionmark.circle.fill",
                    iconColor: .orange,
                    title: "Help & User Guide",
                    accessibilityId: "settingsRowHelp"
                ) {
                    ThemeManager.shared.triggerHaptic()
                    showingHelpSheet = true
                }

                SettingsDivider()

                SettingsNavigationRow(
                    icon: "doc.plaintext.fill",
                    iconColor: .blue,
                    title: "Open Source Licenses",
                    accessibilityId: "settingsRowLicenses"
                ) {
                    ThemeManager.shared.triggerHaptic()
                    navigationPath.append(.licenses)
                }

                SettingsDivider()

                SettingsNavigationRow(
                    icon: "checkmark.shield.fill",
                    iconColor: .green,
                    title: "Privacy Policy",
                    accessibilityId: "settingsRowPrivacy"
                ) {
                    ThemeManager.shared.triggerHaptic()
                    navigationPath.append(.privacy)
                }

                SettingsDivider()

                SettingsNavigationRow(
                    icon: "info.circle.fill",
                    iconColor: .indigo,
                    title: "About ClassFlow",
                    statusValue: CFTheme.appVersionLabel,
                    accessibilityId: "settingsRowAbout"
                ) {
                    ThemeManager.shared.triggerHaptic()
                    navigationPath.append(.about)
                }
            }
        }
    }

    // MARK: - Live Settings Search Results (Synced with Floating Popup Search Bar)

    private struct SearchableSettingEntry: Identifiable {
        let id: String
        let icon: String
        let iconColor: Color
        let title: String
        let section: String
        let keywords: [String]
        let isDestructive: Bool
        var action: (() -> Void)? = nil
    }

    private var filteredEntries: [SearchableSettingEntry] {
        let allEntries: [SearchableSettingEntry] = [
            SearchableSettingEntry(
                id: "semester",
                icon: "folder.fill",
                iconColor: .blue,
                title: "Manage Semesters",
                section: "Academic",
                keywords: ["semester", "term", "active semester", "switch"],
                isDestructive: false
            ) {
                showingManageSemesters = true
            },
            SearchableSettingEntry(
                id: "add_semester",
                icon: "folder.badge.plus",
                iconColor: .teal,
                title: "Add Semester",
                section: "Academic",
                keywords: ["add semester", "new semester", "term"],
                isDestructive: false
            ) {
                showingAddSemester = true
            },
            SearchableSettingEntry(
                id: "holidays",
                icon: "sun.max.fill",
                iconColor: .green,
                title: "Academic Holidays",
                section: "Academic",
                keywords: ["holiday", "holidays", "vacation", "break", "academic"],
                isDestructive: false
            ) {
                showingHolidaysSheet = true
            },
            SearchableSettingEntry(
                id: "flow_ai",
                icon: "sparkles",
                iconColor: .purple,
                title: "Flow AI & Gemini",
                section: "Intelligence",
                keywords: ["ai", "gemini", "flow", "assistant", "api key"],
                isDestructive: false
            ) {
                nav.showingAiSheet = true
            },
            SearchableSettingEntry(
                id: "notifications",
                icon: "bell.fill",
                iconColor: .red,
                title: "Class Notifications",
                section: "Notifications",
                keywords: ["notification", "notifications", "alerts", "class reminder", "bell", "buffer"],
                isDestructive: false
            ) {
                navigationPath = [.notifications]
            },
            SearchableSettingEntry(
                id: "task_reminders",
                icon: "checklist",
                iconColor: .orange,
                title: "Task & Exam Reminders",
                section: "Notifications",
                keywords: ["task reminder", "tasks", "exam reminder", "exams", "deadline"],
                isDestructive: false
            ) {
                navigationPath = [.notifications]
            },
            SearchableSettingEntry(
                id: "appearance",
                icon: "moon.fill",
                iconColor: .indigo,
                title: "Dark Mode & Appearance",
                section: "Appearance",
                keywords: ["dark", "light", "theme", "appearance", "color"],
                isDestructive: false
            ) {
                navigationPath = [.appearance]
            },
            SearchableSettingEntry(
                id: "widgets",
                icon: "square.grid.2x2.fill",
                iconColor: .orange,
                title: "Home & Lock Screen Widgets",
                section: "Widgets",
                keywords: ["widget", "widgets", "home screen", "lock screen", "classes widget", "tasks widget"],
                isDestructive: false
            ) {
                navigationPath = [.widgets]
            },
            SearchableSettingEntry(
                id: "share",
                icon: "square.and.arrow.up.fill",
                iconColor: .blue,
                title: "Share Timetable",
                section: "Data & Backup",
                keywords: ["share", "backup", "json", "export json", "show qr code"],
                isDestructive: false
            ),
            SearchableSettingEntry(
                id: "import",
                icon: "square.and.arrow.down.fill",
                iconColor: .green,
                title: "Import Timetable",
                section: "Data & Backup",
                keywords: ["import", "restore", "cf1", "json", "scan qr code"],
                isDestructive: false
            ),
            SearchableSettingEntry(
                id: "auto_backup",
                icon: "externaldrive.badge.timemachine",
                iconColor: .green,
                title: "Auto-Backup (.cf1)",
                section: "Data & Backup",
                keywords: ["auto", "backup", "snapshot", "mirror", "folder", "cf1", "automatic"],
                isDestructive: false
            ) {
                showingAutoBackupAlert = true
            },
            SearchableSettingEntry(
                id: "ics",
                icon: "calendar.badge.plus",
                iconColor: .orange,
                title: "Export Calendar (.ics)",
                section: "Data & Backup",
                keywords: ["ics", "calendar", "export calendar", "apple calendar"],
                isDestructive: false
            ) {
                exportICSShare()
            },
            SearchableSettingEntry(
                id: "clear_data",
                icon: "trash.fill",
                iconColor: .red,
                title: "Clear All Data",
                section: "Data & Backup",
                keywords: ["clear", "delete", "wipe", "reset all"],
                isDestructive: true
            ) {
                showingClearAlert = true
            },
            SearchableSettingEntry(
                id: "help",
                icon: "questionmark.circle.fill",
                iconColor: .orange,
                title: "Help & User Guide",
                section: "Support",
                keywords: ["help", "guide", "faq", "how to"],
                isDestructive: false
            ) {
                showingHelpSheet = true
            },
            SearchableSettingEntry(
                id: "licenses",
                icon: "doc.plaintext.fill",
                iconColor: .blue,
                title: "Open Source Licenses",
                section: "About",
                keywords: ["license", "licenses", "open source"],
                isDestructive: false
            ) {
                navigationPath = [.licenses]
            },
            SearchableSettingEntry(
                id: "privacy",
                icon: "checkmark.shield.fill",
                iconColor: .green,
                title: "Privacy Policy",
                section: "About",
                keywords: ["privacy", "policy", "security", "local"],
                isDestructive: false
            ) {
                navigationPath = [.privacy]
            },
            SearchableSettingEntry(
                id: "about",
                icon: "info.circle.fill",
                iconColor: .indigo,
                title: "About ClassFlow",
                section: "About",
                keywords: ["about", "version", "database", "stats"],
                isDestructive: false
            ) {
                navigationPath = [.about]
            }
        ]

        return allEntries.filter { entry in
            entry.title.lowercased().contains(query)
                || entry.section.lowercased().contains(query)
                || entry.keywords.contains(where: { $0.contains(query) })
        }
    }

    @ViewBuilder
    private var filteredSearchResultsContent: some View {
        VStack(alignment: .leading, spacing: 0) {
            SettingsSectionHeader("Search Results")
            if filteredEntries.isEmpty {
                SettingsGroupCard {
                    VStack(spacing: 8) {
                        Image(systemName: "magnifyingglass")
                            .font(.system(size: 28))
                            .foregroundColor(.secondary)
                        Text("No settings match \"\(nav.settingsSearchQuery)\"")
                            .font(.system(size: 15, weight: .semibold))
                        Text("Try searching for notifications, widgets, appearance, holidays, or export.")
                            .font(.system(size: 12.5))
                            .foregroundColor(.secondary)
                            .multilineTextAlignment(.center)
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 28)
                    .padding(.horizontal, 16)
                }
            } else {
                SettingsGroupCard {
                    ForEach(Array(filteredEntries.enumerated()), id: \.element.id) { idx, entry in
                        if let kind = BackupMenu(rawValue: entry.id) {
                            backupMenu(kind, searchResult: true)
                        } else if let action = entry.action {
                            SettingsNavigationRow(
                                icon: entry.icon,
                                iconColor: entry.iconColor,
                                title: entry.title,
                                statusValue: entry.section,
                                isDestructive: entry.isDestructive,
                                accessibilityId: "settingsSearchResult_\(entry.id)"
                            ) {
                                ThemeManager.shared.triggerHaptic()
                                withAnimation(.spring(response: 0.28, dampingFraction: 0.85)) {
                                    nav.isSettingsSearchOpen = false
                                    nav.settingsSearchQuery = ""
                                }
                                action()
                            }
                        }

                        if idx < filteredEntries.count - 1 {
                            SettingsDivider()
                        }
                    }
                }
            }
        }
    }

    // MARK: - Share Helpers

    private func exportJSONShare() {
        let json = store.exportJSON()
        let url = FileManager.default.temporaryDirectory.appendingPathComponent("classflow_backup.json")
        if let _ = try? json.write(to: url, atomically: true, encoding: .utf8) {
            shareSheetItem = ShareItem(items: [url])
        } else {
            shareSheetItem = ShareItem(items: [json])
        }
    }

    private func exportCF1Share() {
        do {
            let cf1 = try TimetableQR.compressCF1(store.exportJSON())
            let url = FileManager.default.temporaryDirectory.appendingPathComponent("classflow_backup.cf1")
            if (try? cf1.write(to: url, atomically: true, encoding: .utf8)) != nil {
                shareSheetItem = ShareItem(items: [url])
            } else {
                shareSheetItem = ShareItem(items: [cf1])
            }
        } catch {
            resultAlertTitle = "Export .cf1 Archive"
            importAlertMessage = error.localizedDescription
            showingImportResultAlert = true
        }
    }

    private var lastAutoBackupSummary: String {
        guard store.lastAutoBackupAt > 0 else { return "Not backed up yet" }
        return Self.autoBackupDateFormatter.string(from: Date(timeIntervalSince1970: store.lastAutoBackupAt))
    }

    private var autoBackupSubtitle: String {
        let hasFolder = store.autoBackupFolderName != nil
        let hasTime = store.lastAutoBackupAt > 0
        if hasFolder && hasTime {
            return "Mirror folder • \(lastAutoBackupSummary)"
        } else if hasFolder {
            return "Mirror folder linked"
        } else if hasTime {
            return "Last: \(lastAutoBackupSummary)"
        } else {
            return "Tap to link folder or back up"
        }
    }

    private var autoBackupDialogMessage: String {
        let state = store.autoBackupEnabled ? "Auto-backup is On" : "Auto-backup is Off"
        let folder = store.autoBackupFolderName.map { "Folder: \($0)" } ?? "No mirror folder"
        return "\(state) • \(folder)\nLast snapshot: \(lastAutoBackupSummary)"
    }

    private func handlePickedBackupFolder(_ result: Result<[URL], Error>) {
        switch result {
        case .success(let urls):
            guard let folderURL = urls.first else { return }
            let linked = store.setAutoBackupFolder(url: folderURL)
            resultAlertTitle = "Auto-Backup (.cf1)"
            importAlertMessage = linked
                ? "Auto-backup folder linked: \(folderURL.lastPathComponent)"
                : (store.lastErrorMessage ?? "Could not link auto-backup folder. Check folder permissions and try again.")
            showingImportResultAlert = true
        case .failure(let error):
            let nsErr = error as NSError
            if nsErr.domain == NSCocoaErrorDomain && nsErr.code == NSUserCancelledError { return }
            resultAlertTitle = "Auto-Backup (.cf1)"
            importAlertMessage = "Could not select folder: \(error.localizedDescription)"
            showingImportResultAlert = true
        }
    }

    private func handleImportedBackupFile(_ result: Result<[URL], Error>) {
        switch result {
        case .success(let urls):
            guard let url = urls.first else { return }
            let maxBytes = Self.maxImportBytes
            Task {
                let readResult = await Task.detached(priority: .userInitiated) { () -> Result<String, Error> in
                    let accessed = url.startAccessingSecurityScopedResource()
                    defer { if accessed { url.stopAccessingSecurityScopedResource() } }
                    do {
                        let attrs = try? FileManager.default.attributesOfItem(atPath: url.path)
                        if let size = attrs?[.size] as? Int, size > maxBytes {
                            return .failure(NSError(
                                domain: "ClassFlow.Import",
                                code: 1,
                                userInfo: [NSLocalizedDescriptionKey: "Backup file is too large (over 50 MB)."]
                            ))
                        }
                        let data = try Data(contentsOf: url)
                        if data.count > maxBytes {
                            return .failure(NSError(
                                domain: "ClassFlow.Import",
                                code: 1,
                                userInfo: [NSLocalizedDescriptionKey: "Backup file is too large (over 50 MB)."]
                            ))
                        }
                        guard let text = String(data: data, encoding: .utf8) else {
                            return .failure(NSError(
                                domain: "ClassFlow.Import",
                                code: 2,
                                userInfo: [NSLocalizedDescriptionKey: "Backup file is not valid UTF-8 text."]
                            ))
                        }
                        return .success(text)
                    } catch {
                        return .failure(error)
                    }
                }.value

                await MainActor.run {
                    resultAlertTitle = "Import Backup"
                    switch readResult {
                    case .success(let rawText):
                        let ok = store.importJSON(rawText, sharedSemesterOnly: false)
                        importAlertMessage = ok
                            ? "Backup restored successfully."
                            : (store.lastErrorMessage ?? "Unrecognized backup format.")
                    case .failure(let error):
                        importAlertMessage = "Could not read backup file: \(error.localizedDescription)"
                    }
                    showingImportResultAlert = true
                }
            }
        case .failure(let error):
            let nsErr = error as NSError
            if nsErr.domain == NSCocoaErrorDomain && nsErr.code == NSUserCancelledError { return }
            resultAlertTitle = "Import Backup"
            importAlertMessage = "Could not open backup file: \(error.localizedDescription)"
            showingImportResultAlert = true
        }
    }

    private func exportICSShare() {
        let ics = store.exportICS()
        let url = FileManager.default.temporaryDirectory.appendingPathComponent("classflow_calendar.ics")
        if let _ = try? ics.write(to: url, atomically: true, encoding: .utf8) {
            shareSheetItem = ShareItem(items: [url])
        } else {
            shareSheetItem = ShareItem(items: [ics])
        }
    }
}

// MARK: - Supporting Sheets & Presenters

private struct ShareItem: Identifiable {
    let id = UUID()
    let items: [Any]
}

#if canImport(UIKit)
private struct ShareSheetPresenter: UIViewControllerRepresentable {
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
private struct ShareSheetPresenter: View {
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

private struct SemestersManageSheet: View {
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

private struct HolidaysListSheet: View {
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

private struct HelpSheetView: View {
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

private struct SettingsMenuPillLabel: View {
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
