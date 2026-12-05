import SwiftUI
#if canImport(UIKit)
import UIKit
#endif
#if canImport(UserNotifications)
import UserNotifications
#endif

public enum SettingsSubpage: Hashable {
    case notifications
    case appearance
    case widgets
    case licenses
    case privacy
    case about
}

// MARK: - Shared Android/iOS Settings Chrome Components

struct SettingsSectionHeader: View {
    let title: String

    init(_ title: String) {
        self.title = title
    }

    var body: some View {
        Text(title)
            .font(.headline)
            .foregroundColor(.secondary)
            .padding(.horizontal, 14)
            .padding(.bottom, 6)
    }
}

struct SettingsGroupCard<Content: View>: View {
    @Environment(\.colorScheme) private var colorScheme
    let content: () -> Content

    init(@ViewBuilder content: @escaping () -> Content) {
        self.content = content
    }

    var body: some View {
        VStack(spacing: 0) {
            content()
        }
        .background(
            RoundedRectangle(cornerRadius: 18, style: .continuous)
                .fill(CFTheme.groupedCardFill(colorScheme))
                .overlay(
                    RoundedRectangle(cornerRadius: 18, style: .continuous)
                        .strokeBorder(
                            CFTheme.cardBorder(colorScheme),
                            lineWidth: 0.75
                        )
                )
        )
        .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
    }
}

struct SettingsIconBadge: View {
    let systemImage: String
    let color: Color

    var body: some View {
        RoundedRectangle(cornerRadius: 8, style: .continuous)
            .fill(color.gradient)
            .frame(width: 32, height: 32)
            .overlay {
                Image(systemName: systemImage)
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundColor(.white)
            }
    }
}

struct SettingsDivider: View {
    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        Rectangle()
            .fill(colorScheme == .dark ? Color.white.opacity(0.08) : Color.black.opacity(0.08))
            .frame(height: 0.5)
            .padding(.leading, 56)
    }
}

struct SettingsRowContent: View {
    let icon: String
    let iconColor: Color
    let title: String
    var subtitle: String? = nil
    var statusValue: String? = nil
    var statusColor: Color = .secondary
    var isDestructive: Bool = false
    var accessoryIcon: String? = "chevron.right"

    var body: some View {
        HStack(spacing: 12) {
            SettingsIconBadge(systemImage: icon, color: iconColor)

            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.system(size: 16, weight: .medium))
                    .foregroundColor(isDestructive ? .red : .primary)
                    .lineLimit(1)

                if let subtitle, !subtitle.isEmpty {
                    Text(subtitle)
                        .font(.system(size: 12))
                        .foregroundColor(.secondary)
                        .lineLimit(1)
                }
            }

            Spacer(minLength: 8)

            if let statusValue, !statusValue.isEmpty {
                Text(statusValue)
                    .font(.system(size: 14, weight: .medium))
                    .foregroundColor(statusColor)
                    .lineLimit(1)
            }

            if let accessoryIcon {
                Image(systemName: accessoryIcon)
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundColor(.secondary.opacity(0.65))
            }
        }
        .padding(.horizontal, 14)
        .padding(.vertical, subtitle == nil ? 12 : 10)
        .contentShape(Rectangle())
    }
}

struct SettingsNavigationRow: View {
    let icon: String
    let iconColor: Color
    let title: String
    var subtitle: String? = nil
    var statusValue: String? = nil
    var statusColor: Color = .secondary
    var isDestructive: Bool = false
    var showChevron: Bool = true
    var accessibilityId: String? = nil
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            SettingsRowContent(
                icon: icon,
                iconColor: iconColor,
                title: title,
                subtitle: subtitle,
                statusValue: statusValue,
                statusColor: statusColor,
                isDestructive: isDestructive,
                accessoryIcon: showChevron ? "chevron.right" : nil
            )
        }
        .buttonStyle(.plain)
        .accessibilityIdentifier(accessibilityId ?? "")
    }
}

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
                                store.setNotificationsEnabled(newValue)
                                if newValue {
                                    Task { _ = await manager.requestAuthorization() }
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
            SettingsGroupCard {
                HStack(spacing: 12) {
                    SettingsIconBadge(systemImage: "checkmark.seal.fill", color: .green)
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Alerts Authorized")
                            .font(.system(size: 15, weight: .semibold))
                        Text("\(manager.scheduledCount) notifications synced with iOS")
                            .font(.system(size: 12))
                            .foregroundColor(.secondary)
                    }
                    Spacer()
                    Text("ACTIVE")
                        .font(.system(size: 10, weight: .bold))
                        .foregroundColor(.green)
                        .padding(.horizontal, 8)
                        .padding(.vertical, 4)
                        .background(Capsule().fill(Color.green.opacity(0.16)))
                }
                .padding(14)
            }
        }
        #endif
    }
}

// MARK: - Appearance Subpage (Android-parity Visual Cards)

