import SwiftUI

enum WeekBlockDensity {
    case compact   // 7-day Week view
    case medium    // 3-day view
    case expanded  // 1-day view
}

struct WeekSessionBlockView: View {
    @Environment(\.colorScheme) private var colorScheme
    let session: ClassSession
    let course: Course?
    let record: Attendance?
    let isShifted: Bool
    let isHoliday: Bool
    let density: WeekBlockDensity
    let blockHeight: CGFloat
    let onSelectStatus: (AttendanceStatus) -> Void
    let onShift: () -> Void
    let onRestoreShift: () -> Void
    let onClearAttendance: () -> Void
    let onSelectCourse: () -> Void
    
    private var baseColorHex: String {
        if isHoliday { return "#30D158" }
        if isShifted { return "#BF5AF2" }
        return course?.colorHex ?? "#0A84FF"
    }
    
    private var statusBadgeIcon: (name: String, color: Color)? {
        if isHoliday { return ("sun.max.fill", .green) }
        guard let status = record?.status else {
            return isShifted ? ("calendar.badge.clock", .primary) : nil
        }
        switch status {
        case .present: return ("checkmark.circle.fill", Color(red: 0.25, green: 0.95, blue: 0.45))
        case .absent: return ("xmark.circle.fill", Color(red: 1.0, green: 0.35, blue: 0.35))
        case .cancelled, .holiday: return ("slash.circle.fill", .orange)
        case .shifted: return ("calendar.badge.clock", .primary)
        }
    }
    
    private var isDimmed: Bool {
        isHoliday || record?.status == .cancelled
    }
    
    var body: some View {
        let code = course.flatMap { $0.shortName.isEmpty ? nil : $0.shortName } ?? (course?.name ?? "Class")
        let headerTitle = "\(code) • \(session.startTime)–\(session.endTime)"
        let roomText = session.room ?? course?.room ?? ""
        let style = WeekBlockStyle.make(
            hex: baseColorHex,
            isDark: colorScheme == .dark,
            isSuspended: isDimmed,
            isEmphasizedBorder: isShifted
        )
        let cornerRadius: CGFloat = density == .compact ? 7 : 11
        let blockShape = RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
        
        Menu {
            AttendanceActionMenuContent(
                headerTitle: headerTitle,
                currentStatus: record?.status,
                isShifted: isShifted,
                isHoliday: isHoliday,
                onSelectStatus: onSelectStatus,
                onShift: onShift,
                onRestoreShift: onRestoreShift,
                onClearAttendance: onClearAttendance,
                onSelectCourse: onSelectCourse
            )
        } label: {
            HStack(spacing: 0) {
                Rectangle()
                    .fill(style.stripe)
                    .frame(width: density == .compact ? 3 : 3.5)

                VStack(alignment: .leading, spacing: density == .compact ? 2 : 3) {
                    HStack(alignment: .top, spacing: 3) {
                        Text(density == .expanded ? (course?.name ?? code) : (density == .medium && blockHeight >= 70 ? (course?.name ?? code) : code))
                            .font(.system(size: density == .compact ? 10.5 : (density == .medium ? 11.5 : 13), weight: .bold))
                            .foregroundColor(density == .expanded ? style.expandedTitle : style.title)
                            .lineLimit(density == .compact ? 1 : (density == .expanded || blockHeight >= 70 ? 2 : 1))
                            .minimumScaleFactor(density == .compact ? 0.72 : 0.85)
                        
                        Spacer(minLength: 2)
                        
                        if let badge = statusBadgeIcon {
                            Image(systemName: badge.name)
                                .font(.system(size: density == .compact ? 9.5 : 12, weight: .bold))
                                .foregroundColor(badge.color)
                        }
                    }
                    
                    switch density {
                    case .compact:
                        if !roomText.isEmpty, blockHeight >= 40 {
                            Text(roomText)
                                .font(.system(size: 8.5, weight: .medium))
                                .foregroundColor(style.subtitle)
                                .lineLimit(1)
                        }
                    case .medium:
                        Text("\(session.startTime)–\(session.endTime)")
                            .font(.system(size: 9.5, weight: .semibold))
                            .foregroundColor(style.subtitle)
                            .lineLimit(1)
                            .minimumScaleFactor(0.85)
                        
                        if blockHeight >= 60 {
                            HStack(spacing: 4) {
                                if !roomText.isEmpty {
                                    Text(roomText)
                                        .font(.system(size: 9.5, weight: .medium))
                                        .foregroundColor(style.subtitle)
                                        .lineLimit(1)
                                }
                                Spacer(minLength: 2)
                                if let status = record?.status {
                                    Text(status.title.uppercased())
                                        .font(.system(size: 8.5, weight: .heavy))
                                        .padding(.horizontal, 5)
                                        .padding(.vertical, 2)
                                        .background(Capsule().fill(CFTheme.elevatedPill(colorScheme)))
                                        .foregroundColor(.primary)
                                        .lineLimit(1)
                                }
                            }
                        }
                    case .expanded:
                        HStack(spacing: 8) {
                            Text("\(session.startTime) – \(session.endTime)")
                                .font(.system(size: 11, weight: .semibold))
                                .foregroundColor(style.subtitle)
                                .lineLimit(1)
                            
                            if !roomText.isEmpty {
                                Text("• \(roomText)")
                                    .font(.system(size: 11, weight: .medium))
                                    .foregroundColor(style.subtitle)
                                    .lineLimit(1)
                            }
                            
                            Spacer(minLength: 4)
                            
                            if let status = record?.status {
                                Text(status.title.uppercased())
                                    .font(.system(size: 9.5, weight: .heavy))
                                    .padding(.horizontal, 7)
                                    .padding(.vertical, 2)
                                    .background(Capsule().fill(CFTheme.elevatedPill(colorScheme)))
                                    .foregroundColor(.primary)
                                    .lineLimit(1)
                            } else if !isHoliday {
                                Text("MARK ⌄")
                                    .font(.system(size: 9.5, weight: .bold))
                                    .padding(.horizontal, 7)
                                    .padding(.vertical, 2)
                                    .background(Capsule().fill(CFTheme.elevatedPill(colorScheme)))
                                    .foregroundColor(.primary.opacity(0.9))
                                    .lineLimit(1)
                            }
                        }
                    }
                }
                .padding(.leading, density == .compact ? 4 : (density == .medium ? 6 : 8))
                .padding(.trailing, density == .compact ? 3 : (density == .medium ? 6 : 8))
                .padding(.vertical, density == .compact ? 3.5 : (density == .medium ? 5.5 : 8))
            }
            .frame(maxWidth: .infinity, alignment: .topLeading)
            .frame(height: blockHeight, alignment: .topLeading)
            .background(style.fill)
            .clipShape(blockShape)
            .overlay(
                blockShape.strokeBorder(style.border, lineWidth: isShifted ? 1 : 0.65)
            )
            .padding(.horizontal, 2)
        }
        .suppressFocusRing()
    }
}

