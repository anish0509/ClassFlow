import SwiftUI

public struct AddExamDialog: View {
    public var editingExam: ExamItem?
    @ObservedObject public var store = TimetableStore.shared
    @ObservedObject private var theme = ThemeManager.shared
    @Environment(\.dismiss) private var dismiss
    
    @State private var title: String
    @State private var selectedCourseId: String
    @State private var examType: String
    @State private var examDate: Date
    @State private var examTimeDate: Date
    @State private var location: String
    @State private var notes: String
    @State private var reminderMinutesBefore: Int
    
    private let examTypes = ["Quiz", "Midterm", "Final", "Practical", "Viva"]
    private let reminderOptions: [(minutes: Int, label: String)] = [
        (15, "15 min before"),
        (30, "30 min before"),
        (60, "1 hour before"),
        (120, "2 hours before"),
        (1440, "1 day before")
    ]
    
    public init(editingExam: ExamItem? = nil, preselectedCourseId: String? = nil) {
        self.editingExam = editingExam
        _title = State(initialValue: editingExam?.title ?? "")
        _selectedCourseId = State(initialValue: editingExam?.courseId ?? preselectedCourseId ?? "")
        _examType = State(initialValue: editingExam?.examType ?? "Midterm")
        let initialDate = editingExam.flatMap { ClassSession.parseDate($0.examDate) }
            ?? Date().addingTimeInterval(86400 * 7)
        _examDate = State(initialValue: initialDate)
        _examTimeDate = State(initialValue: ClassSession.dateFromTimeString(editingExam?.examTime, fallbackHour: 10, fallbackMinute: 0, on: initialDate))
        _location = State(initialValue: editingExam?.location ?? "")
        _notes = State(initialValue: editingExam?.notes ?? "")
        _reminderMinutesBefore = State(initialValue: editingExam?.reminderMinutesBefore ?? 60)
    }

    private var trimmedTitle: String {
        title.trimmingCharacters(in: .whitespacesAndNewlines)
    }

    /// Standardized 24-hour "HH:mm" storage format (legacy 12-hour strings remain readable via `ClassSession.parseTimeMinutes`).
    private var formattedExamTime: String {
        let comps = Calendar.current.dateComponents([.hour, .minute], from: examTimeDate)
        return ClassSession.format24Hour((comps.hour ?? 10) * 60 + (comps.minute ?? 0))
    }
    
    public var body: some View {
        NavigationStack {
            Form {
                Section("Exam Information") {
                    TextField("Exam Title (e.g. Midterm 1)", text: $title)
                    if trimmedTitle.isEmpty {
                        Text("Enter an exam title to save.")
                            .font(.caption)
                            .foregroundColor(.secondary)
                    }
                    
                    Picker("Course", selection: $selectedCourseId) {
                        Text("General / None").tag("")
                        ForEach(store.courses) { course in
                            Text("\(course.shortName): \(course.name)").tag(course.id)
                        }
                    }
                    
                    Picker("Exam Type", selection: $examType) {
                        ForEach(examTypes, id: \.self) { type in
                            Text(type).tag(type)
                        }
                    }
                }
                
                Section("Schedule & Venue") {
                    DatePicker("Date", selection: $examDate, displayedComponents: .date)
                    DatePicker("Time", selection: $examTimeDate, displayedComponents: .hourAndMinute)
                    Picker("Reminder", selection: $reminderMinutesBefore) {
                        ForEach(reminderOptions, id: \.minutes) { opt in
                            Text(opt.label).tag(opt.minutes)
                        }
                    }
                    TextField("Venue / Room (e.g. Auditorium Hall 2)", text: $location)
                }
                
                Section("Syllabus & Notes") {
                    TextField("Syllabus topics or instructions", text: $notes, axis: .vertical)
                        .lineLimit(2...4)
                }
            }
            .navigationTitle(editingExam == nil ? "Add Exam" : "Edit Exam")
            .inlineNavigationTitle()
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel", systemImage: "xmark") { dismiss() }
                        .labelStyle(.iconOnly)
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save", systemImage: "checkmark") {
                        saveExam()
                        dismiss()
                    }
                    .labelStyle(.iconOnly)
                    .disabled(trimmedTitle.isEmpty)
                }
            }
            .keyboardDismissToolbar()
        }
        .preferredColorScheme(theme.isDarkMode ? .dark : .light)
    }
    
    private func saveExam() {
        let dateStr = ClassSession.dateString(for: examDate)
        let courseId = selectedCourseId.isEmpty ? nil : selectedCourseId
        let semId = courseId.flatMap { store.course(for: $0)?.semesterId } ?? store.activeSemester()?.id
        let trimmedLoc = location.trimmingCharacters(in: .whitespacesAndNewlines)
        let trimmedNotes = notes.trimmingCharacters(in: .whitespacesAndNewlines)

        if var existing = editingExam {
            existing.title = trimmedTitle
            existing.examType = examType
            existing.courseId = courseId
            existing.examDate = dateStr
            existing.examTime = formattedExamTime
            existing.location = trimmedLoc.isEmpty ? nil : trimmedLoc
            existing.notes = trimmedNotes.isEmpty ? nil : trimmedNotes
            existing.semesterId = semId ?? existing.semesterId
            existing.reminderMinutesBefore = reminderMinutesBefore
            store.updateExam(existing)
        } else {
            let exam = ExamItem(
                title: trimmedTitle,
                examType: examType,
                courseId: courseId,
                examDate: dateStr,
                examTime: formattedExamTime,
                location: trimmedLoc.isEmpty ? nil : trimmedLoc,
                notes: trimmedNotes.isEmpty ? nil : trimmedNotes,
                semesterId: semId,
                reminderMinutesBefore: reminderMinutesBefore
            )
            store.addExam(exam)
        }
    }
}
