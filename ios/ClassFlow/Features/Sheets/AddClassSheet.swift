import SwiftUI

public struct AddClassDialog: View {
    public var editingSession: ClassSession?
    @ObservedObject public var store = TimetableStore.shared
    @ObservedObject private var theme = ThemeManager.shared
    @Environment(\.dismiss) private var dismiss

    @State private var selectedCourseId: String
    @State private var isCreatingNewCourse: Bool

    // New Course Fields (when creating a course inline)
    @State private var newCourseName: String = ""
    @State private var newCourseCode: String = ""
    @State private var newProfessor: String = ""
    @State private var newColorHex: String = "#8FD8EC"

    // Session Schedule Fields
    @State private var room: String
    @State private var roomAutoFilledFromCourse: Bool
    @State private var buildingBlock: String
    @State private var floor: String
    @State private var selectedDay: String
    @State private var startTimeDate: Date
    @State private var endTimeDate: Date
    @State private var lastValidDurationMinutes: Int
    @State private var lastAdjustedEndMinutes: Int? = nil
    @State private var hasPickedCustomDate: Bool
    @State private var repeatMode: String
    @State private var extraDate: Date
    @State private var showingDeleteAlert: Bool = false
    @State private var showingClashConfirm: Bool = false

    private let days = ["monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday"]
    private let repeatOptions: [(value: String, label: String)] = [
        ("weekly", "Weekly"),
        ("once", "Once"),
        ("bi-weekly", "Bi-Weekly"),
        ("monthly", "Monthly")
    ]

    public init(editingSession: ClassSession? = nil, preselectedCourseId: String? = nil) {
        self.editingSession = editingSession
        let sharedStore = TimetableStore.shared

        if let existing = editingSession {
            let startStr = existing.startTime
            let endStr = existing.endTime
            let startMins = ClassSession.parseTimeMinutes(startStr) ?? 9 * 60
            let endMins = ClassSession.parseTimeMinutes(endStr) ?? (startMins + 50)
            let dur = max(15, endMins - startMins)
            let course = sharedStore.course(for: existing.courseId)

            _selectedCourseId = State(initialValue: existing.courseId)
            _isCreatingNewCourse = State(initialValue: false)
            _room = State(initialValue: existing.room ?? "")
            _roomAutoFilledFromCourse = State(initialValue: (existing.room?.isEmpty ?? true) == false && existing.room == course?.room)
            _buildingBlock = State(initialValue: existing.buildingBlock ?? "")
            _floor = State(initialValue: existing.floor ?? "")
            _selectedDay = State(initialValue: ClassSession.normalizeDay(existing.dayOfWeek))
            _startTimeDate = State(initialValue: ClassSession.dateFromTimeString(startStr, fallbackHour: 9, fallbackMinute: 0))
            _endTimeDate = State(initialValue: ClassSession.dateFromTimeString(endStr, fallbackHour: 9, fallbackMinute: 50))
            _lastValidDurationMinutes = State(initialValue: dur)
            _hasPickedCustomDate = State(initialValue: existing.extraDate != nil)
            _repeatMode = State(initialValue: existing.repeatMode.isEmpty ? "weekly" : existing.repeatMode.lowercased())
            _extraDate = State(initialValue: existing.extraDate.flatMap { ClassSession.parseDate($0) } ?? Date())
        } else {
            let resolvedCourse = preselectedCourseId.flatMap { sharedStore.course(for: $0) } ?? sharedStore.courses.first
            let defaultDay = ClassSession.dayName(for: Date())
            let defaultSlot = Self.suggestedOpenSlot(dayOfWeek: defaultDay, in: sharedStore)
            let defaultStart = ClassSession.format24Hour(defaultSlot.startMinutes)
            let defaultEnd = ClassSession.format24Hour(defaultSlot.endMinutes)
            let defaultRoom = resolvedCourse?.room ?? ""

            _selectedCourseId = State(initialValue: resolvedCourse?.id ?? "")
            _isCreatingNewCourse = State(initialValue: resolvedCourse == nil)
            _room = State(initialValue: defaultRoom)
            _roomAutoFilledFromCourse = State(initialValue: !defaultRoom.isEmpty)
            _buildingBlock = State(initialValue: "")
            _floor = State(initialValue: "")
            _selectedDay = State(initialValue: defaultDay)
            _startTimeDate = State(initialValue: ClassSession.dateFromTimeString(defaultStart, fallbackHour: 9, fallbackMinute: 0))
            _endTimeDate = State(initialValue: ClassSession.dateFromTimeString(defaultEnd, fallbackHour: 9, fallbackMinute: 50))
            _lastValidDurationMinutes = State(initialValue: max(15, defaultSlot.endMinutes - defaultSlot.startMinutes))
            _hasPickedCustomDate = State(initialValue: false)
            _repeatMode = State(initialValue: "weekly")
            _extraDate = State(initialValue: Date())
        }
    }

