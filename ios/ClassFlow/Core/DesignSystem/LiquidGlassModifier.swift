import SwiftUI

public struct LiquidGlassModifier: ViewModifier {
    @Environment(\.colorScheme) private var colorScheme
    public var cornerRadius: CGFloat
    public var specularAlpha: Double
    public var shadowRadius: CGFloat
    
    public init(
        cornerRadius: CGFloat = 24,
        specularAlpha: Double = 0.25,
        shadowRadius: CGFloat = 16
    ) {
        self.cornerRadius = cornerRadius
        self.specularAlpha = specularAlpha
        self.shadowRadius = shadowRadius
    }
    
    public func body(content: Content) -> some View {
        let isDark = colorScheme == .dark
        if #available(iOS 26, macOS 26, *) {
            content.glassEffect(.regular, in: RoundedRectangle(cornerRadius: cornerRadius, style: .continuous))
        } else {
            content
                .background {
                    RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                        .fill(isDark ? AnyShapeStyle(.ultraThinMaterial) : AnyShapeStyle(Color.white.opacity(0.92)))
                        .overlay(
                            RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                                .strokeBorder(
                                    LinearGradient(
                                        colors: isDark
                                            ? [
                                                Color.white.opacity(specularAlpha),
                                                Color.white.opacity(specularAlpha * 0.3),
                                                Color.white.opacity(0.02),
                                                Color.white.opacity(specularAlpha * 0.5)
                                            ]
                                            : [
                                                Color.white.opacity(0.95),
                                                Color.black.opacity(0.06),
                                                Color.black.opacity(0.04),
                                                Color.black.opacity(0.08)
                                            ],
                                        startPoint: .topLeading,
                                        endPoint: .bottomTrailing
                                    ),
                                    lineWidth: 0.75
                                )
                        )
                        .shadow(color: Color.black.opacity(isDark ? 0.25 : 0.08), radius: shadowRadius, x: 0, y: isDark ? 6 : 4)
                }
        }
    }
}

public struct LiquidCapsuleGlassModifier: ViewModifier {
    @Environment(\.colorScheme) private var colorScheme
    public var specularAlpha: Double
    public var shadowRadius: CGFloat
    public var isInteractive: Bool
    
    public init(specularAlpha: Double = 0.25, shadowRadius: CGFloat = 16, isInteractive: Bool = false) {
        self.specularAlpha = specularAlpha
        self.shadowRadius = shadowRadius
        self.isInteractive = isInteractive
    }
    
    public func body(content: Content) -> some View {
        let isDark = colorScheme == .dark
        if #available(iOS 26, macOS 26, *) {
            content.glassEffect(isInteractive ? .regular.interactive() : .regular, in: Capsule())
        } else {
            content
                .background {
                    Capsule(style: .continuous)
                        .fill(isDark ? AnyShapeStyle(.ultraThinMaterial) : AnyShapeStyle(Color.white.opacity(0.92)))
                        .overlay(
                            Capsule(style: .continuous)
                                .strokeBorder(
                                    LinearGradient(
                                        colors: isDark
                                            ? [
                                                Color.white.opacity(specularAlpha),
                                                Color.white.opacity(specularAlpha * 0.3),
                                                Color.white.opacity(0.02),
                                                Color.white.opacity(specularAlpha * 0.5)
                                            ]
                                            : [
                                                Color.white.opacity(0.95),
                                                Color.black.opacity(0.06),
                                                Color.black.opacity(0.04),
                                                Color.black.opacity(0.08)
                                            ],
                                        startPoint: .topLeading,
                                        endPoint: .bottomTrailing
                                    ),
                                    lineWidth: 0.75
                                )
                        )
                        .shadow(color: Color.black.opacity(isDark ? 0.25 : 0.08), radius: shadowRadius, x: 0, y: isDark ? 6 : 4)
                }
        }
    }
}

public extension View {
    func liquidGlass(cornerRadius: CGFloat = 24, specularAlpha: Double = 0.25, shadowRadius: CGFloat = 16) -> some View {
        self.modifier(LiquidGlassModifier(cornerRadius: cornerRadius, specularAlpha: specularAlpha, shadowRadius: shadowRadius))
    }
    
    func liquidCapsuleGlass(specularAlpha: Double = 0.25, shadowRadius: CGFloat = 16, isInteractive: Bool = false) -> some View {
        self.modifier(LiquidCapsuleGlassModifier(specularAlpha: specularAlpha, shadowRadius: shadowRadius, isInteractive: isInteractive))
    }
    
    @ViewBuilder
    func inlineNavigationTitle() -> some View {
        #if os(iOS)
        self.navigationBarTitleDisplayMode(.inline)
        #else
        self
        #endif
    }
    
    @ViewBuilder
    func suppressFocusRing() -> some View {
        if #available(macOS 14.0, iOS 17.0, *) {
            self.focusEffectDisabled()
        } else {
            self
        }
    }
}
