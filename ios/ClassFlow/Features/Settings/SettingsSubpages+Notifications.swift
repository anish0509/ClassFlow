import SwiftUI
#if canImport(UserNotifications)
import UserNotifications
#endif

// MARK: - Notifications Subpage

struct NotificationsSettingsView: View {
    @ObservedObject var store = TimetableStore.shared
    @ObservedObject var manager = NotificationManager.shared
    @Environment(\.colorScheme) private var colorScheme

    private let classBufferOptions: [(minutes: Int, label: String)] = [
        (5, "5m before"),
        (10, "10m before"),
        (15, "15m before"),
        (30, "30m before"),
        (60, "1h before")
    ]

    private let taskBufferOptions: [(minutes: Int, label: String)] = [
        (10, "10m before"),
        (30, "30m before"),
        (60, "1h before"),
        (120, "2h before"),
        (240, "4h before")
    ]

    var body: some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: 20) {
                // Permission Status Card
                permissionBanner

                // Class Reminders
                VStack(alignment: .leading, spacing: 0) {
                    SettingsSectionHeader("Class Reminders")
                    SettingsGroupCard {
                        Toggle(isOn: Binding(
                            get: { store.notificationsEnabled },
                            set: { newValue in
                                ThemeManager.shared.triggerHaptic()
                                if newValue {
                                    Task { @MainActor in
                                        await manager.refreshAuthorizationStatus()
                                        #if canImport(UserNotifications)
                                        switch manager.authorizationStatus {
                                        case .notDetermined:
                                            let granted = await manager.requestAuthorization()
                                            store.setNotificationsEnabled(granted)
                                            if granted {
                                                await manager.syncFromStore(store)
                                            }
                                        case .denied:
                                            store.setNotificationsEnabled(false)
                                        default:
                                            store.setNotificationsEnabled(true)
                                        }
                                        #else
                                        store.setNotificationsEnabled(true)
                                        #endif
                                    }
                                } else {
                                    store.setNotificationsEnabled(false)
                                }
                            }
                        )) {
                            HStack(spacing: 12) {
                                SettingsIconBadge(systemImage: "bell.fill", color: .red)
                                Text("Class Notifications")
                                    .font(.system(size: 16, weight: .medium))
                            }
                        }
                        .tint(.blue)
                        .padding(.horizontal, 14)
                        .padding(.vertical, 10)
                        .accessibilityIdentifier("settingsNotificationsToggle")

                        if store.notificationsEnabled {
                            SettingsDivider()

                            HStack(spacing: 12) {
                                SettingsIconBadge(systemImage: "clock.fill", color: .blue)
                                Text("Reminder Buffer")
                                    .font(.system(size: 16, weight: .medium))
                                Spacer()
                                Menu {
                                    ForEach(classBufferOptions, id: \.minutes) { opt in
                                        Button {
                                            ThemeManager.shared.triggerHaptic()
                                            store.setClassReminderBuffer(opt.minutes)
                                        } label: {
                                            if store.classReminderBuffer == opt.minutes {
                                                Label(opt.label, systemImage: "checkmark")
                                            } else {
                                                Text(opt.label)
                                            }
                                        }
                                    }
                                } label: {
                                    HStack(spacing: 4) {
                                        Text(classBufferOptions.first(where: { $0.minutes == store.classReminderBuffer })?.label ?? "\(store.classReminderBuffer)m before")
                                            .font(.system(size: 14, weight: .semibold))
                                        Image(systemName: "chevron.up.chevron.down")
                                            .font(.system(size: 11, weight: .semibold))
                                    }
                                    .foregroundColor(.blue)
                                    .padding(.horizontal, 10)
                                    .padding(.vertical, 5)
                                    .background(Capsule().fill(Color.blue.opacity(0.14)))
                                }
                                .accessibilityIdentifier("classReminderBufferMenu")
                            }
                            .padding(.horizontal, 14)
                            .padding(.vertical, 10)
                        }

                        SettingsDivider()

                        Toggle(isOn: Binding(
                            get: { store.liveActivityEnabled },
                            set: { newValue in
                                ThemeManager.shared.triggerHaptic()
                                store.setLiveActivityEnabled(newValue)
                            }
                        )) {
                            HStack(spacing: 12) {
                                SettingsIconBadge(systemImage: "timer", color: .green)
                                Text("Live Activity Countdown")
                                    .font(.system(size: 16, weight: .medium))
                            }
                        }
                        .tint(.blue)
                        .padding(.horizontal, 14)
                        .padding(.vertical, 10)
                        .accessibilityIdentifier("settingsLiveActivityToggle")
                    }
                }

                // Tasks & Exams
                VStack(alignment: .leading, spacing: 0) {
                    SettingsSectionHeader("Tasks & Exams")
                    SettingsGroupCard {
                        Toggle(isOn: Binding(
                            get: { store.taskReminderEnabled },
                            set: { newValue in
                                ThemeManager.shared.triggerHaptic()
                                store.setTaskReminderEnabled(newValue)
                            }
                        )) {
                            HStack(spacing: 12) {
                                SettingsIconBadge(systemImage: "checklist", color: .orange)
                                Text("Task Deadlines")
                                    .font(.system(size: 16, weight: .medium))
                            }
                        }
                        .tint(.blue)
                        .padding(.horizontal, 14)
                        .padding(.vertical, 10)

                        if store.taskReminderEnabled {
                            SettingsDivider()

                            HStack {
                                Text("Task Lead Time")
                                    .font(.system(size: 15, weight: .medium))
                                    .padding(.leading, 42)
                                Spacer()
                                Menu {
                                    ForEach(taskBufferOptions, id: \.minutes) { opt in
                                        Button {
                                            store.setTaskReminderBuffer(opt.minutes)
                                        } label: {
                                            if store.taskReminderBuffer == opt.minutes {
                                                Label(opt.label, systemImage: "checkmark")
                                            } else {
                                                Text(opt.label)
                                            }
                                        }
                                    }
                                } label: {
                                    HStack(spacing: 4) {
                                        Text(taskBufferOptions.first(where: { $0.minutes == store.taskReminderBuffer })?.label ?? "\(store.taskReminderBuffer)m")
                                            .font(.system(size: 14, weight: .semibold))
                                        Image(systemName: "chevron.up.chevron.down")
                                            .font(.system(size: 11, weight: .semibold))
                                    }
                                    .foregroundColor(.orange)
                                    .padding(.horizontal, 10)
                                    .padding(.vertical, 5)
                                    .background(Capsule().fill(Color.orange.opacity(0.14)))
                                }
                            }
                            .padding(.horizontal, 14)
                            .padding(.vertical, 10)
                        }

                        SettingsDivider()

                        Toggle(isOn: Binding(
                            get: { store.examReminderEnabled },
                            set: { newValue in
                                ThemeManager.shared.triggerHaptic()
                                store.setExamReminderEnabled(newValue)
                            }
                        )) {
                            HStack(spacing: 12) {
                                SettingsIconBadge(systemImage: "doc.text.fill", color: .pink)
                                Text("Exam Reminders")
                                    .font(.system(size: 16, weight: .medium))
                            }
                        }
                        .tint(.blue)
                        .padding(.horizontal, 14)
                        .padding(.vertical, 10)
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 6)
            .padding(.bottom, 110)
        }
        .background(CFTheme.screenBackground(colorScheme).ignoresSafeArea())
        .navigationTitle("Notifications")
        #if os(iOS)
        .navigationBarTitleDisplayMode(.inline)
        #endif
        .onAppear {
            Task {
                await manager.refreshAuthorizationStatus()
            }
        }
    }

    @ViewBuilder
    private var permissionBanner: some View {
        #if canImport(UserNotifications)
        if manager.authorizationStatus == .denied {
            SettingsGroupCard {
                HStack(spacing: 12) {
                    SettingsIconBadge(systemImage: "exclamationmark.triangle.fill", color: .red)
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Notifications Disabled")
                            .font(.system(size: 15, weight: .semibold))
                        Text("Allow alerts in iOS Settings so ClassFlow can notify you.")
                            .font(.system(size: 12))
                            .foregroundColor(.secondary)
                    }
                    Spacer()
                    Button("Settings") {
                        manager.openSystemSettings()
                    }
                    .font(.system(size: 13, weight: .bold))
                    .foregroundColor(.white)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 6)
                    .background(Capsule().fill(Color.red))
                }
                .padding(14)
            }
        } else if manager.authorizationStatus == .notDetermined {
            SettingsGroupCard {
                HStack(spacing: 12) {
                    SettingsIconBadge(systemImage: "bell.badge.fill", color: .blue)
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Enable ClassFlow Alerts")
                            .font(.system(size: 15, weight: .semibold))
                        Text("Grant permission for class, task, and morning digest alerts.")
                            .font(.system(size: 12))
                            .foregroundColor(.secondary)
                    }
                    Spacer()
                    Button("Allow") {
                        Task {
                            let granted = await manager.requestAuthorization()
                            if granted {
                                await manager.syncFromStore(store)
                            }
                        }
                    }
                    .font(.system(size: 13, weight: .bold))
                    .foregroundColor(.white)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 6)
                    .background(Capsule().fill(Color.blue))
                }
                .padding(14)
            }
        } else {
            let statusMeta: (icon: String, color: Color, title: String, badge: String) = {
                switch manager.authorizationStatus {
                case .authorized:
                    return ("checkmark.seal.fill", .green, "Alerts Authorized", "ACTIVE")
                case .provisional:
                    return ("bell.badge.fill", .orange, "Quiet Alerts Enabled", "PROVISIONAL")
                case .ephemeral:
                    return ("clock.badge.checkmark.fill", .blue, "Temporary Alerts", "EPHEMERAL")
                default:
                    return ("bell.fill", .secondary, "Alerts Status Unknown", "CHECK")
                }
            }()
            SettingsGroupCard {
                HStack(spacing: 12) {
                    SettingsIconBadge(systemImage: statusMeta.icon, color: statusMeta.color)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(statusMeta.title)
                            .font(.system(size: 15, weight: .semibold))
                        Text("\(manager.scheduledCount) notifications synced with iOS")
                            .font(.system(size: 12))
                            .foregroundColor(.secondary)
                    }
                    Spacer()
                    Text(statusMeta.badge)
                        .font(.system(size: 10, weight: .bold))
                        .foregroundColor(statusMeta.color)
                        .padding(.horizontal, 8)
                        .padding(.vertical, 4)
                        .background(Capsule().fill(statusMeta.color.opacity(0.16)))
                }
                .padding(14)
            }
        }
        #endif
    }
}