    private static func suggestedOpenSlot(dayOfWeek: String, in store: TimetableStore) -> (startMinutes: Int, endMinutes: Int) {
        let semId = store.activeSemester()?.id
        for hour in [9, 10, 11, 12, 14, 15, 16, 17, 8, 13, 18] {
            let sMins = hour * 60
            let eMins = sMins + 50
            let sStr = ClassSession.format24Hour(sMins)
            let eStr = ClassSession.format24Hour(eMins)
            if store.checkClash(dayOfWeek: dayOfWeek, startTime: sStr, endTime: eStr, semesterId: semId) == nil {
                return (sMins, eMins)
            }
        }
        return (9 * 60, 9 * 60 + 50)
    }

    private func minutes(from date: Date) -> Int {
        let comps = Calendar.current.dateComponents([.hour, .minute], from: date)
        return (comps.hour ?? 0) * 60 + (comps.minute ?? 0)
    }

    private var formattedStartTime: String {
        ClassSession.format24Hour(minutes(from: startTimeDate))
    }

    private var formattedEndTime: String {
        ClassSession.format24Hour(minutes(from: endTimeDate))
    }

    private var selectedCourse: Course? {
        guard !selectedCourseId.isEmpty else { return nil }
        return store.course(for: selectedCourseId)
    }

    private var usesSpecificDate: Bool {
        repeatMode == "once" || repeatMode == "bi-weekly" || repeatMode == "monthly"
    }

    private var showsWeekdayPicker: Bool {
        repeatMode == "weekly" || repeatMode == "bi-weekly"
    }

    private var clashingSession: ClassSession? {
        if usesSpecificDate {
            return store.checkDateClash(
                date: extraDate,
                startTime: formattedStartTime,
                endTime: formattedEndTime,
                excludeClassId: editingSession?.id
            )
        }
        return store.checkClash(
            dayOfWeek: selectedDay,
            startTime: formattedStartTime,
            endTime: formattedEndTime,
            semesterId: selectedCourse?.semesterId ?? store.activeSemester()?.id,
            excludeClassId: editingSession?.id
        )
    }

    private var hasValidTimeRange: Bool {
        minutes(from: endTimeDate) > minutes(from: startTimeDate)
    }