struct WeekExamBlockView: View {
    @Environment(\.colorScheme) private var colorScheme
    let exam: ExamItem
    let course: Course?
    let density: WeekBlockDensity
    let blockHeight: CGFloat
    let onToggleComplete: () -> Void
    let onEdit: () -> Void
    let onDelete: () -> Void
    let onSelectCourse: (() -> Void)?

    private var accentColorHex: String {
        exam.isCompleted ? "#30D158" : "#FF375F"
    }

    private var accentColor: Color {
        exam.isCompleted ? .green : .pink
    }

    var body: some View {
        let code = course.flatMap { $0.shortName.isEmpty ? nil : $0.shortName } ?? exam.examType.uppercased()
        let style = WeekBlockStyle.make(
            hex: accentColorHex,
            isDark: colorScheme == .dark,
            isSuspended: exam.isCompleted
        )
        let blockShape = RoundedRectangle(cornerRadius: density == .compact ? 7 : 11, style: .continuous)
        Menu {
            Button(action: onToggleComplete) {
                Label(
                    exam.isCompleted ? "Mark Pending" : "Mark Completed",
                    systemImage: exam.isCompleted ? "arrow.uturn.backward.circle" : "checkmark.circle"
                )
            }
            Button(action: onEdit) {
                Label("Edit Exam", systemImage: "pencil")
            }
            if let onSelectCourse, course != nil {
                Button(action: onSelectCourse) {
                    Label("Open Course", systemImage: "book.closed")
                }
            }
            Divider()
            Button(role: .destructive, action: onDelete) {
                Label("Delete Exam", systemImage: "trash")
            }
        } label: {
            HStack(spacing: 0) {
                Rectangle()
                    .fill(style.stripe)
                    .frame(width: density == .compact ? 3 : 3.5)

                VStack(alignment: .leading, spacing: density == .compact ? 2 : 3) {
                    if density == .compact {
                        HStack(alignment: .top, spacing: 2) {
                            Text(code)
                                .font(.system(size: 10, weight: .bold))
                                .foregroundColor(style.title)
                                .lineLimit(1)
                                .minimumScaleFactor(0.72)
                            Spacer(minLength: 1)
                            Image(systemName: exam.isCompleted ? "checkmark.circle.fill" : "pencil.and.list.clipboard")
                                .font(.system(size: 9, weight: .bold))
                                .foregroundColor(accentColor)
                        }
                        Text(exam.title)
                            .font(.system(size: 8.5, weight: .medium))
                            .strikethrough(exam.isCompleted)
                            .foregroundColor(style.subtitle)
                            .lineLimit(blockHeight >= 48 ? 2 : 1)
                    } else {
                        HStack(spacing: 4) {
                            Image(systemName: exam.isCompleted ? "checkmark.circle.fill" : "pencil.and.list.clipboard")
                                .font(.system(size: 10, weight: .bold))
                                .foregroundColor(accentColor)
                            Text(density == .expanded ? "\(code): \(exam.title)" : exam.title)
                                .font(.system(size: 11.5, weight: .bold))
                                .strikethrough(exam.isCompleted)
                                .foregroundColor(style.expandedTitle)
                                .lineLimit(2)
                            Spacer(minLength: 0)
                        }

                        HStack(spacing: 4) {
                            Text("\(exam.examTime)\(exam.location.map { " • \($0)" } ?? "")")
                                .font(.system(size: 10, weight: .semibold))
                                .monospacedDigit()
                                .foregroundColor(style.subtitle)
                                .lineLimit(1)

                            Spacer(minLength: 2)

                            if density == .expanded {
                                Text(exam.isCompleted ? "DONE" : "EXAM ⌄")
                                    .font(.system(size: 9.5, weight: .bold))
                                    .padding(.horizontal, 7)
                                    .padding(.vertical, 2)
                                    .background(Capsule().fill(CFTheme.elevatedPill(colorScheme)))
                                    .foregroundColor(.primary)
                                    .lineLimit(1)
                            }
                        }
                    }
                }
                .padding(.leading, density == .compact ? 4 : (density == .medium ? 6 : 8))
                .padding(.trailing, density == .compact ? 3 : (density == .medium ? 6 : 8))
                .padding(.vertical, density == .compact ? 3.5 : (density == .medium ? 5.5 : 8))
            }
            .frame(maxWidth: .infinity, alignment: .topLeading)
            .frame(height: blockHeight, alignment: .topLeading)
            .background(style.fill)
            .clipShape(blockShape)
            .overlay(
                blockShape.strokeBorder(style.border, lineWidth: 0.7)
            )
            .padding(.horizontal, 2)
        }
        .suppressFocusRing()
    }
}

