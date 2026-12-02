import SwiftUI
import UniformTypeIdentifiers

public struct CourseDetailView: View {
    public var course: Course
    @ObservedObject public var store = TimetableStore.shared
    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.dismiss) private var dismiss
    @Environment(\.openURL) private var openURL
    
    @State private var goalSliderValue: Double = 75
    @State private var isEditingGoal: Bool = false
    @State private var showingDeleteAlert: Bool = false
    @State private var sessionPendingDelete: ClassSession? = nil
    @State private var attachmentPendingDelete: CourseAttachment? = nil
    @State private var showingEditCourse: Bool = false
    @State private var showingAddSession: Bool = false
    @State private var editingSession: ClassSession? = nil
    @State private var showingAddTask: Bool = false
    @State private var editingTask: TaskItem? = nil
    @State private var showingAddExam: Bool = false
    @State private var editingExam: ExamItem? = nil
    @State private var showingFileImporter: Bool = false
    @State private var attachmentError: String? = nil
    
    public init(course: Course) {
        self.course = course
    }
    
    private var liveCourse: Course {
        store.course(for: course.id) ?? course
    }
    
    private var targetGoal: Int {
        liveCourse.minAttendanceRequirement ?? store.minAttendanceGoal
    }
    
    public var body: some View {
        let current = liveCourse
        let goal = targetGoal
        let activeGoal = isEditingGoal ? Int(round(goalSliderValue)) : goal
        let percentage = store.attendancePercentage(for: current.id)
        let breakdown = store.attendanceBreakdown(for: current.id)
        let forecast = store.bunkForecast(for: current.id, customTargetGoal: activeGoal)
        let courseSessions = store.classes.filter { $0.courseId == current.id }
        let courseTasks = store.tasks(for: current.id)
        let courseExams = store.exams(for: current.id)
        let courseAttachments = store.attachments(for: current.id)
        
        NavigationStack {
            ScrollView(showsIndicators: false) {
                VStack(alignment: .leading, spacing: 20) {
                    // 1. Course Hero Card
                    VStack(alignment: .leading, spacing: 14) {
                        HStack {
                            Text(current.shortName)
                                .font(.system(size: 13, weight: .bold))
                                .foregroundColor(current.color)
                                .padding(.horizontal, 10)
                                .padding(.vertical, 5)
                                .background(Capsule().fill(current.color.opacity(0.18)))
                            
                            Spacer()
                            
                            Text("\(current.credits) Credits")
                                .font(.system(size: 13, weight: .semibold))
                                .foregroundColor(.secondary)
                        }
                        
                        Text(current.name)
                            .font(.system(size: 24, weight: .bold))
                            .foregroundColor(.primary)
                        
                        HStack(spacing: 16) {
                            Label(current.professor.isEmpty ? "Instructor TBA" : current.professor, systemImage: "person.fill")
                                .font(.system(size: 13, weight: .medium))
                                .foregroundColor(.secondary)
                            
                            Label(current.room.isEmpty ? "Room TBA" : current.room, systemImage: "mappin.and.ellipse")
                                .font(.system(size: 13, weight: .medium))
                                .foregroundColor(.secondary)
                        }
                        
                        if let notes = current.notes, !notes.isEmpty {
                            Text(notes)
                                .font(.system(size: 13))
                                .foregroundColor(.secondary)
                                .padding(.top, 4)
                        }

                        if current.professorEmail?.isEmpty == false ||
                           current.professorPhone?.isEmpty == false ||
                           current.syllabusUrl?.isEmpty == false {
                            HStack(spacing: 8) {
                                if let email = current.professorEmail, !email.isEmpty,
                                   let url = URL(string: "mailto:\(email)") {
                                    Button {
                                        openURL(url)
                                    } label: {
                                        Label("Email", systemImage: "envelope.fill")
                                            .font(.system(size: 11.5, weight: .semibold))
                                            .padding(.horizontal, 10)
                                            .padding(.vertical, 6)
                                            .background(Capsule().fill(current.color.opacity(0.15)))
                                            .foregroundColor(current.color)
                                    }
                                    .buttonStyle(.plain)
                                }
                                if let phone = current.professorPhone, !phone.isEmpty,
                                   let url = URL(string: "tel:\(phone.filter { $0.isNumber || $0 == "+" })") {
                                    Button {
                                        openURL(url)
                                    } label: {
                                        Label("Call", systemImage: "phone.fill")
                                            .font(.system(size: 11.5, weight: .semibold))
                                            .padding(.horizontal, 10)
                                            .padding(.vertical, 6)
                                            .background(Capsule().fill(Color.green.opacity(0.15)))
                                            .foregroundColor(.green)
                                    }
                                    .buttonStyle(.plain)
                                }
                                if let rawSyllabus = current.syllabusUrl, !rawSyllabus.isEmpty,
                                   let url = URL(string: rawSyllabus.hasPrefix("http") ? rawSyllabus : "https://\(rawSyllabus)") {
                                    Button {
                                        openURL(url)
                                    } label: {
                                        Label("Syllabus", systemImage: "link")
                                            .font(.system(size: 11.5, weight: .semibold))
                                            .padding(.horizontal, 10)
                                            .padding(.vertical, 6)
                                            .background(Capsule().fill(Color.blue.opacity(0.15)))
                                            .foregroundColor(.blue)
                                    }
                                    .buttonStyle(.plain)
                                }
                                Spacer()
                            }
                            .padding(.top, 2)
                        }
                    }
                    .padding(18)
                    .background(
                        RoundedRectangle(cornerRadius: 22, style: .continuous)
                            .fill(CFTheme.groupedCardFill(colorScheme))
                            .overlay(
                                RoundedRectangle(cornerRadius: 22, style: .continuous)
                                    .strokeBorder(CFTheme.cardBorder(colorScheme), lineWidth: 0.8)
                            )
                    )
                    
                    // 2. Attendance Status & Ring Gauge Card
                    VStack(alignment: .leading, spacing: 16) {
                        HStack {
                            Text("Attendance Status")
                                .font(.system(size: 18, weight: .bold))
                                .foregroundColor(.primary)
                            
                            Spacer()
                            
                            Label("Goal: \(activeGoal)%", systemImage: "target")
                                .font(.system(size: 12, weight: .semibold, design: .rounded))
                                .foregroundColor(current.color)
                                .padding(.horizontal, 10)
                                .padding(.vertical, 5)
                                .background(Capsule().fill(current.color.opacity(0.15)))
                                .accessibilityIdentifier("courseGoalBadge")
                        }
                        
                        HStack(spacing: 18) {
                            AttendanceRing(
                                percentage: percentage,
                                size: 76,
                                strokeWidth: 7,
                                accentColor: percentage >= Double(activeGoal) ? Color.green : Color.red
                            )
                            
                            VStack(alignment: .leading, spacing: 6) {
                                Text("\(Int(round(percentage)))%")
                                    .font(.system(size: 28, weight: .heavy, design: .rounded))
                                    .foregroundColor(percentage >= Double(activeGoal) ? Color.green : Color.red)
                                
                                HStack(spacing: 12) {
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text("Attended")
                                            .font(.system(size: 11))
                                            .foregroundColor(.secondary)
                                        Text("\(breakdown.attended)")
                                            .font(.system(size: 14, weight: .bold))
                                            .foregroundColor(.primary)
                                    }
                                    
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text("Missed")
                                            .font(.system(size: 11))
                                            .foregroundColor(.secondary)
                                        Text("\(breakdown.missed)")
                                            .font(.system(size: 14, weight: .bold))
                                            .foregroundColor(.red)
                                    }
                                    
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text("Held")
                                            .font(.system(size: 11))
                                            .foregroundColor(.secondary)
                                        Text("\(breakdown.totalHeld)")
                                            .font(.system(size: 14, weight: .bold))
                                            .foregroundColor(.secondary)
                                    }
                                }
                            }
                            
                            Spacer()
                        }

                        // Interactive Goal Slider Card
                        VStack(alignment: .leading, spacing: 8) {
                            HStack(spacing: 8) {
                                Label("Target Goal", systemImage: "slider.horizontal.3")
                                    .font(.system(size: 12, weight: .semibold))
                                    .foregroundColor(.secondary)

                                Spacer()

                                HStack(spacing: 6) {
                                    ForEach([75, 80, 85], id: \.self) { preset in
                                        Button {
                                            ThemeManager.shared.triggerHaptic()
                                            goalSliderValue = Double(preset)
                                            updateGoal(preset)
                                        } label: {
                                            Text("\(preset)%")
                                                .font(.system(size: 11, weight: .bold, design: .rounded))
                                                .foregroundColor(activeGoal == preset ? .white : .secondary)
                                                .padding(.horizontal, 8)
                                                .padding(.vertical, 3.5)
                                                .background(
                                                    Capsule().fill(
                                                        activeGoal == preset
                                                            ? current.color
                                                            : CFTheme.cardBorder(colorScheme).opacity(0.45)
                                                    )
                                                )
                                        }
                                        .buttonStyle(.plain)
                                        .accessibilityIdentifier("goalPreset_\(preset)")
                                    }
                                }
                            }

                            HStack(spacing: 10) {
                                Text("50%")
                                    .font(.system(size: 11, weight: .medium, design: .monospaced))
                                    .foregroundColor(.secondary)

                                Slider(
                                    value: Binding(
                                        get: { goalSliderValue },
                                        set: { newVal in
                                            goalSliderValue = Double(min(95, max(50, Int(round(newVal)))))
                                        }
                                    ),
                                    in: 50...95,
                                    step: 1,
                                    onEditingChanged: { editing in
                                        isEditingGoal = editing
                                        if !editing {
                                            ThemeManager.shared.triggerHaptic()
                                            updateGoal(Int(round(goalSliderValue)))
                                        }
                                    }
                                )
                                .tint(current.color)
                                .accessibilityIdentifier("courseGoalSlider")
                                .accessibilityValue("\(activeGoal) percent")

                                Text("95%")
                                    .font(.system(size: 11, weight: .medium, design: .monospaced))
                                    .foregroundColor(.secondary)
                            }
                        }
                        .padding(12)
                        .background(
                            RoundedRectangle(cornerRadius: 14, style: .continuous)
                                .fill(CFTheme.elevatedPill(colorScheme))
                        )
                        
                        Divider()
                        
                        // Bunk Calculator Advice Banner
                        HStack(spacing: 12) {
                            Image(systemName: forecast.canBunk ? "checkmark.seal.fill" : "exclamationmark.triangle.fill")
                                .font(.system(size: 22))
                                .foregroundColor(forecast.canBunk ? Color.green : Color.red)
                            
                            Text(forecast.message)
                                .font(.system(size: 13, weight: .medium))
                                .foregroundColor(.primary)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                        .padding(12)
                        .background(
                            RoundedRectangle(cornerRadius: 14, style: .continuous)
                                .fill((forecast.canBunk ? Color.green : Color.red).opacity(0.12))
                        )
                    }
                    .padding(18)
                    .background(
                        RoundedRectangle(cornerRadius: 22, style: .continuous)
                            .fill(CFTheme.groupedCardFill(colorScheme))
                            .overlay(
                                RoundedRectangle(cornerRadius: 22, style: .continuous)
                                    .strokeBorder(CFTheme.cardBorder(colorScheme), lineWidth: 0.8)
                            )
                    )
                    
                    // 3. Weekly Schedule
                    VStack(alignment: .leading, spacing: 12) {
                        HStack {
                            Text("Weekly Schedule")
                                .font(.system(size: 18, weight: .bold))
                                .foregroundColor(.primary)
                            Spacer()
                            Button {
                                showingAddSession = true
                            } label: {
                                Label("Add Session", systemImage: "plus.circle.fill")
                                    .font(.system(size: 13, weight: .semibold))
                                    .foregroundColor(current.color)
                            }
                            .buttonStyle(.plain)
                        }
                        
                        if courseSessions.isEmpty {
                            Text("No recurring sessions added yet.")
                                .font(.system(size: 13))
                                .foregroundColor(.secondary)
                        } else {
                            VStack(spacing: 8) {
                                ForEach(courseSessions) { session in
                                    HStack {
                                        Button {
                                            editingSession = session
                                        } label: {
                                            HStack {
                                                Text(session.dayOfWeek.capitalized)
                                                    .font(.system(size: 14, weight: .bold))
                                                    .foregroundColor(current.color)
                                                    .frame(width: 90, alignment: .leading)
                                                
                                                Text("\(session.startTime) - \(session.endTime)")
                                                    .font(.system(size: 13, weight: .medium))
                                                    .foregroundColor(.primary)
                                                
                                                Spacer()
                                                
                                                Text(session.room ?? current.room)
                                                    .font(.system(size: 12))
                                                    .foregroundColor(.secondary)
                                            }
                                        }
                                        .buttonStyle(.plain)
                                        
                                        Button(action: {
                                            sessionPendingDelete = session
                                        }) {
                                            Image(systemName: "trash")
                                                .font(.system(size: 12))
                                                .foregroundColor(.red.opacity(0.8))
                                                .padding(.leading, 6)
                                        }
                                        .buttonStyle(PlainButtonStyle())
                                        .accessibilityLabel("Delete \(session.dayOfWeek.capitalized) session")
                                    }
                                    .padding(.vertical, 8)
                                    .padding(.horizontal, 12)
                                    .background(
                                        RoundedRectangle(cornerRadius: 12, style: .continuous)
                                            .fill(CFTheme.elevatedPill(colorScheme))
                                    )
                                }
                            }
                        }
                    }
                    .padding(18)
                    .background(
                        RoundedRectangle(cornerRadius: 22, style: .continuous)
                            .fill(CFTheme.groupedCardFill(colorScheme))
                            .overlay(
                                RoundedRectangle(cornerRadius: 22, style: .continuous)
                                    .strokeBorder(CFTheme.cardBorder(colorScheme), lineWidth: 0.8)
                            )
                    )
                    
                    // 4. Associated Tasks & Assignments
                    VStack(alignment: .leading, spacing: 12) {
                        HStack {
                            Text("Assignments & Tasks")
                                .font(.system(size: 18, weight: .bold))
                                .foregroundColor(.primary)
                            Spacer()
                            Button {
                                showingAddTask = true
                            } label: {
                                Label("Add Task", systemImage: "plus.circle.fill")
                                    .font(.system(size: 13, weight: .semibold))
                                    .foregroundColor(.orange)
                            }
                            .buttonStyle(.plain)
                        }

                        if courseTasks.isEmpty {
                            Text("No tasks linked to this course yet.")
                                .font(.system(size: 13))
                                .foregroundColor(.secondary)
                        } else {
                            VStack(spacing: 8) {
                                ForEach(courseTasks) { task in
                                    HStack {
                                        Button(action: { store.toggleTask(id: task.id) }) {
                                            Image(systemName: task.status == .completed ? "checkmark.circle.fill" : "circle")
                                                .contentTransition(.symbolEffect(.replace))
                                                .animation(.snappy(duration: 0.22), value: task.status == .completed)
                                                .font(.system(size: 18))
                                                .foregroundColor(task.status == .completed ? .green : .secondary)
                                        }
                                        .buttonStyle(.plain)

                                        Button {
                                            editingTask = task
                                        } label: {
                                            HStack {
                                                Text(task.title)
                                                    .font(.system(size: 13, weight: .medium))
                                                    .strikethrough(task.status == .completed)
                                                    .foregroundColor(task.status == .completed ? .secondary : .primary)
                                                    .lineLimit(1)
                                                Spacer()
                                                if let due = task.dueDate {
                                                    Text(task.dueTime.map { "\(due) • \($0)" } ?? due)
                                                        .font(.system(size: 11))
                                                        .foregroundColor(task.isOverdue ? .red : .secondary)
                                                }
                                            }
                                        }
                                        .buttonStyle(.plain)
                                    }
                                    .padding(10)
                                    .background(RoundedRectangle(cornerRadius: 12).fill(CFTheme.elevatedPill(colorScheme)))
                                }
                            }
                        }
                    }
                    .padding(18)
                    .background(
                        RoundedRectangle(cornerRadius: 22, style: .continuous)
                            .fill(CFTheme.groupedCardFill(colorScheme))
                            .overlay(
                                RoundedRectangle(cornerRadius: 22, style: .continuous)
                                    .strokeBorder(CFTheme.cardBorder(colorScheme), lineWidth: 0.8)
                            )
                    )
                    
                    // 7. Associated Exams
                    VStack(alignment: .leading, spacing: 12) {
                        HStack {
                            Text("Upcoming Exams")
                                .font(.system(size: 18, weight: .bold))
                                .foregroundColor(.primary)
                            Spacer()
                            Button {
                                showingAddExam = true
                            } label: {
                                Label("Add Exam", systemImage: "plus.circle.fill")
                                    .font(.system(size: 13, weight: .semibold))
                                    .foregroundColor(.pink)
                            }
                            .buttonStyle(.plain)
                        }

                        if courseExams.isEmpty {
                            Text("No exams scheduled for this course.")
                                .font(.system(size: 13))
                                .foregroundColor(.secondary)
                        } else {
                            VStack(spacing: 8) {
                                ForEach(courseExams) { exam in
                                    Button {
                                        editingExam = exam
                                    } label: {
                                        HStack {
                                            VStack(alignment: .leading, spacing: 2) {
                                                Text(exam.title)
                                                    .font(.system(size: 14, weight: .semibold))
                                                    .strikethrough(exam.isCompleted)
                                                    .foregroundColor(.primary)
                                                Text("\(exam.examDate) • \(exam.examTime)")
                                                    .font(.system(size: 12))
                                                    .foregroundColor(.secondary)
                                            }
                                            Spacer()
                                            Text(exam.examType)
                                                .font(.system(size: 11, weight: .bold))
                                                .foregroundColor(.pink)
                                        }
                                        .padding(10)
                                        .background(RoundedRectangle(cornerRadius: 12).fill(CFTheme.elevatedPill(colorScheme)))
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                        }
                    }
                    .padding(18)
                    .background(
                        RoundedRectangle(cornerRadius: 22, style: .continuous)
                            .fill(CFTheme.groupedCardFill(colorScheme))
                            .overlay(
                                RoundedRectangle(cornerRadius: 22, style: .continuous)
                                    .strokeBorder(CFTheme.cardBorder(colorScheme), lineWidth: 0.8)
                            )
                    )

                    // 8. Course Attachments (PDFs, Images, Notes)
                    VStack(alignment: .leading, spacing: 12) {
                        HStack {
                            Text("Files & Attachments")
                                .font(.system(size: 18, weight: .bold))
                                .foregroundColor(.primary)
                            Spacer()
                            Button {
                                showingFileImporter = true
                            } label: {
                                Label("Attach File", systemImage: "paperclip.circle.fill")
                                    .font(.system(size: 13, weight: .semibold))
                                    .foregroundColor(current.color)
                            }
                            .buttonStyle(.plain)
                        }

                        if let attachmentError {
                            Text(attachmentError)
                                .font(.system(size: 12))
                                .foregroundColor(.red)
                        }

                        if courseAttachments.isEmpty {
                            Text("Attach syllabi, handouts, or past question papers.")
                                .font(.system(size: 13))
                                .foregroundColor(.secondary)
                        } else {
                            VStack(spacing: 8) {
                                ForEach(courseAttachments) { attachment in
                                    HStack(spacing: 10) {
                                        Image(systemName: attachment.fileType == "pdf" ? "doc.richtext.fill" : (attachment.fileType == "image" ? "photo.fill" : "doc.fill"))
                                            .foregroundColor(current.color)
                                        VStack(alignment: .leading, spacing: 2) {
                                            Text(attachment.fileName)
                                                .font(.system(size: 13, weight: .semibold))
                                                .lineLimit(1)
                                            if let date = attachment.attachedDate {
                                                Text(date)
                                                    .font(.system(size: 11))
                                                    .foregroundColor(.secondary)
                                            }
                                        }
                                        Spacer()
                                        if FileManager.default.fileExists(atPath: attachment.localPath) {
                                            ShareLink(item: URL(fileURLWithPath: attachment.localPath)) {
                                                Image(systemName: "square.and.arrow.up")
                                                    .font(.system(size: 13, weight: .semibold))
                                                    .foregroundColor(.blue)
                                            }
                                        }
                                        Button {
                                            attachmentPendingDelete = attachment
                                        } label: {
                                            Image(systemName: "trash")
                                                .font(.system(size: 12))
                                                .foregroundColor(.red.opacity(0.85))
                                        }
                                        .buttonStyle(.plain)
                                        .accessibilityLabel("Delete \(attachment.fileName)")
                                    }
                                    .padding(10)
                                    .background(RoundedRectangle(cornerRadius: 12).fill(CFTheme.elevatedPill(colorScheme)))
                                }
                            }
                        }
                    }
                    .padding(18)
                    .background(
                        RoundedRectangle(cornerRadius: 22, style: .continuous)
                            .fill(CFTheme.groupedCardFill(colorScheme))
                            .overlay(
                                RoundedRectangle(cornerRadius: 22, style: .continuous)
                                    .strokeBorder(CFTheme.cardBorder(colorScheme), lineWidth: 0.8)
                            )
                    )
                    
                    // 9. Delete Course Button
                    Button(action: { showingDeleteAlert = true }) {
                        HStack {
                            Spacer()
                            Image(systemName: "trash")
                            Text("Delete Course")
                            Spacer()
                        }
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundColor(.red)
                        .padding(.vertical, 14)
                        .background(
                            RoundedRectangle(cornerRadius: 16, style: .continuous)
                                .fill(Color.red.opacity(0.12))
                        )
                    }
                    .padding(.top, 10)
                    .padding(.bottom, 30)
                }
                .padding(.horizontal, 16)
                .padding(.top, 10)
            }
            .background(CFTheme.screenBackground(colorScheme).ignoresSafeArea())
            .navigationTitle(current.shortName)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Close") { dismiss() }
                }
                ToolbarItem(placement: .primaryAction) {
                    Button("Edit") {
                        showingEditCourse = true
                    }
                }
            }
            .onAppear {
                goalSliderValue = Double(targetGoal)
            }
            .onChange(of: targetGoal) { _, newGoal in
                if !isEditingGoal {
                    goalSliderValue = Double(newGoal)
                }
            }
            .alert("Delete Class Session?", isPresented: Binding(
                get: { sessionPendingDelete != nil },
                set: { if !$0 { sessionPendingDelete = nil } }
            )) {
                Button("Delete", role: .destructive) {
                    if let session = sessionPendingDelete {
                        store.deleteClassSession(id: session.id)
                        sessionPendingDelete = nil
                    }
                }
                Button("Cancel", role: .cancel) {
                    sessionPendingDelete = nil
                }
            } message: {
                if let session = sessionPendingDelete {
                    Text("Remove \(session.dayOfWeek.capitalized) (\(session.startTime)–\(session.endTime)) from the weekly schedule?")
                }
            }
            .alert("Delete Attachment?", isPresented: Binding(
                get: { attachmentPendingDelete != nil },
                set: { if !$0 { attachmentPendingDelete = nil } }
            )) {
                Button("Delete", role: .destructive) {
                    if let attachment = attachmentPendingDelete {
                        store.deleteAttachment(id: attachment.id)
                        attachmentPendingDelete = nil
                    }
                }
                Button("Cancel", role: .cancel) {
                    attachmentPendingDelete = nil
                }
            } message: {
                if let attachment = attachmentPendingDelete {
                    Text("Permanently remove \"\(attachment.fileName)\" from this course?")
                }
            }
            .alert("Delete Course?", isPresented: $showingDeleteAlert) {
                Button("Delete", role: .destructive) {
                    store.deleteCourse(id: current.id)
                    dismiss()
                }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("This will permanently remove \(current.name) and all its scheduled sessions and attendance history.")
            }
            .sheet(isPresented: $showingEditCourse) {
                AddCourseDialog(editingCourse: current)
            }
            .sheet(isPresented: $showingAddSession) {
                AddClassDialog(preselectedCourseId: current.id)
            }
            .sheet(item: $editingSession) { session in
                AddClassDialog(editingSession: session)
            }
            .sheet(isPresented: $showingAddTask) {
                AddTaskDialog(preselectedCourseId: current.id)
            }
            .sheet(item: $editingTask) { task in
                AddTaskDialog(editingTask: task)
            }
            .sheet(isPresented: $showingAddExam) {
                AddExamDialog(preselectedCourseId: current.id)
            }
            .sheet(item: $editingExam) { exam in
                AddExamDialog(editingExam: exam)
            }
            .fileImporter(
                isPresented: $showingFileImporter,
                allowedContentTypes: [.pdf, .image, .item],
                allowsMultipleSelection: false
            ) { result in
                importAttachmentResult(result, courseId: current.id)
            }
        }
    }

    private func importAttachmentResult(_ result: Result<[URL], Error>, courseId: String) {
        switch result {
        case .success(let urls):
            guard let sourceURL = urls.first else { return }
            let accessed = sourceURL.startAccessingSecurityScopedResource()
            defer {
                if accessed { sourceURL.stopAccessingSecurityScopedResource() }
            }
            let attachmentsDir = TimetableDatabase.defaultStorageDirectory()
                .appendingPathComponent("Attachments", isDirectory: true)
            try? FileManager.default.createDirectory(at: attachmentsDir, withIntermediateDirectories: true)
            let destURL = attachmentsDir.appendingPathComponent("\(UUID().uuidString)_\(sourceURL.lastPathComponent)")
            do {
                try FileManager.default.copyItem(at: sourceURL, to: destURL)
                let ext = sourceURL.pathExtension.lowercased()
                let fileType: String = ext == "pdf" ? "pdf" : (["png", "jpg", "jpeg", "heic", "webp"].contains(ext) ? "image" : "other")
                let attachment = CourseAttachment(
                    courseId: courseId,
                    fileName: sourceURL.lastPathComponent,
                    localPath: destURL.path,
                    fileType: fileType,
                    attachedDate: ClassSession.dateString(for: Date()),
                    attachedTime: ClassSession.format24Hour(
                        (Calendar.current.component(.hour, from: Date()) * 60) +
                        Calendar.current.component(.minute, from: Date())
                    )
                )
                store.addAttachment(attachment)
                attachmentError = nil
            } catch {
                attachmentError = "Could not attach file: \(error.localizedDescription)"
            }
        case .failure(let error):
            attachmentError = error.localizedDescription
        }
    }
    
    private func updateGoal(_ newGoal: Int) {
        var updated = liveCourse
        updated.minAttendanceRequirement = newGoal
        store.updateCourse(updated)
    }
}