    private var suggestedRooms: [String] {
        var seen = Set<String>()
        var result: [String] = []
        func appendIfNew(_ raw: String?) {
            let trimmed = (raw ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
            guard !trimmed.isEmpty else { return }
            let key = trimmed.lowercased()
            if seen.insert(key).inserted {
                result.append(trimmed)
            }
        }
        for recent in store.recentRooms { appendIfNew(recent) }
        appendIfNew(selectedCourse?.room)
        for c in store.courses { appendIfNew(c.room) }
        for s in store.classes { appendIfNew(s.room) }
        return Array(result.prefix(6))
    }

    private var inlineCourseValidationError: String? {
        guard isCreatingNewCourse || selectedCourseId.isEmpty else { return nil }
        let cleanName = newCourseName.trimmingCharacters(in: .whitespacesAndNewlines)
        let cleanCode = newCourseCode.trimmingCharacters(in: .whitespacesAndNewlines)
        if cleanName.isEmpty && cleanCode.isEmpty { return nil }
        if cleanName.isEmpty { return "Enter a course name." }
        if cleanCode.isEmpty { return "Enter a short course code." }
        if store.courses.contains(where: { $0.shortName.caseInsensitiveCompare(cleanCode) == .orderedSame }) {
            return "A course with code \"\(cleanCode)\" already exists in this semester."
        }
        return nil
    }

    private var canSave: Bool {
        guard hasValidTimeRange else { return false }
        if isCreatingNewCourse || selectedCourseId.isEmpty {
            let cleanName = newCourseName.trimmingCharacters(in: .whitespacesAndNewlines)
            let cleanCode = newCourseCode.trimmingCharacters(in: .whitespacesAndNewlines)
            return !cleanName.isEmpty && !cleanCode.isEmpty && inlineCourseValidationError == nil
        }
        return true
    }

    public var body: some View {
        NavigationStack {
            Form {
                Section("Course") {
                    if !store.courses.isEmpty {
                        Picker("Course", selection: $selectedCourseId) {
                            if editingSession == nil {
                                Text("New Course...").tag("")
                            }
                            ForEach(store.courses) { c in
                                Text("\(c.shortName) • \(c.name)").tag(c.id)
                            }
                        }
                        .pickerStyle(.menu)
                        .accessibilityIdentifier("addClassCoursePicker")
                        .onChange(of: selectedCourseId) { _, newId in
                            if let c = store.course(for: newId) {
                                isCreatingNewCourse = false
                                if room.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || roomAutoFilledFromCourse {
                                    room = c.room
                                    roomAutoFilledFromCourse = !c.room.isEmpty
                                }
                            } else {
                                isCreatingNewCourse = true
                                if roomAutoFilledFromCourse {
                                    room = ""
                                    roomAutoFilledFromCourse = false
                                }
                            }
                        }

                        if let selectedCourse, !isCreatingNewCourse {
                            HStack(spacing: 10) {
                                Circle()
                                    .fill(selectedCourse.color)
                                    .frame(width: 10, height: 10)
                                Text(selectedCourse.professor.isEmpty ? selectedCourse.name : "\(selectedCourse.name) • \(selectedCourse.professor)")
                                    .font(.system(size: 12.5, weight: .medium))
                                    .foregroundColor(.secondary)
                                    .lineLimit(1)
                            }
                        }
                    }

                    if isCreatingNewCourse || store.courses.isEmpty {
                        TextField("Course Name (e.g. Distributed Systems)", text: $newCourseName)
                            .accessibilityIdentifier("addClassNewCourseNameField")
                        TextField("Short Code (e.g. CS-401)", text: $newCourseCode)
                            .accessibilityIdentifier("addClassNewCourseCodeField")
                        TextField("Professor Name (optional)", text: $newProfessor)
                            .accessibilityIdentifier("addClassNewProfessorField")

                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 10) {
                                ForEach(CFTheme.courseColors, id: \.hex) { swatch in
                                    let isSelected = newColorHex.lowercased() == swatch.hex.lowercased()
                                    Button {
                                        ThemeManager.shared.triggerHaptic()
                                        newColorHex = swatch.hex
                                    } label: {
                                        Circle()
                                            .fill(Color(hex: swatch.hex))
                                            .frame(width: 28, height: 28)
                                            .overlay(
                                                Circle().stroke(Color.primary, lineWidth: isSelected ? 2.5 : 0)
                                            )
                                    }
                                    .buttonStyle(.plain)
                                    .accessibilityLabel(swatch.name)
                                    .accessibilityAddTraits(isSelected ? .isSelected : [])
                                }
                            }
                            .padding(.vertical, 4)
                        }

                        if let err = inlineCourseValidationError {
                            Label(err, systemImage: "exclamationmark.triangle.fill")
                                .font(.caption)
                                .foregroundColor(.red)
                        }
                    }
                }

                Section("Schedule") {
                    Picker("Repeat", selection: $repeatMode) {
                        ForEach(repeatOptions, id: \.value) { opt in
                            Text(opt.label).tag(opt.value)
                        }
                    }
                    .accessibilityIdentifier("addClassRepeatPicker")
                    .onChange(of: repeatMode) { _, newMode in
                        if (newMode == "once" || newMode == "monthly" || newMode == "bi-weekly"), !hasPickedCustomDate {
                            if ClassSession.normalizeDay(ClassSession.dayName(for: extraDate)) != ClassSession.normalizeDay(selectedDay) {
                                extraDate = Self.nextDate(matchingWeekday: selectedDay, from: extraDate)
                            }
                        }
                    }

                    if showsWeekdayPicker {
                        Picker("Day", selection: $selectedDay) {
                            ForEach(days, id: \.self) { day in
                                Text(day.capitalized).tag(day)
                            }
                        }
                        .accessibilityIdentifier("addClassDayPicker")
                        .onChange(of: selectedDay) { _, newDay in
                            if repeatMode == "bi-weekly",
                               ClassSession.normalizeDay(ClassSession.dayName(for: extraDate)) != ClassSession.normalizeDay(newDay) {
                                extraDate = Self.nextDate(matchingWeekday: newDay, from: extraDate)
                            }
                        }
                    }

                    if usesSpecificDate {
                        DatePicker(
                            repeatMode == "bi-weekly" ? "Starting Date" : "Date",
                            selection: $extraDate,
                            displayedComponents: .date
                        )
                        .accessibilityIdentifier("addClassDatePicker")
                        .onChange(of: extraDate) { _, newDate in
                            hasPickedCustomDate = true
                            selectedDay = ClassSession.dayName(for: newDate)
                        }
                    }

                    DatePicker("Start Time", selection: $startTimeDate, displayedComponents: .hourAndMinute)
                        .onChange(of: startTimeDate) { _, newStart in
                            let sMins = minutes(from: newStart)
                            let targetEnd = min(23 * 60 + 59, sMins + max(15, lastValidDurationMinutes))
                            lastAdjustedEndMinutes = targetEnd
                            endTimeDate = ClassSession.dateFromTimeString(ClassSession.format24Hour(targetEnd), on: newStart)
                        }

                    DatePicker("End Time", selection: $endTimeDate, displayedComponents: .hourAndMinute)
                        .onChange(of: endTimeDate) { _, newEnd in
                            let endMins = minutes(from: newEnd)
                            if let expected = lastAdjustedEndMinutes, endMins == expected {
                                lastAdjustedEndMinutes = nil
                                return
                            }
                            lastAdjustedEndMinutes = nil
                            let diff = endMins - minutes(from: startTimeDate)
                            if diff > 0 {
                                lastValidDurationMinutes = diff
                            }
                        }

                    if !hasValidTimeRange {
                        Label("End time must be later than start time.", systemImage: "exclamationmark.triangle.fill")
                            .font(.system(size: 12.5, weight: .medium))
                            .foregroundColor(.red)
                    } else if let clash = clashingSession {
                        let clashCourse = store.course(for: clash.courseId)
                        Label(
                            "Clashes with \(clashCourse?.shortName ?? "existing class") (\(clash.startTime) – \(clash.endTime))",
                            systemImage: "exclamationmark.triangle.fill"
                        )
                        .font(.system(size: 12.5, weight: .medium))
                        .foregroundColor(.orange)
                    }
                }

                Section("Location") {
                    LabeledContent("Room") {
                        TextField("e.g. LH-101, A13-1A", text: $room)
                            .multilineTextAlignment(.trailing)
                            .accessibilityIdentifier("addClassRoomField")
                            .onChange(of: room) { _, newVal in
                                if let courseRoom = selectedCourse?.room, newVal != courseRoom {
                                    roomAutoFilledFromCourse = false
                                }
                            }
                    }

                    if !suggestedRooms.isEmpty {
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 8) {
                                ForEach(suggestedRooms, id: \.self) { recent in
                                    let isCurrent = room.caseInsensitiveCompare(recent) == .orderedSame
                                    Button(recent) {
                                        ThemeManager.shared.triggerHaptic()
                                        room = recent
                                        roomAutoFilledFromCourse = false
                                    }
                                    .font(.system(size: 11.5, weight: .semibold))
                                    .padding(.horizontal, 10)
                                    .padding(.vertical, 5)
                                    .background(Capsule().fill(Color.blue.opacity(isCurrent ? 0.28 : 0.14)))
                                    .foregroundColor(.blue)
                                    .buttonStyle(.plain)
                                }
                            }
                            .padding(.vertical, 2)
                        }
                    }

                    LabeledContent("Block") {
                        TextField("Optional (e.g. A13)", text: $buildingBlock)
                            .multilineTextAlignment(.trailing)
                    }

                    LabeledContent("Floor") {
                        TextField("Optional (e.g. 1st)", text: $floor)
                            .multilineTextAlignment(.trailing)
                    }
                }

