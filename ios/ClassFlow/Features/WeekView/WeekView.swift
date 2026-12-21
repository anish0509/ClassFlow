import SwiftUI

public enum WeekScheduleMode: String, CaseIterable, Identifiable {
    case day = "1 Day"
    case threeDay = "3 Days"
    case week = "Week"
    case month = "Month"
    
    public var id: String { rawValue }
    
    public var iconName: String {
        switch self {
        case .day: return "rectangle.portrait"
        case .threeDay: return "rectangle.split.3x1"
        case .week: return "calendar"
        case .month: return "square.grid.3x2"
        }
    }
}

public struct WeekView: View {
    @Environment(\.colorScheme) private var colorScheme
    @ObservedObject public var store = TimetableStore.shared
    @CFState private var focusedDate: Date = Calendar.current.startOfDay(for: Date())
    @CFState private var viewMode: WeekScheduleMode = .week
    @State private var shiftTarget: ShiftTarget? = nil
    @State private var taskPendingDelete: TaskItem? = nil
    @State private var examPendingDelete: ExamItem? = nil
    @State private var dragOffsetX: CGFloat = 0
    @State private var slideForward: Bool = true
    @State private var hasScrolledInitially: Bool = false
    
    private let timeColumnWidth: CGFloat = 44
    private let hourHeight: CGFloat = 58
    
    public init() {}
    
    private var visibleHours: [Int] {
        Array(0...23)
    }
    
    private var initialScrollHour: Int {
        let classStarts = store.classes.map { $0.startMinutes / 60 }
        let examStarts = store.exams.map { $0.startMinutes / 60 }
        let taskStarts = store.tasks.compactMap { $0.dueMinutes }.map { $0 / 60 }
        let minStart = (classStarts + examStarts + taskStarts).min()
        if let minStart {
            return max(0, min(18, minStart - 1))
        }
        return 7
    }
    
    private var visibleDays: [(label: String, dateNumber: Int, fullDay: String, date: Date)] {
        let cal = Calendar.current
        let anchor = cal.startOfDay(for: focusedDate)
        let labels = ["SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT"]
        let fullDays = ["sunday", "monday", "tuesday", "wednesday", "thursday", "friday", "saturday"]
        
        let startDate: Date
        let count: Int
        switch viewMode {
        case .day:
            startDate = anchor
            count = 1
        case .threeDay:
            startDate = anchor
            count = 3
        case .week:
            let weekday = cal.component(.weekday, from: anchor) // 1 = Sun, 2 = Mon ... 7 = Sat
            let offsetToMonday = weekday == 1 ? -6 : (2 - weekday)
            startDate = cal.date(byAdding: .day, value: offsetToMonday, to: anchor) ?? anchor
            count = 7
        case .month:
            startDate = anchor
            count = 0
        }
        
        return (0..<count).compactMap { idx in
            guard let date = cal.date(byAdding: .day, value: idx, to: startDate) else { return nil }
            let weekdayIdx = cal.component(.weekday, from: date) - 1
            let dayNum = cal.component(.day, from: date)
            return (labels[weekdayIdx], dayNum, fullDays[weekdayIdx], date)
        }
    }
    
    private var navigationTitleText: String {
        switch viewMode {
        case .day:
            return ClassSession.headerDateLabel(for: focusedDate)
        case .threeDay:
            return "3-Day Schedule"
        case .week:
            return "Week Schedule"
        case .month:
            return ClassSession.monthYearLabel(for: focusedDate)
        }
    }
    
    private var isCurrentPeriodFocused: Bool {
        let cal = Calendar.current
        switch viewMode {
        case .day:
            return cal.isDateInToday(focusedDate)
        case .threeDay, .week:
            return visibleDays.contains { cal.isDateInToday($0.date) }
        case .month:
            let nowComps = cal.dateComponents([.year, .month], from: Date())
            let focComps = cal.dateComponents([.year, .month], from: focusedDate)
            return nowComps.year == focComps.year && nowComps.month == focComps.month
        }
    }
    
    private var pageIdentity: String {
        let cal = Calendar.current
        if viewMode == .month {
            let y = cal.component(.year, from: focusedDate)
            let m = cal.component(.month, from: focusedDate)
            return "month_\(y)_\(m)"
        }
        return "\(viewMode.rawValue)_\(ClassSession.dateString(for: visibleDays.first?.date ?? focusedDate))"
    }
    
