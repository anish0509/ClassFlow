import SwiftUI
#if canImport(UIKit)
import UIKit
#endif

public enum AppTab: Int, CaseIterable, Identifiable {
    case today = 0
    case week = 1
    case classes = 2
    case settings = 3
    case action = 4
    
    public var id: Int { rawValue }
    
    public var title: String {
        switch self {
        case .today: "Home"
        case .week: "Schedule"
        case .classes: "Courses"
        case .settings: "Settings"
        case .action: "Add"
        }
    }
    
    public var icon: String {
        switch self {
        case .today: "TabHome"
        case .week: "calendar"
        case .classes: "books.vertical"
        case .settings: "TabSettings"
        case .action: "plus"
        }
    }
}

public struct ContentView: View {
    @ObservedObject public var nav = NavigationCoordinator.shared
    @ObservedObject public var theme = ThemeManager.shared
    @ObservedObject public var store = TimetableStore.shared
    @Environment(\.colorScheme) private var colorScheme
    
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var selectedTab: AppTab = .today
    
    @State private var actionFrame: CGRect = .zero

    private let addActions: [(title: String, icon: String, badgeColor: Color)] = [
        (title: "Add Class Session", icon: "calendar.badge.clock", badgeColor: Color(red: 0.0, green: 0.55, blue: 1.0)),
        (title: "Add Course", icon: "book.closed.fill", badgeColor: Color(red: 0.62, green: 0.35, blue: 0.95)),
        (title: "Add Task / Assignment", icon: "checkmark.circle.fill", badgeColor: Color(red: 1.0, green: 0.58, blue: 0.0)),
        (title: "Add Exam / Test", icon: "pencil.and.list.clipboard", badgeColor: Color(red: 1.0, green: 0.22, blue: 0.37)),
        (title: "Add Holiday", icon: "sun.max.fill", badgeColor: Color(red: 0.20, green: 0.78, blue: 0.35)),
        (title: "Add Semester", icon: "calendar.badge.plus", badgeColor: Color(red: 0.18, green: 0.80, blue: 0.78))
    ]
    
    public init() {}
    
