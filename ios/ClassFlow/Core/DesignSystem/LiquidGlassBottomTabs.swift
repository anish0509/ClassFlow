import SwiftUI
#if canImport(UIKit)
import UIKit
#endif

public struct NavigationTabItem: Identifiable, Equatable {
    public let id: Int
    public let title: String
    public let systemImage: String
    public let selectedSystemImage: String
    
    public init(id: Int, title: String, systemImage: String, selectedSystemImage: String? = nil) {
        self.id = id
        self.title = title
        self.systemImage = systemImage
        self.selectedSystemImage = selectedSystemImage ?? systemImage
    }
}

/// Official Apple iOS Liquid Glass Floating Tab Bar
/// Authentic 1:1 match to Apple iOS 27 Liquid Glass design system:
/// - Pure crystalline translucent liquid glass with dynamic real-time refraction
/// - Luminous specular hairline rim with dual-point refraction lighting
/// - Fluid liquid droplet active tab indicator with authentic spring stretch & squash physics
/// - Tactile haptic feedback ticks on live tab crossing
/// - High-contrast SF Pro iconography (outline when inactive, filled when active)
public struct LiquidGlassBottomTabs: View {
    public let tabs: [NavigationTabItem]
    @Binding public var selectedIndex: Int
    public var onTabSelected: ((Int) -> Void)?
    
    @Environment(\.colorScheme) private var colorScheme
    @CFState private var dragOffset: CGFloat = 0
    @CFState private var isDragging: Bool = false
    @CFState private var hoveredTabIndex: Int = 0
    @CFState private var lastHapticTabIndex: Int = -1
    
    public init(
        tabs: [NavigationTabItem],
        selectedIndex: Binding<Int>,
        onTabSelected: ((Int) -> Void)? = nil
    ) {
        self.tabs = tabs
        self._selectedIndex = selectedIndex
        self.onTabSelected = onTabSelected
    }
    
