import SwiftUI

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
                                theme.setDarkMode(newVal)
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
        .accessibilityLabel("\(title) theme")
        .accessibilityAddTraits(isSelected ? .isSelected : [])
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
                        Picker("Classes widget size", selection: $classesPreviewCompact) {
                            Text("Medium").tag(false)
                            Text("Small").tag(true)
                        }
                        .labelsHidden()
                        .accessibilityLabel("Classes widget size")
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
        let shape = RoundedRectangle(cornerRadius: 24, style: .continuous)
        content
            .background {
                shape
                    .fill(isDark ? Color.white.opacity(0.06) : Color.black.opacity(0.04))
                    .overlay(
                        shape.strokeBorder(
                            isDark ? Color.white.opacity(0.12) : Color.black.opacity(0.08),
                            lineWidth: 0.75
                        )
                    )
            }
    }
}

private struct WidgetPreviewGlassRowModifier: ViewModifier {
    @Environment(\.colorScheme) private var colorScheme
    let accent: Color

    func body(content: Content) -> some View {
        let isDark = colorScheme == .dark
        content
            .background(
                RoundedRectangle(cornerRadius: 14, style: .continuous)
                    .fill(isDark ? Color.white.opacity(0.06) : Color.black.opacity(0.04))
            )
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
            } else if compact, let first = snapshot.todayClasses.first {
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
                                    .font(.system(size: 10, weight: .medium, design: .monospaced))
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
                                    .font(.system(size: 10, weight: .bold))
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
                                .font(.system(size: 10, weight: .bold))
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