                if let existing = editingSession {
                    Section {
                        Button(role: .destructive) {
                            showingDeleteAlert = true
                        } label: {
                            HStack {
                                Spacer()
                                Label("Delete Class Session", systemImage: "trash")
                                    .font(.system(size: 15, weight: .semibold))
                                Spacer()
                            }
                        }
                        .accessibilityIdentifier("addClassDeleteButton")
                        .alert("Delete Class Session?", isPresented: $showingDeleteAlert) {
                            Button("Delete", role: .destructive) {
                                store.deleteClassSession(id: existing.id)
                                dismiss()
                            }
                            Button("Cancel", role: .cancel) {}
                        } message: {
                            Text("This will remove this \(existing.dayOfWeek.capitalized) (\(existing.startTime)–\(existing.endTime)) session.")
                        }
                    }
                }
            }
            .navigationTitle(editingSession == nil ? "Add Class" : "Edit Class")
            .inlineNavigationTitle()
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel", systemImage: "xmark") { dismiss() }
                        .labelStyle(.iconOnly)
                        .accessibilityIdentifier("addClassCancelButton")
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save", systemImage: "checkmark") {
                        if clashingSession != nil {
                            showingClashConfirm = true
                        } else {
                            saveClass()
                            dismiss()
                        }
                    }
                    .labelStyle(.iconOnly)
                    .disabled(!canSave)
                    .accessibilityIdentifier("addClassSaveButton")
                }
            }
            .keyboardDismissToolbar()
            .alert("Schedule Clash", isPresented: $showingClashConfirm) {
                Button("Save Anyway") {
                    saveClass()
                    dismiss()
                }
                Button("Cancel", role: .cancel) {}
            } message: {
                if let clash = clashingSession {
                    let clashName = store.course(for: clash.courseId)?.shortName ?? "another class"
                    Text("This session overlaps with \(clashName) (\(clash.startTime)–\(clash.endTime)). Save it anyway?")
                } else {
                    Text("This session overlaps with an existing class. Save it anyway?")
                }
            }
        }
        .preferredColorScheme(theme.isDarkMode ? .dark : .light)
    }

    private static func nextDate(matchingWeekday dayName: String, from anchor: Date) -> Date {
        let map: [String: Int] = [
            "sunday": 1, "monday": 2, "tuesday": 3, "wednesday": 4,
            "thursday": 5, "friday": 6, "saturday": 7
        ]
        let targetWeekday = map[ClassSession.normalizeDay(dayName)] ?? 2
        let cal = Calendar.current
        let start = cal.startOfDay(for: anchor)
        let currentWeekday = cal.component(.weekday, from: start)
        let delta = (targetWeekday - currentWeekday + 7) % 7
        return cal.date(byAdding: .day, value: delta, to: start) ?? start
    }

    private func saveClass() {
        let activeSemesterId = store.activeSemester()?.id
        let courseId: String
        if !selectedCourseId.isEmpty, !isCreatingNewCourse {
            courseId = selectedCourseId
        } else {
            let newCourse = Course(
                name: newCourseName.trimmingCharacters(in: .whitespacesAndNewlines),
                shortName: newCourseCode.trimmingCharacters(in: .whitespacesAndNewlines),
                professor: newProfessor.trimmingCharacters(in: .whitespacesAndNewlines),
                room: room.trimmingCharacters(in: .whitespacesAndNewlines),
                colorHex: newColorHex,
                semesterId: activeSemesterId
            )
            store.addCourse(newCourse)
            courseId = newCourse.id
        }

        let trimmedRoom = room.trimmingCharacters(in: .whitespacesAndNewlines)
        let trimmedBlock = buildingBlock.trimmingCharacters(in: .whitespacesAndNewlines)
        let trimmedFloor = floor.trimmingCharacters(in: .whitespacesAndNewlines)
        let effectiveDay = (repeatMode == "once" || repeatMode == "monthly")
            ? ClassSession.dayName(for: extraDate)
            : selectedDay
        let extraDateStr: String? = usesSpecificDate
            ? ClassSession.dateString(for: extraDate)
            : nil

        if var existing = editingSession {
            existing.courseId = courseId
            existing.dayOfWeek = effectiveDay
            existing.startTime = formattedStartTime
            existing.endTime = formattedEndTime
            existing.room = trimmedRoom.isEmpty ? nil : trimmedRoom
            existing.buildingBlock = trimmedBlock.isEmpty ? nil : trimmedBlock
            existing.floor = trimmedFloor.isEmpty ? nil : trimmedFloor
            existing.isExtra = repeatMode == "once"
            existing.extraDate = extraDateStr
            existing.repeatMode = repeatMode
            store.updateClassSession(existing)
        } else {
            let newSession = ClassSession(
                courseId: courseId,
                dayOfWeek: effectiveDay,
                startTime: formattedStartTime,
                endTime: formattedEndTime,
                room: trimmedRoom.isEmpty ? nil : trimmedRoom,
                semesterId: store.course(for: courseId)?.semesterId ?? activeSemesterId,
                buildingBlock: trimmedBlock.isEmpty ? nil : trimmedBlock,
                floor: trimmedFloor.isEmpty ? nil : trimmedFloor,
                isExtra: repeatMode == "once",
                extraDate: extraDateStr,
                repeatMode: repeatMode
            )
            store.addClassSession(newSession)
        }
    }
}