    private func stepSchedule(forward: Bool) {
        let cal = Calendar.current
        let anchor = cal.startOfDay(for: focusedDate)
        let nextDate: Date?
        switch viewMode {
        case .day:
            nextDate = cal.date(byAdding: .day, value: forward ? 1 : -1, to: anchor)
        case .threeDay:
            nextDate = cal.date(byAdding: .day, value: forward ? 3 : -3, to: anchor)
        case .week:
            nextDate = cal.date(byAdding: .day, value: forward ? 7 : -7, to: anchor)
        case .month:
            nextDate = cal.date(byAdding: .month, value: forward ? 1 : -1, to: anchor)
        }
        guard let target = nextDate else { return }
        slideForward = forward
        ThemeManager.shared.triggerHaptic()
        withAnimation(.spring(response: 0.34, dampingFraction: 0.84)) {
            focusedDate = target
            dragOffsetX = 0
        }
    }
    
    private func jumpToToday() {
        let today = Calendar.current.startOfDay(for: Date())
        slideForward = today >= Calendar.current.startOfDay(for: focusedDate)
        ThemeManager.shared.triggerHaptic()
        withAnimation(.spring(response: 0.32, dampingFraction: 0.82)) {
            focusedDate = today
            dragOffsetX = 0
        }
    }
    
