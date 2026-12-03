import SwiftUI

public struct AddHolidayDialog: View {
    public var editingHoliday: HolidayItem?
    @ObservedObject public var store = TimetableStore.shared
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
    
    public var body: some View {
        NavigationStack {
            Form {
                Section("Holiday Details") {
                    TextField("Occasion (e.g. Diwali Break, Tech Fest)", text: $reason)
                    DatePicker("Date", selection: $holidayDate, displayedComponents: .date)
                    Toggle("Academic Break (No Classes)", isOn: $isAcademic)
                }
            }
            .navigationTitle(editingHoliday == nil ? "Add Holiday" : "Edit Holiday")
            .navigationBarTitleDisplayMode(.inline)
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
                    .disabled(reason.trimmingCharacters(in: .whitespaces).isEmpty)
                }
            }
        }
    }
    
    private func saveHoliday() {
        let dateStr = ClassSession.dateString(for: holidayDate)
        let trimmedReason = reason.trimmingCharacters(in: .whitespaces)
        if var existing = editingHoliday {
            existing.date = dateStr
            existing.reason = trimmedReason
            existing.isAcademic = isAcademic
            store.updateHoliday(existing)
        } else {
            let holiday = HolidayItem(
                date: dateStr,
                reason: trimmedReason,
                isAcademic: isAcademic
            )
            store.addHoliday(holiday)
        }
    }
}
