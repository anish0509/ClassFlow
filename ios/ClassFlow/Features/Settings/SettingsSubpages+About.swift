import SwiftUI
#if canImport(UIKit)
import UIKit
#elseif canImport(AppKit)
import AppKit
#endif

// MARK: - About, Licenses, Privacy Subpages

struct AboutSettingsView: View {
    @ObservedObject var store = TimetableStore.shared
    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.openURL) private var openURL
    @State private var logoTapCount: Int = 0
    @State private var toastMessage: String? = nil

    var body: some View {
        ZStack(alignment: .bottom) {
            ScrollView(showsIndicators: false) {
                VStack(spacing: 18) {
                    // 1. App Identity Header (Android parity)
                    VStack(spacing: 8) {
                        ZStack {
                            Circle()
                                .fill(
                                    RadialGradient(
                                        colors: [
                                            Color.blue.opacity(0.32),
                                            Color.purple.opacity(0.16),
                                            Color.clear
                                        ],
                                        center: .center,
                                        startRadius: 8,
                                        endRadius: 48
                                    )
                                )
                                .frame(width: 94, height: 94)

                            RoundedRectangle(cornerRadius: 24, style: .continuous)
                                .fill(
                                    LinearGradient(
                                        colors: [Color(red: 0.08, green: 0.56, blue: 1.0), Color.purple],
                                        startPoint: .topLeading,
                                        endPoint: .bottomTrailing
                                    )
                                )
                                .frame(width: 74, height: 74)
                                .overlay(
                                    RoundedRectangle(cornerRadius: 24, style: .continuous)
                                        .strokeBorder(
                                            LinearGradient(
                                                colors: [.white.opacity(0.45), .white.opacity(0.12)],
                                                startPoint: .top,
                                                endPoint: .bottom
                                            ),
                                            lineWidth: 1
                                        )
                                )
                                .overlay {
                                    Image(systemName: "graduationcap.fill")
                                        .font(.system(size: 34, weight: .bold))
                                        .foregroundColor(.white)
                                }
                                .shadow(color: Color.blue.opacity(0.28), radius: 12, x: 0, y: 6)
                        }
                        .onTapGesture {
                            ThemeManager.shared.triggerHaptic()
                            logoTapCount += 1
                            if logoTapCount >= 5 {
                                showToast("ClassFlow Build \(CFTheme.appVersionLabel) • SQLite Engine")
                                logoTapCount = 0
                            }
                        }

                        Text("ClassFlow")
                            .font(.system(size: 25, weight: .bold))
                            .foregroundColor(.primary)

                        Button {
                            ThemeManager.shared.triggerHaptic()
                            showToast("ClassFlow \(CFTheme.appVersionLabel) • Local SQLite Build")
                        } label: {
                            HStack(spacing: 6) {
                                Circle()
                                    .fill(Color.green)
                                    .frame(width: 7, height: 7)
                                Text("\(CFTheme.appVersionLabel) • Release Build")
                                    .font(.system(size: 12.5, weight: .semibold, design: .rounded))
                                    .foregroundColor(.primary.opacity(0.88))
                            }
                            .padding(.horizontal, 14)
                            .padding(.vertical, 6)
                            .background(
                                Capsule(style: .continuous)
                                    .fill(CFTheme.elevatedPill(colorScheme))
                                    .overlay(
                                        Capsule(style: .continuous)
                                            .strokeBorder(CFTheme.controlStroke(colorScheme), lineWidth: 0.7)
                                    )
                            )
                        }
                        .buttonStyle(.plain)
                    }
                    .padding(.top, 8)

                    // 2. Resources Section
                    VStack(alignment: .leading, spacing: 8) {
                        sectionHeader("Resources")

                        aboutLinkRow(
                            icon: "chevron.left.forwardslash.chevron.right",
                            iconColor: .purple,
                            title: "Source Code & Docs",
                            subtitle: "github.com/anish0509/ClassFlow",
                            urlString: "https://github.com/anish0509/ClassFlow"
                        )
                    }

                    // 4. Developer & Contact Section
                    VStack(alignment: .leading, spacing: 8) {
                        sectionHeader("Developer & Contact")

                        aboutLinkRow(
                            icon: "person.fill",
                            iconColor: .cyan,
                            title: "Anish Kumar",
                            subtitle: "Creator of ClassFlow",
                            urlString: "https://github.com/anish0509"
                        )

                        aboutLinkRow(
                            icon: "at",
                            iconColor: .pink,
                            title: "Instagram",
                            subtitle: "@anish.___18__",
                            urlString: "https://www.instagram.com/anish.___18__"
                        )

                        aboutLinkRow(
                            icon: "briefcase.fill",
                            iconColor: Color(red: 0.05, green: 0.52, blue: 0.96),
                            title: "LinkedIn",
                            subtitle: "anish-kumar-94331a324",
                            urlString: "https://www.linkedin.com/in/anish-kumar-94331a324"
                        )

                        Button {
                            ThemeManager.shared.triggerHaptic()
                            let email = "anish.kmr0509@gmail.com"
                            if let mailURL = URL(string: "mailto:\(email)?subject=ClassFlow%20Feedback") {
                                #if canImport(UIKit)
                                if UIApplication.shared.canOpenURL(mailURL) {
                                    openURL(mailURL)
                                } else {
                                    UIPasteboard.general.string = email
                                    showToast("Copied \(email)")
                                }
                                #elseif canImport(AppKit)
                                if NSWorkspace.shared.urlForApplication(toOpen: mailURL) != nil {
                                    openURL(mailURL)
                                } else {
                                    NSPasteboard.general.clearContents()
                                    NSPasteboard.general.setString(email, forType: .string)
                                    showToast("Copied \(email)")
                                }
                                #else
                                openURL(mailURL)
                                #endif
                            }
                        } label: {
                            aboutRowLabel(
                                icon: "envelope.fill",
                                iconColor: .orange,
                                title: "Email",
                                subtitle: "anish.kmr0509@gmail.com"
                            )
                        }
                        .buttonStyle(.plain)
                        .suppressFocusRing()
                    }
                }
                .padding(.horizontal, 16)
                .padding(.bottom, 110)
            }
            .background(CFTheme.screenBackground(colorScheme).ignoresSafeArea())

            if let toastMessage {
                Text(toastMessage)
                    .font(.system(size: 12.5, weight: .semibold))
                    .foregroundColor(.primary)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 8)
                    .background(Capsule().fill(.ultraThinMaterial))
                    .overlay(Capsule().strokeBorder(CFTheme.controlStroke(colorScheme), lineWidth: 0.7))
                    .padding(.bottom, 108)
                    .transition(.move(edge: .bottom).combined(with: .opacity))
            }
        }
        .navigationTitle("About ClassFlow")
        #if os(iOS)
        .navigationBarTitleDisplayMode(.inline)
        #endif
    }

    private func sectionHeader(_ title: String) -> some View {
        Text(title)
            .font(.system(size: 12.5, weight: .semibold))
            .foregroundColor(.secondary)
            .padding(.leading, 4)
    }

    private func aboutLinkRow(icon: String, iconColor: Color, title: String, subtitle: String, urlString: String) -> some View {
        Button {
            ThemeManager.shared.triggerHaptic()
            if let url = URL(string: urlString) {
                openURL(url)
            }
        } label: {
            aboutRowLabel(icon: icon, iconColor: iconColor, title: title, subtitle: subtitle)
        }
        .buttonStyle(.plain)
        .suppressFocusRing()
    }

    private func aboutRowLabel(icon: String, iconColor: Color, title: String, subtitle: String) -> some View {
        HStack(spacing: 12) {
            RoundedRectangle(cornerRadius: 10, style: .continuous)
                .fill(iconColor.opacity(colorScheme == .dark ? 0.18 : 0.14))
                .frame(width: 36, height: 36)
                .overlay(
                    RoundedRectangle(cornerRadius: 10, style: .continuous)
                        .strokeBorder(iconColor.opacity(0.28), lineWidth: 0.6)
                )
                .overlay {
                    Image(systemName: icon)
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundColor(iconColor)
                }

            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundColor(.primary)
                Text(subtitle)
                    .font(.system(size: 12))
                    .foregroundColor(.secondary)
                    .lineLimit(1)
            }

            Spacer(minLength: 8)

            Image(systemName: "arrow.up.right")
                .font(.system(size: 12, weight: .semibold))
                .foregroundColor(.secondary.opacity(0.7))
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 11)
        .liquidGlass(cornerRadius: 20, specularAlpha: 0.20, shadowRadius: 8)
        .contentShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
    }

    private func showToast(_ text: String) {
        withAnimation(.spring(response: 0.3, dampingFraction: 0.8)) {
            toastMessage = text
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 2.2) {
            withAnimation(.easeOut(duration: 0.25)) {
                if toastMessage == text { toastMessage = nil }
            }
        }
    }
}