    public var body: some View {
        GeometryReader { proxy in
            let totalWidth = proxy.size.width
            let horizontalPadding: CGFloat = 4
            let availableWidth = max(0, totalWidth - (horizontalPadding * 2))
            let tabWidth = availableWidth / CGFloat(max(1, tabs.count))
            let indicatorInset: CGFloat = 3
            let indicatorWidth = tabWidth - (indicatorInset * 2)
            let baseDropletX = horizontalPadding + (CGFloat(selectedIndex) * tabWidth) + indicatorInset
            let currentDropletX = baseDropletX + dragOffset
            
            // Fluid liquid mercury elasticity calculations
            let displacement = abs(dragOffset)
            let stretchRatio = min(0.40, displacement / max(1, tabWidth))
            let stretchFactor: CGFloat = isDragging ? (1.0 + stretchRatio * 0.85) : 1.0
            let squashFactor: CGFloat = isDragging ? max(0.85, 1.0 - stretchRatio * 0.35) : 1.0
            
            ZStack(alignment: .leading) {
                // Layer 1: Fluid Liquid Droplet Active Tab Indicator
                // Translucent liquid glass mercury droplet with specular sheen
                ZStack {
                    // Droplet Body
                    Capsule(style: .continuous)
                        .fill(
                            colorScheme == .dark
                                ? Color.white.opacity(isDragging ? 0.30 : 0.22)
                                : Color.white.opacity(isDragging ? 0.85 : 0.70)
                        )
                    
                    // Specular Top Sheen Reflection
                    Capsule(style: .continuous)
                        .fill(
                            LinearGradient(
                                stops: [
                                    .init(color: Color.white.opacity(isDragging ? 0.60 : 0.40), location: 0.0),
                                    .init(color: Color.white.opacity(0.08), location: 0.35),
                                    .init(color: Color.clear, location: 0.70)
                                ],
                                startPoint: .top,
                                endPoint: .bottom
                            )
                        )
                        .padding(0.75)
                    
                    // Specular Inner Rim
                    Capsule(style: .continuous)
                        .strokeBorder(
                            colorScheme == .dark
                                ? Color.white.opacity(isDragging ? 0.65 : 0.40)
                                : Color.white.opacity(0.80),
                            lineWidth: 0.75
                        )
                }
                .frame(width: indicatorWidth, height: 52)
                .scaleEffect(
                    x: stretchFactor,
                    y: squashFactor,
                    anchor: dragOffset >= 0 ? .leading : .trailing
                )
                .shadow(
                    color: Color.black.opacity(isDragging ? 0.30 : 0.16),
                    radius: isDragging ? 10 : 5,
                    x: 0,
                    y: isDragging ? 4 : 2
                )
                .offset(x: currentDropletX)
                .animation(.spring(response: 0.32, dampingFraction: 0.68), value: selectedIndex)
                .animation(.interactiveSpring(response: 0.15, dampingFraction: 0.80), value: dragOffset)
                .animation(.spring(response: 0.22, dampingFraction: 0.75), value: isDragging)
                
                // Layer 2: SF Pro Tab Glyphs & Typography
                HStack(spacing: 0) {
                    ForEach(tabs) { tab in
                        let isSelectedTab = selectedIndex == tab.id
                        let isHoveredTab = isDragging && hoveredTabIndex == tab.id
                        let isActive = isHoveredTab || (!isDragging && isSelectedTab)
                        
                        Button(action: {
                            #if canImport(UIKit)
                            UIImpactFeedbackGenerator(style: .light).impactOccurred()
                            #endif
                            withAnimation(.spring(response: 0.32, dampingFraction: 0.68)) {
                                selectedIndex = tab.id
                                onTabSelected?(tab.id)
                            }
                        }) {
                            VStack(spacing: 4) {
                                Image(systemName: isActive ? tab.selectedSystemImage : tab.systemImage)
                                    .font(.system(size: 20, weight: isActive ? .semibold : .medium))
                                    .symbolRenderingMode(.hierarchical)
                                    .foregroundColor(
                                        isActive
                                            ? (colorScheme == .dark ? Color.white : Color.black)
                                            : (colorScheme == .dark ? Color.white.opacity(0.60) : Color.black.opacity(0.55))
                                    )
                                    .scaleEffect(isActive ? (isDragging ? 1.14 : 1.06) : 1.0)
                                
                                Text(tab.title)
                                    .font(.system(size: 11, weight: isActive ? .semibold : .medium, design: .default))
                                    .foregroundColor(
                                        isActive
                                            ? (colorScheme == .dark ? Color.white : Color.black)
                                            : (colorScheme == .dark ? Color.white.opacity(0.60) : Color.black.opacity(0.55))
                                    )
                            }
                            .frame(maxWidth: .infinity, maxHeight: .infinity)
                            .contentShape(Rectangle())
                        }
                        .buttonStyle(PlainButtonStyle())
                        .suppressFocusRing()
                    }
                }
                .padding(.horizontal, horizontalPadding)
                .frame(height: 64)
            }
            .frame(height: 64)
            // Authentic Apple Liquid Glass Material Backing
            .background(
                Capsule(style: .continuous)
                    .fill(.ultraThinMaterial)
            )
            .background(
                Capsule(style: .continuous)
                    .fill(colorScheme == .dark ? Color.white.opacity(0.10) : Color.white.opacity(0.40))
            )
            // Specular Hairline Perimeter Rim
            .overlay(
                Capsule(style: .continuous)
                    .strokeBorder(
                        LinearGradient(
                            stops: [
                                .init(color: Color.white.opacity(0.75), location: 0.0),
                                .init(color: Color.white.opacity(0.18), location: 0.45),
                                .init(color: Color.white.opacity(0.45), location: 1.0)
                            ],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        ),
                        lineWidth: 0.85
                    )
            )
            .shadow(color: Color.black.opacity(0.22), radius: 18, x: 0, y: 8)
            .shadow(color: Color.black.opacity(0.08), radius: 4, x: 0, y: 2)
            .glassEffect(.regular.interactive(), in: Capsule())
            .simultaneousGesture(
                DragGesture(minimumDistance: 0)
                    .onChanged { value in
                        if !isDragging {
                            isDragging = true
                            hoveredTabIndex = selectedIndex
                            lastHapticTabIndex = selectedIndex
                            #if canImport(UIKit)
                            UIImpactFeedbackGenerator(style: .light).impactOccurred()
                            #endif
                        }
                        
                        dragOffset = value.translation.width
                        
                        // Compute live hovered tab index under finger
                        let rawHoverIndex = selectedIndex + Int(round(dragOffset / max(1, tabWidth)))
                        let currentHover = max(0, min(tabs.count - 1, rawHoverIndex))
                        
                        if currentHover != lastHapticTabIndex {
                            lastHapticTabIndex = currentHover
                            #if canImport(UIKit)
                            UISelectionFeedbackGenerator().selectionChanged()
                            #endif
                        }
                        hoveredTabIndex = currentHover
                    }
                    .onEnded { value in
                        let translation = value.translation.width
                        let velocity = value.predictedEndTranslation.width
                        let predictedOffset = translation + (velocity * 0.2)
                        let predictedTabChange = Int(round(predictedOffset / max(1, tabWidth)))
                        let targetIndex = max(0, min(tabs.count - 1, selectedIndex + predictedTabChange))
                        
                        #if canImport(UIKit)
                        UIImpactFeedbackGenerator(style: .medium).impactOccurred()
                        #endif
                        
                        withAnimation(.spring(response: 0.32, dampingFraction: 0.68)) {
                            selectedIndex = targetIndex
                            dragOffset = 0
                            isDragging = false
                            hoveredTabIndex = targetIndex
                            lastHapticTabIndex = -1
                            onTabSelected?(targetIndex)
                        }
                    }
            )
        }
        .frame(height: 64)
    }
}
