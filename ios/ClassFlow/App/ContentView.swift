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
        case .today: "Today"
        case .week: "Week"
        case .classes: "Classes"
        case .settings: "Settings"
        case .action: "Add"
        }
    }
    
    public var icon: String {
        switch self {
        case .today: "sun.horizon"
        case .week: "calendar"
        case .classes: "books.vertical"
        case .settings: "gearshape"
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
            Tab("Today", systemImage: "sun.horizon", value: AppTab.today) {
                HomeView(
                    onOpenAdd: { nav.showingAddClassSheet = true },
                    onOpenAi: { nav.showingAiSheet = true }
                )
            }
            Tab("Week", systemImage: "calendar", value: AppTab.week) {
                WeekView()
            }
            Tab("Classes", systemImage: "books.vertical", value: AppTab.classes) {
                ClassesView(
                    onOpenAdd: { nav.showingAddClassSheet = true }
                )
            }
            Tab("Settings", systemImage: "gearshape", value: AppTab.settings) {
                SettingsView()
            }
            if #available(iOS 27.0, *) {
                Tab(
                    selectedTab == .settings ? "Search" : "Add",
                    systemImage: selectedTab == .settings ? "magnifyingglass" : "plus",
                    value: AppTab.action,
                    role: .prominent
                ) {
                    Color.clear
                }
            } else {
                Tab(
                    selectedTab == .settings ? "Search" : "Add",
                    systemImage: selectedTab == .settings ? "magnifyingglass" : "plus",
                    value: AppTab.action,
                    role: .search
                ) {
                    Color.clear
                }
            }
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
        .onOpenURL { url in
            handleIncomingURL(url)
        }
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
    @ScaledMetric(relativeTo: .body) private var menuWidth: CGFloat = 236

    @State private var rowFrames: [Int: CGRect] = [:]
    @State private var highlightedIndex: Int? = nil
    @State private var dragStretchY: CGFloat = 0
    @State private var dragStretchX: CGFloat = 0

    private var stretchScaleY: CGFloat {
        1.0 + min(0.14, abs(dragStretchY) / 180.0)
    }

    private var stretchScaleX: CGFloat {
        1.0 - min(0.045, abs(dragStretchY) / 520.0)
    }

    private var stretchAnchor: UnitPoint {
        dragStretchY < 0 ? .bottom : .top
    }

    var body: some View {
        GeometryReader { geometry in
            ZStack(alignment: .bottomTrailing) {
                if isOpen {
                    Color.black.opacity(0.18)
                        .ignoresSafeArea()
                        .onTapGesture { isOpen = false }
                        .accessibilityHidden(true)
                        .transition(.opacity)

                    ViewThatFits(in: .vertical) {
                        menuContent.fixedSize(horizontal: false, vertical: true)
                        ScrollView { menuContent }
                    }
                    .frame(width: min(menuWidth, max(0, geometry.size.width - 24)))
                    .coordinateSpace(name: "addMenuSpace")
                    .onPreferenceChange(AddMenuRowFrameKey.self) { frames in
                        if rowFrames != frames {
                            rowFrames = frames
                        }
                    }
                    .glassEffect(.regular.interactive(), in: .rect(cornerRadius: 26))
                    .scaleEffect(x: stretchScaleX, y: stretchScaleY, anchor: stretchAnchor)
                    .offset(x: dragStretchX * 0.25, y: dragStretchY * 0.35)
                    .simultaneousGesture(dragMenuGesture)
                    .accessibilityAction(.escape) { isOpen = false }
                    .transition(reduceMotion ? .opacity : .actionFission(from: source))
                    .padding(.trailing, 12)
                    .padding(.bottom, 68)
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomTrailing)
            .animation(reduceMotion ? nil : ActionFission.animation(open: isOpen), value: isOpen)
            .onChange(of: isOpen) { _, open in
                if !open {
                    highlightedIndex = nil
                    dragStretchY = 0
                    dragStretchX = 0
                }
            }
        }
        .allowsHitTesting(isOpen)
    }

    private var menuContent: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text("Quick Add")
                .font(.footnote.weight(.medium))
                .foregroundStyle(.secondary)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.leading, 48)
                .padding(.trailing, 16)
                .padding(.top, 12)
                .padding(.bottom, 4)

            ForEach(Array(actions.enumerated()), id: \.offset) { index, item in
                if index == 4 {
                    Divider()
                        .opacity(0.45)
                        .padding(.horizontal, 16)
                        .padding(.vertical, 4)
                }

                Button {
                    triggerSelection(item.title)
                } label: {
                    HStack(spacing: 12) {
                        Image(systemName: item.icon)
                            .font(.system(size: 16.5, weight: .semibold))
                            .symbolRenderingMode(.hierarchical)
                            .foregroundStyle(item.badgeColor)
                            .frame(width: 24)
                        Text(item.title)
                            .font(.system(size: 16, weight: .medium))
                            .foregroundStyle(.primary)
                            .multilineTextAlignment(.leading)
                            .lineLimit(1)
                            .minimumScaleFactor(0.9)
                    }
                    .padding(.horizontal, 12)
                    .padding(.vertical, 4)
                    .frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
                    .contentShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                }
                .buttonStyle(LiquidMenuRowButtonStyle(
                    isHighlighted: highlightedIndex == index,
                    isDark: colorScheme == .dark
                ))
                .background(
                    GeometryReader { proxy in
                        Color.clear.preference(
                            key: AddMenuRowFrameKey.self,
                            value: [index: proxy.frame(in: .named("addMenuSpace"))]
                        )
                    }
                )
            }
        }
        .padding(.horizontal, 6)
        .padding(.bottom, 8)
    }

    private var dragMenuGesture: some Gesture {
        DragGesture(minimumDistance: 4, coordinateSpace: .named("addMenuSpace"))
            .onChanged { value in
                guard isOpen, !reduceMotion else { return }
                let y = value.location.y
                let nextIndex = rowFrames.first(where: { y >= $0.value.minY && y <= $0.value.maxY })?.key
                if nextIndex != highlightedIndex {
                    withAnimation(.easeOut(duration: 0.12)) {
                        highlightedIndex = nextIndex
                    }
                    if nextIndex != nil {
                        #if canImport(UIKit)
                        UIImpactFeedbackGenerator(style: .light).impactOccurred(intensity: 0.65)
                        #endif
                    }
                }

                let dy = value.translation.height
                let dx = value.translation.width
                let dampedY = copysign(1, dy) * 26.0 * (1.0 - exp(-abs(dy) / 90.0))
                let dampedX = copysign(1, dx) * 14.0 * (1.0 - exp(-abs(dx) / 110.0))
                withAnimation(.interactiveSpring(response: 0.18, dampingFraction: 0.72)) {
                    dragStretchY = dampedY
                    dragStretchX = dampedX
                }
            }
            .onEnded { value in
                let draggedDist = hypot(value.translation.width, value.translation.height)
                let targetIdx = highlightedIndex
                withAnimation(.spring(response: 0.36, dampingFraction: 0.62)) {
                    highlightedIndex = nil
                    dragStretchY = 0
                    dragStretchX = 0
                }
                if draggedDist >= 6, let idx = targetIdx, actions.indices.contains(idx), isOpen {
                    triggerSelection(actions[idx].title)
                } else if draggedDist > 72, value.translation.height > 72, targetIdx == nil, isOpen {
                    isOpen = false
                }
            }
    }

    private func triggerSelection(_ title: String) {
        guard isOpen else { return }
        isOpen = false
        onSelectAction(title)
    }
}

private struct AddMenuRowFrameKey: PreferenceKey {
    static var defaultValue: [Int: CGRect] = [:]
    static func reduce(value: inout [Int: CGRect], nextValue: () -> [Int: CGRect]) {
        value.merge(nextValue(), uniquingKeysWith: { _, new in new })
    }
}

private struct LiquidMenuRowButtonStyle: ButtonStyle {
    let isHighlighted: Bool
    let isDark: Bool

    func makeBody(configuration: Configuration) -> some View {
        let active = isHighlighted || configuration.isPressed
        configuration.label
            .background(
                RoundedRectangle(cornerRadius: 14, style: .continuous)
                    .fill((isDark ? Color.white : Color.black).opacity(active ? (isDark ? 0.15 : 0.08) : 0.0))
            )
            .scaleEffect(active ? 1.015 : 1.0)
            .animation(.spring(response: 0.22, dampingFraction: 0.75), value: active)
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
struct ActionFission: AnimatableModifier {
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
