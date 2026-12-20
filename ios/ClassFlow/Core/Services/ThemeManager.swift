import Foundation
import SwiftUI
#if canImport(UIKit)
import UIKit
#endif

@MainActor
public final class ThemeManager: ObservableObject {
    public static let shared = ThemeManager()
    
    private let settingsDao: SettingsDao
    
    @Published public var isDarkMode: Bool {
        didSet {
            do {
                try settingsDao.setBool(SettingsDao.Keys.isDarkMode, value: isDarkMode)
            } catch {
                print("[ThemeManager] Failed persisting isDarkMode: \(error.localizedDescription)")
            }
            applyInterfaceStyle()
        }
    }
    
    #if canImport(UIKit)
    private let hapticGenerator = UIImpactFeedbackGenerator(style: .medium)
    #endif

    public init(database: TimetableDatabase = .shared) {
        self.settingsDao = database.settingsDao
        do {
            self.isDarkMode = try database.settingsDao.getBool(SettingsDao.Keys.isDarkMode, default: true)
        } catch {
            print("[ThemeManager] Failed loading isDarkMode: \(error.localizedDescription)")
            self.isDarkMode = true
        }
        DispatchQueue.main.async { [weak self] in
            self?.applyInterfaceStyle()
            #if canImport(UIKit)
            self?.hapticGenerator.prepare()
            #endif
        }
    }
    
    public func applyInterfaceStyle() {
        #if os(iOS)
        let style: UIUserInterfaceStyle = isDarkMode ? .dark : .light
        for scene in UIApplication.shared.connectedScenes {
            if let windowScene = scene as? UIWindowScene {
                for window in windowScene.windows {
                    window.overrideUserInterfaceStyle = style
                }
            }
        }
        #endif
    }
    
    public func setDarkMode(_ enabled: Bool) {
        isDarkMode = enabled
    }
    
    public func triggerHaptic() {
        #if canImport(UIKit)
        hapticGenerator.impactOccurred()
        hapticGenerator.prepare()
        #endif
    }
}
