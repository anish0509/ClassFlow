import SwiftUI
import AppKit
import ClassFlow

class AppDelegate: NSObject, NSApplicationDelegate {
    func applicationDidFinishLaunching(_ notification: Notification) {
        NSApp.setActivationPolicy(.regular)
        NSApp.activate(ignoringOtherApps: true)
        
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.1) {
            for window in NSApp.windows {
                window.center()
                window.makeKeyAndOrderFront(nil)
            }
        }
    }
    
    func applicationShouldTerminateAfterLastWindowClosed(_ sender: NSApplication) -> Bool {
        return true
    }
}

// iOS 27 Status Bar with Dynamic Island
struct iOSStatusBar: View {
    var body: some View {
        HStack(alignment: .center) {
            // Time
            Text("9:41")
                .font(.system(size: 15, weight: .semibold, design: .rounded))
                .foregroundColor(.white)
                .frame(width: 60, alignment: .leading)
            
            Spacer()
            
            // Dynamic Island
            HStack(spacing: 8) {
                Spacer()
                // Front Camera Sensor
                Circle()
                    .fill(Color(red: 0.08, green: 0.12, blue: 0.22))
                    .frame(width: 10, height: 10)
                    .overlay(
                        Circle().stroke(Color.white.opacity(0.1), lineWidth: 0.5)
                    )
            }
            .padding(.trailing, 10)
            .frame(width: 125, height: 35)
            .background(Color.black)
            .clipShape(Capsule())
            .overlay(
                Capsule().stroke(Color.white.opacity(0.08), lineWidth: 0.5)
            )
            
            Spacer()
            
            // Indicators: Signal, 5G, Battery
            HStack(spacing: 5) {
                // Signal Bars
                HStack(alignment: .bottom, spacing: 1.5) {
                    RoundedRectangle(cornerRadius: 1).frame(width: 3, height: 4)
                    RoundedRectangle(cornerRadius: 1).frame(width: 3, height: 6)
                    RoundedRectangle(cornerRadius: 1).frame(width: 3, height: 8)
                    RoundedRectangle(cornerRadius: 1).frame(width: 3, height: 10)
                }
                .foregroundColor(.white)
                
                Text("5G")
                    .font(.system(size: 11, weight: .bold))
                    .foregroundColor(.white)
                
                // Battery Icon
                ZStack(alignment: .leading) {
                    RoundedRectangle(cornerRadius: 4)
                        .stroke(Color.white.opacity(0.5), lineWidth: 1)
                        .frame(width: 23, height: 12)
                    
                    RoundedRectangle(cornerRadius: 2)
                        .fill(Color(red: 0.2, green: 0.85, blue: 0.4))
                        .frame(width: 17, height: 8)
                        .padding(.leading, 2)
                }
            }
            .frame(width: 65, alignment: .trailing)
        }
        .padding(.horizontal, 22)
        .padding(.top, 10)
        .padding(.bottom, 4)
        .background(Color.black)
    }
}

@main
struct MacPreviewApp: App {
    @NSApplicationDelegateAdaptor(AppDelegate.self) var appDelegate
    @ObservedObject var theme = ThemeManager.shared
    
    var body: some Scene {
        Window("ClassFlow — iOS 27", id: "main") {
            VStack(spacing: 0) {
                // Dynamic Island & Status Bar
                iOSStatusBar()
                
                // Main App
                ContentView()
            }
            .preferredColorScheme(theme.isDarkMode ? .dark : .light)
            .frame(width: 393, height: 852)
            .background(Color.black)
            .clipShape(RoundedRectangle(cornerRadius: 50, style: .continuous))
            .overlay(
                // Titanium Edge Border
                RoundedRectangle(cornerRadius: 50, style: .continuous)
                    .strokeBorder(
                        LinearGradient(
                            colors: [
                                Color(white: 0.35),
                                Color(white: 0.15),
                                Color(white: 0.10),
                                Color(white: 0.25)
                            ],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        ),
                        lineWidth: 2.5
                    )
            )
            .shadow(color: Color.black.opacity(0.6), radius: 32, x: 0, y: 16)
        }
        .windowStyle(.hiddenTitleBar)
        .windowResizability(.contentSize)
    }
}
