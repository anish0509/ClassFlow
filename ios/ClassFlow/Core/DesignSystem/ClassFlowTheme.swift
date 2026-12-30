import SwiftUI
#if canImport(UIKit)
import UIKit
#endif

/// Adaptive semantic design tokens ensuring consistent contrast and surfaces
/// across both Light and Dark modes on iOS.
public enum CFTheme {
    public static func screenBackground(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? .black : Color(red: 0.949, green: 0.949, blue: 0.969)
    }

    public static func cardBackground(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? Color(red: 0.11, green: 0.11, blue: 0.13) : .white
    }

    public static func groupedCardFill(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? Color.white.opacity(0.065) : .white
    }

    public static func cardBorder(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? Color.white.opacity(0.09) : Color.black.opacity(0.07)
    }

    public static func elevatedPill(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? Color.white.opacity(0.09) : Color.black.opacity(0.06)
    }

    public static func controlStroke(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? Color.white.opacity(0.18) : Color.black.opacity(0.10)
    }

    public static func hairline(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? Color.white.opacity(0.08) : Color.black.opacity(0.08)
    }

    public static func shadow(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? Color.black.opacity(0.32) : Color.black.opacity(0.07)
    }

    public static func todayBadgeFill(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? .white : .blue
    }

    public static func todayBadgeText(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? .black : .white
    }

    public static func selectedDayCapsuleFill(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? Color.white.opacity(0.92) : .blue
    }

    public static func selectedDayLabelText(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? Color.black.opacity(0.75) : Color.white.opacity(0.90)
    }

    public static func selectedDayNumberText(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? .black : .white
    }

    public static func unselectedDayCapsuleFill(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? Color.white.opacity(0.04) : Color.black.opacity(0.035)
    }

    public static func pillBadgeForeground(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? Color.black.opacity(0.75) : Color.white.opacity(0.95)
    }

    public static var appVersionString: String {
        let short = (Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String)?
            .trimmingCharacters(in: .whitespacesAndNewlines)
        return (short?.isEmpty == false ? short! : "1.0.0")
    }

    public static var appVersionLabel: String {
        "v\(appVersionString)"
    }

    public static let courseColors: [(hex: String, name: String)] = [
        ("#8FD8EC", "Sky Blue"),
        ("#C3B1E1", "Lavender"),
        ("#2DD4BF", "Teal"),
        ("#A78BFA", "Violet"),
        ("#EC4899", "Pink"),
        ("#06B6D4", "Cyan"),
        ("#F97316", "Orange"),
        ("#10B981", "Emerald"),
        ("#EF4444", "Red"),
        ("#8B5CF6", "Purple")
    ]

    /// Unified Monday-first Gregorian calendar used consistently across Home, Week, and Month views.
    public static var scheduleCalendar: Calendar {
        var cal = Calendar(identifier: .gregorian)
        cal.firstWeekday = 2 // Monday
        cal.minimumDaysInFirstWeek = 4
        cal.timeZone = .current
        cal.locale = .current
        return cal
    }

    public static func startOfWeek(containing date: Date, calendar: Calendar = scheduleCalendar) -> Date {
        let dayStart = calendar.startOfDay(for: date)
        let weekday = calendar.component(.weekday, from: dayStart)
        let delta = (weekday - calendar.firstWeekday + 7) % 7
        return calendar.date(byAdding: .day, value: -delta, to: dayStart) ?? dayStart
    }

    public static func isValidEmail(_ raw: String) -> Bool {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty, !trimmed.contains(" ") else { return false }
        let pattern = #"^[A-Z0-9._%+\-]+@[A-Z0-9.\-]+\.[A-Z]{2,}$"#
        return trimmed.range(of: pattern, options: [.regularExpression, .caseInsensitive]) != nil
    }

    /// Validates and normalizes an http/https URL (case-insensitive scheme check).
    /// Rejects non-http(s) schemes such as `javascript:` or `file:`.
    public static func normalizedHTTPURL(_ raw: String) -> URL? {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty, !trimmed.contains(" ") else { return nil }
        let lower = trimmed.lowercased()
        let candidate: String
        if let schemeRange = lower.range(of: "://") {
            let scheme = String(lower[..<schemeRange.lowerBound])
            guard scheme == "http" || scheme == "https" else { return nil }
            candidate = trimmed
        } else if lower.contains(":") && !lower.hasPrefix("localhost") && !lower.contains("/") {
            return nil
        } else {
            candidate = "https://\(trimmed)"
        }
        guard let url = URL(string: candidate),
              let scheme = url.scheme?.lowercased(),
              scheme == "http" || scheme == "https",
              let host = url.host, !host.isEmpty else {
            return nil
        }
        return url
    }

