import SwiftUI

private enum MonthDayEvent: Identifiable {
    case holiday(HolidayItem)
    case exam(ExamItem)
    case session(ClassSession)
    case task(TaskItem)
    
    var id: String {
        switch self {
        case .holiday(let h): return "h_\(h.id)"
        case .exam(let e): return "e_\(e.id)"
        case .session(let s): return "s_\(s.id)_\(s.startTime)"
        case .task(let t): return "t_\(t.id)"
        }
    }
}

/// Full Google Calendar-style month calendar grid showing classes, holidays, exams, and tasks.
/// Supports tapping a day cell to jump to 1-Day view and tapping any class chip to mark attendance.
public struct MonthViewGrid: View {
    public let focusedDate: Date
    @ObservedObject public var store = TimetableStore.shared
    public var onSelectDate: (Date) -> Void
    public var onShiftSession: (ClassSession, Date) -> Void
    @State private var taskPendingDelete: TaskItem? = nil
    @State private var examPendingDelete: ExamItem? = nil
    
    private let weekdayLabels = ["MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN"]
    
    public init(
        focusedDate: Date,
        onSelectDate: @escaping (Date) -> Void,
        onShiftSession: @escaping (ClassSession, Date) -> Void
    ) {
        self.focusedDate = focusedDate
        self.onSelectDate = onSelectDate
        self.onShiftSession = onShiftSession
    }
    
    private var monthGridDates: (dates: [Date], numRows: Int, displayedMonth: Int) {
        let cal = Calendar.current
        let anchor = cal.startOfDay(for: focusedDate)
        let comps = cal.dateComponents([.year, .month], from: anchor)
        let firstOfMonth = cal.date(from: comps) ?? anchor
        let displayedMonth = cal.component(.month, from: firstOfMonth)
        let firstWeekday = cal.component(.weekday, from: firstOfMonth) // 1 = Sun ... 7 = Sat
        // Monday-start week (consistent with WeekView): Mon=0 ... Sun=6
        let startOffset = (firstWeekday + 5) % 7
        let gridStart = cal.date(byAdding: .day, value: -startOffset, to: firstOfMonth) ?? firstOfMonth
        let daysInMonth = cal.range(of: .day, in: .month, for: firstOfMonth)?.count ?? 30
        let numRows = (startOffset + daysInMonth > 35) ? 6 : 5
        let totalCells = numRows * 7
        let dates = (0..<totalCells).compactMap { cal.date(byAdding: .day, value: $0, to: gridStart) }
        return (dates, numRows, displayedMonth)
    }
    
    public var body: some View {
        let gridInfo = monthGridDates
        let todayWeekdayIdx = (Calendar.current.component(.weekday, from: Date()) + 5) % 7
        
        GeometryReader { geo in
            let headerHeight: CGFloat = 28
            let bottomBarClearance: CGFloat = 92
            let gridHeight = max(260, geo.size.height - headerHeight - bottomBarClearance)
            let cellWidth = max(40, geo.size.width / 7.0)
            let cellHeight = max(44, gridHeight / CGFloat(gridInfo.numRows))
            
            VStack(spacing: 0) {
                // Weekday Header Row (SUN - SAT)
                HStack(spacing: 0) {
                    ForEach(0..<7, id: \.self) { idx in
                        Text(weekdayLabels[idx])
                            .font(.system(size: 11, weight: idx == todayWeekdayIdx ? .bold : .semibold))
                            .foregroundColor(idx == todayWeekdayIdx ? .primary : .secondary.opacity(0.75))
                            .frame(width: cellWidth, height: headerHeight)
                    }
                }
                
                Divider()
                
                // Month Calendar Grid
                VStack(spacing: 0) {
                    ForEach(0..<gridInfo.numRows, id: \.self) { row in
                        HStack(spacing: 0) {
                            ForEach(0..<7, id: \.self) { col in
                                let cellIndex = row * 7 + col
                                if cellIndex < gridInfo.dates.count {
                                    let cellDate = gridInfo.dates[cellIndex]
                                    let isCurrentMonth = Calendar.current.component(.month, from: cellDate) == gridInfo.displayedMonth
                                    MonthDayCellView(
                                        date: cellDate,
                                        isCurrentMonth: isCurrentMonth,
                                        isFocused: Calendar.current.isDate(cellDate, inSameDayAs: focusedDate),
                                        cellWidth: cellWidth,
                                        cellHeight: cellHeight,
                                        showRightBorder: col < 6,
                                        showBottomBorder: row < gridInfo.numRows - 1,
                                        store: store,
                                        onSelectDate: { onSelectDate(cellDate) },
                                        onShiftSession: { session in onShiftSession(session, cellDate) },
                                        onDeleteTask: { taskPendingDelete = $0 },
                                        onDeleteExam: { examPendingDelete = $0 }
                                    )
                                }
                            }
                        }
                    }
                }
                .frame(height: gridHeight)
                
                Spacer(minLength: bottomBarClearance)
            }
        }
        .taskAndExamDeleteAlerts(
            store: store,
            taskPendingDelete: $taskPendingDelete,
            examPendingDelete: $examPendingDelete
        )
    }
}

