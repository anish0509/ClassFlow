import SwiftUI

// MARK: - Shared Option 1 Split-Timeline Helpers

private let uniformCardMinHeight: CGFloat = 98

private struct TimelineSplitTimeColumn: View {
    let primaryText: String
    let secondaryText: String?
    let captionText: String?
    var primaryColor: Color = .primary
    var captionColor: Color = .secondary.opacity(0.7)

    var body: some View {
        VStack(alignment: .trailing, spacing: 1.5) {
            Text(primaryText)
                .font(.system(size: 13.5, weight: .bold, design: .rounded))
                .monospacedDigit()
                .foregroundColor(primaryColor)
                .lineLimit(1)

            if let secondaryText, !secondaryText.isEmpty {
                Text(secondaryText)
                    .font(.system(size: 11, weight: .medium, design: .rounded))
                    .monospacedDigit()
                    .foregroundColor(.secondary)
                    .lineLimit(1)
            }

            if let captionText, !captionText.isEmpty {
                Text(captionText)
                    .font(.system(size: 9.5, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundColor(captionColor)
                    .lineLimit(1)
                    .minimumScaleFactor(0.85)
                    .padding(.top, 1.5)
            }
        }
        .frame(width: 48, alignment: .trailing)
        .padding(.leading, 16)
        .padding(.vertical, 9)
    }
}

private struct TimelineAccentStripe: View {
    let color: Color

    var body: some View {
        RoundedRectangle(cornerRadius: 2.5, style: .continuous)
            .fill(
                LinearGradient(
                    colors: [color, color.opacity(0.68)],
                    startPoint: .top,
                    endPoint: .bottom
                )
            )
            .frame(width: 4)
            .padding(.vertical, 14)
            .padding(.leading, 72)
            .shadow(color: color.opacity(0.35), radius: 4, x: 0, y: 0)
    }
}

private struct TimelineActionPillLabel: View {
    let icon: String
    let title: String
    let tint: Color

    var body: some View {
        HStack(spacing: 4) {
            Image(systemName: icon)
                .font(.system(size: 11, weight: .bold))
            Text(title)
                .font(.system(size: 11.5, weight: .semibold))
            Image(systemName: "chevron.down")
                .font(.system(size: 9, weight: .bold))
                .opacity(0.75)
        }
        .padding(.horizontal, 9)
        .padding(.vertical, 4)
        .background(
            Capsule(style: .continuous)
                .fill(tint.opacity(0.14))
                .overlay(
                    Capsule(style: .continuous)
                        .strokeBorder(tint.opacity(0.32), lineWidth: 0.7)
                )
        )
        .foregroundColor(tint)
        .fixedSize()
    }
}

// MARK: - Class Session Timeline Card

public struct ClassSessionGlassCard: View {
    public var session: ClassSession
    public var course: Course?
    public var isNow: Bool
    public var statusBadge: String?
    public var currentStatus: AttendanceStatus?
    public var isShifted: Bool
    public var isShiftedAway: Bool
    public var shiftedNote: String?
    public var isHoliday: Bool
    public var onSelectCourse: (() -> Void)?
    public var onSelectStatus: ((AttendanceStatus) -> Void)?
    public var onShift: (() -> Void)?
    public var onRestoreShift: (() -> Void)?
    public var onClearAttendance: (() -> Void)?
    
    public init(
        session: ClassSession,
        course: Course?,
        isNow: Bool = false,
        statusBadge: String? = nil,
        currentStatus: AttendanceStatus? = nil,
        isShifted: Bool = false,
        isShiftedAway: Bool = false,
        shiftedNote: String? = nil,
        isHoliday: Bool = false,
        onSelectCourse: (() -> Void)? = nil,
        onSelectStatus: ((AttendanceStatus) -> Void)? = nil,
        onShift: (() -> Void)? = nil,
        onRestoreShift: (() -> Void)? = nil,
        onClearAttendance: (() -> Void)? = nil
    ) {
        self.session = session
        self.course = course
        self.isNow = isNow
        self.statusBadge = statusBadge
        self.currentStatus = currentStatus
        self.isShifted = isShifted
        self.isShiftedAway = isShiftedAway
        self.shiftedNote = shiftedNote
        self.isHoliday = isHoliday
        self.onSelectCourse = onSelectCourse
        self.onSelectStatus = onSelectStatus
        self.onShift = onShift
        self.onRestoreShift = onRestoreShift
        self.onClearAttendance = onClearAttendance
    }
    
    private var stripeColor: Color {
        if isHoliday { return .green }
        if isShifted || isShiftedAway { return Color(red: 0.75, green: 0.35, blue: 0.95) }
        return course?.color ?? .blue
    }
    
    private var headerMenuTitle: String {
        let code: String
        if let short = course?.shortName, !short.isEmpty {
            code = short
        } else {
            code = course?.name ?? "Class"
        }
        return "\(code) • \(session.startTime)–\(session.endTime)"
    }

    private var durationLabel: String? {
        if isNow && currentStatus == nil && !isHoliday {
            return "LIVE"
        }
        let mins = session.endMinutes - session.startMinutes
        guard mins > 0 else { return nil }
        if mins >= 60 {
            let h = mins / 60
            let rem = mins % 60
            return rem == 0 ? "\(h)h" : "\(h)h \(rem)m"
        }
        return "\(mins)m"
    }

    private var metaLine: String? {
        var parts: [String] = []
        if let code = course?.shortName, !code.isEmpty {
            parts.append(code)
        }
        if let room = session.room ?? course?.room, !room.isEmpty {
            parts.append(room)
        }
        return parts.isEmpty ? nil : parts.joined(separator: " • ")
    }
    
    public var body: some View {
        cardSurface
    }

    private var cardSurface: some View {
        let isLiveUnmarked = isNow && currentStatus == nil && !isHoliday

        return HStack(alignment: .top, spacing: 0) {
            TimelineSplitTimeColumn(
                primaryText: session.startTime,
                secondaryText: session.endTime,
                captionText: durationLabel,
                primaryColor: isLiveUnmarked ? .mint : .primary,
                captionColor: isLiveUnmarked ? .mint : .secondary.opacity(0.65)
            )

            VStack(alignment: .leading, spacing: 2) {
                HStack(alignment: .center, spacing: 8) {
                    HStack(spacing: 6) {
                        if let metaLine {
                            Text(metaLine)
                                .font(.system(size: 11, weight: .bold, design: .rounded))
                                .foregroundColor(stripeColor)
                                .lineLimit(1)
                        }

                        if isLiveUnmarked {
                            HStack(spacing: 3.5) {
                                Circle()
                                    .fill(Color.mint)
                                    .frame(width: 5.5, height: 5.5)
                                Text("LIVE")
                                    .font(.system(size: 9.5, weight: .heavy, design: .rounded))
                                    .foregroundColor(.mint)
                            }
                            .padding(.horizontal, 6)
                            .padding(.vertical, 1.5)
                            .background(Capsule().fill(Color.mint.opacity(0.14)))
                        }
                    }

                    Spacer(minLength: 6)

                    if isHoliday {
                        Label("HOLIDAY", systemImage: "sun.max.fill")
                            .font(.system(size: 10, weight: .bold, design: .rounded))
                            .foregroundColor(.green)
                            .padding(.horizontal, 8)
                            .padding(.vertical, 3)
                            .background(Capsule().fill(Color.green.opacity(0.16)))
                    } else if onSelectStatus != nil || onShift != nil {
                        AttendanceStatusMenuButton(
                            currentStatus: isShiftedAway ? .shifted : currentStatus,
                            isShifted: isShifted || isShiftedAway,
                            isHoliday: isHoliday,
                            headerTitle: headerMenuTitle,
                            unmarkedTitle: "Mark",
                            onSelectStatus: onSelectStatus,
                            onShift: onShift,
                            onRestoreShift: onRestoreShift,
                            onClearAttendance: onClearAttendance,
                            onSelectCourse: onSelectCourse
                        )
                    }
                }

                Text(course?.name ?? "Course")
                    .font(.system(size: 15, weight: .bold))
                    .foregroundColor(.primary)
                    .multilineTextAlignment(.leading)
                    .lineLimit(2)

                if let prof = course?.professor, !prof.isEmpty {
                    Label(prof, systemImage: "person.crop.circle.fill")
                        .font(.system(size: 11.5, weight: .medium))
                        .symbolRenderingMode(.hierarchical)
                        .foregroundColor(.secondary)
                        .lineLimit(1)
                }

                if let shiftedNote, !shiftedNote.isEmpty {
                    HStack(spacing: 5) {
                        Image(systemName: "arrow.left.arrow.right.circle.fill")
                            .font(.system(size: 10.5, weight: .semibold))
                        Text(shiftedNote)
                            .font(.system(size: 10.5, weight: .semibold))
                            .lineLimit(1)
                    }
                    .foregroundColor(Color(red: 0.78, green: 0.45, blue: 0.98))
                    .padding(.horizontal, 8)
                    .padding(.vertical, 3)
                    .background(
                        RoundedRectangle(cornerRadius: 8, style: .continuous)
                            .fill(Color.purple.opacity(0.14))
                    )
                    .padding(.top, 2)
                }
            }
            .padding(.leading, 22)
            .padding(.trailing, 16)
            .padding(.vertical, 9)
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .frame(maxWidth: .infinity, minHeight: uniformCardMinHeight, alignment: .top)
        .overlay(alignment: .leading) {
            TimelineAccentStripe(color: stripeColor)
        }
        .opacity(isShiftedAway || isHoliday ? 0.65 : 1.0)
        .liquidGlass(cornerRadius: 32, specularAlpha: isNow ? 0.34 : 0.24, shadowRadius: 10)
        .overlay(
            RoundedRectangle(cornerRadius: 32, style: .continuous)
                .strokeBorder(
                    isLiveUnmarked ? Color.mint.opacity(0.38) : Color.clear,
                    lineWidth: 1
                )
        )
        .contentShape(RoundedRectangle(cornerRadius: 32, style: .continuous))
    }
}

// MARK: - Task Timeline Glass Card

public struct TaskTimelineGlassCard: View {
    public var task: TaskItem
    public var course: Course?
    public var onToggleComplete: () -> Void
    public var onEdit: (() -> Void)? = nil
    public var onDelete: (() -> Void)? = nil
    public var onSelectCourse: (() -> Void)? = nil

    public init(
        task: TaskItem,
        course: Course? = nil,
        onToggleComplete: @escaping () -> Void,
        onEdit: (() -> Void)? = nil,
        onDelete: (() -> Void)? = nil,
        onSelectCourse: (() -> Void)? = nil
    ) {
        self.task = task
        self.course = course
        self.onToggleComplete = onToggleComplete
        self.onEdit = onEdit
        self.onDelete = onDelete
        self.onSelectCourse = onSelectCourse
    }

    private var accentColor: Color {
        if task.status == .completed { return .green }
        if task.isOverdue { return .red }
        return course?.color ?? .orange
    }

    private var timeColumnPrimary: String {
        if let time = task.dueTime, !time.isEmpty {
            return time
        }
        return "ANY"
    }

    private var timeColumnSecondary: String? {
        if let dueDate = task.dueDate, !dueDate.isEmpty, dueDate != ClassSession.dateString(for: Date()),
           let shortDay = TimetableStore.shortDateLabel(from: dueDate) {
            return shortDay
        }
        return task.dueTime?.isEmpty == false ? "Due" : "Today"
    }

    private var timeColumnCaption: String? {
        if task.status == .completed { return "DONE" }
        if task.isOverdue { return "LATE" }
        return task.priority == .high ? "HIGH" : nil
    }

    private var metaLine: String {
        var parts = ["TASK"]
        if let code = course?.shortName, !code.isEmpty {
            parts.append(code)
        }
        if task.status != .completed && task.isOverdue {
            parts.append("OVERDUE")
        } else if task.status != .completed {
            parts.append(task.priority.title.uppercased())
        }
        return parts.joined(separator: " • ")
    }

    public var body: some View {
        let isCompleted = task.status == .completed
        let pillTint: Color = isCompleted ? .green : accentColor

        HStack(alignment: .top, spacing: 0) {
            TimelineSplitTimeColumn(
                primaryText: timeColumnPrimary,
                secondaryText: timeColumnSecondary,
                captionText: timeColumnCaption,
                primaryColor: (!isCompleted && task.isOverdue) ? .red : .primary,
                captionColor: isCompleted ? .green : ((!isCompleted && task.isOverdue) ? .red : .orange)
            )

            VStack(alignment: .leading, spacing: 2) {
                HStack(alignment: .center, spacing: 8) {
                    Text(metaLine)
                        .font(.system(size: 11, weight: .bold, design: .rounded))
                        .foregroundColor(accentColor)
                        .lineLimit(1)

                    Spacer(minLength: 6)

                    Menu {
                        Button(action: onToggleComplete) {
                            Label(
                                isCompleted ? "Mark Pending" : "Mark Completed",
                                systemImage: isCompleted ? "arrow.uturn.backward.circle" : "checkmark.circle"
                            )
                        }
                        if let onEdit {
                            Button(action: onEdit) {
                                Label("Edit Task", systemImage: "pencil")
                            }
                        }
                        if let onSelectCourse, course != nil {
                            Button(action: onSelectCourse) {
                                Label("Open Course", systemImage: "book.closed")
                            }
                        }
                        if let onDelete {
                            Divider()
                            Button(role: .destructive, action: onDelete) {
                                Label("Delete Task", systemImage: "trash")
                            }
                        }
                    } label: {
                        TimelineActionPillLabel(
                            icon: isCompleted ? "checkmark.circle.fill" : "checkmark.circle",
                            title: isCompleted ? "Done" : "Mark",
                            tint: pillTint
                        )
                    }
                    .accessibilityIdentifier("taskCardMenuButton")
                }

                HStack(alignment: .firstTextBaseline, spacing: 7) {
                    Button(action: {
                        ThemeManager.shared.triggerHaptic()
                        onToggleComplete()
                    }) {
                        Image(systemName: isCompleted ? "checkmark.circle.fill" : "circle")
                            .contentTransition(.symbolEffect(.replace))
                            .animation(.snappy(duration: 0.22), value: isCompleted)
                            .font(.system(size: 17, weight: .semibold))
                            .foregroundColor(isCompleted ? .green : accentColor)
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(isCompleted ? "Mark task pending" : "Mark task completed")

                    Text(task.title)
                        .font(.system(size: 15, weight: .bold))
                        .strikethrough(isCompleted)
                        .foregroundColor(isCompleted ? .secondary : .primary)
                        .multilineTextAlignment(.leading)
                        .lineLimit(2)
                }

                if let desc = task.description, !desc.isEmpty {
                    Text(desc)
                        .font(.system(size: 11.5, weight: .medium))
                        .foregroundColor(.secondary)
                        .lineLimit(1)
                } else if let courseName = course?.name, !courseName.isEmpty {
                    Label(courseName, systemImage: "book.closed.fill")
                        .font(.system(size: 11.5, weight: .medium))
                        .symbolRenderingMode(.hierarchical)
                        .foregroundColor(.secondary)
                        .lineLimit(1)
                }
            }
            .padding(.leading, 22)
            .padding(.trailing, 16)
            .padding(.vertical, 9)
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .frame(maxWidth: .infinity, minHeight: uniformCardMinHeight, alignment: .top)
        .overlay(alignment: .leading) {
            TimelineAccentStripe(color: accentColor)
        }
        .opacity(isCompleted ? 0.68 : 1.0)
        .liquidGlass(cornerRadius: 32, specularAlpha: 0.24, shadowRadius: 10)
        .contentShape(RoundedRectangle(cornerRadius: 32, style: .continuous))
    }
}

// MARK: - Exam Timeline Glass Card

public struct ExamTimelineGlassCard: View {
    public var exam: ExamItem
    public var course: Course?
    public var onToggleComplete: () -> Void
    public var onEdit: (() -> Void)? = nil
    public var onDelete: (() -> Void)? = nil
    public var onSelectCourse: (() -> Void)? = nil

    public init(
        exam: ExamItem,
        course: Course? = nil,
        onToggleComplete: @escaping () -> Void,
        onEdit: (() -> Void)? = nil,
        onDelete: (() -> Void)? = nil,
        onSelectCourse: (() -> Void)? = nil
    ) {
        self.exam = exam
        self.course = course
        self.onToggleComplete = onToggleComplete
        self.onEdit = onEdit
        self.onDelete = onDelete
        self.onSelectCourse = onSelectCourse
    }

    private var accentColor: Color {
        exam.isCompleted ? .green : .pink
    }

    private var parsedTimeParts: (start: String, end: String?) {
        let trimmed = exam.examTime.trimmingCharacters(in: .whitespacesAndNewlines)
        for sep in ["-", "–"] {
            if trimmed.contains(sep) {
                let comps = trimmed.components(separatedBy: sep).map { $0.trimmingCharacters(in: .whitespaces) }
                if comps.count >= 2, !comps[0].isEmpty {
                    return (comps[0], comps[1].isEmpty ? nil : comps[1])
                }
            }
        }
        return (trimmed.isEmpty ? "EXAM" : trimmed, nil)
    }

    private var metaLine: String {
        var parts = [exam.examType.uppercased()]
        if let code = course?.shortName, !code.isEmpty {
            parts.append(code)
        }
        if let loc = exam.location, !loc.isEmpty {
            parts.append(loc)
        }
        return parts.joined(separator: " • ")
    }

    public var body: some View {
        let timeParts = parsedTimeParts
        let pillTint: Color = exam.isCompleted ? .green : .pink

        HStack(alignment: .top, spacing: 0) {
            TimelineSplitTimeColumn(
                primaryText: timeParts.start,
                secondaryText: timeParts.end,
                captionText: exam.isCompleted ? "DONE" : "EXAM",
                primaryColor: .primary,
                captionColor: pillTint
            )

            VStack(alignment: .leading, spacing: 2) {
                HStack(alignment: .center, spacing: 8) {
                    Text(metaLine)
                        .font(.system(size: 11, weight: .bold, design: .rounded))
                        .foregroundColor(accentColor)
                        .lineLimit(1)

                    Spacer(minLength: 6)

                    Menu {
                        Button(action: onToggleComplete) {
                            Label(
                                exam.isCompleted ? "Mark Pending" : "Mark Completed",
                                systemImage: exam.isCompleted ? "arrow.uturn.backward.circle" : "checkmark.circle"
                            )
                        }
                        if let onEdit {
                            Button(action: onEdit) {
                                Label("Edit Exam", systemImage: "pencil")
                            }
                        }
                        if let onSelectCourse, course != nil {
                            Button(action: onSelectCourse) {
                                Label("Open Course", systemImage: "book.closed")
                            }
                        }
                        if let onDelete {
                            Divider()
                            Button(role: .destructive, action: onDelete) {
                                Label("Delete Exam", systemImage: "trash")
                            }
                        }
                    } label: {
                        TimelineActionPillLabel(
                            icon: exam.isCompleted ? "checkmark.circle.fill" : "checkmark.circle",
                            title: exam.isCompleted ? "Done" : "Mark",
                            tint: pillTint
                        )
                    }
                    .accessibilityIdentifier("examCardMenuButton")
                }

                Text(course.map { "\($0.name): \(exam.title)" } ?? exam.title)
                    .font(.system(size: 15, weight: .bold))
                    .strikethrough(exam.isCompleted)
                    .foregroundColor(exam.isCompleted ? .secondary : .primary)
                    .multilineTextAlignment(.leading)
                    .lineLimit(2)

                if let notes = exam.notes, !notes.isEmpty {
                    Text(notes)
                        .font(.system(size: 11.5, weight: .medium))
                        .foregroundColor(.secondary)
                        .lineLimit(1)
                }
            }
            .padding(.leading, 22)
            .padding(.trailing, 16)
            .padding(.vertical, 9)
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .frame(maxWidth: .infinity, minHeight: uniformCardMinHeight, alignment: .top)
        .overlay(alignment: .leading) {
            TimelineAccentStripe(color: accentColor)
        }
        .opacity(exam.isCompleted ? 0.68 : 1.0)
        .liquidGlass(cornerRadius: 32, specularAlpha: 0.24, shadowRadius: 10)
        .contentShape(RoundedRectangle(cornerRadius: 32, style: .continuous))
    }
}