struct AppearanceSettingsView: View {
    @ObservedObject var theme = ThemeManager.shared
    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: 20) {
                VStack(alignment: .leading, spacing: 0) {
                    SettingsSectionHeader("Theme")
                    SettingsGroupCard {
                        VStack(spacing: 18) {
                            HStack(spacing: 20) {
                                ThemePreviewCard(
                                    title: "Light",
                                    isDarkPreview: false,
                                    isSelected: !theme.isDarkMode
                                ) {
                                    ThemeManager.shared.triggerHaptic()
                                    theme.setDarkMode(false)
                                }

                                ThemePreviewCard(
                                    title: "Dark",
                                    isDarkPreview: true,
                                    isSelected: theme.isDarkMode
                                ) {
                                    ThemeManager.shared.triggerHaptic()
                                    theme.setDarkMode(true)
                                }
                            }
                            .padding(.top, 8)
                        }
                        .padding(.horizontal, 20)
                        .padding(.vertical, 16)

                        SettingsDivider()

                        Toggle(isOn: Binding(
                            get: { theme.isDarkMode },
                            set: { newVal in
                                ThemeManager.shared.triggerHaptic()
                                theme.isDarkMode = newVal
                            }
                        )) {
                            HStack(spacing: 12) {
                                SettingsIconBadge(systemImage: theme.isDarkMode ? "moon.fill" : "sun.max.fill", color: .indigo)
                                Text("Dark Mode")
                                    .font(.system(size: 16, weight: .medium))
                            }
                        }
                        .tint(.blue)
                        .padding(.horizontal, 14)
                        .padding(.vertical, 11)
                        .accessibilityIdentifier("settingsDarkModeToggle")
                    }
                }

                SettingsGroupCard {
                    HStack(spacing: 12) {
                        SettingsIconBadge(systemImage: "sparkles", color: .blue)
                        Text("Liquid Glass surfaces automatically adapt blur vibrancy, specular highlights, and text contrast between Light and Dark themes.")
                            .font(.system(size: 13))
                            .foregroundColor(.secondary)
                    }
                    .padding(14)
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 6)
            .padding(.bottom, 110)
        }
        .background(CFTheme.screenBackground(colorScheme).ignoresSafeArea())
        .navigationTitle("Appearance")
        #if os(iOS)
        .navigationBarTitleDisplayMode(.inline)
        #endif
    }
}

private struct ThemePreviewCard: View {
    let title: String
    let isDarkPreview: Bool
    let isSelected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(spacing: 10) {
                ZStack(alignment: .topLeading) {
                    RoundedRectangle(cornerRadius: 16, style: .continuous)
                        .fill(isDarkPreview ? Color(red: 0.08, green: 0.09, blue: 0.12) : Color(red: 0.96, green: 0.96, blue: 0.98))
                        .frame(height: 144)
                        .overlay(
                            RoundedRectangle(cornerRadius: 16, style: .continuous)
                                .strokeBorder(isSelected ? Color.blue : Color.gray.opacity(0.28), lineWidth: isSelected ? 2.5 : 1)
                        )

                    VStack(alignment: .leading, spacing: 8) {
                        HStack {
                            Capsule()
                                .fill(isDarkPreview ? Color.white.opacity(0.75) : Color.black.opacity(0.75))
                                .frame(width: 40, height: 6)
                            Spacer()
                            Circle()
                                .fill(Color.blue)
                                .frame(width: 8, height: 8)
                        }

                        RoundedRectangle(cornerRadius: 8, style: .continuous)
                            .fill(isDarkPreview ? Color.white.opacity(0.11) : Color.white)
                            .frame(height: 36)
                            .overlay(alignment: .leading) {
                                HStack(spacing: 6) {
                                    RoundedRectangle(cornerRadius: 2).fill(Color.cyan).frame(width: 3, height: 22)
                                    VStack(alignment: .leading, spacing: 3) {
                                        Capsule().fill(isDarkPreview ? Color.white.opacity(0.8) : Color.black.opacity(0.8)).frame(width: 52, height: 5)
                                        Capsule().fill(Color.gray.opacity(0.5)).frame(width: 34, height: 4)
                                    }
                                }
                                .padding(.horizontal, 8)
                            }

                        RoundedRectangle(cornerRadius: 8, style: .continuous)
                            .fill(isDarkPreview ? Color.white.opacity(0.08) : Color.white.opacity(0.9))
                            .frame(height: 36)
                            .overlay(alignment: .leading) {
                                HStack(spacing: 6) {
                                    RoundedRectangle(cornerRadius: 2).fill(Color.purple).frame(width: 3, height: 22)
                                    VStack(alignment: .leading, spacing: 3) {
                                        Capsule().fill(isDarkPreview ? Color.white.opacity(0.8) : Color.black.opacity(0.8)).frame(width: 44, height: 5)
                                        Capsule().fill(Color.gray.opacity(0.5)).frame(width: 28, height: 4)
                                    }
                                }
                                .padding(.horizontal, 8)
                            }
                    }
                    .padding(12)
                }

                Text(title)
                    .font(.system(size: 14, weight: isSelected ? .bold : .medium))
                    .foregroundColor(isSelected ? .blue : .primary)

                Image(systemName: isSelected ? "checkmark.circle.fill" : "circle")
                    .contentTransition(.symbolEffect(.replace))
                    .animation(.snappy(duration: 0.22), value: isSelected)
                    .font(.system(size: 20))
                    .foregroundColor(isSelected ? .blue : .secondary.opacity(0.45))
            }
        }
        .buttonStyle(.plain)
        .frame(maxWidth: .infinity)
    }
}

