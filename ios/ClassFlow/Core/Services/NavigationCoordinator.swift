import SwiftUI

public enum ActiveSheet: Identifiable, Equatable {
    case addClass
    case editClass(ClassSession)
    case addCourse
    case editCourse(Course)
    case addTask
    case editTask(TaskItem)
    case addExam
    case editExam(ExamItem)
    case addSemester
    case addHoliday
    case ai
    case geminiSetup
    case courseDetail(Course)
    
    public var id: String {
        switch self {
        case .addClass: return "addClass"
        case .editClass(let s): return "editClass_\(s.id)"
        case .addCourse: return "addCourse"
        case .editCourse(let c): return "editCourse_\(c.id)"
        case .addTask: return "addTask"
        case .editTask(let t): return "editTask_\(t.id)"
        case .addExam: return "addExam"
        case .editExam(let e): return "editExam_\(e.id)"
        case .addSemester: return "addSemester"
        case .addHoliday: return "addHoliday"
        case .ai: return "ai"
        case .geminiSetup: return "geminiSetup"
        case .courseDetail(let c): return "course_\(c.id)"
        }
    }
}

@MainActor
public final class NavigationCoordinator: ObservableObject {
    public static let shared = NavigationCoordinator()
    
    @Published public var selectedTabIndex: Int = 0 // Default to Today
    @Published public var activeSheet: ActiveSheet? = nil
    @Published public var showingActionMenu: Bool = false
    @Published public var isSettingsSearchOpen: Bool = false
    @Published public var settingsSearchQuery: String = ""
    
    public var showingAddClassSheet: Bool {
        get { activeSheet == .addClass }
        set { activeSheet = newValue ? .addClass : nil }
    }
    public var showingAddCourseSheet: Bool {
        get { activeSheet == .addCourse }
        set { activeSheet = newValue ? .addCourse : nil }
    }
    public var showingAddTaskSheet: Bool {
        get { activeSheet == .addTask }
        set { activeSheet = newValue ? .addTask : nil }
    }
    public var showingAddExamSheet: Bool {
        get { activeSheet == .addExam }
        set { activeSheet = newValue ? .addExam : nil }
    }
    public var showingAddSemesterSheet: Bool {
        get { activeSheet == .addSemester }
        set { activeSheet = newValue ? .addSemester : nil }
    }
    public var showingAddHolidaySheet: Bool {
        get { activeSheet == .addHoliday }
        set { activeSheet = newValue ? .addHoliday : nil }
    }
    public var showingAiSheet: Bool {
        get { activeSheet == .ai }
        set { activeSheet = newValue ? .ai : nil }
    }
    public var showingGeminiSetupSheet: Bool {
        get { activeSheet == .geminiSetup }
        set { activeSheet = newValue ? .geminiSetup : nil }
    }
    public var selectedCourseForDetail: Course? {
        get {
            if case .courseDetail(let c) = activeSheet { return c }
            return nil
        }
        set {
            if let c = newValue { activeSheet = .courseDetail(c) }
            else if case .courseDetail = activeSheet { activeSheet = nil }
        }
    }
    
    public init() {}
    
    public func selectTab(_ index: Int) {
        withAnimation(.interpolatingSpring(stiffness: 350, damping: 25)) {
            selectedTabIndex = index
            showingActionMenu = false
            if index != 3 {
                isSettingsSearchOpen = false
                settingsSearchQuery = ""
            }
        }
    }
    
    public func toggleActionMenu() {
        withAnimation(.spring(response: 0.35, dampingFraction: 0.76)) {
            showingActionMenu.toggle()
        }
    }
    
    public func toggleSettingsSearch() {
        withAnimation(.spring(response: 0.28, dampingFraction: 0.78)) {
            isSettingsSearchOpen.toggle()
            if !isSettingsSearchOpen {
                settingsSearchQuery = ""
            }
        }
    }
}