private struct MonthDayCellView: View {
    @Environment(\.colorScheme) private var colorScheme
    let date: Date
    let isCurrentMonth: Bool
    let isFocused: Bool
    let cellWidth: CGFloat
    let cellHeight: CGFloat
    let showRightBorder: Bool
    let showBottomBorder: Bool
    @ObservedObject var store: TimetableStore
    let onSelectDate: () -> Void
    let onShiftSession: (ClassSession) -> Void
    let onDeleteTask: (TaskItem) -> Void
    let onDeleteExam: (ExamItem) -> Void
    
    var body: some View {
        let cal = Calendar.current
        let isToday = cal.isDateInToday(date)
        let dayNum = cal.component(.day, from: date)
        let dateStr = ClassSession.dateString(for: date)
        
        let dayHolidays = store.holidays.filter { $0.date == dateStr }
        let isAcademicHoliday = dayHolidays.contains { $0.isAcademic }
        let dayExams = store.exams(forDate: date).filter { !$0.isCompleted }
        let daySessions = store.sessions(forDate: date)
        let dayTasks = store.tasks(forDate: date).filter { $0.status != .completed }
        
        let events: [MonthDayEvent] = {
            var timed: [(mins: Int, order: Int, event: MonthDayEvent)] = []
            dayHolidays.forEach { timed.append((0, 0, .holiday($0))) }
            dayExams.forEach { timed.append(($0.startMinutes, 1, .exam($0))) }
            daySessions.forEach { timed.append(($0.startMinutes, 2, .session($0))) }
            dayTasks.forEach { timed.append(($0.dueMinutes ?? Int.max, 3, .task($0))) }
            return timed
                .sorted { lhs, rhs in
                    if lhs.mins != rhs.mins { return lhs.mins < rhs.mins }
                    return lhs.order < rhs.order
                }
                .map(\.event)
        }()
        
        let availableChipsHeight = max(0, cellHeight - 26)
        let maxWithoutMore = max(1, Int(availableChipsHeight / 17.5))
        let maxWithMore = max(1, Int(max(0, availableChipsHeight - 13) / 17.5))
        let visibleCount = events.count <= maxWithoutMore ? events.count : maxWithMore
        let visibleEvents = Array(events.prefix(visibleCount))
        let overflowCount = max(0, events.count - visibleCount)
        
        ZStack(alignment: .top) {
            // Tap cell surface to drill directly into 1-Day schedule
            Color.clear
                .contentShape(Rectangle())
                .onTapGesture {
                    ThemeManager.shared.triggerHaptic()
                    onSelectDate()
                }
            
            VStack(spacing: 2) {
                // Day Number Badge
                Text("\(dayNum)")
                    .font(.system(size: 11.5, weight: isToday || isFocused ? .bold : (isCurrentMonth ? .medium : .regular)))
                    .foregroundColor(
                        isToday ? CFTheme.todayBadgeText(colorScheme) :
                            (isFocused ? .primary :
                                (isCurrentMonth ? .primary : .secondary))
                    )
                    .frame(minWidth: 22, minHeight: 19)
                    .background(
                        Capsule()
                            .fill(
                                isToday ? CFTheme.todayBadgeFill(colorScheme) :
                                    (isFocused ? Color.blue.opacity(0.22) : Color.clear)
                            )
                    )
                    .padding(.top, 3)
                
                // Compact Event Chips
                VStack(spacing: 2) {
                    ForEach(visibleEvents) { event in
                        eventChip(event, dateStr: dateStr, isAcademicHoliday: isAcademicHoliday)
                    }
                    
                    if overflowCount > 0 {
                        Text("+\(overflowCount) more")
                            .font(.system(size: 8.5, weight: .semibold))
                            .foregroundColor(.secondary)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .padding(.leading, 2)
                    }
                }
                .padding(.horizontal, 2.5)
                
                Spacer(minLength: 0)
            }
            .frame(width: cellWidth, height: cellHeight)
            
            // Right Divider
            if showRightBorder {
                HStack {
                    Spacer()
                    Rectangle()
                        .fill(CFTheme.hairline(colorScheme))
                        .frame(width: 0.5)
                }
            }
            
            // Bottom Divider
            if showBottomBorder {
                VStack {
                    Spacer()
                    Rectangle()
                        .fill(CFTheme.hairline(colorScheme))
                        .frame(height: 0.5)
                }
            }
        }
        .frame(width: cellWidth, height: cellHeight)
        .background(
            isToday
                ? CFTheme.elevatedPill(colorScheme)
                : (isFocused ? Color.blue.opacity(0.06) : Color.clear)
        )
    }
    
