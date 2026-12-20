import SwiftUI

public struct AddCourseDialog: View {
    public var editingCourse: Course?
    @ObservedObject public var store = TimetableStore.shared
    @ObservedObject private var theme = ThemeManager.shared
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

    private var trimmedName: String { name.trimmingCharacters(in: .whitespacesAndNewlines) }
    private var trimmedCode: String { shortName.trimmingCharacters(in: .whitespacesAndNewlines) }
    private var trimmedEmail: String { professorEmail.trimmingCharacters(in: .whitespacesAndNewlines) }
    private var trimmedURL: String { syllabusUrl.trimmingCharacters(in: .whitespacesAndNewlines) }
    private var parsedCredits: Int? {
        guard let value = Int(credits.trimmingCharacters(in: .whitespacesAndNewlines)), (1...20).contains(value) else {
            return nil
        }
        return value
    }

    private var duplicateError: String? {
        guard !trimmedCode.isEmpty || !trimmedName.isEmpty else { return nil }
        let existing = store.courses.filter { $0.id != editingCourse?.id }
        if !trimmedCode.isEmpty, existing.contains(where: { $0.shortName.caseInsensitiveCompare(trimmedCode) == .orderedSame }) {
            return "A course with code \"\(trimmedCode)\" already exists."
        }
        if !trimmedName.isEmpty, existing.contains(where: { $0.name.caseInsensitiveCompare(trimmedName) == .orderedSame }) {
            return "A course named \"\(trimmedName)\" already exists."
        }
        return nil
    }

    private var emailError: String? {
        guard !trimmedEmail.isEmpty else { return nil }
        return CFTheme.isValidEmail(trimmedEmail) ? nil : "Enter a valid email address."
    }

    private var urlError: String? {
        guard !trimmedURL.isEmpty else { return nil }
        return CFTheme.normalizedHTTPURL(trimmedURL) != nil ? nil : "Enter a valid http:// or https:// URL."
    }

    private var creditsError: String? {
        guard !credits.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else { return "Enter credits (1–20)." }
        return parsedCredits != nil ? nil : "Credits must be a number between 1 and 20."
    }

    private var canSave: Bool {
        !trimmedName.isEmpty
            && !trimmedCode.isEmpty
            && duplicateError == nil
            && parsedCredits != nil
            && emailError == nil
            && urlError == nil
    }
    
    public var body: some View {
        NavigationStack {
            Form {
                Section("Course Details") {
                    TextField("Course Name (e.g. Introduction to AI)", text: $name)
                    TextField("Short Code (e.g. CS-305)", text: $shortName)
                    TextField("Professor (e.g. Dr. Varun Dutt)", text: $professor)
                    if let duplicateError {
                        Label(duplicateError, systemImage: "exclamationmark.triangle.fill")
                            .font(.caption)
                            .foregroundColor(.red)
                    }
                }
                
                Section("Location & Credits") {
                    TextField("Default Room / Hall (e.g. A13-1A)", text: $room)
                    TextField("Credits (1–20)", text: $credits)
                        #if os(iOS)
                        .keyboardType(.numberPad)
                        #endif
                    if let creditsError {
                        Label(creditsError, systemImage: "exclamationmark.triangle.fill")
                            .font(.caption)
                            .foregroundColor(.red)
                    }
                }

                Section("Contact & Syllabus (Optional)") {
                    TextField("Professor Email", text: $professorEmail)
                        #if os(iOS)
                        .keyboardType(.emailAddress)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                        #endif
                    if let emailError {
                        Label(emailError, systemImage: "exclamationmark.triangle.fill")
                            .font(.caption)
                            .foregroundColor(.red)
                    }
                    TextField("Professor Phone", text: $professorPhone)
                        #if os(iOS)
                        .keyboardType(.phonePad)
                        #endif
                    TextField("Syllabus URL", text: $syllabusUrl)
                        #if os(iOS)
                        .keyboardType(.URL)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                        #endif
                    if let urlError {
                        Label(urlError, systemImage: "exclamationmark.triangle.fill")
                            .font(.caption)
                            .foregroundColor(.red)
                    }
                    TextField("Notes / Course Overview", text: $notes, axis: .vertical)
                        .lineLimit(2...4)
                }
                
                Section("Accent Color") {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 12) {
                            ForEach(CFTheme.courseColors, id: \.hex) { swatch in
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
            .inlineNavigationTitle()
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
                    .disabled(!canSave)
                }
            }
            .keyboardDismissToolbar()
        }
        .preferredColorScheme(theme.isDarkMode ? .dark : .light)
    }
    
    private func saveCourse() {
        guard let creds = parsedCredits else { return }
        let phone = professorPhone.trimmingCharacters(in: .whitespacesAndNewlines)
        let normalizedSyllabus = trimmedURL.isEmpty ? nil : CFTheme.normalizedHTTPURL(trimmedURL)?.absoluteString
        let cleanedNotes = notes.trimmingCharacters(in: .whitespacesAndNewlines)
        let cleanedProf = professor.trimmingCharacters(in: .whitespacesAndNewlines)
        let cleanedRoom = room.trimmingCharacters(in: .whitespacesAndNewlines)

        if var existing = editingCourse {
            existing.name = trimmedName
            existing.shortName = trimmedCode
            existing.professor = cleanedProf
            existing.credits = creds
            existing.room = cleanedRoom
            existing.colorHex = selectedColorHex
            existing.professorEmail = trimmedEmail.isEmpty ? nil : trimmedEmail
            existing.professorPhone = phone.isEmpty ? nil : phone
            existing.syllabusUrl = normalizedSyllabus
            existing.notes = cleanedNotes.isEmpty ? nil : cleanedNotes
            store.updateCourse(existing)
        } else {
            let course = Course(
                name: trimmedName,
                shortName: trimmedCode,
                professor: cleanedProf,
                credits: creds,
                room: cleanedRoom,
                colorHex: selectedColorHex,
                semesterId: store.activeSemester()?.id,
                professorEmail: trimmedEmail.isEmpty ? nil : trimmedEmail,
                professorPhone: phone.isEmpty ? nil : phone,
                syllabusUrl: normalizedSyllabus,
                notes: cleanedNotes.isEmpty ? nil : cleanedNotes
            )
            store.addCourse(course)
        }
    }
}