    /// Returns a high-contrast foreground color (black or white) for a pastel or saturated fill color hex.
    public static func legibleForeground(onHex hex: String) -> Color {
        let clean = hex.trimmingCharacters(in: CharacterSet.alphanumerics.inverted)
        var value: UInt64 = 0
        Scanner(string: clean).scanHexInt64(&value)
        let r, g, b: Double
        switch clean.count {
        case 3:
            r = Double((value >> 8) * 17) / 255.0
            g = Double(((value >> 4) & 0xF) * 17) / 255.0
            b = Double((value & 0xF) * 17) / 255.0
        case 6:
            r = Double((value >> 16) & 0xFF) / 255.0
            g = Double((value >> 8) & 0xFF) / 255.0
            b = Double(value & 0xFF) / 255.0
        case 8:
            r = Double((value >> 16) & 0xFF) / 255.0
            g = Double((value >> 8) & 0xFF) / 255.0
            b = Double(value & 0xFF) / 255.0
        default:
            return .white
        }
        let luminance = 0.2126 * r + 0.7152 * g + 0.0722 * b
        return luminance > 0.62 ? Color.black.opacity(0.88) : .white
    }

    /// Darkens overly bright pastel colors on light backgrounds so text/badges keep readable contrast.
    public static func readableAccent(forHex hex: String, in scheme: ColorScheme) -> Color {
        guard scheme == .light else { return Color(hex: hex) }
        let clean = hex.trimmingCharacters(in: CharacterSet.alphanumerics.inverted)
        var value: UInt64 = 0
        Scanner(string: clean).scanHexInt64(&value)
        let r, g, b: Double
        switch clean.count {
        case 3:
            r = Double((value >> 8) * 17) / 255.0
            g = Double(((value >> 4) & 0xF) * 17) / 255.0
            b = Double((value & 0xF) * 17) / 255.0
        case 6, 8:
            r = Double((value >> 16) & 0xFF) / 255.0
            g = Double((value >> 8) & 0xFF) / 255.0
            b = Double(value & 0xFF) / 255.0
        default:
            return Color(hex: hex)
        }
        let luminance = 0.2126 * r + 0.7152 * g + 0.0722 * b
        if luminance > 0.58 {
            return Color(red: r * 0.55, green: g * 0.55, blue: b * 0.58)
        }
        return Color(red: r, green: g, blue: b)
    }

    public static func dismissKeyboard() {
        #if os(iOS)
        UIApplication.shared.sendAction(#selector(UIResponder.resignFirstResponder), to: nil, from: nil, for: nil)
        #endif
    }
}

public extension View {
    @ViewBuilder
    func keyboardDismissToolbar() -> some View {
        #if os(iOS)
        self
            .scrollDismissesKeyboard(.interactively)
            .toolbar {
                ToolbarItemGroup(placement: .keyboard) {
                    Spacer()
                    Button("Done") {
                        CFTheme.dismissKeyboard()
                    }
                }
            }
        #else
        self
        #endif
    }

    @ViewBuilder
    func optionalAccessibilityIdentifier(_ id: String?) -> some View {
        if let id, !id.isEmpty {
            self.accessibilityIdentifier(id)
        } else {
            self
        }
    }

    /// Presents a standard destructive confirmation alert before deleting any optional item.
    func deleteConfirmationAlert<Item>(
        item: Binding<Item?>,
        title: (Item) -> String,
        message: (Item) -> String,
        confirmTitle: String = "Delete",
        onDelete: @escaping (Item) -> Void
    ) -> some View {
        let current = item.wrappedValue
        return alert(
            current.map(title) ?? "Delete?",
            isPresented: Binding(
                get: { item.wrappedValue != nil },
                set: { if !$0 { item.wrappedValue = nil } }
            )
        ) {
            Button(confirmTitle, role: .destructive) {
                if let target = item.wrappedValue {
                    onDelete(target)
                    item.wrappedValue = nil
                }
            }
            Button("Cancel", role: .cancel) {
                item.wrappedValue = nil
            }
        } message: {
            if let target = current {
                Text(message(target))
            }
        }
    }

    /// Presents native iOS delete confirmation alerts for pending Task or Exam deletions.
    func taskAndExamDeleteAlerts(
        store: TimetableStore,
        taskPendingDelete: Binding<TaskItem?>,
        examPendingDelete: Binding<ExamItem?>
    ) -> some View {
        deleteConfirmationAlert(
            item: taskPendingDelete,
            title: { _ in "Delete Task?" },
            message: { task in "Permanently remove \"\(task.title)\" from your schedule?" },
            onDelete: { store.deleteTask(id: $0.id) }
        )
        .deleteConfirmationAlert(
            item: examPendingDelete,
            title: { _ in "Delete Exam?" },
            message: { exam in "Permanently remove \"\(exam.title)\" from your schedule?" },
            onDelete: { store.deleteExam(id: $0.id) }
        )
    }
}
