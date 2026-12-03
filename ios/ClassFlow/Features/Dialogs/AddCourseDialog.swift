import SwiftUI

public struct AddCourseDialog: View {
    public var editingCourse: Course?
    @ObservedObject public var store = TimetableStore.shared
    @Environment(\.dismiss) private var dismiss
    
    @State private var name: String = ""
    @State private var shortName: String = ""
    @State private var professor: String = ""
    @State private var credits: String = "3"
    @State private var room: String = ""
    @State private var professorEmail: String = ""
    @State private var professorPhone: String = ""
    @State private var syllabusUrl: String = ""
    @State private var notes: String = ""
    @State private var selectedColorHex: String = "#8FD8EC"
    
    private let courseColors: [(hex: String, name: String)] = [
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
    
    public init(editingCourse: Course? = nil) {
        self.editingCourse = editingCourse
        _name = State(initialValue: editingCourse?.name ?? "")
        _shortName = State(initialValue: editingCourse?.shortName ?? "")
        _professor = State(initialValue: editingCourse?.professor ?? "")
        _credits = State(initialValue: String(editingCourse?.credits ?? 3))
        _room = State(initialValue: editingCourse?.room ?? "")
        _professorEmail = State(initialValue: editingCourse?.professorEmail ?? "")
        _professorPhone = State(initialValue: editingCourse?.professorPhone ?? "")
        _syllabusUrl = State(initialValue: editingCourse?.syllabusUrl ?? "")
        _notes = State(initialValue: editingCourse?.notes ?? "")
        _selectedColorHex = State(initialValue: editingCourse?.colorHex ?? "#8FD8EC")
    }
    
    public var body: some View {
        NavigationStack {
            Form {
                Section("Course Details") {
                    TextField("Course Name (e.g. Introduction to AI)", text: $name)
                    TextField("Short Code (e.g. CS-305)", text: $shortName)
                    TextField("Professor (e.g. Dr. Varun Dutt)", text: $professor)
                }
                
                Section("Location & Credits") {
                    TextField("Default Room / Hall (e.g. A13-1A)", text: $room)
                    TextField("Credits (e.g. 3)", text: $credits)
                        #if os(iOS)
                        .keyboardType(.numberPad)
                        #endif
                }

                Section("Contact & Syllabus (Optional)") {
                    TextField("Professor Email", text: $professorEmail)
                        #if os(iOS)
                        .keyboardType(.emailAddress)
                        .textInputAutocapitalization(.never)
                        #endif
                    TextField("Professor Phone", text: $professorPhone)
                        #if os(iOS)
                        .keyboardType(.phonePad)
                        #endif
                    TextField("Syllabus URL", text: $syllabusUrl)
                        #if os(iOS)
                        .keyboardType(.URL)
                        .textInputAutocapitalization(.never)
                        #endif
                    TextField("Notes / Course Overview", text: $notes, axis: .vertical)
                        .lineLimit(2...4)
                }
                
                Section("Accent Color") {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 12) {
                            ForEach(courseColors, id: \.hex) { swatch in
                                let isSelected = selectedColorHex.lowercased() == swatch.hex.lowercased()
                                Button {
                                    ThemeManager.shared.triggerHaptic()
                                    selectedColorHex = swatch.hex
                                } label: {
                                    Circle()
                                        .fill(Color(hex: swatch.hex))
                                        .frame(width: 34, height: 34)
                                        .overlay(
                                            Circle()
                                                .stroke(Color.primary, lineWidth: isSelected ? 2.5 : 0)
                                        )
                                        .shadow(color: Color(hex: swatch.hex).opacity(0.4), radius: 4, x: 0, y: 2)
                                }
                                .buttonStyle(.plain)
                                .accessibilityLabel(swatch.name)
                                .accessibilityAddTraits(isSelected ? .isSelected : [])
                            }
                        }
                        .padding(.vertical, 6)
                    }
                }
            }
            .navigationTitle(editingCourse == nil ? "Add Course" : "Edit Course")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel", systemImage: "xmark") { dismiss() }
                        .labelStyle(.iconOnly)
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save", systemImage: "checkmark") {
                        saveCourse()
                        dismiss()
                    }
                    .labelStyle(.iconOnly)
                    .disabled(name.trimmingCharacters(in: .whitespaces).isEmpty || shortName.trimmingCharacters(in: .whitespaces).isEmpty)
                }
            }
        }
    }
    
    private func saveCourse() {
        let creds = max(1, Int(credits.trimmingCharacters(in: .whitespaces)) ?? 3)
        let email = professorEmail.trimmingCharacters(in: .whitespacesAndNewlines)
        let phone = professorPhone.trimmingCharacters(in: .whitespacesAndNewlines)
        let syllabus = syllabusUrl.trimmingCharacters(in: .whitespacesAndNewlines)
        let cleanedNotes = notes.trimmingCharacters(in: .whitespacesAndNewlines)

        if var existing = editingCourse {
            existing.name = name.trimmingCharacters(in: .whitespaces)
            existing.shortName = shortName.trimmingCharacters(in: .whitespaces)
            existing.professor = professor.trimmingCharacters(in: .whitespaces)
            existing.credits = creds
            existing.room = room.trimmingCharacters(in: .whitespaces)
            existing.colorHex = selectedColorHex
            existing.professorEmail = email.isEmpty ? nil : email
            existing.professorPhone = phone.isEmpty ? nil : phone
            existing.syllabusUrl = syllabus.isEmpty ? nil : syllabus
            existing.notes = cleanedNotes.isEmpty ? nil : cleanedNotes
            store.updateCourse(existing)
        } else {
            let course = Course(
                name: name.trimmingCharacters(in: .whitespaces),
                shortName: shortName.trimmingCharacters(in: .whitespaces),
                professor: professor.trimmingCharacters(in: .whitespaces),
                credits: creds,
                room: room.trimmingCharacters(in: .whitespaces),
                colorHex: selectedColorHex,
                semesterId: store.activeSemester()?.id,
                professorEmail: email.isEmpty ? nil : email,
                professorPhone: phone.isEmpty ? nil : phone,
                syllabusUrl: syllabus.isEmpty ? nil : syllabus,
                notes: cleanedNotes.isEmpty ? nil : cleanedNotes
            )
            store.addCourse(course)
        }
    }
}