// MARK: - Widgets Subpage

struct WidgetsSettingsView: View {
    @ObservedObject var store = TimetableStore.shared
    @Environment(\.colorScheme) private var colorScheme
    @State private var classesPreviewCompact = false
    @State private var didRefresh = false

    private var snapshot: WidgetSnapshot {
        store.buildWidgetSnapshot(for: Date())
    }

    var body: some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: 20) {
                // Header / Sync action
                SettingsGroupCard {
                    HStack(spacing: 12) {
                        SettingsIconBadge(systemImage: "square.grid.2x2.fill", color: .orange)
                        VStack(alignment: .leading, spacing: 2) {
                            Text("ClassFlow iOS Widgets")
                                .font(.system(size: 16, weight: .semibold))
                            Text("\(snapshot.todayClasses.count) classes today • \(snapshot.pendingTasks.count) pending tasks synced")
                                .font(.system(size: 12))
                                .foregroundColor(.secondary)
                        }
                        Spacer()
                        Button {
                            ThemeManager.shared.triggerHaptic()
                            store.syncExternalIntegrations()
                            withAnimation(.spring(response: 0.3, dampingFraction: 0.75)) {
                                didRefresh = true
                            }
                            DispatchQueue.main.asyncAfter(deadline: .now() + 2.0) {
                                didRefresh = false
                            }
                        } label: {
                            Text(didRefresh ? "Synced" : "Refresh")
                                .font(.system(size: 13, weight: .bold))
                                .foregroundColor(.white)
                                .padding(.horizontal, 12)
                                .padding(.vertical, 6)
                                .background(Capsule().fill(didRefresh ? Color.green : Color.orange))
                        }
                        .accessibilityIdentifier("settingsRefreshWidgetsButton")
                    }
                    .padding(14)
                }

                // Classes Widget Preview
                VStack(alignment: .leading, spacing: 0) {
                    HStack {
                        SettingsSectionHeader("Today's Classes Widget")
                        Spacer()
                        Picker("", selection: $classesPreviewCompact) {
                            Text("Medium").tag(false)
                            Text("Small").tag(true)
                        }
                        .pickerStyle(.segmented)
                        .frame(width: 140)
                        .padding(.bottom, 6)
                    }

                    LiveClassesWidgetPreviewCard(snapshot: snapshot, compact: classesPreviewCompact)
                }

                // Tasks Widget Preview
                VStack(alignment: .leading, spacing: 0) {
                    SettingsSectionHeader("Pending Tasks Widget")
                    LiveTasksWidgetPreviewCard(snapshot: snapshot)
                }

                // How to Add Instructions
                VStack(alignment: .leading, spacing: 0) {
                    SettingsSectionHeader("Add To Home or Lock Screen")
                    SettingsGroupCard {
                        VStack(alignment: .leading, spacing: 10) {
                            instructionRow(step: "1", text: "Touch and hold an empty area on your Home Screen until apps jiggle.")
                            instructionRow(step: "2", text: "Tap Edit (+) in the top-left corner, then Add Widget.")
                            instructionRow(step: "3", text: "Search for ClassFlow and choose Today's Classes or Pending Tasks (Small, Medium, Large, or Lock Screen).")
                        }
                        .padding(14)
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 6)
            .padding(.bottom, 110)
        }
        .background(CFTheme.screenBackground(colorScheme).ignoresSafeArea())
        .navigationTitle("Widgets")
        #if os(iOS)
        .navigationBarTitleDisplayMode(.inline)
        #endif
    }

    private func instructionRow(step: String, text: String) -> some View {
        HStack(alignment: .top, spacing: 10) {
            Text(step)
                .font(.system(size: 12, weight: .bold))
                .foregroundColor(.white)
                .frame(width: 20, height: 20)
                .background(Circle().fill(Color.orange))
            Text(text)
                .font(.system(size: 13))
                .foregroundColor(.secondary)
        }
    }
}

private struct WidgetPreviewGlassContainerModifier: ViewModifier {
    @Environment(\.colorScheme) private var colorScheme
    let primaryTint: Color
    let secondaryTint: Color