struct WeekTaskBlockView: View {
    @Environment(\.colorScheme) private var colorScheme
    let task: TaskItem
    let course: Course?
    let density: WeekBlockDensity
    let blockHeight: CGFloat
    let onToggleComplete: () -> Void
    let onEdit: () -> Void
    let onDelete: () -> Void
    let onSelectCourse: (() -> Void)?

    private var accentColor: Color {
        if task.status == .completed { return .green }
        if task.isOverdue { return .red }
        return course?.color ?? .orange
    }

    var body: some View {
        Menu {
            Button(action: onToggleComplete) {
                Label(
                    task.status == .completed ? "Mark Pending" : "Mark Completed",
                    systemImage: task.status == .completed ? "arrow.uturn.backward.circle" : "checkmark.circle"
                )
            }
            Button(action: onEdit) {
                Label("Edit Task", systemImage: "pencil")
            }
            if let onSelectCourse, course != nil {
                Button(action: onSelectCourse) {
                    Label("Open Course", systemImage: "book.closed")
                }
            }
            Divider()
            Button(role: .destructive, action: onDelete) {
                Label("Delete Task", systemImage: "trash")
            }
        } label: {
            let compactHeader = course.flatMap { $0.shortName.isEmpty ? nil : $0.shortName } ?? "TASK"
            let taskHex: String = {
                if task.status == .completed { return "#30D158" }
                if task.isOverdue { return "#FF453A" }
                return course?.colorHex ?? "#FF9F0A"
            }()
            let style = WeekBlockStyle.make(
                hex: taskHex,
                isDark: colorScheme == .dark,
                isSuspended: task.status == .completed
            )
            let blockShape = RoundedRectangle(cornerRadius: density == .compact ? 7 : 11, style: .continuous)
            HStack(spacing: 0) {
                Rectangle()
                    .fill(style.stripe)
                    .frame(width: density == .compact ? 3 : 3.5)

                VStack(alignment: .leading, spacing: density == .compact ? 2 : 3) {
                    if density == .compact {
                        HStack(alignment: .top, spacing: 2) {
                            Text(compactHeader)
                                .font(.system(size: 10, weight: .bold))
                                .foregroundColor(style.title)
                                .lineLimit(1)
                                .minimumScaleFactor(0.72)
                            Spacer(minLength: 1)
                            Image(systemName: task.status == .completed ? "checkmark.circle.fill" : "checklist")
                                .font(.system(size: 9, weight: .bold))
                                .foregroundColor(accentColor)
                        }
                        Text(task.title)
                            .font(.system(size: 8.5, weight: .medium))
                            .strikethrough(task.status == .completed)
                            .foregroundColor(style.subtitle)
                            .lineLimit(1)
                    } else {
                        HStack(spacing: 4) {
                            Image(systemName: task.status == .completed ? "checkmark.circle.fill" : "checklist")
                                .font(.system(size: 10, weight: .bold))
                                .foregroundColor(accentColor)
                            Text(task.title)
                                .font(.system(size: 11.5, weight: .bold))
                                .strikethrough(task.status == .completed)
                                .foregroundColor(style.expandedTitle)
                                .lineLimit(1)
                            Spacer(minLength: 0)
                        }

                        if let time = task.dueTime {
                            HStack(spacing: 4) {
                                Text("Due \(time)\(course.map { " • \($0.shortName)" } ?? "")")
                                    .font(.system(size: 9.5, weight: .medium))
                                    .monospacedDigit()
                                    .foregroundColor(style.subtitle)
                                    .lineLimit(1)

                                Spacer(minLength: 2)

                                if density == .expanded {
                                    Text(task.status == .completed ? "DONE" : "TASK ⌄")
                                        .font(.system(size: 9.5, weight: .bold))
                                        .padding(.horizontal, 7)
                                        .padding(.vertical, 2)
                                        .background(Capsule().fill(CFTheme.elevatedPill(colorScheme)))
                                        .foregroundColor(.primary)
                                        .lineLimit(1)
                                }
                            }
                        }
                    }
                }
                .padding(.leading, density == .compact ? 4 : (density == .medium ? 6 : 8))
                .padding(.trailing, density == .compact ? 3 : (density == .medium ? 6 : 8))
                .padding(.vertical, density == .compact ? 3.5 : (density == .medium ? 5.5 : 8))
            }
            .frame(maxWidth: .infinity, alignment: .topLeading)
            .frame(height: blockHeight, alignment: .topLeading)
            .background(style.fill)
            .clipShape(blockShape)
            .overlay(
                blockShape.strokeBorder(style.border, lineWidth: 0.7)
            )
            .padding(.horizontal, 2)
        }
        .suppressFocusRing()
    }
}

