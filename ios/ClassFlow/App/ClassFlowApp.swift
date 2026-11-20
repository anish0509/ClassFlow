import SwiftUI
#if canImport(UIKit)
import UIKit
#endif

@MainActor
public func handleIncomingURL(_ url: URL) {
    print("[URL] handleIncomingURL: \(url)")
    let nav = NavigationCoordinator.shared
    let store = TimetableStore.shared
    
    let host = url.host ?? ""
    let path = url.path
    
    if host == "tab" {
        if path == "/0" { nav.selectTab(0) }
        else if path == "/1" { nav.selectTab(1) }
        else if path == "/2" { nav.selectTab(2) }
        else if path == "/3" { nav.selectTab(3) }
    } else if host == "search" {
        let query = URLComponents(url: url, resolvingAgainstBaseURL: false)?.queryItems?.first(where: { $0.name == "q" })?.value ?? ""
        nav.selectTab(3)
        nav.isSettingsSearchOpen = true
        nav.settingsSearchQuery = query
    } else if host == "tasks" {
        nav.selectTab(0)
    } else if host == "ai" {
        nav.activeSheet = .ai
    } else if host == "course" {
        if let comps = URLComponents(url: url, resolvingAgainstBaseURL: false),
           let id = comps.queryItems?.first(where: { $0.name == "id" })?.value,
           let course = store.course(for: id) {
            nav.activeSheet = .courseDetail(course)
        }
    } else if host == "add" {
        if path == "/menu" {
            withAnimation(.spring(response: 0.42, dampingFraction: 0.64, blendDuration: 0.15)) {
                nav.showingActionMenu = true
            }
        } else {
            nav.showingActionMenu = false
            if path == "/class" { nav.activeSheet = .addClass }
            else if path == "/course" { nav.activeSheet = .addCourse }
            else if path == "/task" { nav.activeSheet = .addTask }
            else if path == "/exam" { nav.activeSheet = .addExam }
            else if path == "/semester" { nav.activeSheet = .addSemester }
            else if path == "/holiday" { nav.activeSheet = .addHoliday }
        }
    } else if host == "dismiss" {
        withAnimation(.spring(response: 0.32, dampingFraction: 0.8)) {
            nav.showingActionMenu = false
        }
        nav.activeSheet = nil
    }
}

#if os(iOS)
@main
public struct ClassFlowApp: App {
    @StateObject private var theme = ThemeManager.shared
    @Environment(\.scenePhase) private var scenePhase
    
    public init() {
        if ProcessInfo.processInfo.arguments.contains("--uitesting-reset-demo") {
            ThemeManager.shared.setDarkMode(true)
            TimetableStore.shared.resetToDemoData()
        }
        NotificationManager.shared.configureDelegate()
    }
    
    public var body: some Scene {
        WindowGroup {
            ContentView()
                .preferredColorScheme(theme.isDarkMode ? .dark : .light)
                .onOpenURL { url in
                    handleIncomingURL(url)
                }
                .onChange(of: scenePhase) { _, phase in
                    if phase == .active {
                        TimetableStore.shared.syncExternalIntegrations()
                        Task {
                            await NotificationManager.shared.refreshAuthorizationStatus()
                        }
                    }
                }
        }
    }
}
#endif