    func body(content: Content) -> some View {
        let isDark = colorScheme == .dark
        content
            .background {
                ZStack {
                    RoundedRectangle(cornerRadius: 24, style: .continuous)
                        .fill(
                            LinearGradient(
                                colors: isDark
                                    ? [Color(red: 0.05, green: 0.07, blue: 0.13), Color(red: 0.09, green: 0.11, blue: 0.19)]
                                    : [Color(red: 0.94, green: 0.96, blue: 1.00), Color(red: 0.89, green: 0.93, blue: 0.99)],
                                startPoint: .topLeading,
                                endPoint: .bottomTrailing
                            )
                        )
                    RadialGradient(
                        colors: [primaryTint.opacity(isDark ? 0.24 : 0.18), .clear],
                        center: .topLeading,
                        startRadius: 4,
                        endRadius: 200
                    )
                    RadialGradient(
                        colors: [secondaryTint.opacity(isDark ? 0.18 : 0.12), .clear],
                        center: .bottomTrailing,
                        startRadius: 8,
                        endRadius: 210
                    )
                    RoundedRectangle(cornerRadius: 24, style: .continuous)
                        .fill(.ultraThinMaterial)
                        .opacity(isDark ? 0.56 : 0.65)
                }
                .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
                .overlay(
                    RoundedRectangle(cornerRadius: 24, style: .continuous)
                        .strokeBorder(
                            LinearGradient(
                                colors: isDark
                                    ? [Color.white.opacity(0.32), Color.white.opacity(0.08), primaryTint.opacity(0.22)]
                                    : [Color.white.opacity(0.95), Color.black.opacity(0.06), primaryTint.opacity(0.16)],
                                startPoint: .topLeading,
                                endPoint: .bottomTrailing
                            ),
                            lineWidth: 0.9
                        )
                )
                .shadow(color: CFTheme.shadow(colorScheme), radius: 14, x: 0, y: 6)
            }
    }
}

private struct WidgetPreviewGlassRowModifier: ViewModifier {
    @Environment(\.colorScheme) private var colorScheme
    let accent: Color

    func body(content: Content) -> some View {
        let isDark = colorScheme == .dark
        content
            .background {
                RoundedRectangle(cornerRadius: 13, style: .continuous)
                    .fill(isDark ? AnyShapeStyle(.ultraThinMaterial) : AnyShapeStyle(Color.white.opacity(0.72)))
                    .overlay {
                        LinearGradient(
                            colors: [accent.opacity(isDark ? 0.11 : 0.08), Color.clear],
                            startPoint: .leading,
                            endPoint: .trailing
                        )
                        .clipShape(RoundedRectangle(cornerRadius: 13, style: .continuous))
                    }
                    .overlay {
                        RoundedRectangle(cornerRadius: 13, style: .continuous)
                            .strokeBorder(
                                LinearGradient(
                                    colors: isDark
                                        ? [Color.white.opacity(0.24), Color.white.opacity(0.06)]
                                        : [Color.white.opacity(0.92), Color.black.opacity(0.06)],
                                    startPoint: .topLeading,
                                    endPoint: .bottomTrailing
                                ),
                                lineWidth: 0.7
                            )
                    }
            }
    }
}

