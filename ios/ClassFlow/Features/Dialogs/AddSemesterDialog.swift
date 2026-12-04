import SwiftUI

public struct AddSemesterDialog: View {
    public var editingSemester: SemesterItem?
    @ObservedObject public var store = TimetableStore.shared
    @Environment(\.dismiss) private var dismiss
    
    @State private var semesterName: String
    @State private var startDate: Date
    @State private var endDate: Date
    @State private var isActive: Bool
    
    public init(editingSemester: SemesterItem? = nil) {
        self.editingSemester = editingSemester
        _semesterName = State(initialValue: editingSemester?.name ?? "")
        _startDate = State(initialValue: editingSemester.flatMap { ClassSession.parseDate($0.startDate) } ?? Date())
        _endDate = State(initialValue: editingSemester.flatMap { ClassSession.parseDate($0.endDate) }
            ?? (Calendar.current.date(byAdding: .month, value: 4, to: Date()) ?? Date()))
        _isActive = State(initialValue: editingSemester?.isActive ?? true)
    }
    
    public var body: some View {
        NavigationStack {
            Form {
                Section("Semester Details") {
                    TextField("Name (e.g. Semester 6, Fall 2026)", text: $semesterName)
                    Toggle("Set as Current Active Semester", isOn: $isActive)
                }
                
                Section("Duration") {
                    DatePicker("Start Date", selection: $startDate, displayedComponents: .date)
                    DatePicker("End Date", selection: $endDate, displayedComponents: .date)
                }
            }
            .navigationTitle(editingSemester == nil ? "Add Semester" : "Edit Semester")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel", systemImage: "xmark") { dismiss() }
                        .labelStyle(.iconOnly)
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save", systemImage: "checkmark") {
                        saveSemester()
                        dismiss()
                    }
                    .labelStyle(.iconOnly)
                    .disabled(semesterName.trimmingCharacters(in: .whitespaces).isEmpty)
                }
            }
        }
    }
    
    private func saveSemester() {
        let startStr = ClassSession.dateString(for: startDate)
        let endStr = ClassSession.dateString(for: max(startDate, endDate))
        let trimmed = semesterName.trimmingCharacters(in: .whitespaces)
        
        if var existing = editingSemester {
            existing.name = trimmed
            existing.startDate = startStr
            existing.endDate = endStr
            existing.isActive = isActive
            store.updateSemester(existing)
        } else {
            let sem = SemesterItem(
                name: trimmed,
                startDate: startStr,
                endDate: endStr,
                isActive: isActive
            )
            store.addSemester(sem)
        }
    }
}
