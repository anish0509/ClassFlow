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
                    statusValue: (store.geminiApiKey?.isEmpty == false) ? "Connected" : "Setup",
                    statusColor: (store.geminiApiKey?.isEmpty == false) ? .green : .purple,
                    accessibilityId: "settingsRowFlowAI"
                ) {
                    ThemeManager.shared.triggerHaptic()
                    nav.showingGeminiSetupSheet = true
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
                nav.showingGeminiSetupSheet = true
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