    @ViewBuilder
    private func eventChip(_ event: MonthDayEvent, dateStr: String, isAcademicHoliday: Bool) -> some View {
        switch event {
        case .holiday(let holiday):
            let bg: Color = holiday.isAcademic ? .orange : .green
            Text(holiday.reason)
                .font(.system(size: 8.5, weight: .bold))
                .foregroundColor(.primary)
                .lineLimit(1)
                .padding(.horizontal, 3.5)
                .frame(maxWidth: .infinity, minHeight: 15, maxHeight: 15, alignment: .leading)
                .background(
                    RoundedRectangle(cornerRadius: 4, style: .continuous)
                        .fill(bg.opacity(0.30))
                )
                .allowsHitTesting(false)
            
        case .exam(let exam):
            Menu {
                Button(action: { store.toggleExamCompleted(id: exam.id) }) {
                    Label(exam.isCompleted ? "Mark Pending" : "Mark Completed", systemImage: "checkmark.circle")
                }
                Button(action: { NavigationCoordinator.shared.activeSheet = .editExam(exam) }) {
                    Label("Edit Exam", systemImage: "pencil")
                }
                Button(role: .destructive, action: { onDeleteExam(exam) }) {
                    Label("Delete Exam", systemImage: "trash")
                }
            } label: {
                Text("\(exam.examTime.split(separator: " ").first.map(String.init) ?? "") \(exam.title)".trimmingCharacters(in: .whitespaces))
                    .font(.system(size: 8.5, weight: .bold))
                    .foregroundColor(.primary)
                    .lineLimit(1)
                    .padding(.horizontal, 3.5)
                    .frame(maxWidth: .infinity, minHeight: 15, maxHeight: 15, alignment: .leading)
                    .background(
                        RoundedRectangle(cornerRadius: 4, style: .continuous)
                            .fill(Color.pink.opacity(0.30))
                    )
            }
            .buttonStyle(PlainButtonStyle())
            .suppressFocusRing()
            
        case .session(let session):
            let course = store.course(for: session.courseId)
            let record = store.attendanceRecord(for: session.id, courseId: session.courseId, date: dateStr)
            let shiftIn = store.shiftInRecord(for: session.id, onDate: dateStr)
            let isShifted = shiftIn != nil || record?.status == .shifted
            let label = (course?.shortName.isEmpty == false ? course?.shortName : course?.name) ?? "Class"
            let chipColor: Color = isShifted ? Color(red: 0.65, green: 0.30, blue: 0.90) : (course?.color ?? .blue)
            let isCancelled = record?.status == .cancelled
            let dimmed = isAcademicHoliday || isCancelled
            
            Menu {
                AttendanceActionMenuContent(
                    headerTitle: "\(label) • \(session.startTime)–\(session.endTime)",
                    currentStatus: record?.status,
                    isShifted: isShifted,
                    isHoliday: isAcademicHoliday,
                    onSelectStatus: { newStatus in
                        store.markAttendance(
                            classId: session.id,
                            courseId: session.courseId,
                            date: dateStr,
                            status: newStatus
                        )
                    },
                    onShift: {
                        onShiftSession(session)
                    },
                    onRestoreShift: {
                        store.restoreShift(
                            classId: session.id,
                            courseId: session.courseId,
                            onDate: date
                        )
                    },
                    onClearAttendance: {
                        store.removeAttendance(
                            classId: session.id,
                            courseId: session.courseId,
                            date: dateStr
                        )
                    },
                    onSelectCourse: {
                        NavigationCoordinator.shared.selectedCourseForDetail = course
                    }
                )
            } label: {
                HStack(spacing: 2.5) {
                    Text(label)
                        .font(.system(size: 8.5, weight: .semibold))
                        .foregroundColor(.primary.opacity(dimmed ? 0.75 : 1.0))
                        .strikethrough(dimmed)
                        .lineLimit(1)
                    
                    Spacer(minLength: 0)
                    
                    if let status = record?.status {
                        Circle()
                            .fill(statusDotColor(status))
                            .frame(width: 4.5, height: 4.5)
                    } else if isShifted {
                        Circle()
                            .fill(Color.primary)
                            .frame(width: 4.5, height: 4.5)
                    }
                }
                .padding(.horizontal, 3.5)
                .frame(maxWidth: .infinity, minHeight: 15, maxHeight: 15, alignment: .leading)
                .background(
                    RoundedRectangle(cornerRadius: 4, style: .continuous)
                        .fill(chipColor.opacity(dimmed ? 0.12 : (isCurrentMonth ? 0.30 : 0.18)))
                )
            }
            .buttonStyle(PlainButtonStyle())
            .suppressFocusRing()
            
        case .task(let task):
            Menu {
                Button(action: { store.toggleTask(id: task.id) }) {
                    Label(task.status == .completed ? "Mark Pending" : "Mark Completed", systemImage: "checkmark.circle")
                }
                Button(action: { NavigationCoordinator.shared.activeSheet = .editTask(task) }) {
                    Label("Edit Task", systemImage: "pencil")
                }
                Button(role: .destructive, action: { onDeleteTask(task) }) {
                    Label("Delete Task", systemImage: "trash")
                }
            } label: {
                Text(task.dueTime.map { "\($0) \(task.title)" } ?? task.title)
                    .font(.system(size: 8.5, weight: .medium))
                    .foregroundColor(.primary)
                    .lineLimit(1)
                    .padding(.horizontal, 3.5)
                    .frame(maxWidth: .infinity, minHeight: 15, maxHeight: 15, alignment: .leading)
                    .background(
                        RoundedRectangle(cornerRadius: 4, style: .continuous)
                            .fill(Color.green.opacity(0.30))
                    )
            }
            .buttonStyle(PlainButtonStyle())
            .suppressFocusRing()
        }
    }
    
    private func statusDotColor(_ status: AttendanceStatus) -> Color {
        switch status {
        case .present: return Color(red: 0.25, green: 0.95, blue: 0.45)
        case .absent: return Color(red: 1.0, green: 0.35, blue: 0.35)
        case .cancelled, .holiday: return .orange
        case .shifted: return .primary
        }
    }
}