    private var horizontalSwipeGesture: some Gesture {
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
                        stepSchedule(forward: true)
                        return
                    } else if dx > 42 || predicted > 120 {
                        stepSchedule(forward: false)
                        return
                    }
                }
                withAnimation(.spring(response: 0.28, dampingFraction: 0.82)) {
                    dragOffsetX = 0
                }
            }
    }

    public var body: some View {
        let hours = visibleHours
        let firstHour = hours.first ?? 7
        
        NavigationStack {
            VStack(spacing: 0) {
                HStack(alignment: .center, spacing: 10) {
                    Text(navigationTitleText)
                        .font(.system(size: 30, weight: .bold))
                        .foregroundColor(.primary)
                        .lineLimit(1)
                        .minimumScaleFactor(0.8)
                        .accessibilityIdentifier("weekHeaderTitle")
                        .accessibilityAddTraits(.isHeader)

                    Spacer(minLength: 8)

                    if !isCurrentPeriodFocused {
                        Button(action: jumpToToday) {
                            Text("Today")
                                .font(.system(size: 13, weight: .bold))
                                .foregroundColor(Color(red: 0.04, green: 0.55, blue: 1.0))
                                .padding(.horizontal, 12)
                                .padding(.vertical, 8)
                                .liquidCapsuleGlass(specularAlpha: 0.22, shadowRadius: 8, isInteractive: true)
                        }
                        .buttonStyle(.plain)
                        .accessibilityIdentifier("weekTodayButton")
                    }

                    Menu {
                        ForEach(WeekScheduleMode.allCases) { mode in
                            Button {
                                ThemeManager.shared.triggerHaptic()
                                withAnimation(.spring(response: 0.30, dampingFraction: 0.84)) {
                                    viewMode = mode
                                }
                            } label: {
                                Label(
                                    viewMode == mode ? "\(mode.rawValue) ✓" : mode.rawValue,
                                    systemImage: mode.iconName
                                )
                            }
                            .accessibilityIdentifier("viewModeOption_\(mode.rawValue)")
                        }
                    } label: {
                        HStack(spacing: 5) {
                            Image(systemName: viewMode.iconName)
                                .font(.system(size: 12, weight: .semibold))
                            Text(viewMode.rawValue)
                                .font(.system(size: 13, weight: .bold))
                                .lineLimit(1)
                            Image(systemName: "chevron.down")
                                .font(.system(size: 9, weight: .bold))
                                .opacity(0.8)
                        }
                        .fixedSize()
                        .foregroundColor(.primary)
                        .padding(.horizontal, 12)
                        .padding(.vertical, 8)
                        .background(
                            Capsule(style: .continuous)
                                .fill(colorScheme == .dark ? AnyShapeStyle(.ultraThinMaterial) : AnyShapeStyle(Color.white.opacity(0.92)))
                                .overlay(
                                    Capsule(style: .continuous)
                                        .strokeBorder(
                                            Color.primary.opacity(colorScheme == .dark ? 0.18 : 0.10),
                                            lineWidth: 0.75
                                        )
                                )
                        )
                        .shadow(color: Color.black.opacity(colorScheme == .dark ? 0.25 : 0.08), radius: 8, x: 0, y: 3)
                        .contentShape(Capsule())
                    }
                    .buttonStyle(.plain)
                    .suppressFocusRing()
                    .accessibilityIdentifier("viewModeMenuButton")
                }
                .padding(.horizontal, 20)
                .padding(.top, 6)
                .padding(.bottom, 8)

                // Main Schedule Body (Month Grid OR 1D / 3D / Week Hourly Timeline)
                Group {
                    if viewMode == .month {
                        MonthViewGrid(
                            focusedDate: focusedDate,
                            onSelectDate: { tappedDate in
                                slideForward = tappedDate >= focusedDate
                                withAnimation(.spring(response: 0.32, dampingFraction: 0.82)) {
                                    focusedDate = tappedDate
                                    viewMode = .day
                                }
                            },
                            onShiftSession: { session, date in
                                let dateStr = ClassSession.dateString(for: date)
                                let record = store.attendanceRecord(for: session.id, courseId: session.courseId, date: dateStr)
                                let shiftIn = store.shiftInRecord(for: session.id, onDate: dateStr)
                                shiftTarget = ShiftTarget(
                                    session: session,
                                    originalDate: date,
                                    existingShift: shiftIn ?? (record?.status == .shifted ? record : nil)
                                )
                            }
                        )
                        .id(pageIdentity)
                        .offset(x: dragOffsetX)
                        .transition(
                            .asymmetric(
                                insertion: .move(edge: slideForward ? .trailing : .leading).combined(with: .opacity),
                                removal: .move(edge: slideForward ? .leading : .trailing).combined(with: .opacity)
                            )
                        )
                        .simultaneousGesture(horizontalSwipeGesture, including: .all)
                    } else {
                        GeometryReader { geo in
                            let gridWidth = max(220, geo.size.width - timeColumnWidth - 8)
                            let columnWidth = gridWidth / CGFloat(max(1, visibleDays.count))
                            
                            VStack(spacing: 0) {
                                // Days Header Row (Tap any day header to open that day's 1-Day schedule)
                                HStack(spacing: 0) {
                                    Color.clear
                                        .frame(width: timeColumnWidth, height: 28)
                                    
                                    ForEach(Array(visibleDays.enumerated()), id: \.element.date) { idx, day in
                                        let isToday = Calendar.current.isDateInToday(day.date)
                                        let isFocused = Calendar.current.isDate(day.date, inSameDayAs: focusedDate)
                                        let dayDateStr = ClassSession.dateString(for: day.date)
                                        let isHolidayDay = store.isAcademicHoliday(date: dayDateStr)
                                        
                                        Button {
                                            ThemeManager.shared.triggerHaptic()
                                            withAnimation(.spring(response: 0.3, dampingFraction: 0.82)) {
                                                focusedDate = day.date
                                                if viewMode != .day {
                                                    viewMode = .day
                                                }
                                            }
                                        } label: {
                                            VStack(spacing: 4) {
                                                HStack(spacing: 3) {
                                                    Text(day.label)
                                                        .font(.system(size: 10, weight: .semibold))
                                                        .foregroundColor(
                                                            isHolidayDay ? .green :
                                                                (isToday || isFocused ? .primary : .secondary)
                                                        )
                                                    if isHolidayDay {
                                                        Circle()
                                                            .fill(Color.green)
                                                            .frame(width: 4, height: 4)
                                                    }
                                                }
                                                
                                                Text("\(day.dateNumber)")
                                                    .font(.system(size: 15, weight: isToday || isFocused ? .bold : .medium))
                                                    .foregroundColor(isToday ? CFTheme.todayBadgeText(colorScheme) : .primary)
                                                    .frame(width: 28, height: 28)
                                                    .background(
                                                        Circle().fill(
                                                            isToday
                                                                ? CFTheme.todayBadgeFill(colorScheme)
                                                                : (isFocused && viewMode != .week ? Color.blue.opacity(0.22) : Color.clear)
                                                        )
                                                    )
                                                    .accessibilityIdentifier("weekDayNum_\(idx)")
                                            }
                                            .frame(width: columnWidth)
                                        }
                                        .buttonStyle(PlainButtonStyle())
                                        .suppressFocusRing()
                                    }
                                }
                                .padding(.trailing, 8)
                                .padding(.vertical, 6)
                                .background(CFTheme.screenBackground(colorScheme))
                                .contentShape(Rectangle())
                                .simultaneousGesture(horizontalSwipeGesture, including: .all)
                                
                                // Untimed Tasks Row (shown only when a visible day has tasks without a specific due time)
                                let visibleUntimedTasks = visibleDays.map { day in
                                    store.tasks(forDate: day.date).filter { $0.dueMinutes == nil }
                                }
                                if visibleUntimedTasks.contains(where: { !$0.isEmpty }) {
                                    HStack(alignment: .top, spacing: 0) {
                                        Text("TASKS")
                                            .font(.system(size: 8.5, weight: .bold))
                                            .foregroundColor(.secondary)
                                            .frame(width: timeColumnWidth, alignment: .trailing)
                                            .padding(.trailing, 6)
                                            .padding(.top, 5)

                                        HStack(alignment: .top, spacing: 0) {
                                            ForEach(Array(visibleDays.enumerated()), id: \.element.date) { idx, _ in
                                                let dayTasks = visibleUntimedTasks[idx]
                                                VStack(spacing: 3) {
                                                    ForEach(dayTasks) { task in
                                                        WeekUntimedTaskChip(
                                                            task: task,
                                                            course: task.courseId.flatMap { store.course(for: $0) },
                                                            compact: viewMode == .week,
                                                            onToggle: { store.toggleTask(id: task.id) },
                                                            onEdit: { NavigationCoordinator.shared.activeSheet = .editTask(task) },
                                                            onDelete: { taskPendingDelete = task }
                                                        )
                                                    }
                                                }
                                                .frame(width: columnWidth, alignment: .top)
                                            }
                                        }
                                        .frame(width: gridWidth)
                                    }
                                    .padding(.trailing, 8)
                                    .padding(.bottom, 6)
                                    .background(CFTheme.screenBackground(colorScheme))

                                    Divider()
                                        .background(CFTheme.hairline(colorScheme))
                                }

                                // Timetable Vertical Scroll Grid (Full 24h)
                                ScrollViewReader { scrollProxy in
                                    ScrollView(.vertical, showsIndicators: false) {
                                        HStack(alignment: .top, spacing: 0) {
                                            // Time Labels Column (Stationary across horizontal swipes)
                                            VStack(spacing: 0) {
                                                ForEach(hours, id: \.self) { hour in
                                                    Text(String(format: "%02d:00", hour))
                                                        .font(.system(size: 10, weight: .medium))
                                                        .monospacedDigit()
                                                        .foregroundColor(colorScheme == .dark ? Color.white.opacity(0.56) : Color(red: 0.235, green: 0.235, blue: 0.263).opacity(0.72))
                                                        .frame(width: timeColumnWidth, height: hourHeight, alignment: .topTrailing)
                                                        .padding(.trailing, 6)
                                                        .offset(y: hour == 0 ? 1 : -6)
                                                        .id(hour)
                                                        .accessibilityIdentifier("weekHour_\(hour)")
                                                }
                                            }
                                            
                                            // Day Columns & Grid Lines
                                            ZStack(alignment: .topLeading) {
                                                VStack(spacing: 0) {
                                                    ForEach(hours, id: \.self) { _ in
                                                        Divider()
                                                            .background(CFTheme.hairline(colorScheme))
                                                            .frame(height: hourHeight, alignment: .top)
                                                    }
                                                }
                                                .frame(width: gridWidth)
                                                
                                                HStack(spacing: 0) {
                                                    ForEach(visibleDays, id: \.date) { day in
                                                        let dayDateStr = ClassSession.dateString(for: day.date)
                                                        let daySessions = store.sessions(forDate: day.date)
                                                        let dayExams = store.exams(forDate: day.date)
                                                        let dayTimedTasks = store.tasks(forDate: day.date).filter { $0.dueMinutes != nil }
                                                        let isAcademicHolidayDay = store.isAcademicHoliday(date: dayDateStr)
                                                        let placedBlocks = WeekDayLayout.layout(
                                                            sessions: daySessions,
                                                            exams: dayExams,
                                                            timedTasks: dayTimedTasks
                                                        )
                                                        
                                                        let density: WeekBlockDensity = {
                                                            switch viewMode {
                                                            case .day: return .expanded
                                                            case .threeDay: return .medium
                                                            case .week, .month: return .compact
                                                            }
                                                        }()
                                                        
                                                        ZStack(alignment: .topLeading) {
                                                            Rectangle()
                                                                .strokeBorder(CFTheme.hairline(colorScheme), lineWidth: 0.5)
                                                            
                                                            ForEach(placedBlocks) { placed in
                                                                let laneWidth = columnWidth / CGFloat(max(1, placed.laneCount))
                                                                let xOffset = CGFloat(placed.laneIndex) * laneWidth
                                                                let topOffset = CGFloat(placed.startMinutes - (firstHour * 60)) * (hourHeight / 60.0)
                                                                let rawHeight = CGFloat(placed.endMinutes - placed.startMinutes) * (hourHeight / 60.0)
                                                                let blockHeight = max(28, rawHeight - 2)

                                                                Group {
                                                                    switch placed.kind {
                                                                    case .session(let session):
                                                                        let course = store.course(for: session.courseId)
                                                                        let record = store.attendanceRecord(for: session.id, courseId: session.courseId, date: dayDateStr)
                                                                        let shiftIn = store.shiftInRecord(for: session.id, onDate: dayDateStr)
                                                                        WeekSessionBlockView(
                                                                            session: session,
                                                                            course: course,
                                                                            record: record,
                                                                            isShifted: shiftIn != nil || record?.status == .shifted,
                                                                            isHoliday: isAcademicHolidayDay,
                                                                            density: density,
                                                                            blockHeight: blockHeight,
                                                                            onSelectStatus: { newStatus in
                                                                                store.markAttendance(
                                                                                    classId: session.id,
                                                                                    courseId: session.courseId,
                                                                                    date: dayDateStr,
                                                                                    status: newStatus
                                                                                )
                                                                            },
                                                                            onShift: {
                                                                                shiftTarget = ShiftTarget(
                                                                                    session: session,
                                                                                    originalDate: day.date,
                                                                                    existingShift: shiftIn ?? (record?.status == .shifted ? record : nil)
                                                                                )
                                                                            },
                                                                            onRestoreShift: {
                                                                                store.restoreShift(
                                                                                    classId: session.id,
                                                                                    courseId: session.courseId,
                                                                                    onDate: day.date
                                                                                )
                                                                            },
                                                                            onClearAttendance: {
                                                                                store.removeAttendance(
                                                                                    classId: session.id,
                                                                                    courseId: session.courseId,
                                                                                    date: dayDateStr
                                                                                )
                                                                            },
                                                                            onSelectCourse: {
                                                                                NavigationCoordinator.shared.selectedCourseForDetail = course
                                                                            }
                                                                        )

                                                                    case .exam(let exam):
                                                                        let course = exam.courseId.flatMap { store.course(for: $0) }
                                                                        WeekExamBlockView(
                                                                            exam: exam,
                                                                            course: course,
                                                                            density: density,
                                                                            blockHeight: blockHeight,
                                                                            onToggleComplete: { store.toggleExamCompleted(id: exam.id) },
                                                                            onEdit: { NavigationCoordinator.shared.activeSheet = .editExam(exam) },
                                                                            onDelete: { examPendingDelete = exam },
                                                                            onSelectCourse: course.map { c in
                                                                                { NavigationCoordinator.shared.selectedCourseForDetail = c }
                                                                            }
                                                                        )

                                                                    case .task(let task):
                                                                        let course = task.courseId.flatMap { store.course(for: $0) }
                                                                        WeekTaskBlockView(
                                                                            task: task,
                                                                            course: course,
                                                                            density: density,
                                                                            blockHeight: blockHeight,
                                                                            onToggleComplete: { store.toggleTask(id: task.id) },
                                                                            onEdit: { NavigationCoordinator.shared.activeSheet = .editTask(task) },
                                                                            onDelete: { taskPendingDelete = task },
                                                                            onSelectCourse: course.map { c in
                                                                                { NavigationCoordinator.shared.selectedCourseForDetail = c }
                                                                            }
                                                                        )
                                                                    }
                                                                }
                                                                .frame(width: laneWidth)
                                                                .offset(x: xOffset, y: max(0, topOffset))
                                                            }
                                                            
                                                            if Calendar.current.isDateInToday(day.date) {
                                                                let comps = Calendar.current.dateComponents([.hour, .minute], from: Date())
                                                                let nowMinutes = (comps.hour ?? 0) * 60 + (comps.minute ?? 0)
                                                                let nowOffset = CGFloat(nowMinutes - (firstHour * 60)) * (hourHeight / 60.0)
                                                                HStack(spacing: 0) {
                                                                    Circle()
                                                                        .fill(Color.red)
                                                                        .frame(width: 6, height: 6)
                                                                    Rectangle()
                                                                        .fill(Color.red.opacity(0.85))
                                                                        .frame(height: 1.5)
                                                                }
                                                                .offset(x: -3, y: max(0, nowOffset - 3))
                                                                .allowsHitTesting(false)
                                                            }
                                                        }
                                                        .frame(width: columnWidth)
                                                    }
                                                }
                                                .frame(width: gridWidth)
                                            }
                                            .id(pageIdentity)
                                            .offset(x: dragOffsetX)
                                            .transition(
                                                .asymmetric(
                                                    insertion: .move(edge: slideForward ? .trailing : .leading).combined(with: .opacity),
                                                    removal: .move(edge: slideForward ? .leading : .trailing).combined(with: .opacity)
                                                )
                                            )
                                        }
                                        .padding(.trailing, 8)
                                        .padding(.bottom, 120)
                                    }
                                    .onAppear {
                                        if !hasScrolledInitially {
                                            hasScrolledInitially = true
                                            DispatchQueue.main.async {
                                                scrollProxy.scrollTo(initialScrollHour, anchor: .top)
                                            }
                                        }
                                    }
                                    .onChange(of: viewMode) { _, newMode in
                                        if newMode != .month {
                                            DispatchQueue.main.asyncAfter(deadline: .now() + 0.05) {
                                                scrollProxy.scrollTo(initialScrollHour, anchor: .top)
                                            }
                                        }
                                    }
                                    .contentShape(Rectangle())
                                    .simultaneousGesture(horizontalSwipeGesture, including: .all)
                                }
                            }
                        }
                    }
                }
            }
            #if os(iOS)
            .toolbar(.hidden, for: .navigationBar)
            #endif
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

private enum WeekBlockDensity {
    case compact   // 7-day Week view
    case medium    // 3-day view
    case expanded  // 1-day view
}

private struct WeekSessionBlockView: View {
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

// MARK: - Week Timeline Overlap Layout + Task / Exam Block Views

private struct WeekPlacedBlock: Identifiable {
    enum Kind {
        case session(ClassSession)
        case exam(ExamItem)
        case task(TaskItem)
    }

    let id: String
    let startMinutes: Int
    let endMinutes: Int
    let orderWeight: Int
    let kind: Kind
    var laneIndex: Int = 0
    var laneCount: Int = 1
}

private enum WeekDayLayout {
    static func layout(
        sessions: [ClassSession],
        exams: [ExamItem],
        timedTasks: [TaskItem]
    ) -> [WeekPlacedBlock] {
        var raw: [WeekPlacedBlock] = []

        for s in sessions {
            let start = max(0, min(23 * 60 + 30, s.startMinutes))
            let end = min(24 * 60, max(start + 30, s.endMinutes))
            raw.append(WeekPlacedBlock(
                id: "s_\(s.id)_\(s.startTime)",
                startMinutes: start,
                endMinutes: end,
                orderWeight: 0,
                kind: .session(s)
            ))
        }

        for e in exams {
            let start = max(0, min(23 * 60, e.startMinutes))
            let end = min(24 * 60, start + 75)
            raw.append(WeekPlacedBlock(
                id: "e_\(e.id)",
                startMinutes: start,
                endMinutes: end,
                orderWeight: 1,
                kind: .exam(e)
            ))
        }

        for t in timedTasks {
            guard let dueMins = t.dueMinutes else { continue }
            // Keep late evening deadlines like 23:59 comfortably inside the 24h timeline bottom bound.
            let visualStart = min(23 * 60 + 18, max(0, dueMins))
            let visualEnd = min(24 * 60, visualStart + 42)
            raw.append(WeekPlacedBlock(
                id: "t_\(t.id)",
                startMinutes: visualStart,
                endMinutes: visualEnd,
                orderWeight: 2,
                kind: .task(t)
            ))
        }

        raw.sort { lhs, rhs in
            if lhs.startMinutes != rhs.startMinutes { return lhs.startMinutes < rhs.startMinutes }
            if lhs.endMinutes != rhs.endMinutes { return lhs.endMinutes < rhs.endMinutes }
            return lhs.orderWeight < rhs.orderWeight
        }

        guard !raw.isEmpty else { return [] }

        // Partition into connected overlapping clusters so non-overlapping classes keep full column width.
        var output: [WeekPlacedBlock] = []
        var cluster: [WeekPlacedBlock] = []
        var clusterMaxEnd = -1

        func finalizeCluster(_ items: [WeekPlacedBlock]) {
            guard !items.isEmpty else { return }
            var laneEnds: [Int] = []
            var assigned = items
            for idx in assigned.indices {
                let itemStart = assigned[idx].startMinutes
                if let reusable = laneEnds.firstIndex(where: { $0 <= itemStart }) {
                    assigned[idx].laneIndex = reusable
                    laneEnds[reusable] = assigned[idx].endMinutes
                } else {
                    assigned[idx].laneIndex = laneEnds.count
                    laneEnds.append(assigned[idx].endMinutes)
                }
            }
            let totalLanes = max(1, laneEnds.count)
            for idx in assigned.indices {
                assigned[idx].laneCount = totalLanes
            }
            output.append(contentsOf: assigned)
        }

        for block in raw {
            if cluster.isEmpty || block.startMinutes < clusterMaxEnd {
                cluster.append(block)
                clusterMaxEnd = max(clusterMaxEnd, block.endMinutes)
            } else {
                finalizeCluster(cluster)
                cluster = [block]
                clusterMaxEnd = block.endMinutes
            }
        }
        finalizeCluster(cluster)
        return output
    }
}

private struct WeekExamBlockView: View {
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

private struct WeekTaskBlockView: View {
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

private struct WeekUntimedTaskChip: View {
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

private struct WeekBlockStyle {
    let fill: Color
    let border: Color
    let stripe: Color
    let title: Color
    let expandedTitle: Color
    let subtitle: Color

    static func make(
        hex: String,
        isDark: Bool,
        isSuspended: Bool,
        isEmphasizedBorder: Bool = false
    ) -> WeekBlockStyle {
        let (r, g, b) = parseRGB(hex: hex)
        let (h, s, v) = rgbToHSV(r: r, g: g, b: b)
        let isChromatic = s > 0.12

        if isDark {
            let accentSat = isChromatic ? min(0.94, max(0.52, s * 1.06)) : s
            let accentVal = max(0.92, v)
            let (ar, ag, ab) = hsvToRGB(h: h, s: accentSat, v: accentVal)
            let accent = Color(red: ar, green: ag, blue: ab)
            let t = isSuspended ? 0.11 : 0.25
            let base = 16.0 / 255.0
            let baseB = 19.0 / 255.0
            let fill = Color(
                red: base + (ar - base) * t,
                green: base + (ag - base) * t,
                blue: baseB + (ab - baseB) * t
            )
            let borderAlpha: Double = isEmphasizedBorder ? 0.78 : (isSuspended ? 0.28 : 0.46)
            let title = Color(
                red: ar + (1.0 - ar) * 0.36,
                green: ag + (1.0 - ag) * 0.36,
                blue: ab + (1.0 - ab) * 0.36
            ).opacity(isSuspended ? 0.60 : 1.0)
            return WeekBlockStyle(
                fill: fill,
                border: accent.opacity(borderAlpha),
                stripe: accent.opacity(isSuspended ? 0.48 : 0.98),
                title: title,
                expandedTitle: Color.white.opacity(isSuspended ? 0.62 : 0.96),
                subtitle: Color.white.opacity(isSuspended ? 0.45 : 0.78)
            )
        } else {
            let accentSat = isChromatic ? min(0.92, max(0.45, s * 1.04)) : s
            let accentVal = min(0.86, v)
            let (ar, ag, ab) = hsvToRGB(h: h, s: accentSat, v: accentVal)
            let accent = Color(red: ar, green: ag, blue: ab)
            let t = isSuspended ? 0.08 : 0.15
            let fill = Color(
                red: 1.0 + (ar - 1.0) * t,
                green: 1.0 + (ag - 1.0) * t,
                blue: 1.0 + (ab - 1.0) * t
            )
            let borderAlpha: Double = isEmphasizedBorder ? 0.68 : (isSuspended ? 0.22 : 0.34)
            let titleSat = isChromatic ? max(0.62, s) : s
            let titleVal = min(0.46, v)
            let (tr, tg, tb) = hsvToRGB(h: h, s: titleSat, v: titleVal)
            let title = Color(red: tr, green: tg, blue: tb).opacity(isSuspended ? 0.58 : 1.0)
            let darkBase = 28.0 / 255.0
            let subtitle = Color(
                red: tr + (darkBase - tr) * 0.35,
                green: tg + (darkBase - tg) * 0.35,
                blue: tb + (darkBase - tb) * 0.35
            ).opacity(isSuspended ? 0.45 : 0.78)
            return WeekBlockStyle(
                fill: fill,
                border: accent.opacity(borderAlpha),
                stripe: accent.opacity(isSuspended ? 0.45 : 0.95),
                title: title,
                expandedTitle: Color(red: 17.0 / 255.0, green: 17.0 / 255.0, blue: 19.0 / 255.0).opacity(isSuspended ? 0.58 : 0.95),
                subtitle: subtitle
            )
        }
    }

    private static func parseRGB(hex: String) -> (Double, Double, Double) {
        let clean = hex.trimmingCharacters(in: CharacterSet.alphanumerics.inverted)
        var value: UInt64 = 0
        Scanner(string: clean).scanHexInt64(&value)
        switch clean.count {
        case 3:
            return (
                Double((value >> 8) * 17) / 255.0,
                Double(((value >> 4) & 0xF) * 17) / 255.0,
                Double((value & 0xF) * 17) / 255.0
            )
        case 6, 8:
            return (
                Double((value >> 16) & 0xFF) / 255.0,
                Double((value >> 8) & 0xFF) / 255.0,
                Double(value & 0xFF) / 255.0
            )
        default:
            return (10.0 / 255.0, 132.0 / 255.0, 1.0)
        }
    }

    private static func rgbToHSV(r: Double, g: Double, b: Double) -> (Double, Double, Double) {
        let maxC = max(r, max(g, b))
        let minC = min(r, min(g, b))
        let delta = maxC - minC
        var h: Double = 0
        if delta > 0.0001 {
            if maxC == r {
                h = ((g - b) / delta).truncatingRemainder(dividingBy: 6)
            } else if maxC == g {
                h = ((b - r) / delta) + 2
            } else {
                h = ((r - g) / delta) + 4
            }
            h *= 60
            if h < 0 { h += 360 }
        }
        let s = maxC > 0.0001 ? delta / maxC : 0
        return (h, s, maxC)
    }

    private static func hsvToRGB(h: Double, s: Double, v: Double) -> (Double, Double, Double) {
        let c = v * s
        let x = c * (1 - abs((h / 60).truncatingRemainder(dividingBy: 2) - 1))
        let m = v - c
        let (r1, g1, b1): (Double, Double, Double)
        switch h {
        case 0..<60: (r1, g1, b1) = (c, x, 0)
        case 60..<120: (r1, g1, b1) = (x, c, 0)
        case 120..<180: (r1, g1, b1) = (0, c, x)
        case 180..<240: (r1, g1, b1) = (0, x, c)
        case 240..<300: (r1, g1, b1) = (x, 0, c)
        default: (r1, g1, b1) = (c, 0, x)
        }
        return (r1 + m, g1 + m, b1 + m)
    }
}