    public var body: some View {
        TabView(selection: $selectedTab) {
            Tab("Home", image: "TabHome", value: AppTab.today) {
                HomeView(
                    onOpenAdd: { nav.showingAddClassSheet = true },
                    onOpenAi: { nav.showingAiSheet = true }
                )
            }
            Tab("Schedule", systemImage: "calendar", value: AppTab.week) {
                WeekView()
            }
            Tab("Courses", systemImage: "books.vertical", value: AppTab.classes) {
                ClassesView()
            }
            Tab("Settings", image: "TabSettings", value: AppTab.settings) {
                SettingsView()
            }
            #if compiler(>=6.4)
            if #available(iOS 27.0, macOS 27.0, *) {
                Tab(
                    selectedTab == .settings ? "Search" : "Add",
                    systemImage: selectedTab == .settings ? "magnifyingglass" : (nav.showingActionMenu ? "xmark" : "plus"),
                    value: AppTab.action,
                    role: .prominent
                ) {
                    Color.clear
                }
            } else {
                Tab(
                    selectedTab == .settings ? "Search" : "Add",
                    systemImage: selectedTab == .settings ? "magnifyingglass" : (nav.showingActionMenu ? "xmark" : "plus"),
                    value: AppTab.action,
                    role: .search
                ) {
                    Color.clear
                }
            }
            #else
            Tab(
                selectedTab == .settings ? "Search" : "Add",
                systemImage: selectedTab == .settings ? "magnifyingglass" : (nav.showingActionMenu ? "xmark" : "plus"),
                value: AppTab.action,
                role: .search
            ) {
                Color.clear
            }
            #endif
        }
        #if os(iOS)
        .background(ActionTabLocator(frame: $actionFrame, active: nav.showingActionMenu || nav.isSettingsSearchOpen))
        #endif
        .ignoresSafeArea(.keyboard, edges: .bottom)
        .symbolRenderingMode(.hierarchical)
        .tint(Color.accentColor)
        .preferredColorScheme(theme.isDarkMode ? .dark : .light)
        .overlay {
            AddDropletMenuOverlay(
                isOpen: $nav.showingActionMenu,
                actions: addActions,
                source: actionFrame,
                onSelectAction: { title in
                    handleActionSelected(title)
                }
            )
        }
        .overlay(alignment: .bottom) {
            SettingsSearchPopupOverlay(
                isOpen: $nav.isSettingsSearchOpen,
                query: $nav.settingsSearchQuery,
                visible: selectedTab == .settings,
                source: actionFrame
            )
        }
        .sheet(item: $nav.activeSheet) { sheet in
            Group {
                switch sheet {
                case .addClass:
                    AddClassDialog()
                case .editClass(let session):
                    AddClassDialog(editingSession: session)
                case .addCourse:
                    AddCourseDialog()
                case .editCourse(let course):
                    AddCourseDialog(editingCourse: course)
                case .addTask:
                    AddTaskDialog()
                case .editTask(let task):
                    AddTaskDialog(editingTask: task)
                case .addExam:
                    AddExamDialog()
                case .editExam(let exam):
                    AddExamDialog(editingExam: exam)
                case .addSemester:
                    AddSemesterDialog()
                case .addHoliday:
                    AddHolidayDialog()
                case .ai:
                    FlowAiView()
                case .geminiSetup:
                    GeminiSetupSheet()
                case .courseDetail(let course):
                    CourseDetailView(course: course)
                }
            }
            .preferredColorScheme(theme.isDarkMode ? .dark : .light)
            .presentationDragIndicator(.visible)
        }
        .transaction { transaction in
            if reduceMotion {
                transaction.animation = nil
                transaction.disablesAnimations = true
            }
        }
        #if !os(iOS)
        .onOpenURL { url in
            handleIncomingURL(url)
        }
        #endif
        .onChange(of: selectedTab) { oldTab, newTab in
            if newTab == .action {
                selectedTab = oldTab
                #if canImport(UIKit)
                UIImpactFeedbackGenerator(style: .medium).impactOccurred()
                #endif
                if oldTab == .settings {
                    nav.toggleSettingsSearch()
                } else {
                    nav.showingActionMenu.toggle()
                }
            } else {
                nav.selectedTabIndex = newTab.rawValue
                if newTab != .settings {
                    nav.isSettingsSearchOpen = false
                }
            }
        }
        .onChange(of: nav.selectedTabIndex) { _, newIndex in
            if let tab = AppTab(rawValue: newIndex), tab != selectedTab {
                withAnimation(.spring(response: 0.32, dampingFraction: 0.78)) {
                    selectedTab = tab
                }
            }
        }
    }
    
    private func handleActionSelected(_ title: String) {
        #if canImport(UIKit)
        UIImpactFeedbackGenerator(style: .light).impactOccurred()
        #endif
        switch title {
        case "Add Class Session":
            nav.activeSheet = .addClass
        case "Add Course":
            nav.activeSheet = .addCourse
        case "Add Task / Assignment":
            nav.activeSheet = .addTask
        case "Add Exam / Test":
            nav.activeSheet = .addExam
        case "Add Holiday":
            nav.activeSheet = .addHoliday
        case "Add Semester":
            nav.activeSheet = .addSemester
        default:
            break
        }
    }
}

// MARK: - Add Menu

struct AddDropletMenuOverlay: View {
    @Binding var isOpen: Bool
    let actions: [(title: String, icon: String, badgeColor: Color)]
    let source: CGRect
    let onSelectAction: (String) -> Void

    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    @State private var keepMounted: Bool = false
    @State private var scrimProgress: Double = 0
    @State private var unmountTask: Task<Void, Never>? = nil

    private var scrimOpacity: Double {
        (colorScheme == .dark ? 0.60 : 0.24) * scrimProgress
    }

