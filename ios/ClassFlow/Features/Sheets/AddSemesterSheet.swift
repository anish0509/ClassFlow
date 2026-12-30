import SwiftUI

public struct AddSemesterDialog: View {
    public var editingSemester: SemesterItem?
    @ObservedObject public var store = TimetableStore.shared
    @ObservedObject private var theme = ThemeManager.shared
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

    private var trimmedName: String {
        semesterName.trimmingCharacters(in: .whitespacesAndNewlines)
    }

    private var hasValidDateRange: Bool {
        Calendar.current.startOfDay(for: endDate) >= Calendar.current.startOfDay(for: startDate)
    }

    private var duplicateError: String? {
        guard !trimmedName.isEmpty else { return nil }
        if store.semesters.contains(where: {
            $0.id != editingSemester?.id && $0.name.caseInsensitiveCompare(trimmedName) == .orderedSame
        }) {
            return "A semester named \"\(trimmedName)\" already exists."
        }
        return nil
    }
    
    public var body: some View {
        NavigationStack {
            Form {
                Section("Semester Details") {
                    TextField("Name (e.g. Semester 6, Fall 2026)", text: $semesterName)
                    if let duplicateError {
                        Label(duplicateError, systemImage: "exclamationmark.triangle.fill")
                            .font(.caption)
                            .foregroundColor(.red)
                    } else if trimmedName.isEmpty {
                        Text("Enter a semester name to save.")
                            .font(.caption)
                            .foregroundColor(.secondary)
                    }
                    Toggle("Set as Current Active Semester", isOn: $isActive)
                }
                
                Section("Duration") {
                    DatePicker("Start Date", selection: $startDate, displayedComponents: .date)
                    DatePicker("End Date", selection: $endDate, displayedComponents: .date)
                    if !hasValidDateRange {
                        Label("End date cannot be earlier than start date.", systemImage: "exclamationmark.triangle.fill")
                            .font(.caption)
                            .foregroundColor(.red)
                    }
                }
            }
            .navigationTitle(editingSemester == nil ? "Add Semester" : "Edit Semester")
            .inlineNavigationTitle()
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
                    .disabled(trimmedName.isEmpty || !hasValidDateRange || duplicateError != nil)
                }
            }
            .keyboardDismissToolbar()
        }
        .preferredColorScheme(theme.isDarkMode ? .dark : .light)
    }
    
    private func saveSemester() {
        guard hasValidDateRange else { return }
        let startStr = ClassSession.dateString(for: startDate)
        let endStr = ClassSession.dateString(for: endDate)
        
        if var existing = editingSemester {
            existing.name = trimmedName
            existing.startDate = startStr
            existing.endDate = endStr
            existing.isActive = isActive
            store.updateSemester(existing)
        } else {
            let sem = SemesterItem(
                name: trimmedName,
                startDate: startStr,
                endDate: endStr,
                isActive: isActive
            )
            store.addSemester(sem)
        }
    }
}
