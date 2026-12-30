import SwiftUI

extension CourseDetailView {
    private static func telURL(for rawPhone: String) -> URL? {
        let digits = rawPhone.trimmingCharacters(in: .whitespacesAndNewlines)
            .filter { $0.isNumber || $0 == "+" }
        guard !digits.isEmpty else { return nil }
        return URL(string: "tel:\(digits)")
    }

    func heroSection(current: Course, accentTextColor: Color) -> some View {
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

    func attendanceSection(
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

    func statBlock(label: String, value: String, color: Color) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(label)
                .font(.system(size: 11))
                .foregroundColor(.secondary)
            Text(value)
                .font(.system(size: 14, weight: .bold))
                .foregroundColor(color)
        }
    }

    func scheduleSection(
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

    func assignmentsSection(courseTasks: [TaskItem]) -> some View {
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

    func examsSection(courseExams: [ExamItem]) -> some View {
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

    func attachmentsSection(courseAttachments: [CourseAttachment], accentTextColor: Color) -> some View {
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

    func syllabusSection(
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

    func syllabusTopicRow(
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
}
