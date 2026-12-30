import SwiftUI
import UniformTypeIdentifiers

public struct CourseDetailView: View {
    public var course: Course
    @ObservedObject public var store = TimetableStore.shared
    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.dismiss) private var dismiss
    @Environment(\.openURL) private var openURL
    
    @State private var showingDeleteAlert: Bool = false
    @State private var sessionPendingDelete: ClassSession? = nil
    @State private var attachmentPendingDelete: CourseAttachment? = nil
    @State private var topicPendingDelete: SyllabusTopic? = nil
    @State private var showingEditCourse: Bool = false
    @State private var showingAddSession: Bool = false
    @State private var editingSession: ClassSession? = nil
    @State private var showingAddTask: Bool = false
    @State private var editingTask: TaskItem? = nil
    @State private var showingAddExam: Bool = false
    @State private var editingExam: ExamItem? = nil
    @State private var showingFileImporter: Bool = false
    @State private var attachmentError: String? = nil
    @State private var showingAddTopicSheet: Bool = false
    @State private var topicUnitDraft: String = "Unit 1"
    @State private var topicTitleDraft: String = ""
    @State private var topicExamIdDraft: String? = nil
    @State private var topicMinutesDraft: Int = 45
    @State private var studyPlanStatusMessage: String? = nil
    @State private var showingFlowAiFromCourse: Bool = false
    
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
        let activeGoal = min(100, max(60, targetGoal))
        let percentage = store.attendancePercentage(for: current.id)
        let breakdown = store.attendanceBreakdown(for: current.id)
        let forecast = store.bunkForecast(for: current.id, customTargetGoal: activeGoal)
        let courseSessions = store.classes.filter { $0.courseId == current.id }
        let courseTasks = store.tasks(for: current.id)
        let courseExams = store.exams(for: current.id)
        let courseAttachments = store.attachments(for: current.id)
        let syllabusTopics = store.syllabusTopics(for: current.id)
        let syllabusStats = store.syllabusCompletion(for: current.id)
        let accentTextColor = CFTheme.readableAccent(forHex: current.colorHex, in: colorScheme)
        
        NavigationStack {
            ScrollView(showsIndicators: false) {
                VStack(alignment: .leading, spacing: 20) {
                    heroSection(current: current, accentTextColor: accentTextColor)
                    
                    // 2. Attendance Status & Ring Gauge Card
                    attendanceSection(
                        current: current,
                        activeGoal: activeGoal,
                        percentage: percentage,
                        breakdown: breakdown,
                        forecast: forecast,
                        accentTextColor: accentTextColor
                    )
                    scheduleSection(
                        current: current,
                        courseSessions: courseSessions,
                        accentTextColor: accentTextColor
                    )
                    
                    assignmentsSection(courseTasks: courseTasks)
                    examsSection(courseExams: courseExams)
                    attachmentsSection(courseAttachments: courseAttachments, accentTextColor: accentTextColor)
                    
                    syllabusSection(
                        current: current,
                        courseExams: courseExams,
                        syllabusTopics: syllabusTopics,
                        syllabusStats: syllabusStats,
                        accentTextColor: accentTextColor
                    )

                    // 10. Delete Course Button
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
            .inlineNavigationTitle()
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
            .modifier(CourseDetailAlertsModifier(
                current: current,
                sessionPendingDelete: $sessionPendingDelete,
                attachmentPendingDelete: $attachmentPendingDelete,
                topicPendingDelete: $topicPendingDelete,
                showingDeleteAlert: $showingDeleteAlert,
                studyPlanStatusMessage: $studyPlanStatusMessage,
                store: store,
                onDismissCourse: { dismiss() }
            ))
            .modifier(CourseDetailSheetsModifier(
                current: current,
                courseExams: courseExams,
                showingEditCourse: $showingEditCourse,
                showingAddSession: $showingAddSession,
                editingSession: $editingSession,
                showingAddTask: $showingAddTask,
                editingTask: $editingTask,
                showingAddExam: $showingAddExam,
                editingExam: $editingExam,
                showingFileImporter: $showingFileImporter,
                showingFlowAiFromCourse: $showingFlowAiFromCourse,
                showingAddTopicSheet: $showingAddTopicSheet,
                topicUnitDraft: $topicUnitDraft,
                topicTitleDraft: $topicTitleDraft,
                topicExamIdDraft: $topicExamIdDraft,
                topicMinutesDraft: $topicMinutesDraft,
                studyPlanStatusMessage: $studyPlanStatusMessage,
                store: store,
                onImportAttachment: { importAttachmentResult($0, courseId: current.id) }
            ))
            .onChange(of: syllabusTopics.count) { _, _ in
                studyPlanStatusMessage = nil
            }
        }
    }

    private static let maxAttachmentBytes = 50 * 1024 * 1024

    private static func mailtoURL(for email: String) -> URL? {
        var components = URLComponents()
        components.scheme = "mailto"
        components.path = email
        return components.url
    }

    private func importAttachmentResult(_ result: Result<[URL], Error>, courseId: String) {
        switch result {
        case .success(let urls):
            guard let sourceURL = urls.first else { return }
            let maxBytes = Self.maxAttachmentBytes
            Task {
                let copyResult = await Task.detached(priority: .userInitiated) { () -> Result<CourseAttachment, Error> in
                    let accessed = sourceURL.startAccessingSecurityScopedResource()
                    defer {
                        if accessed { sourceURL.stopAccessingSecurityScopedResource() }
                    }
                    do {
                        let resourceValues = try? sourceURL.resourceValues(forKeys: [.fileSizeKey])
                        if let size = resourceValues?.fileSize, size > maxBytes {
                            return .failure(NSError(
                                domain: "ClassFlow.Attachment",
                                code: 1,
                                userInfo: [NSLocalizedDescriptionKey: "File exceeds the 50 MB attachment limit."]
                            ))
                        }
                        let attachmentsDir = TimetableDatabase.defaultStorageDirectory()
                            .appendingPathComponent("Attachments", isDirectory: true)
                        try FileManager.default.createDirectory(at: attachmentsDir, withIntermediateDirectories: true)

                        let rawName = sourceURL.lastPathComponent
                        let safeName = rawName.isEmpty ? "attachment" : rawName.replacingOccurrences(of: "/", with: "_")
                        let destURL = attachmentsDir.appendingPathComponent("\(UUID().uuidString)_\(safeName)")
                        try FileManager.default.copyItem(at: sourceURL, to: destURL)

                        let copiedAttrs = try? FileManager.default.attributesOfItem(atPath: destURL.path)
                        if let copiedSize = copiedAttrs?[.size] as? Int, copiedSize > maxBytes {
                            try? FileManager.default.removeItem(at: destURL)
                            return .failure(NSError(
                                domain: "ClassFlow.Attachment",
                                code: 1,
                                userInfo: [NSLocalizedDescriptionKey: "File exceeds the 50 MB attachment limit."]
                            ))
                        }

                        let ext = sourceURL.pathExtension.lowercased()
                        let fileType: String = ext == "pdf" ? "pdf" : (["png", "jpg", "jpeg", "heic", "webp"].contains(ext) ? "image" : "other")
                        let now = Date()
                        let attachment = CourseAttachment(
                            courseId: courseId,
                            fileName: safeName,
                            localPath: destURL.path,
                            fileType: fileType,
                            attachedDate: ClassSession.dateString(for: now),
                            attachedTime: ClassSession.format24Hour(
                                (Calendar.current.component(.hour, from: now) * 60) +
                                Calendar.current.component(.minute, from: now)
                            )
                        )
                        return .success(attachment)
                    } catch {
                        return .failure(error)
                    }
                }.value

                await MainActor.run {
                    switch copyResult {
                    case .success(let attachment):
                        store.addAttachment(attachment)
                        attachmentError = nil
                    case .failure(let error):
                        attachmentError = "Could not attach file: \(error.localizedDescription)"
                    }
                }
            }
        case .failure(let error):
            let nsErr = error as NSError
            if nsErr.domain == NSCocoaErrorDomain && nsErr.code == NSUserCancelledError { return }
            attachmentError = error.localizedDescription
        }
    }
    
    private static func telURL(for rawPhone: String) -> URL? {
        let digits = rawPhone.trimmingCharacters(in: .whitespacesAndNewlines)
            .filter { $0.isNumber || $0 == "+" }
        guard !digits.isEmpty else { return nil }
        return URL(string: "tel:\(digits)")
    }

    private func heroSection(current: Course, accentTextColor: Color) -> some View {
        let emailURL = current.professorEmail
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
            .flatMap { $0.isEmpty ? nil : Self.mailtoURL(for: $0) }
        let phoneURL = current.professorPhone.flatMap(Self.telURL(for:))
        let syllabusURL = current.syllabusUrl.flatMap(CFTheme.normalizedHTTPURL(_:))

        return VStack(alignment: .leading, spacing: 14) {
            HStack {
                Text(current.shortName)
                    .font(.system(size: 13, weight: .bold))
                    .foregroundColor(accentTextColor)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 5)
                    .background(Capsule().fill(current.color.opacity(0.22)))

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

            if emailURL != nil || phoneURL != nil || syllabusURL != nil {
                HStack(spacing: 8) {
                    if let emailURL {
                        Button { openURL(emailURL) } label: {
                            Label("Email", systemImage: "envelope.fill")
                                .font(.system(size: 12, weight: .semibold))
                                .padding(.horizontal, 10)
                                .padding(.vertical, 6)
                                .background(Capsule().fill(current.color.opacity(0.20)))
                                .foregroundColor(accentTextColor)
                        }
                        .buttonStyle(.plain)
                    }
                    if let phoneURL {
                        Button { openURL(phoneURL) } label: {
                            Label("Call", systemImage: "phone.fill")
                                .font(.system(size: 12, weight: .semibold))
                                .padding(.horizontal, 10)
                                .padding(.vertical, 6)
                                .background(Capsule().fill(Color.green.opacity(0.15)))
                                .foregroundColor(.green)
                        }
                        .buttonStyle(.plain)
                    }
                    if let syllabusURL {
                        Button { openURL(syllabusURL) } label: {
                            Label("Syllabus", systemImage: "link")
                                .font(.system(size: 12, weight: .semibold))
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
    }

    private func attendanceSection(
        current: Course,
        activeGoal: Int,
        percentage: Double,
        breakdown: (attended: Int, missed: Int, cancelled: Int, totalHeld: Int),
        forecast: (canBunk: Bool, count: Int, message: String),
        accentTextColor: Color
    ) -> some View {
        let onTarget = percentage >= Double(activeGoal)
        let statusColor: Color = breakdown.totalHeld == 0 ? .secondary : (onTarget ? .green : .red)
        return VStack(alignment: .leading, spacing: 16) {
            HStack {
                Text("Attendance Status")
                    .font(.system(size: 18, weight: .bold))
                    .foregroundColor(.primary)

                Spacer()

                Menu {
                    ForEach([60, 65, 70, 75, 80, 85, 90, 95, 100], id: \.self) { pct in
                        Button {
                            ThemeManager.shared.triggerHaptic()
                            updateGoal(pct)
                        } label: {
                            if activeGoal == pct {
                                Label("\(pct)%", systemImage: "checkmark")
                            } else {
                                Text("\(pct)%")
                            }
                        }
                    }
                } label: {
                    HStack(spacing: 4) {
                        Image(systemName: "target")
                            .font(.system(size: 11, weight: .semibold))
                        Text("Goal: \(activeGoal)%")
                            .font(.system(size: 12, weight: .semibold, design: .rounded))
                        Image(systemName: "chevron.up.chevron.down")
                            .font(.system(size: 9.5, weight: .semibold))
                    }
                    .foregroundColor(accentTextColor)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 5)
                    .background(Capsule().fill(current.color.opacity(0.18)))
                    .overlay(Capsule().strokeBorder(current.color.opacity(0.32), lineWidth: 0.75))
                }
                .accessibilityIdentifier("courseGoalBadge")
            }

            HStack(spacing: 18) {
                AttendanceRing(
                    percentage: percentage,
                    size: 78,
                    strokeWidth: 7,
                    accentColor: onTarget ? .green : .red
                )

                VStack(alignment: .leading, spacing: 8) {
                    Text(breakdown.totalHeld == 0 ? "No Classes Held" : (onTarget ? "On Target" : "Below \(activeGoal)% Goal"))
                        .font(.system(size: 20, weight: .bold, design: .rounded))
                        .foregroundColor(statusColor)

                    HStack(spacing: 12) {
                        statBlock(label: "Attended", value: "\(breakdown.attended)", color: .primary)
                        statBlock(label: "Missed", value: "\(breakdown.missed)", color: .red)
                        statBlock(label: "Held", value: "\(breakdown.totalHeld)", color: .secondary)
                    }
                }

                Spacer()
            }

            HStack(spacing: 12) {
                Image(systemName: forecast.canBunk ? "checkmark.seal.fill" : "exclamationmark.triangle.fill")
                    .font(.system(size: 22))
                    .foregroundColor(forecast.canBunk ? .green : .red)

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
    }

    private func statBlock(label: String, value: String, color: Color) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(label)
                .font(.system(size: 11))
                .foregroundColor(.secondary)
            Text(value)
                .font(.system(size: 14, weight: .bold))
                .foregroundColor(color)
        }
    }

    private func scheduleSection(
        current: Course,
        courseSessions: [ClassSession],
        accentTextColor: Color
    ) -> some View {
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
                        .foregroundColor(accentTextColor)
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
                                        .foregroundColor(accentTextColor)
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
                                    .font(.system(size: 14, weight: .medium))
                                    .foregroundColor(.red.opacity(0.85))
                                    .frame(width: 44, height: 44)
                                    .contentShape(Rectangle())
                            }
                            .buttonStyle(PlainButtonStyle())
                            .accessibilityLabel("Delete \(session.dayOfWeek.capitalized) session")
                        }
                        .padding(.vertical, 2)
                        .padding(.leading, 12)
                        .padding(.trailing, 2)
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
    }

    private func assignmentsSection(courseTasks: [TaskItem]) -> some View {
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
                            Button(action: {
                                ThemeManager.shared.triggerHaptic()
                                store.toggleTask(id: task.id)
                            }) {
                                Image(systemName: task.status == .completed ? "checkmark.circle.fill" : "circle")
                                    .contentTransition(.symbolEffect(.replace))
                                    .animation(.snappy(duration: 0.22), value: task.status == .completed)
                                    .font(.system(size: 18))
                                    .foregroundColor(task.status == .completed ? .green : .secondary)
                                    .frame(width: 44, height: 44)
                                    .contentShape(Rectangle())
                            }
                            .buttonStyle(.plain)
                            .accessibilityLabel(task.status == .completed ? "Mark \(task.title) pending" : "Mark \(task.title) completed")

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
                        .padding(.horizontal, 6)
                        .padding(.vertical, 2)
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
    }

    private func examsSection(courseExams: [ExamItem]) -> some View {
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
    }

    private func attachmentsSection(courseAttachments: [CourseAttachment], accentTextColor: Color) -> some View {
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
                        .foregroundColor(accentTextColor)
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
                        let fileExists = FileManager.default.fileExists(atPath: attachment.localPath)
                        HStack(spacing: 10) {
                            Image(systemName: attachment.fileType == "pdf" ? "doc.richtext.fill" : (attachment.fileType == "image" ? "photo.fill" : "doc.fill"))
                                .foregroundColor(fileExists ? accentTextColor : .orange)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(attachment.fileName)
                                    .font(.system(size: 13, weight: .semibold))
                                    .lineLimit(1)
                                HStack(spacing: 6) {
                                    if let date = attachment.attachedDate {
                                        Text(date)
                                            .font(.system(size: 11))
                                            .foregroundColor(.secondary)
                                    }
                                    if !fileExists {
                                        Label("Missing file", systemImage: "exclamationmark.triangle.fill")
                                            .font(.system(size: 10.5, weight: .semibold))
                                            .foregroundColor(.orange)
                                    }
                                }
                            }
                            Spacer()
                            if fileExists {
                                ShareLink(item: URL(fileURLWithPath: attachment.localPath)) {
                                    Image(systemName: "square.and.arrow.up")
                                        .font(.system(size: 14, weight: .semibold))
                                        .foregroundColor(.blue)
                                        .frame(width: 44, height: 44)
                                        .contentShape(Rectangle())
                                }
                                .accessibilityLabel("Share \(attachment.fileName)")
                            }
                            Button {
                                attachmentPendingDelete = attachment
                            } label: {
                                Image(systemName: "trash")
                                    .font(.system(size: 14, weight: .medium))
                                    .foregroundColor(.red.opacity(0.85))
                                    .frame(width: 44, height: 44)
                                    .contentShape(Rectangle())
                            }
                            .buttonStyle(.plain)
                            .accessibilityLabel("Delete \(attachment.fileName)")
                        }
                        .padding(.leading, 10)
                        .padding(.trailing, 2)
                        .padding(.vertical, 2)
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
    }

    private func syllabusSection(
        current: Course,
        courseExams: [ExamItem],
        syllabusTopics: [SyllabusTopic],
        syllabusStats: (completed: Int, total: Int, percentage: Double),
        accentTextColor: Color
    ) -> some View {
        let examMap = Dictionary(courseExams.map { ($0.id, $0) }, uniquingKeysWith: { first, _ in first })
        return VStack(alignment: .leading, spacing: 12) {
            HStack {
                HStack(spacing: 8) {
                    Text("Syllabus Checklist")
                        .font(.system(size: 18, weight: .bold))
                        .foregroundColor(.primary)
                    if syllabusStats.total > 0 {
                        Text("\(syllabusStats.completed)/\(syllabusStats.total) • \(Int(round(syllabusStats.percentage)))%")
                            .font(.system(size: 11, weight: .bold))
                            .foregroundColor(accentTextColor)
                            .padding(.horizontal, 8)
                            .padding(.vertical, 3)
                            .background(Capsule().fill(current.color.opacity(0.20)))
                    }
                }
                Spacer()
                Button {
                    topicUnitDraft = syllabusTopics.last?.unitTitle ?? "Unit 1"
                    topicTitleDraft = ""
                    topicExamIdDraft = courseExams.first?.id
                    topicMinutesDraft = 45
                    showingAddTopicSheet = true
                } label: {
                    Label("Add Topic", systemImage: "plus.circle.fill")
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundColor(accentTextColor)
                }
                .buttonStyle(.plain)
            }

            if syllabusStats.total > 0 {
                ProgressView(value: Double(syllabusStats.completed), total: Double(syllabusStats.total))
                    .tint(accentTextColor)
            }

            if syllabusTopics.isEmpty {
                Text("Add units and topics manually, or scan a syllabus PDF / photo inside Flow AI.")
                    .font(.system(size: 13))
                    .foregroundColor(.secondary)

                Button {
                    showingFlowAiFromCourse = true
                } label: {
                    Label("Scan Syllabus in Flow AI", systemImage: "sparkles")
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundColor(accentTextColor)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 10)
                        .background(RoundedRectangle(cornerRadius: 12).fill(current.color.opacity(0.18)))
                }
                .buttonStyle(.plain)
            } else {
                VStack(spacing: 8) {
                    ForEach(syllabusTopics) { topic in
                        syllabusTopicRow(topic: topic, courseExams: courseExams, examMap: examMap, accentTextColor: accentTextColor)
                    }
                }

                Button {
                    ThemeManager.shared.triggerHaptic()
                    let created = store.generateRevisionPlan(forCourseId: current.id)
                    if created.isEmpty {
                        studyPlanStatusMessage = syllabusTopics.allSatisfy(\.isCompleted)
                            ? "All topics are already marked complete."
                            : "No new study blocks could be placed (already scheduled or no free slots)."
                    } else {
                        let suffix = created.count == 1 ? "" : "s"
                        studyPlanStatusMessage = "Scheduled \(created.count) revision block\(suffix) into free timetable gaps."
                    }
                } label: {
                    Label("Generate Revision Schedule", systemImage: "sparkles")
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundColor(accentTextColor)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 11)
                        .background(RoundedRectangle(cornerRadius: 14).fill(current.color.opacity(0.20)))
                }
                .buttonStyle(.plain)

                if let studyPlanStatusMessage {
                    Text(studyPlanStatusMessage)
                        .font(.system(size: 12, weight: .medium))
                        .foregroundColor(.secondary)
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
    }

    private func syllabusTopicRow(
        topic: SyllabusTopic,
        courseExams: [ExamItem],
        examMap: [String: ExamItem],
        accentTextColor: Color
    ) -> some View {
        HStack(spacing: 6) {
            Button {
                ThemeManager.shared.triggerHaptic()
                studyPlanStatusMessage = nil
                store.toggleSyllabusTopic(id: topic.id)
            } label: {
                Image(systemName: topic.isCompleted ? "checkmark.circle.fill" : "circle")
                    .font(.system(size: 18))
                    .foregroundColor(topic.isCompleted ? .green : .secondary)
                    .frame(width: 44, height: 44)
                    .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel(topic.isCompleted ? "Mark \(topic.topicTitle) incomplete" : "Mark \(topic.topicTitle) complete")

            VStack(alignment: .leading, spacing: 3) {
                Text(topic.topicTitle)
                    .font(.system(size: 13.5, weight: .medium))
                    .strikethrough(topic.isCompleted)
                    .foregroundColor(topic.isCompleted ? .secondary : .primary)
                    .lineLimit(2)

                HStack(spacing: 6) {
                    Text("\(topic.unitTitle) • \(topic.estimatedMinutes)m")
                        .font(.system(size: 11, weight: .semibold))
                        .foregroundColor(accentTextColor)

                    if !courseExams.isEmpty {
                        Menu {
                            Button("No Linked Exam") {
                                studyPlanStatusMessage = nil
                                store.linkSyllabusTopic(id: topic.id, examId: nil)
                            }
                            ForEach(courseExams) { ex in
                                Button("\(ex.title) (\(ex.examDate))") {
                                    studyPlanStatusMessage = nil
                                    store.linkSyllabusTopic(id: topic.id, examId: ex.id)
                                }
                            }
                        } label: {
                            Label(
                                topic.linkedExamId.flatMap { examMap[$0]?.title } ?? "Link exam",
                                systemImage: "link"
                            )
                            .font(.system(size: 11, weight: .semibold))
                            .foregroundColor(.blue)
                            .padding(.horizontal, 6)
                            .padding(.vertical, 2)
                            .background(Capsule().fill(Color.blue.opacity(0.14)))
                        }
                    }
                }
            }

            Spacer(minLength: 4)

            Button {
                topicPendingDelete = topic
            } label: {
                Image(systemName: "trash")
                    .font(.system(size: 14, weight: .medium))
                    .foregroundColor(.red.opacity(0.85))
                    .frame(width: 44, height: 44)
                    .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Delete \(topic.topicTitle)")
        }
        .padding(.leading, 4)
        .padding(.trailing, 2)
        .padding(.vertical, 4)
        .background(RoundedRectangle(cornerRadius: 12).fill(CFTheme.elevatedPill(colorScheme)))
    }

    private func updateGoal(_ newGoal: Int) {
        var updated = liveCourse
        updated.minAttendanceRequirement = newGoal
        store.updateCourse(updated)
    }
}

private struct CourseDetailAlertsModifier: ViewModifier {
    let current: Course
    @Binding var sessionPendingDelete: ClassSession?
    @Binding var attachmentPendingDelete: CourseAttachment?
    @Binding var topicPendingDelete: SyllabusTopic?
    @Binding var showingDeleteAlert: Bool
    @Binding var studyPlanStatusMessage: String?
    @ObservedObject var store: TimetableStore
    let onDismissCourse: () -> Void

    func body(content: Content) -> some View {
        content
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
                Button("Cancel", role: .cancel) { sessionPendingDelete = nil }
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
                Button("Cancel", role: .cancel) { attachmentPendingDelete = nil }
            } message: {
                if let attachment = attachmentPendingDelete {
                    Text("Permanently remove \"\(attachment.fileName)\" from this course?")
                }
            }
            .deleteConfirmationAlert(
                item: $topicPendingDelete,
                title: { _ in "Delete Syllabus Topic?" },
                message: { topic in "Remove \"\(topic.topicTitle)\" (\(topic.unitTitle)) from the syllabus checklist?" },
                onDelete: { topic in
                    studyPlanStatusMessage = nil
                    store.deleteSyllabusTopic(id: topic.id)
                }
            )
            .alert("Delete Course?", isPresented: $showingDeleteAlert) {
                Button("Delete", role: .destructive) {
                    store.deleteCourse(id: current.id)
                    onDismissCourse()
                }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("This will permanently remove \(current.name) and all its scheduled sessions and attendance history.")
            }
    }
}

private struct CourseDetailSheetsModifier: ViewModifier {
    let current: Course
    let courseExams: [ExamItem]
    @Binding var showingEditCourse: Bool
    @Binding var showingAddSession: Bool
    @Binding var editingSession: ClassSession?
    @Binding var showingAddTask: Bool
    @Binding var editingTask: TaskItem?
    @Binding var showingAddExam: Bool
    @Binding var editingExam: ExamItem?
    @Binding var showingFileImporter: Bool
    @Binding var showingFlowAiFromCourse: Bool
    @Binding var showingAddTopicSheet: Bool
    @Binding var topicUnitDraft: String
    @Binding var topicTitleDraft: String
    @Binding var topicExamIdDraft: String?
    @Binding var topicMinutesDraft: Int
    @Binding var studyPlanStatusMessage: String?
    @ObservedObject var store: TimetableStore
    let onImportAttachment: (Result<[URL], Error>) -> Void

    func body(content: Content) -> some View {
        content
            .sheet(isPresented: $showingEditCourse) { AddCourseDialog(editingCourse: current) }
            .sheet(isPresented: $showingAddSession) { AddClassDialog(preselectedCourseId: current.id) }
            .sheet(item: $editingSession) { session in AddClassDialog(editingSession: session) }
            .sheet(isPresented: $showingAddTask) { AddTaskDialog(preselectedCourseId: current.id) }
            .sheet(item: $editingTask) { task in AddTaskDialog(editingTask: task) }
            .sheet(isPresented: $showingAddExam) { AddExamDialog(preselectedCourseId: current.id) }
            .sheet(item: $editingExam) { exam in AddExamDialog(editingExam: exam) }
            .fileImporter(
                isPresented: $showingFileImporter,
                allowedContentTypes: [.pdf, .image, .item],
                allowsMultipleSelection: false,
                onCompletion: onImportAttachment
            )
            .sheet(isPresented: $showingFlowAiFromCourse) { FlowAiView(initialCourseContext: current) }
            .sheet(isPresented: $showingAddTopicSheet) {
                AddSyllabusTopicSheet(
                    courseId: current.id,
                    courseExams: courseExams,
                    unitDraft: $topicUnitDraft,
                    titleDraft: $topicTitleDraft,
                    examIdDraft: $topicExamIdDraft,
                    minutesDraft: $topicMinutesDraft,
                    onSaved: {
                        studyPlanStatusMessage = nil
                        showingAddTopicSheet = false
                    },
                    onCancel: { showingAddTopicSheet = false },
                    store: store
                )
            }
    }
}

private struct AddSyllabusTopicSheet: View {
    let courseId: String
    let courseExams: [ExamItem]
    @Binding var unitDraft: String
    @Binding var titleDraft: String
    @Binding var examIdDraft: String?
    @Binding var minutesDraft: Int
    let onSaved: () -> Void
    let onCancel: () -> Void
    @ObservedObject var store: TimetableStore

    var body: some View {
        let cleanUnit = unitDraft.trimmingCharacters(in: .whitespacesAndNewlines)
        let cleanTitle = titleDraft.trimmingCharacters(in: .whitespacesAndNewlines)
        NavigationStack {
            Form {
                Section("Syllabus Topic") {
                    TextField("Unit (e.g. Unit 1: Graphs)", text: $unitDraft)
                    if cleanUnit.isEmpty {
                        Text("Enter a unit name.").font(.caption).foregroundColor(.red)
                    }
                    TextField("Topic title", text: $titleDraft)
                    if cleanTitle.isEmpty {
                        Text("Enter a topic title.").font(.caption).foregroundColor(.secondary)
                    }
                    Picker("Duration", selection: $minutesDraft) {
                        Text("30 mins").tag(30)
                        Text("45 mins").tag(45)
                        Text("60 mins").tag(60)
                    }
                }
                if !courseExams.isEmpty {
                    Section("Link Exam") {
                        Picker("Exam", selection: $examIdDraft) {
                            Text("None").tag(Optional<String>.none)
                            ForEach(courseExams) { exam in
                                Text("\(exam.title) (\(exam.examDate))").tag(Optional(exam.id))
                            }
                        }
                    }
                }
            }
            .navigationTitle("Add Topic")
            .inlineNavigationTitle()
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel", action: onCancel) }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        guard !cleanUnit.isEmpty, !cleanTitle.isEmpty else { return }
                        _ = store.saveSyllabusTopics(
                            courseId: courseId,
                            entries: [(cleanUnit, cleanTitle, minutesDraft)],
                            linkedExamId: examIdDraft
                        )
                        onSaved()
                    }
                    .disabled(cleanUnit.isEmpty || cleanTitle.isEmpty)
                }
            }
            .keyboardDismissToolbar()
        }
        .presentationDetents([.medium])
    }
}
