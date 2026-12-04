import SwiftUI

public struct HomeView: View {
    @ObservedObject public var store = TimetableStore.shared
    @Environment(\.colorScheme) private var colorScheme
    @CFState private var selectedDate: Date = Calendar.current.startOfDay(for: Date())
    @State private var shiftTarget: ShiftTarget? = nil
    @State private var taskPendingDelete: TaskItem? = nil
    @State private var examPendingDelete: ExamItem? = nil
    @State private var dragOffsetX: CGFloat = 0
    @State private var slideForward: Bool = true
    
    public var onOpenAdd: (() -> Void)? = nil
    public var onOpenAi: (() -> Void)? = nil
    
    public init(onOpenAdd: (() -> Void)? = nil, onOpenAi: (() -> Void)? = nil) {
        self.onOpenAdd = onOpenAdd
        self.onOpenAi = onOpenAi
    }
    
    private var currentWeekDates: [(dayLabel: String, dayNumber: Int, fullDay: String, date: Date)] {
        let cal = Calendar.current
        let startOfSelected = cal.startOfDay(for: selectedDate)
        let weekday = cal.component(.weekday, from: startOfSelected) // 1 = Sun ... 7 = Sat
        let sundayOffset = -(weekday - 1)
        let labels = ["SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT"]
        let fullDays = ["sunday", "monday", "tuesday", "wednesday", "thursday", "friday", "saturday"]
        
        return (0..<7).compactMap { offset in
            guard let date = cal.date(byAdding: .day, value: sundayOffset + offset, to: startOfSelected) else { return nil }
            let dayNum = cal.component(.day, from: date)
            return (labels[offset], dayNum, fullDays[offset], date)
        }
    }
    
    private var selectedDateTitle: String {
        ClassSession.headerDateLabel(for: selectedDate)
    }

    private enum TodayTimelineEntry: Identifiable {
        case session(ClassSession)
        case shiftedAway(session: ClassSession, record: Attendance)
        case exam(ExamItem)
        case task(TaskItem)

        var id: String {
            switch self {
            case .session(let s): return "session_\(s.id)_\(s.startTime)"
            case .shiftedAway(let s, _): return "shifted_\(s.id)_\(s.startTime)"
            case .exam(let e): return "exam_\(e.id)"
            case .task(let t): return "task_\(t.id)"
            }
        }

        var sortMinutes: Int {
            switch self {
            case .session(let s), .shiftedAway(let s, _):
                return s.startMinutes
            case .exam(let e):
                return e.startMinutes
            case .task(let t):
                return t.dueMinutes ?? Int.max
            }
        }

        var kindOrder: Int {
            switch self {
            case .exam: return 0
            case .session: return 1
            case .task: return 2
            case .shiftedAway: return 3
            }
        }
    }
    
    private var selectedDateString: String {
        ClassSession.dateString(for: selectedDate)
    }
    
    private func stepDay(by delta: Int) {
        let cal = Calendar.current
        guard let nextDate = cal.date(byAdding: .day, value: delta, to: cal.startOfDay(for: selectedDate)) else { return }
        slideForward = delta >= 0
        ThemeManager.shared.triggerHaptic()
        withAnimation(.spring(response: 0.34, dampingFraction: 0.84)) {
            selectedDate = nextDate
            dragOffsetX = 0
        }
    }
    
    private func selectDate(_ date: Date) {
        let cal = Calendar.current
        let target = cal.startOfDay(for: date)
        let current = cal.startOfDay(for: selectedDate)
        slideForward = target >= current
        ThemeManager.shared.triggerHaptic()
        withAnimation(.spring(response: 0.32, dampingFraction: 0.82)) {
            selectedDate = target
            dragOffsetX = 0
        }
    }
    