private struct LiveClassesWidgetPreviewCard: View {
    @Environment(\.colorScheme) private var colorScheme
    let snapshot: WidgetSnapshot
    let compact: Bool

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                HStack(spacing: 6) {
                    Image(systemName: "calendar.badge.clock")
                        .font(.system(size: 11, weight: .bold))
                        .foregroundColor(.cyan)
                        .frame(width: 22, height: 22)
                        .background(Circle().fill(Color.cyan.opacity(colorScheme == .dark ? 0.20 : 0.15)))
                    Text("Today's Classes")
                        .font(.system(size: 13.5, weight: .bold))
                        .foregroundColor(.primary)
                }
                Spacer()
                Text(snapshot.semesterName)
                    .font(.system(size: 10, weight: .bold, design: .rounded))
                    .foregroundColor(.cyan)
                    .lineLimit(1)
                    .padding(.horizontal, 8)
                    .padding(.vertical, 3)
                    .background(Capsule().fill(Color.cyan.opacity(colorScheme == .dark ? 0.18 : 0.14)))
            }

            if snapshot.isHolidayToday {
                HStack(spacing: 8) {
                    Image(systemName: "sun.max.fill")
                        .foregroundColor(.green)
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Academic Holiday")
                            .font(.system(size: 14, weight: .bold))
                            .foregroundColor(.green)
                        Text(snapshot.holidayReason ?? "No scheduled classes today")
                            .font(.system(size: 12))
                            .foregroundColor(.secondary)
                    }
                }
                .padding(10)
                .frame(maxWidth: .infinity, alignment: .leading)
                .modifier(WidgetPreviewGlassRowModifier(accent: .green))
            } else if snapshot.todayClasses.isEmpty {
                VStack(alignment: .leading, spacing: 4) {
                    Text("No Classes Today")
                        .font(.system(size: 14, weight: .bold))
                        .foregroundColor(.primary)
                    Text("Enjoy your free schedule or check pending tasks.")
                        .font(.system(size: 12))
                        .foregroundColor(.secondary)
                }
                .padding(10)
                .frame(maxWidth: .infinity, alignment: .leading)
                .modifier(WidgetPreviewGlassRowModifier(accent: .green))
            } else if compact {
                let first = snapshot.todayClasses[0]
                let accent = Color(hex: first.colorHex)
                HStack(spacing: 10) {
                    Capsule()
                        .fill(accent)
                        .frame(width: 3.5, height: 48)
                        .shadow(color: accent.opacity(0.45), radius: 4)
                    VStack(alignment: .leading, spacing: 3) {
                        Text(first.shortName)
                            .font(.system(size: 11, weight: .bold))
                            .foregroundColor(accent)
                        Text(first.courseName)
                            .font(.system(size: 14.5, weight: .bold))
                            .foregroundColor(.primary)
                            .lineLimit(1)
                        Text("\(first.startTime)–\(first.endTime) • \(first.room)")
                            .font(.system(size: 10.5, design: .monospaced))
                            .foregroundColor(.secondary)
                            .lineLimit(1)
                    }
                    Spacer()
                }
                .padding(10)
                .modifier(WidgetPreviewGlassRowModifier(accent: accent))
            } else {
                VStack(spacing: 7) {
                    ForEach(snapshot.todayClasses.prefix(3)) { entry in
                        let accent = Color(hex: entry.colorHex)
                        HStack(spacing: 8) {
                            VStack(alignment: .trailing, spacing: 0.5) {
                                Text(entry.startTime)
                                    .font(.system(size: 10.5, weight: .bold, design: .monospaced))
                                    .foregroundColor(.primary)
                                Text(entry.endTime)
                                    .font(.system(size: 8.5, weight: .medium, design: .monospaced))
                                    .foregroundColor(.secondary)
                            }
                            .frame(width: 36, alignment: .trailing)

                            Capsule()
                                .fill(accent)
                                .frame(width: 3.5, height: 26)
                                .shadow(color: accent.opacity(0.45), radius: 3)

                            VStack(alignment: .leading, spacing: 1) {
                                Text("\(entry.shortName) • \(entry.courseName)")
                                    .font(.system(size: 12.5, weight: .semibold))
                                    .foregroundColor(.primary)
                                    .lineLimit(1)
                                Text(entry.room.isEmpty ? "Room TBA" : entry.room)
                                    .font(.system(size: 10.5))
                                    .foregroundColor(.secondary)
                                    .lineLimit(1)
                            }
                            Spacer()
                            if let status = entry.attendanceStatus {
                                let statusColor: Color = status == "present" ? .green : (status == "absent" ? .red : .orange)
                                Text(status.uppercased())
                                    .font(.system(size: 9, weight: .bold))
                                    .foregroundColor(statusColor)
                                    .padding(.horizontal, 7)
                                    .padding(.vertical, 3)
                                    .background(Capsule().fill(statusColor.opacity(colorScheme == .dark ? 0.18 : 0.14)))
                            }
                        }
                        .padding(.horizontal, 10)
                        .padding(.vertical, 7)
                        .modifier(WidgetPreviewGlassRowModifier(accent: accent))
                    }
                }
            }
        }
        .padding(14)
        .frame(maxWidth: compact ? 210 : .infinity, alignment: .leading)
        .modifier(WidgetPreviewGlassContainerModifier(primaryTint: .cyan, secondaryTint: .blue))
    }
}