struct WeekUntimedTaskChip: View {
    let task: TaskItem
    let course: Course?
    let compact: Bool
    let onToggle: () -> Void
    let onEdit: () -> Void
    let onDelete: () -> Void

    var body: some View {
        let color: Color = task.status == .completed ? .green : (task.isOverdue ? .red : (course?.color ?? .orange))
        Menu {
            Button(action: onToggle) {
                Label(
                    task.status == .completed ? "Mark Pending" : "Mark Completed",
                    systemImage: task.status == .completed ? "arrow.uturn.backward.circle" : "checkmark.circle"
                )
            }
            Button(action: onEdit) {
                Label("Edit Task", systemImage: "pencil")
            }
            Divider()
            Button(role: .destructive, action: onDelete) {
                Label("Delete Task", systemImage: "trash")
            }
        } label: {
            HStack(spacing: 3) {
                Image(systemName: task.status == .completed ? "checkmark.circle.fill" : "circle")
                    .font(.system(size: compact ? 8 : 9.5, weight: .bold))
                    .foregroundColor(color)
                Text(task.title)
                    .font(.system(size: compact ? 8.5 : 10, weight: .semibold))
                    .strikethrough(task.status == .completed)
                    .foregroundColor(.primary)
                    .lineLimit(1)
            }
            .padding(.horizontal, compact ? 4 : 6)
            .padding(.vertical, 3)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(
                RoundedRectangle(cornerRadius: 6, style: .continuous)
                    .fill(color.opacity(0.20))
            )
            .padding(.horizontal, 2)
        }
        .buttonStyle(.plain)
        .suppressFocusRing()
    }
}
