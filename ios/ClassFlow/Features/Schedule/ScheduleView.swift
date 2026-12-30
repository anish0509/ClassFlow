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
