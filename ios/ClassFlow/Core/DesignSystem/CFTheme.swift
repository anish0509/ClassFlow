import SwiftUI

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
}

public extension View {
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