private struct LiveTasksWidgetPreviewCard: View {
    @Environment(\.colorScheme) private var colorScheme
    let snapshot: WidgetSnapshot

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                HStack(spacing: 6) {
                    Image(systemName: "checkmark.circle.fill")
                        .font(.system(size: 11, weight: .bold))
                        .foregroundColor(.purple)
                        .frame(width: 22, height: 22)
                        .background(Circle().fill(Color.purple.opacity(colorScheme == .dark ? 0.20 : 0.15)))
                    Text("Pending Tasks")
                        .font(.system(size: 13.5, weight: .bold))
                        .foregroundColor(.primary)
                }
                Spacer()
                Text("\(snapshot.pendingTasks.count) pending")
                    .font(.system(size: 10.5, weight: .bold, design: .rounded))
                    .foregroundColor(.purple)
                    .padding(.horizontal, 8)
                    .padding(.vertical, 3)
                    .background(Capsule().fill(Color.purple.opacity(colorScheme == .dark ? 0.20 : 0.14)))
            }

            if snapshot.pendingTasks.isEmpty {
                Text("All caught up! Add tasks or assignments with the + button.")
                    .font(.system(size: 12.5))
                    .foregroundColor(.secondary)
                    .padding(10)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .modifier(WidgetPreviewGlassRowModifier(accent: .green))
            } else {
                VStack(spacing: 7) {
                    ForEach(snapshot.pendingTasks.prefix(3)) { task in
                        let accent = Color(hex: task.courseColorHex ?? "#BF5AF2")
                        HStack(spacing: 9) {
                            Circle()
                                .strokeBorder(accent, lineWidth: 2)
                                .frame(width: 14, height: 14)
                                .shadow(color: accent.opacity(0.35), radius: 3)

                            VStack(alignment: .leading, spacing: 1) {
                                Text(task.title)
                                    .font(.system(size: 12.5, weight: .semibold))
                                    .foregroundColor(.primary)
                                    .lineLimit(1)
                                HStack(spacing: 5) {
                                    if let short = task.courseShortName {
                                        Text(short)
                                            .font(.system(size: 10, weight: .bold))
                                            .foregroundColor(accent)
                                    }
                                    if let due = task.dueDate {
                                        Text(task.dueTime.map { "Due \(due) \($0)" } ?? "Due \(due)")
                                            .font(.system(size: 10, design: .monospaced))
                                            .foregroundColor(task.isOverdue ? .red : .secondary)
                                    }
                                }
                            }
                            Spacer()
                            Text(task.priority.uppercased())
                                .font(.system(size: 9, weight: .bold))
                                .foregroundColor(task.priority == "high" ? .orange : .secondary)
                                .padding(.horizontal, 7)
                                .padding(.vertical, 3)
                                .background(Capsule().fill((task.priority == "high" ? Color.orange : accent).opacity(colorScheme == .dark ? 0.18 : 0.13)))
                        }
                        .padding(.horizontal, 10)
                        .padding(.vertical, 7)
                        .modifier(WidgetPreviewGlassRowModifier(accent: accent))
                    }
                }
            }
        }
        .padding(14)
        .modifier(WidgetPreviewGlassContainerModifier(primaryTint: .purple, secondaryTint: Color(red: 0.42, green: 0.35, blue: 0.96)))
    }
}

// MARK: - About, Licenses, Privacy Subpages