    var body: some View {
        GeometryReader { geometry in
            let globalFrame = geometry.frame(in: .global)
            let hasValidSource = !source.isEmpty && source.maxX <= globalFrame.maxX + 4 && source.minY > globalFrame.minY
            let trailingPad: CGFloat = hasValidSource
                ? max(16, min(28, globalFrame.maxX - source.maxX))
                : 20
            let bottomPad: CGFloat = hasValidSource
                ? max(66, min(110, (globalFrame.maxY - geometry.safeAreaInsets.bottom) - source.minY + 14))
                : 78

            ZStack(alignment: .bottomTrailing) {
                if keepMounted || scrimProgress > 0.002 {
                    Color.black
                        .opacity(scrimOpacity)
                        .ignoresSafeArea()
                        .onTapGesture { isOpen = false }
                        .allowsHitTesting(isOpen)
                        .accessibilityHidden(true)
                }

                if keepMounted {
                    pillStack
                        .padding(.trailing, trailingPad)
                        .padding(.bottom, bottomPad)
                        .allowsHitTesting(isOpen)
                        .accessibilityAction(.escape) { isOpen = false }
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomTrailing)
            .animation(nil, value: keepMounted)
            .animation(nil, value: trailingPad)
            .animation(nil, value: bottomPad)
        }
        .allowsHitTesting(isOpen || scrimProgress > 0.002)
        .onChange(of: isOpen, initial: true) { _, open in
            unmountTask?.cancel()
            unmountTask = nil
            if open {
                keepMounted = true
                if reduceMotion {
                    scrimProgress = 1
                } else {
                    withAnimation(.easeOut(duration: 0.26)) {
                        scrimProgress = 1
                    }
                }
            } else {
                if reduceMotion {
                    scrimProgress = 0
                    keepMounted = false
                } else {
                    withAnimation(.easeIn(duration: 0.20)) {
                        scrimProgress = 0
                    }
                    unmountTask = Task { @MainActor in
                        try? await Task.sleep(nanoseconds: 290_000_000)
                        guard !Task.isCancelled, !isOpen else { return }
                        keepMounted = false
                    }
                }
            }
        }
        .onDisappear {
            unmountTask?.cancel()
            unmountTask = nil
        }
    }

    @ViewBuilder
    private var pillStack: some View {
        let stack = VStack(alignment: .trailing, spacing: 9) {
            ForEach(Array(actions.enumerated()), id: \.offset) { index, item in
                let indexFromBottom = (actions.count - 1) - index
                LiquidAddPillButton(
                    title: item.title,
                    icon: item.icon,
                    badgeColor: item.badgeColor,
                    indexFromBottom: indexFromBottom,
                    indexFromTop: index,
                    isOpen: isOpen,
                    isDark: colorScheme == .dark,
                    reduceMotion: reduceMotion
                ) {
                    triggerSelection(item.title)
                }
            }
        }

        if #available(iOS 26, macOS 26, *) {
            GlassEffectContainer(spacing: 4) {
                stack
            }
        } else {
            stack
        }
    }

    private func triggerSelection(_ title: String) {
        guard isOpen else { return }
        isOpen = false
        onSelectAction(title)
    }
}

private struct LiquidAddPillButton: View {
    let title: String
    let icon: String
    let badgeColor: Color
    let indexFromBottom: Int
    let indexFromTop: Int
    let isOpen: Bool
    let isDark: Bool
    let reduceMotion: Bool
    let onTap: () -> Void

    @State private var moveProgress: CGFloat = 0
    @State private var scaleXProgress: CGFloat = 0
    @State private var scaleYProgress: CGFloat = 0
    @State private var opacityProgress: Double = 0
    @State private var animTask: Task<Void, Never>? = nil

    private var currentScaleX: CGFloat {
        max(0.4, 0.66 + (1.0 - 0.66) * scaleXProgress)
    }

    private var currentScaleY: CGFloat {
        max(0.4, 0.68 + (1.0 - 0.68) * scaleYProgress)
    }

    var body: some View {
        Button(action: onTap) {
            HStack(spacing: 11) {
                Image(systemName: icon)
                    .font(.system(size: 16.5, weight: .semibold))
                    .symbolRenderingMode(.hierarchical)
                    .foregroundStyle(badgeColor)
                    .frame(width: 20)
                Text(title)
                    .font(.system(size: 15.5, weight: .medium))
                    .foregroundStyle(isDark ? Color.white : Color(red: 0.04, green: 0.06, blue: 0.09))
                    .lineLimit(1)
                    .fixedSize(horizontal: true, vertical: false)
            }
            .padding(.leading, 18)
            .padding(.trailing, 22)
            .frame(minHeight: 50)
            .contentShape(Capsule(style: .continuous))
        }
        .buttonStyle(LiquidAddPillButtonStyle())
        .liquidCapsuleGlass(isInteractive: true)
        .shadow(
            color: Color.black.opacity(isDark ? 0.36 : 0.10),
            radius: 14,
            x: 0,
            y: 6
        )
        .scaleEffect(x: currentScaleX, y: currentScaleY, anchor: .trailing)
        .offset(
            x: 32 * (1 - moveProgress),
            y: 12 * (1 - moveProgress)
        )
        .opacity(min(1, max(0, opacityProgress)))
        .onAppear {
            if isOpen {
                runOpenAnimation()
            }
        }
        .onChange(of: isOpen) { _, open in
            if open {
                runOpenAnimation()
            } else {
                runCloseAnimation()
            }
        }
        .onDisappear {
            animTask?.cancel()
            animTask = nil
        }
    }