    public var body: some View {
        let daySessions = store.sessions(forDate: selectedDate)
        let shiftedAway = store.shiftedAwayRecords(forDate: selectedDate)
        let dayTasks = store.tasks(forDate: selectedDate)
        let dayExams = store.exams(forDate: selectedDate)
        let dateStr = selectedDateString
        let holiday = store.holiday(for: dateStr)
        let isToday = Calendar.current.isDateInToday(selectedDate)
        let timedTasks = dayTasks.filter { $0.dueMinutes != nil }
        let untimedDayTasks = dayTasks.filter { $0.dueMinutes == nil }
        let undatedPendingTasks = isToday
            ? store.tasks.filter { $0.status == .pending && ($0.dueDate == nil || $0.dueDate?.isEmpty == true) }
            : []
        let untimedTasks = untimedDayTasks + undatedPendingTasks
        let overdueTasks = isToday
            ? store.tasks
                .filter { $0.status == .pending && !($0.dueDate ?? "").isEmpty && ($0.dueDate ?? "") < dateStr }
                .sorted { ($0.dueDate ?? "") < ($1.dueDate ?? "") }
            : []
        let timelineEntries: [TodayTimelineEntry] = {
            var list: [TodayTimelineEntry] = []
            daySessions.forEach { list.append(.session($0)) }
            shiftedAway.forEach { list.append(.shiftedAway(session: $0.session, record: $0.record)) }
            dayExams.forEach { list.append(.exam($0)) }
            timedTasks.forEach { list.append(.task($0)) }
            return list.sorted { lhs, rhs in
                if lhs.sortMinutes != rhs.sortMinutes {
                    return lhs.sortMinutes < rhs.sortMinutes
                }
                return lhs.kindOrder < rhs.kindOrder
            }
        }()
        
        NavigationStack {
            ScrollView(showsIndicators: false) {
                VStack(alignment: .leading, spacing: 16) {
                    // Horizontal 7-Day Selector Bar
                    HStack(spacing: 8) {
                        ForEach(Array(currentWeekDates.enumerated()), id: \.offset) { _, item in
                            let isSelected = Calendar.current.isDate(item.date, inSameDayAs: selectedDate)
                            let isCurrentToday = Calendar.current.isDateInToday(item.date)
                            
                            Button(action: {
                                selectDate(item.date)
                            }) {
                                VStack(spacing: 6) {
                                    Text(item.dayLabel)
                                        .font(.system(size: 11, weight: .semibold))
                                        .foregroundColor(
                                            isSelected
                                                ? CFTheme.selectedDayLabelText(colorScheme)
                                                : .secondary
                                        )
                                    
                                    Text("\(item.dayNumber)")
                                        .font(.system(size: 17, weight: .bold))
                                        .foregroundColor(
                                            isSelected
                                                ? CFTheme.selectedDayNumberText(colorScheme)
                                                : .primary
                                        )
                                    
                                    if isSelected {
                                        Circle()
                                            .fill(colorScheme == .dark ? Color(red: 0.0, green: 0.6, blue: 1.0) : Color.white)
                                            .frame(width: 4, height: 4)
                                    } else if isCurrentToday {
                                        Circle()
                                            .fill(Color.blue.opacity(0.75))
                                            .frame(width: 4, height: 4)
                                    }
                                }
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 10)
                                .background(
                                    Capsule(style: .continuous)
                                        .fill(
                                            isSelected
                                                ? CFTheme.selectedDayCapsuleFill(colorScheme)
                                                : CFTheme.unselectedDayCapsuleFill(colorScheme)
                                        )
                                )
                            }
                            .buttonStyle(PlainButtonStyle())
                            .suppressFocusRing()
                        }
                    }
                    .padding(.horizontal, 14)
                    .padding(.vertical, 8)
                    .liquidGlass(cornerRadius: 32, specularAlpha: 0.16, shadowRadius: 8)
                    .padding(.horizontal, 16)
                    
                    // Swipeable Day Schedule Content
                    VStack(alignment: .leading, spacing: 18) {
                        // Academic Holiday Banner (from SQLite holidays table)
                        if let holiday {
                            HStack(spacing: 12) {
                                Image(systemName: "sun.max.fill")
                                    .font(.system(size: 18, weight: .semibold))
                                    .foregroundColor(.green)
                                
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(holiday.isAcademic ? "ACADEMIC HOLIDAY" : "HOLIDAY")
                                        .font(.system(size: 10, weight: .bold))
                                        .foregroundColor(.green)
                                    Text(holiday.reason)
                                        .font(.system(size: 15, weight: .semibold))
                                        .foregroundColor(.primary)
                                }
                                Spacer()
                            }
                            .padding(14)
                            .liquidGlass(cornerRadius: 18, specularAlpha: 0.18, shadowRadius: 8)
                            .padding(.horizontal, 16)
                        }
                        
                        // Chronological Day Schedule: Classes, Exams, and Timed Tasks
                        if timelineEntries.isEmpty && untimedTasks.isEmpty && overdueTasks.isEmpty {
                            VStack(spacing: 12) {
                                Image(systemName: holiday?.isAcademic == true ? "sun.max.fill" : "sparkles")
                                    .font(.system(size: 38))
                                    .foregroundColor(.secondary)
                                Text(holiday?.isAcademic == true ? "Enjoy your holiday!" : "No classes or deadlines for \(selectedDateTitle)")
                                    .font(.system(size: 16, weight: .medium))
                                    .foregroundColor(.secondary)
                                    .multilineTextAlignment(.center)
                                
                                Text("Swipe left or right to switch days")
                                    .font(.system(size: 12, weight: .medium))
                                    .foregroundColor(.secondary.opacity(0.65))
                            }
                            .frame(maxWidth: .infinity)
                            .padding(.top, 40)
                        } else {
                            let nowMinutes = {
                                let cal = Calendar.current
                                return cal.component(.hour, from: Date()) * 60 + cal.component(.minute, from: Date())
                            }()
                            
                            VStack(spacing: 14) {
                                ForEach(timelineEntries) { entry in
                                    switch entry {
                                    case .session(let session):
                                        let course = store.course(for: session.courseId)
                                        let record = store.attendanceRecord(for: session.id, courseId: session.courseId, date: dateStr)
                                        let shiftIn = store.shiftInRecord(for: session.id, onDate: dateStr)
                                        let isSameDayShift = shiftIn != nil && shiftIn?.date == dateStr
                                        let isCrossDayShiftIn = shiftIn != nil && shiftIn?.date != dateStr
                                        let isOngoing = isToday && nowMinutes >= session.startMinutes && nowMinutes <= session.endMinutes
                                        
                                        let shiftedNote: String? = {
                                            if let shiftIn {
                                                if isCrossDayShiftIn {
                                                    let origLabel = TimetableStore.shortDateLabel(from: shiftIn.date) ?? shiftIn.date
                                                    return "Shifted from \(origLabel) • \(session.startTime)–\(session.endTime)"
                                                } else if isSameDayShift {
                                                    return "Rescheduled • \(session.startTime)–\(session.endTime)"
                                                }
                                            }
                                            return nil
                                        }()
                                        
                                        let badge: String = {
                                            if holiday?.isAcademic == true {
                                                return "HOLIDAY"
                                            }
                                            if let record {
                                                return record.status.title.uppercased()
                                            }
                                            if shiftIn != nil {
                                                return "SHIFTED"
                                            }
                                            return isOngoing ? "ONGOING" : "UPCOMING"
                                        }()
                                        
                                        ClassSessionGlassCard(
                                            session: session,
                                            course: course,
                                            isNow: isOngoing,
                                            statusBadge: badge,
                                            currentStatus: record?.status,
                                            isShifted: shiftIn != nil,
                                            isShiftedAway: false,
                                            shiftedNote: shiftedNote,
                                            isHoliday: holiday?.isAcademic == true,
                                            onSelectCourse: nil,
                                            onSelectStatus: { newStatus in
                                                store.markAttendance(classId: session.id, courseId: session.courseId, date: dateStr, status: newStatus)
                                            },
                                            onShift: {
                                                shiftTarget = ShiftTarget(
                                                    session: session,
                                                    originalDate: selectedDate,
                                                    existingShift: shiftIn ?? (record?.status == .shifted ? record : nil)
                                                )
                                            },
                                            onRestoreShift: {
                                                store.restoreShift(classId: session.id, courseId: session.courseId, onDate: selectedDate)
                                            },
                                            onClearAttendance: {
                                                store.removeAttendance(classId: session.id, courseId: session.courseId, date: dateStr)
                                            }
                                        )

                                    case .shiftedAway(let session, let record):
                                        let course = store.course(for: session.courseId)
                                        let destDate = TimetableStore.shortDateLabel(from: record.shiftedToDate) ?? (record.shiftedToDate ?? "")
                                        let destTime = record.shiftedStartTime ?? session.startTime
                                        let shiftSummary = "Shifted to \(destDate) • \(destTime)"
                                        
                                        ClassSessionGlassCard(
                                            session: session,
                                            course: course,
                                            isNow: false,
                                            statusBadge: "SHIFTED",
                                            currentStatus: .shifted,
                                            isShifted: true,
                                            isShiftedAway: true,
                                            shiftedNote: shiftSummary,
                                            isHoliday: holiday?.isAcademic == true,
                                            onSelectCourse: nil,
                                            onSelectStatus: { newStatus in
                                                store.markAttendance(classId: session.id, courseId: session.courseId, date: dateStr, status: newStatus)
                                            },
                                            onShift: {
                                                shiftTarget = ShiftTarget(
                                                    session: session,
                                                    originalDate: selectedDate,
                                                    existingShift: record
                                                )
                                            },
                                            onRestoreShift: {
                                                store.restoreShift(classId: session.id, courseId: session.courseId, onDate: selectedDate)
                                            },
                                            onClearAttendance: {
                                                store.restoreShift(classId: session.id, courseId: session.courseId, onDate: selectedDate)
                                            }
                                        )

                                    case .exam(let exam):
                                        let course = exam.courseId.flatMap { store.course(for: $0) }
                                        ExamTimelineGlassCard(
                                            exam: exam,
                                            course: course,
                                            onToggleComplete: {
                                                store.toggleExamCompleted(id: exam.id)
                                            },
                                            onEdit: {
                                                NavigationCoordinator.shared.activeSheet = .editExam(exam)
                                            },
                                            onDelete: {
                                                examPendingDelete = exam
                                            },
                                            onSelectCourse: course.map { c in
                                                { NavigationCoordinator.shared.selectedCourseForDetail = c }
                                            }
                                        )

                                    case .task(let task):
                                        let course = task.courseId.flatMap { store.course(for: $0) }
                                        TaskTimelineGlassCard(
                                            task: task,
                                            course: course,
                                            onToggleComplete: {
                                                store.toggleTask(id: task.id)
                                            },
                                            onEdit: {
                                                NavigationCoordinator.shared.activeSheet = .editTask(task)
                                            },
                                            onDelete: {
                                                taskPendingDelete = task
                                            },
                                            onSelectCourse: course.map { c in
                                                { NavigationCoordinator.shared.selectedCourseForDetail = c }
                                            }
                                        )
                                    }
                                }

                                if !overdueTasks.isEmpty {
                                    HStack(spacing: 6) {
                                        Circle()
                                            .fill(Color.red)
                                            .frame(width: 6, height: 6)
                                        Text("OVERDUE")
                                            .font(.system(size: 11, weight: .bold))
                                            .tracking(0.5)
                                            .foregroundColor(.red)
                                        Spacer()
                                    }
                                    .padding(.top, 4)

                                    ForEach(overdueTasks) { task in
                                        let course = task.courseId.flatMap { store.course(for: $0) }
                                        TaskTimelineGlassCard(
                                            task: task,
                                            course: course,
                                            onToggleComplete: {
                                                store.toggleTask(id: task.id)
                                            },
                                            onEdit: {
                                                NavigationCoordinator.shared.activeSheet = .editTask(task)
                                            },
                                            onDelete: {
                                                taskPendingDelete = task
                                            },
                                            onSelectCourse: course.map { c in
                                                { NavigationCoordinator.shared.selectedCourseForDetail = c }
                                            }
                                        )
                                    }
                                }

                                if !untimedTasks.isEmpty {
                                    HStack {
                                        Text(isToday ? "DUE TODAY • ANYTIME" : "ANYTIME")
                                            .font(.system(size: 11, weight: .bold))
                                            .tracking(0.4)
                                            .foregroundColor(.secondary)
                                        Spacer()
                                    }
                                    .padding(.top, 4)

                                    ForEach(untimedTasks) { task in
                                        let course = task.courseId.flatMap { store.course(for: $0) }
                                        TaskTimelineGlassCard(
                                            task: task,
                                            course: course,
                                            onToggleComplete: {
                                                store.toggleTask(id: task.id)
                                            },
                                            onEdit: {
                                                NavigationCoordinator.shared.activeSheet = .editTask(task)
                                            },
                                            onDelete: {
                                                taskPendingDelete = task
                                            },
                                            onSelectCourse: course.map { c in
                                                { NavigationCoordinator.shared.selectedCourseForDetail = c }
                                            }
                                        )
                                    }
                                }
                            }
                            .padding(.horizontal, 16)
                        }
                    }
                    .id(dateStr)
                    .offset(x: dragOffsetX)
                    .transition(
                        .asymmetric(
                            insertion: .move(edge: slideForward ? .trailing : .leading).combined(with: .opacity),
                            removal: .move(edge: slideForward ? .leading : .trailing).combined(with: .opacity)
                        )
                    )
                    
                    // Extra bottom spacing for floating bottom bar
                    Spacer().frame(height: 120)
                }
                .padding(.top, 6)
            }
            .navigationTitle(selectedDateTitle)
            #if os(iOS)
            .toolbarTitleDisplayMode(.inlineLarge)
            #endif
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    HStack(spacing: 8) {
                        if !isToday {
                            Button(action: {
                                selectDate(Date())
                            }) {
                                Text("Today")
                                    .font(.system(size: 12, weight: .bold))
                                    .foregroundColor(Color(red: 0.04, green: 0.55, blue: 1.0))
                            }
                            .accessibilityIdentifier("homeTodayButton")
                        }

                        Button(action: {
                            ThemeManager.shared.triggerHaptic()
                            onOpenAi?()
                        }) {
                            Label("Flow AI", systemImage: "sparkles")
                                .labelStyle(.iconOnly)
                                .font(.system(size: 15, weight: .semibold))
                                .foregroundColor(.purple)
                        }
                        .accessibilityIdentifier("homeAiButton")
                    }
                }
            }
            .contentShape(Rectangle())
            .simultaneousGesture(
                DragGesture(minimumDistance: 14, coordinateSpace: .global)
                    .onChanged { value in
                        let dx = value.translation.width
                        let dy = value.translation.height
                        if abs(dx) > abs(dy) * 1.25 {
                            dragOffsetX = min(max(dx * 0.25, -80), 80)
                        } else if dragOffsetX != 0 {
                            dragOffsetX = 0
                        }
                    }
                    .onEnded { value in
                        let dx = value.translation.width
                        let dy = value.translation.height
                        let predicted = value.predictedEndTranslation.width
                        if abs(dx) > abs(dy) * 1.15 {
                            if dx < -42 || predicted < -120 {
                                stepDay(by: 1)
                                return
                            } else if dx > 42 || predicted > 120 {
                                stepDay(by: -1)
                                return
                            }
                        }
                        withAnimation(.spring(response: 0.28, dampingFraction: 0.82)) {
                            dragOffsetX = 0
                        }
                    },
                including: .all
            )
            .background(CFTheme.screenBackground(colorScheme).ignoresSafeArea())
            .sheet(item: $shiftTarget) { target in
                ShiftClassDialog(target: target)
            }
            .taskAndExamDeleteAlerts(
                store: store,
                taskPendingDelete: $taskPendingDelete,
                examPendingDelete: $examPendingDelete
            )
        }
    }
}