struct AboutSettingsView: View {
    @ObservedObject var store = TimetableStore.shared
    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.openURL) private var openURL
    @State private var logoTapCount: Int = 0
    @State private var toastMessage: String? = nil

    var body: some View {
        ZStack(alignment: .bottom) {
            ScrollView(showsIndicators: false) {
                VStack(spacing: 18) {
                    // 1. App Identity Header (Android parity)
                    VStack(spacing: 8) {
                        ZStack {
                            Circle()
                                .fill(
                                    RadialGradient(
                                        colors: [
                                            Color.blue.opacity(0.32),
                                            Color.purple.opacity(0.16),
                                            Color.clear
                                        ],
                                        center: .center,
                                        startRadius: 8,
                                        endRadius: 48
                                    )
                                )
                                .frame(width: 94, height: 94)

                            RoundedRectangle(cornerRadius: 24, style: .continuous)
                                .fill(
                                    LinearGradient(
                                        colors: [Color(red: 0.08, green: 0.56, blue: 1.0), Color.purple],
                                        startPoint: .topLeading,
                                        endPoint: .bottomTrailing
                                    )
                                )
                                .frame(width: 74, height: 74)
                                .overlay(
                                    RoundedRectangle(cornerRadius: 24, style: .continuous)
                                        .strokeBorder(
                                            LinearGradient(
                                                colors: [.white.opacity(0.45), .white.opacity(0.12)],
                                                startPoint: .top,
                                                endPoint: .bottom
                                            ),
                                            lineWidth: 1
                                        )
                                )
                                .overlay {
                                    Image(systemName: "graduationcap.fill")
                                        .font(.system(size: 34, weight: .bold))
                                        .foregroundColor(.white)
                                }
                                .shadow(color: Color.blue.opacity(0.28), radius: 12, x: 0, y: 6)
                        }
                        .onTapGesture {
                            ThemeManager.shared.triggerHaptic()
                            logoTapCount += 1
                            if logoTapCount >= 5 {
                                showToast("ClassFlow Build v2.5.9 • SQLite Engine")
                                logoTapCount = 0
                            }
                        }

                        Text("ClassFlow")
                            .font(.system(size: 25, weight: .bold))
                            .foregroundColor(.primary)

                        Button {
                            ThemeManager.shared.triggerHaptic()
                            showToast("ClassFlow v2.5.9 • Local SQLite Build")
                        } label: {
                            HStack(spacing: 6) {
                                Circle()
                                    .fill(Color.green)
                                    .frame(width: 7, height: 7)
                                Text("v2.5.9 • Release Build")
                                    .font(.system(size: 12.5, weight: .semibold, design: .rounded))
                                    .foregroundColor(.primary.opacity(0.88))
                            }
                            .padding(.horizontal, 14)
                            .padding(.vertical, 6)
                            .background(
                                Capsule(style: .continuous)
                                    .fill(CFTheme.elevatedPill(colorScheme))
                                    .overlay(
                                        Capsule(style: .continuous)
                                            .strokeBorder(CFTheme.controlStroke(colorScheme), lineWidth: 0.7)
                                    )
                            )
                        }
                        .buttonStyle(.plain)
                    }
                    .padding(.top, 8)

                    // 2. Live Local Stats Strip
                    HStack(spacing: 0) {
                        let semCount = store.semesters.count
                        let courseCount = store.courses.count
                        let classCount = store.classes.count
                        let deadlineCount = store.tasks.count + store.exams.count
                        statTile(semCount == 1 ? "Semester" : "Semesters", value: "\(semCount)", color: .blue)
                        Divider().frame(height: 28)
                        statTile(courseCount == 1 ? "Course" : "Courses", value: "\(courseCount)", color: .purple)
                        Divider().frame(height: 28)
                        statTile(classCount == 1 ? "Class" : "Classes", value: "\(classCount)", color: .teal)
                        Divider().frame(height: 28)
                        statTile(deadlineCount == 1 ? "Deadline" : "Deadlines", value: "\(deadlineCount)", color: .orange)
                    }
                    .padding(.vertical, 12)
                    .liquidGlass(cornerRadius: 20, specularAlpha: 0.22, shadowRadius: 8)

                    // 3. Resources Section
                    VStack(alignment: .leading, spacing: 8) {
                        sectionHeader("Resources")

                        aboutLinkRow(
                            icon: "globe",
                            iconColor: .blue,
                            title: "Official Website",
                            subtitle: "anish0509.github.io/ClassFlow",
                            urlString: "https://anish0509.github.io/ClassFlow"
                        )

                        aboutLinkRow(
                            icon: "chevron.left.forwardslash.chevron.right",
                            iconColor: .purple,
                            title: "Source Code & Docs",
                            subtitle: "github.com/anish0509/ClassFlow",
                            urlString: "https://github.com/anish0509/ClassFlow"
                        )
                    }

                    // 4. Developer & Contact Section
                    VStack(alignment: .leading, spacing: 8) {
                        sectionHeader("Developer & Contact")

                        aboutLinkRow(
                            icon: "person.fill",
                            iconColor: .cyan,
                            title: "Anish Kumar",
                            subtitle: "Creator of ClassFlow",
                            urlString: "https://github.com/anish0509"
                        )

                        aboutLinkRow(
                            icon: "at",
                            iconColor: .pink,
                            title: "Instagram",
                            subtitle: "@anish.___18__",
                            urlString: "https://www.instagram.com/anish.___18__?igsh=MXBmdGowbDFjdjV0cQ=="
                        )

                        aboutLinkRow(
                            icon: "briefcase.fill",
                            iconColor: Color(red: 0.05, green: 0.52, blue: 0.96),
                            title: "LinkedIn",
                            subtitle: "anish-kumar-94331a324",
                            urlString: "https://www.linkedin.com/in/anish-kumar-94331a324?utm_source=share_via&utm_content=profile&utm_medium=member_android"
                        )

                        Button {
                            ThemeManager.shared.triggerHaptic()
                            if let mailURL = URL(string: "mailto:anish.kmr0509@gmail.com?subject=ClassFlow%20Feedback") {
                                #if canImport(UIKit)
                                if UIApplication.shared.canOpenURL(mailURL) {
                                    openURL(mailURL)
                                } else {
                                    UIPasteboard.general.string = "anish.kmr0509@gmail.com"
                                    showToast("Copied anish.kmr0509@gmail.com")
                                }
                                #else
                                openURL(mailURL)
                                #endif
                            }
                        } label: {
                            aboutRowLabel(
                                icon: "envelope.fill",
                                iconColor: .orange,
                                title: "Email",
                                subtitle: "anish.kmr0509@gmail.com"
                            )
                        }
                        .buttonStyle(.plain)
                        .suppressFocusRing()
                    }

                    // 5. Storage Privacy Footer
                    VStack(spacing: 4) {
                        Text("ClassFlow stores your timetable, attendance logs, tasks, exams, and semester data 100% locally in SQLite.")
                            .font(.system(size: 12))
                            .foregroundColor(.secondary)
                            .multilineTextAlignment(.center)
                    }
                    .padding(.horizontal, 10)
                    .padding(.top, 4)
                }
                .padding(.horizontal, 16)
                .padding(.bottom, 110)
            }
            .background(CFTheme.screenBackground(colorScheme).ignoresSafeArea())

            if let toastMessage {
                Text(toastMessage)
                    .font(.system(size: 12.5, weight: .semibold))
                    .foregroundColor(.primary)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 8)
                    .background(Capsule().fill(.ultraThinMaterial))
                    .overlay(Capsule().strokeBorder(CFTheme.controlStroke(colorScheme), lineWidth: 0.7))
                    .padding(.bottom, 24)
                    .transition(.move(edge: .bottom).combined(with: .opacity))
            }
        }
        .navigationTitle("About ClassFlow")
        #if os(iOS)
        .navigationBarTitleDisplayMode(.inline)
        #endif
    }

    private func sectionHeader(_ title: String) -> some View {
        Text(title)
            .font(.system(size: 12.5, weight: .semibold))
            .foregroundColor(.secondary)
            .padding(.leading, 4)
    }

    private func statTile(_ label: String, value: String, color: Color) -> some View {
        VStack(spacing: 3) {
            Text(value)
                .font(.system(size: 17, weight: .bold, design: .rounded))
                .monospacedDigit()
                .foregroundColor(color)
            Text(label)
                .font(.system(size: 10.5, weight: .medium))
                .foregroundColor(.secondary)
        }
        .frame(maxWidth: .infinity)
    }

    private func aboutLinkRow(icon: String, iconColor: Color, title: String, subtitle: String, urlString: String) -> some View {
        Button {
            ThemeManager.shared.triggerHaptic()
            if let url = URL(string: urlString) {
                openURL(url)
            }
        } label: {
            aboutRowLabel(icon: icon, iconColor: iconColor, title: title, subtitle: subtitle)
        }
        .buttonStyle(.plain)
        .suppressFocusRing()
    }

    private func aboutRowLabel(icon: String, iconColor: Color, title: String, subtitle: String) -> some View {
        HStack(spacing: 12) {
            RoundedRectangle(cornerRadius: 10, style: .continuous)
                .fill(iconColor.opacity(colorScheme == .dark ? 0.18 : 0.14))
                .frame(width: 36, height: 36)
                .overlay(
                    RoundedRectangle(cornerRadius: 10, style: .continuous)
                        .strokeBorder(iconColor.opacity(0.28), lineWidth: 0.6)
                )
                .overlay {
                    Image(systemName: icon)
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundColor(iconColor)
                }

            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundColor(.primary)
                Text(subtitle)
                    .font(.system(size: 12))
                    .foregroundColor(.secondary)
                    .lineLimit(1)
            }

            Spacer(minLength: 8)

            Image(systemName: "arrow.up.right")
                .font(.system(size: 12, weight: .semibold))
                .foregroundColor(.secondary.opacity(0.7))
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 11)
        .liquidGlass(cornerRadius: 20, specularAlpha: 0.20, shadowRadius: 8)
        .contentShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
    }

    private func showToast(_ text: String) {
        withAnimation(.spring(response: 0.3, dampingFraction: 0.8)) {
            toastMessage = text
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 2.2) {
            withAnimation(.easeOut(duration: 0.25)) {
                if toastMessage == text { toastMessage = nil }
            }
        }
    }
}