    private func runOpenAnimation() {
        animTask?.cancel()
        if opacityProgress < 0.01 {
            moveProgress = 0
            scaleXProgress = 0
            scaleYProgress = 0
        }
        if reduceMotion {
            moveProgress = 1
            scaleXProgress = 1
            scaleYProgress = 1
            opacityProgress = 1
            return
        }
        let openDelayNs = UInt64(max(0, indexFromBottom)) * 34_000_000
        animTask = Task { @MainActor in
            if openDelayNs > 0 {
                try? await Task.sleep(nanoseconds: openDelayNs)
                guard !Task.isCancelled, isOpen else { return }
            }
            // Coupled second-order springs matching Android's Option 3 elastic overshoot (stiffness 270/245/310)
            withAnimation(.interpolatingSpring(mass: 1.0, stiffness: 270, damping: 18.4, initialVelocity: 0)) {
                moveProgress = 1
            }
            withAnimation(.interpolatingSpring(mass: 1.0, stiffness: 245, damping: 16.3, initialVelocity: 0)) {
                scaleXProgress = 1
            }
            withAnimation(.interpolatingSpring(mass: 1.0, stiffness: 310, damping: 21.1, initialVelocity: 0)) {
                scaleYProgress = 1
            }
            withAnimation(.easeOut(duration: 0.17)) {
                opacityProgress = 1
            }
        }
    }

    private func runCloseAnimation() {
        animTask?.cancel()
        if reduceMotion {
            moveProgress = 0
            scaleXProgress = 0
            scaleYProgress = 0
            opacityProgress = 0
            return
        }
        let closeDelayNs = UInt64(max(0, indexFromTop)) * 16_000_000
        animTask = Task { @MainActor in
            if closeDelayNs > 0 {
                try? await Task.sleep(nanoseconds: closeDelayNs)
                guard !Task.isCancelled, !isOpen else { return }
            }
            // 0.125 lands seamlessly at ~0.72 scale and +28pt * 0.875 = +24.5pt right drift without interruption snap
            withAnimation(.interpolatingSpring(mass: 1.0, stiffness: 680, damping: 43.8, initialVelocity: 0)) {
                moveProgress = 0.125
                scaleXProgress = 0.125
                scaleYProgress = 0.125
            }
            withAnimation(.easeIn(duration: 0.14)) {
                opacityProgress = 0
            }
        }
    }
}

private struct LiquidAddPillButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.965 : 1.0)
            .animation(.spring(response: 0.22, dampingFraction: 0.72), value: configuration.isPressed)
    }
}

#if os(iOS)
/// Use UIKit's popover source geometry; the prominent tab can move on rotation or iPad.
private struct ActionTabLocator: UIViewRepresentable {
    @Binding var frame: CGRect
    let active: Bool

    final class Probe: UIView {
        var report: ((CGRect) -> Void)?
        var wasActive: Bool = false

        override func layoutSubviews() {
            super.layoutSubviews()
            guard let window, let root = window.rootViewController,
                  let tabs = tabController(in: root),
                  let rect = tabs.tabs.last?.frame(in: window) ?? tabs.tabBar.items?.last?.frame(in: window) else { return }
            if !rect.isEmpty, !rect.isInfinite { report?(rect) }
        }

        private func tabController(in controller: UIViewController) -> UITabBarController? {
            if let tabs = controller as? UITabBarController { return tabs }
            return controller.children.lazy.compactMap { self.tabController(in: $0) }.first
        }
    }

    func makeUIView(context: Context) -> Probe {
        let probe = Probe()
        probe.isUserInteractionEnabled = false
        return probe
    }

    func updateUIView(_ probe: Probe, context: Context) {
        probe.report = { rect in
            DispatchQueue.main.async {
                if abs(frame.minX - rect.minX) > 1 ||
                    abs(frame.minY - rect.minY) > 1 ||
                    abs(frame.width - rect.width) > 1 ||
                    abs(frame.height - rect.height) > 1 {
                    frame = rect
                }
            }
        }
        // Avoid triggering redundant layout passes on every SwiftUI body evaluation.
        if (active && !probe.wasActive) || frame.isEmpty {
            probe.setNeedsLayout()
        }
        probe.wasActive = active
    }
}
#endif

extension AnyTransition {
    static func actionFission(from source: CGRect) -> AnyTransition {
        .modifier(active: ActionFission(progress: 0, source: source),
                  identity: ActionFission(progress: 1, source: source))
    }
}

