import SwiftUI

public struct AddTaskDialog: View {
    public var editingTask: TaskItem?
    @ObservedObject public var store = TimetableStore.shared
    @ObservedObject private var theme = ThemeManager.shared
    @Environment(\.dismiss) private var dismiss
    
    @State private var title: String
    @State private var description: String
    @State private var selectedPriority: TaskPriority
    @State private var dueDate: Date
    @State private var hasDueTime: Bool
    @State private var dueTimeDate: Date
    @State private var selectedCourseId: String
    
    public init(editingTask: TaskItem? = nil, preselectedCourseId: String? = nil) {
        self.editingTask = editingTask
        _title = State(initialValue: editingTask?.title ?? "")
        _description = State(initialValue: editingTask?.description ?? "")
        _selectedPriority = State(initialValue: editingTask?.priority ?? .medium)
        _dueDate = State(initialValue: editingTask?.dueDate.flatMap { ClassSession.parseDate($0) } ?? Date())
        let parsedDueTime = editingTask?.dueTime.flatMap { ClassSession.parseTimeMinutes($0) }
        _hasDueTime = State(initialValue: parsedDueTime != nil || editingTask == nil)
        _dueTimeDate = State(initialValue: ClassSession.dateFromTimeString(editingTask?.dueTime, fallbackHour: 18, fallbackMinute: 0))
        _selectedCourseId = State(initialValue: editingTask?.courseId ?? preselectedCourseId ?? "")
    }
    
    public var body: some View {
        NavigationStack {
            Form {
                Section(header: Text("Task Details")) {
                    TextField("Task Title", text: $title)
                    if title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                        Text("Enter a task title to save.")
                            .font(.caption)
                            .foregroundColor(.secondary)
                    }
                    TextField("Description (optional)", text: $description, axis: .vertical)
                        .lineLimit(2...4)
                }
                
                Section(header: Text("Priority & Schedule")) {
                    Picker("Priority", selection: $selectedPriority) {
                        ForEach(TaskPriority.allCases, id: \.self) { p in
                            Text(p.title).tag(p)
                        }
                    }
                    DatePicker("Due Date", selection: $dueDate, displayedComponents: [.date])
                    Toggle("Include Due Time", isOn: $hasDueTime)
                    if hasDueTime {
                        DatePicker("Due Time", selection: $dueTimeDate, displayedComponents: [.hourAndMinute])
                    }
                }
                
                Section(header: Text("Course")) {
                    Picker("Select Course", selection: $selectedCourseId) {
                        Text("None").tag("")
                        ForEach(store.courses) { c in
                            Text(c.shortName + " - " + c.name).tag(c.id)
                        }
                    }
                }
            }
            .navigationTitle(editingTask == nil ? "Add Task" : "Edit Task")
            .inlineNavigationTitle()
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel", systemImage: "xmark") { dismiss() }
                        .labelStyle(.iconOnly)
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save", systemImage: "checkmark") {
                        saveTask()
                        dismiss()
                    }
                    .labelStyle(.iconOnly)
                    .disabled(title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                }
            }
            .keyboardDismissToolbar()
        }
        .preferredColorScheme(theme.isDarkMode ? .dark : .light)
    }

    private func saveTask() {
        let dateStr = ClassSession.dateString(for: dueDate)
        let timeStr: String? = hasDueTime ? {
            let comps = Calendar.current.dateComponents([.hour, .minute], from: dueTimeDate)
            return ClassSession.format24Hour((comps.hour ?? 18) * 60 + (comps.minute ?? 0))
        }() : nil
        let trimmedTitle = title.trimmingCharacters(in: .whitespacesAndNewlines)
        let trimmedDesc = description.trimmingCharacters(in: .whitespacesAndNewlines)
        let courseId = selectedCourseId.isEmpty ? nil : selectedCourseId
        let semId = courseId.flatMap { store.course(for: $0)?.semesterId } ?? store.activeSemester()?.id

        if var existing = editingTask {
            existing.courseId = courseId
            existing.semesterId = semId ?? existing.semesterId
            existing.title = trimmedTitle
            existing.description = trimmedDesc.isEmpty ? nil : trimmedDesc
            existing.dueDate = dateStr
            existing.dueTime = timeStr
            existing.priority = selectedPriority
            store.updateTask(existing)
        } else {
            let task = TaskItem(
                courseId: courseId,
                semesterId: semId,
                title: trimmedTitle,
                description: trimmedDesc.isEmpty ? nil : trimmedDesc,
                dueDate: dateStr,
                dueTime: timeStr,
                priority: selectedPriority
            )
            store.addTask(task)
        }
    }
}