struct LicensesDetailView: View {
    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: 14) {
                SettingsGroupCard {
                    VStack(alignment: .leading, spacing: 10) {
                        Text("Apple Frameworks & Open Standards")
                            .font(.system(size: 16, weight: .bold))
                        Text("• SQLite3 (Public Domain) — Embedded relational database engine.\n• SwiftUI & WidgetKit — Native Apple UI and Home/Lock Screen widgets.\n• UserNotifications — Local reminder scheduling.\n• RFC 5545 (.ics) & CryptoKit — Standard calendar export and verified JSON/CF1 backup format.")
                            .font(.system(size: 14))
                            .foregroundColor(.secondary)
                    }
                    .padding(14)
                }
            }
            .padding(16)
            .padding(.bottom, 110)
        }
        .background(CFTheme.screenBackground(colorScheme).ignoresSafeArea())
        .navigationTitle("Open Source Licenses")
        #if os(iOS)
        .navigationBarTitleDisplayMode(.inline)
        #endif
    }
}

struct PrivacyDetailView: View {
    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: 14) {
                SettingsGroupCard {
                    VStack(alignment: .leading, spacing: 10) {
                        Text("Local-First Privacy")
                            .font(.system(size: 16, weight: .bold))
                        Text("All academic schedules, attendance logs, tasks, exams, and course attachments stay stored privately on your device inside ClassFlow's SQLite database.\n\nNo personal analytics or timetable telemetry is uploaded to third-party servers. If you configure an optional Gemini API key for Flow AI, requests are sent directly from your device using your own key.")
                            .font(.system(size: 14))
                            .foregroundColor(.secondary)
                    }
                    .padding(14)
                }
            }
            .padding(16)
            .padding(.bottom, 110)
        }
        .background(CFTheme.screenBackground(colorScheme).ignoresSafeArea())
        .navigationTitle("Privacy Policy")
        #if os(iOS)
        .navigationBarTitleDisplayMode(.inline)
        #endif
    }
}