/// Travel as a bead first; reveal the controls only after the glass neck separates.
struct ActionFission: ViewModifier, @preconcurrency Animatable {
    var progress: CGFloat
    let source: CGRect

    var animatableData: CGFloat {
        get { progress }
        set { progress = newValue }
    }

    static func animation(open: Bool) -> Animation {
        .spring(duration: open ? 0.56 : 0.40, bounce: open ? 0.28 : 0.10)
    }

    func body(content: Content) -> some View {
        let sourceRect = source
        let time = progress
        let reveal = min(1, max(0, (progress - 0.48) / 0.40))
        content
            .opacity(reveal)
            .visualEffect { panel, proxy in
                let frame = proxy.frame(in: .global)
                let drop = DropGeometry(panel: frame, source: sourceRect, progress: time)
                return panel
                    .scaleEffect(x: drop.bounds.width / max(1, frame.width),
                                 y: drop.bounds.height / max(1, frame.height))
                    .offset(x: drop.bounds.midX - frame.midX, y: drop.bounds.midY - frame.midY)
            }
            .background {
                if reveal < 1 {
                    GeometryReader { proxy in
                        let frame = proxy.frame(in: .global)
                        let drop = DropGeometry(panel: frame, source: sourceRect, progress: time)
                        drop.silhouette
                            .offsetBy(dx: -frame.minX, dy: -frame.minY)
                            .fill(.regularMaterial)
                            .opacity(1 - reveal)
                    }
                    .accessibilityHidden(true)
                    .allowsHitTesting(false)
                }
            }
    }
}

/// Coordinates are in the window. Both the liquid outline and the arriving panel use
/// the same bounds so there is no handoff jump on separation (or on reattachment).
private struct DropGeometry {
    let center: CGPoint
    let radius: CGFloat
    let direction: CGFloat
    let phase: CGFloat
    let bounds: CGRect
    let beadCenter: CGPoint

    init(panel: CGRect, source: CGRect, progress: CGFloat) {
        center = source.isEmpty ? CGPoint(x: panel.maxX - 22, y: panel.maxY + 40)
                                : CGPoint(x: source.midX, y: source.midY)
        radius = source.isEmpty ? 26 : min(source.width, source.height) / 2
        direction = panel.midY < center.y ? -1 : 1
        phase = min(1, max(0, progress / 0.48))
        let travel = radius * 2.35 * phase
        beadCenter = CGPoint(x: center.x, y: center.y + direction * travel)
        let diameter = 2 * radius * (1 - 0.28 * phase)
        let expansion = max(0, (progress - 0.48) / 0.52)
        let width = diameter + (panel.width - diameter) * expansion
        let height = diameter + (panel.height - diameter) * expansion
        bounds = CGRect(x: beadCenter.x + (panel.midX - beadCenter.x) * expansion - width / 2,
                        y: beadCenter.y + (panel.midY - beadCenter.y) * expansion - height / 2,
                        width: width, height: height)
    }

    var silhouette: Path {
        guard phase < 1 else {
            let corner = min(bounds.width / 2, bounds.height / 2)
            return Path(roundedRect: bounds, cornerRadius: corner)
        }

        // Start at both sides of the button. Slide the attachment points around its
        // circumference until they meet at the pole, thinning the neck to zero.
        let angle = phase * .pi / 2
        let beadRadius = bounds.width / 2
        let baseX = radius * cos(angle)
        let tipX = beadRadius * cos(angle)
        let baseY = radius * sin(angle)
        let tipY = abs(beadCenter.y - center.y) - beadRadius * sin(angle)
        let waistY = (baseY + tipY) / 2
        let waistX = min(baseX, tipX) * (1 - phase)
        func point(_ x: CGFloat, _ y: CGFloat) -> CGPoint {
            CGPoint(x: center.x + x, y: center.y + direction * y)
        }
        var neck = Path()
        neck.move(to: point(-baseX, baseY))
        neck.addCurve(to: point(-tipX, tipY), control1: point(-waistX, waistY), control2: point(-waistX, waistY))
        neck.addLine(to: point(tipX, tipY))
        neck.addCurve(to: point(baseX, baseY), control1: point(waistX, waistY), control2: point(waistX, waistY))
        neck.closeSubpath()

        let button = CGRect(x: center.x - radius, y: center.y - radius, width: radius * 2, height: radius * 2)
        return Path(ellipseIn: bounds).union(neck).subtracting(Path(ellipseIn: button))
    }
}
