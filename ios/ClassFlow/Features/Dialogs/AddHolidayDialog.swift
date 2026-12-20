import SwiftUI

public struct AddHolidayDialog: View {
    public var editingHoliday: HolidayItem?
    @ObservedObject public var store = TimetableStore.shared
    @ObservedObject private var theme = ThemeManager.shared
    @Environment(\.dismiss) private var dismiss
    
    @State private var reason: String
    @State private var holidayDate: Date
    @State private var isAcademic: Bool
    
    public init(editingHoliday: HolidayItem? = nil) {
        self.editingHoliday = editingHoliday
        _reason = State(initialValue: editingHoliday?.reason ?? "")
        _holidayDate = State(initialValue: editingHoliday.flatMap { ClassSession.parseDate($0.date) } ?? Date())
        _isAcademic = State(initialValue: editingHoliday?.isAcademic ?? true)
    }

    private var trimmedReason: String {
        reason.trimmingCharacters(in: .whitespacesAndNewlines)
    }

    private var dateString: String {
        ClassSession.dateString(for: holidayDate)
    }

    private var duplicateError: String? {
        if let existing = store.holidays.first(where: { $0.date == dateString && $0.id != editingHoliday?.id }) {
            return "A holiday (\"\(existing.reason)\") is already added on \(dateString)."
        }
        return nil
    }
    
    public var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextField("Occasion (e.g. Diwali Break, Tech Fest)", text: $reason)
                    DatePicker("Date", selection: $holidayDate, displayedComponents: .date)
                    Toggle("Academic Break (No Classes)", isOn: $isAcademic)
                    if let duplicateError {
                        Label(duplicateError, systemImage: "exclamationmark.triangle.fill")
                            .font(.caption)
                            .foregroundColor(.red)
                    } else if trimmedReason.isEmpty {
                        Text("Enter a holiday name or occasion to save.")
                            .font(.caption)
                            .foregroundColor(.secondary)
                    }
                } header: {
                    Text("Holiday Details")
                } footer: {
                    Text("Academic breaks suspend scheduled classes and reminders on that date without deleting existing attendance logs or shifted-class records.")
                }
            }
            .navigationTitle(editingHoliday == nil ? "Add Holiday" : "Edit Holiday")
            .inlineNavigationTitle()
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel", systemImage: "xmark") { dismiss() }
                        .labelStyle(.iconOnly)
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save", systemImage: "checkmark") {
                        saveHoliday()
                        dismiss()
                    }
                    .labelStyle(.iconOnly)
                    .disabled(trimmedReason.isEmpty || duplicateError != nil)
                }
            }
            .keyboardDismissToolbar()
        }
        .preferredColorScheme(theme.isDarkMode ? .dark : .light)
    }
    
    private func saveHoliday() {
        if var existing = editingHoliday {
            existing.date = dateString
            existing.reason = trimmedReason
            existing.isAcademic = isAcademic
            store.updateHoliday(existing)
        } else {
            let holiday = HolidayItem(
                date: dateString,
                reason: trimmedReason,
                isAcademic: isAcademic
            )
            store.addHoliday(holiday)
        }
    }
}
