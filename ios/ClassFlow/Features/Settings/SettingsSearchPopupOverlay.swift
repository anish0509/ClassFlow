import SwiftUI
#if canImport(UIKit)
import UIKit
import Combine
#endif

/// Floating Liquid Glass search bar that emerges with fluid iOS spring physics
/// directly above the bottom tab bar when searching Settings.
public struct SettingsSearchPopupOverlay: View {
    @Environment(\.colorScheme) private var colorScheme
    @Binding public var isOpen: Bool
    @Binding public var query: String
    public let visible: Bool

    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    let source: CGRect

    @FocusState private var isFieldFocused: Bool
    @State private var dragDismissOffset: CGFloat = 0
    @State private var keyboardOverlap: CGFloat = 0

    public init(isOpen: Binding<Bool>, query: Binding<String>, visible: Bool, source: CGRect = .zero) {
        self.source = source
        self._isOpen = isOpen
        self._query = query
        self.visible = visible
    }

    private var effectiveBottomPadding: CGFloat {
        keyboardOverlap > 12 ? (keyboardOverlap + 10) : 68
    }

    public var body: some View {
        ZStack(alignment: .bottom) {
            if isOpen && visible {
                HStack(spacing: 10) {
                    Image(systemName: "magnifyingglass")
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundStyle(.secondary)

                    TextField("Search settings, alerts, widgets...", text: $query)
                        .font(.system(size: 16, weight: .medium))
                        .autocorrectionDisabled()
                        #if os(iOS)
                        .textInputAutocapitalization(.never)
                        .submitLabel(.search)
                        #endif
                        .focused($isFieldFocused)
                        .accessibilityIdentifier("settingsSearchField")
                        .onSubmit {
                            isFieldFocused = false
                        }

                    if !query.isEmpty {
                        Button {
                            withAnimation(.spring(response: 0.25, dampingFraction: 0.8)) {
                                query = ""
                            }
                        } label: {
                            Image(systemName: "xmark.circle.fill")
                                .font(.system(size: 16))
                                .foregroundStyle(.secondary)
                        }
                        .buttonStyle(.plain)
                        .accessibilityIdentifier("settingsSearchClearButton")
                    }

                    Button {
                        dismissSearch()
                    } label: {
                        Text("Done")
                            .font(.system(size: 14, weight: .semibold))
                            .foregroundStyle(.primary)
                            .padding(.horizontal, 11)
                            .padding(.vertical, 6)
                            .background(Capsule().fill(CFTheme.elevatedPill(colorScheme)))
                    }
                    .buttonStyle(.plain)
                    .accessibilityIdentifier("settingsSearchCloseButton")
                }
                .padding(.horizontal, 16)
                .frame(height: 52)
                .glassEffect(.regular.interactive(), in: Capsule())
                .shadow(color: CFTheme.shadow(colorScheme), radius: 18, y: 8)
                .offset(y: max(0, dragDismissOffset))
                .gesture(
                    DragGesture(minimumDistance: 12)
                        .onChanged { value in
                            if value.translation.height > 0 {
                                dragDismissOffset = value.translation.height * 0.65
                            }
                        }
                        .onEnded { value in
                            if value.translation.height > 44 || value.predictedEndTranslation.height > 90 {
                                dismissSearch()
                            } else {
                                withAnimation(.spring(response: 0.3, dampingFraction: 0.8)) {
                                    dragDismissOffset = 0
                                }
                            }
                        }
                )
                .accessibilityElement(children: .contain)
                .transition(reduceMotion ? .opacity : .actionFission(from: source))
            }
        }
        .padding(.horizontal, 16)
        .padding(.bottom, effectiveBottomPadding)
        .ignoresSafeArea(.keyboard, edges: .bottom)
        .animation(
            reduceMotion ? nil : ActionFission.animation(open: isOpen),
            value: isOpen
        )
        .animation(.spring(response: 0.32, dampingFraction: 0.84), value: effectiveBottomPadding)
        .onChange(of: isOpen) { _, open in
            if open && visible {
                dragDismissOffset = 0
                DispatchQueue.main.asyncAfter(deadline: .now() + (reduceMotion ? 0 : 0.44)) {
                    if isOpen && visible {
                        isFieldFocused = true
                    }
                }
            } else {
                isFieldFocused = false
                dragDismissOffset = 0
            }
        }
        .onChange(of: visible) { _, isVis in
            if !isVis {
                isFieldFocused = false
            }
        }
        #if os(iOS)
        .onReceive(NotificationCenter.default.publisher(for: UIResponder.keyboardWillChangeFrameNotification)) { note in
            guard let frame = note.userInfo?[UIResponder.keyboardFrameEndUserInfoKey] as? CGRect else { return }
            let screenHeight = UIApplication.shared.connectedScenes
                .compactMap { ($0 as? UIWindowScene)?.screen.bounds.height }
                .first ?? 0
            let safeBottom = UIApplication.shared.connectedScenes
                .compactMap { ($0 as? UIWindowScene)?.windows.first(where: { $0.isKeyWindow })?.safeAreaInsets.bottom }
                .first ?? 0
            let visibleHeight = max(0, screenHeight - frame.minY)
            let overlap = max(0, visibleHeight - safeBottom)
            if abs(keyboardOverlap - overlap) > 1 {
                keyboardOverlap = overlap
            }
        }
        .onReceive(NotificationCenter.default.publisher(for: UIResponder.keyboardWillHideNotification)) { _ in
            keyboardOverlap = 0
        }
        #endif
    }

    private func dismissSearch() {
        isFieldFocused = false
        withAnimation(.spring(response: 0.30, dampingFraction: 0.85)) {
            query = ""
            isOpen = false
            dragDismissOffset = 0
        }
    }
}