struct LicensesDetailView: View {
    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: 14) {
                SettingsGroupCard {
                    VStack(alignment: .leading, spacing: 10) {
                        Text("Apple Frameworks & Open Standards")
                            .font(.system(size: 16, weight: .bold))
                        Text("• SQLite3 (Public Domain) — Embedded relational database engine.\n• SwiftUI & WidgetKit — Native Apple UI and Home/Lock Screen widgets.\n• UserNotifications — Local reminder scheduling.\n• zlib & RFC 5545 (.ics) — Standard calendar export and verified JSON/CF1 backup format.")
                            .font(.system(size: 14))
                            .foregroundColor(.secondary)
                    }
                    .padding(14)
                }
            }
            .padding(16)
            .padding(.bottom, 110)
        }
        .background(CFTheme.screenBackground(colorScheme).ignoresSafeArea())
        .navigationTitle("Open Source Licenses")
        #if os(iOS)
        .navigationBarTitleDisplayMode(.inline)
        #endif
    }
}

struct PrivacyDetailView: View {
    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: 14) {
                SettingsGroupCard {
                    VStack(alignment: .leading, spacing: 10) {
                        Text("Local-First Privacy")
                            .font(.system(size: 16, weight: .bold))
                        Text("All academic schedules, attendance logs, tasks, exams, and course attachments stay stored privately on your device inside ClassFlow's SQLite database.\n\nNo personal analytics or timetable telemetry is uploaded to third-party servers. If you configure an optional Gemini API key for Flow AI, requests are sent directly from your device using your own key.")
                            .font(.system(size: 14))
                            .foregroundColor(.secondary)
                    }
                    .padding(14)
                }
            }
            .padding(16)
            .padding(.bottom, 110)
        }
        .background(CFTheme.screenBackground(colorScheme).ignoresSafeArea())
        .navigationTitle("Privacy Policy")
        #if os(iOS)
        .navigationBarTitleDisplayMode(.inline)
        #endif
    }
}
