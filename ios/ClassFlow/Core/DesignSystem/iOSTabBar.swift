import SwiftUI

/// Authentic iOS 27 Floating Liquid Glass Tab Bar built strictly following
/// Apple Developer Human Interface Guidelines (HIG).
public struct iOSTabBar: View {
    public let tabs: [NavigationTabItem]
    @Binding public var selectedIndex: Int
    public var onTabSelected: ((Int) -> Void)?
    
    @CFState private var dragOffset: CGFloat = 0
    @CFState private var isDragging: Bool = false
    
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
            let horizontalPadding: CGFloat = 6
            let availableWidth = max(0, totalWidth - (horizontalPadding * 2))
            let tabWidth = availableWidth / CGFloat(max(1, tabs.count))
            let baseDropletX = horizontalPadding + (CGFloat(selectedIndex) * tabWidth)
            let currentDropletX = baseDropletX + dragOffset
            
            ZStack(alignment: .leading) {
                // Background Layer: Continuous Crystalline Glass Capsule
                Capsule(style: .continuous)
                    .fill(.ultraThinMaterial)
                    .overlay(
                        Capsule(style: .continuous)
                            .strokeBorder(
                                LinearGradient(
                                    colors: [
                                        Color.white.opacity(0.32),
                                        Color.white.opacity(0.12),
                                        Color.white.opacity(0.04),
                                        Color.white.opacity(0.20)
                                    ],
                                    startPoint: .topLeading,
                                    endPoint: .bottomTrailing
                                ),
                                lineWidth: 0.8
                            )
                    )
                    .shadow(color: Color.black.opacity(0.35), radius: 20, x: 0, y: 8)
                
                // Active Tab Sliding Droplet Capsule (iOS 27 Liquid Glass Highlight)
                Capsule(style: .continuous)
                    .fill(Color.white.opacity(isDragging ? 0.20 : 0.14))
                    .overlay(
                        Capsule(style: .continuous)
                            .strokeBorder(
                                LinearGradient(
                                    colors: [
                                        Color.white.opacity(isDragging ? 0.70 : 0.45),
                                        Color(red: 0.0, green: 0.55, blue: 1.0).opacity(isDragging ? 0.60 : 0.25),
                                        Color.white.opacity(0.15)
                                    ],
                                    startPoint: .topLeading,
                                    endPoint: .bottomTrailing
                                ),
                                lineWidth: isDragging ? 1.25 : 0.75
                            )
                    )
                    .overlay(
                        // Top Specular Gleam
                        Capsule(style: .continuous)
                            .fill(
                                LinearGradient(
                                    colors: [
                                        Color.white.opacity(0.40),
                                        Color.white.opacity(0.0)
                                    ],
                                    startPoint: .top,
                                    endPoint: .center
                                )
                            )
                            .padding(1)
                    )
                    .shadow(color: Color(red: 0.0, green: 0.5, blue: 1.0).opacity(0.25), radius: 10, x: 0, y: 3)
                    .frame(width: tabWidth - 4, height: 52)
                    .padding(.leading, 2)
                    .scaleEffect(x: isDragging ? 1.08 : 1.0, y: isDragging ? 1.12 : 1.0, anchor: .center)
                    .offset(x: currentDropletX)
                    .animation(.interpolatingSpring(stiffness: 350, damping: 25), value: selectedIndex)
                    .animation(.interpolatingSpring(stiffness: 350, damping: 25), value: dragOffset)
                    .animation(.spring(response: 0.25, dampingFraction: 0.7), value: isDragging)
                
                // Tab Items
                HStack(spacing: 0) {
                    ForEach(tabs) { tab in
                        let isSelected = selectedIndex == tab.id
                        Button(action: {
                            ThemeManager.shared.triggerHaptic()
                            withAnimation(.interpolatingSpring(stiffness: 380, damping: 26)) {
                                selectedIndex = tab.id
                                onTabSelected?(tab.id)
                            }
                        }) {
                            VStack(spacing: 4) {
                                Image(systemName: tab.systemImage)
                                    .font(.system(size: 20, weight: isSelected ? .semibold : .regular))
                                    .foregroundColor(isSelected ? Color(red: 0.0, green: 0.55, blue: 1.0) : Color.secondary)
                                    .scaleEffect(isSelected ? 1.08 : 1.0)
                                
                                Text(tab.title)
                                    .font(.system(size: 11, weight: isSelected ? .bold : .medium, design: .rounded))
                                    .foregroundColor(isSelected ? Color(red: 0.0, green: 0.55, blue: 1.0) : Color.secondary)
                            }
                            .frame(maxWidth: .infinity, maxHeight: .infinity)
                            .contentShape(Rectangle())
                        }
                        .buttonStyle(PlainButtonStyle())
                    }
                }
                .padding(.horizontal, horizontalPadding)
            }
            .gesture(
                DragGesture(minimumDistance: 4)
                    .onChanged { value in
                        isDragging = true
                        dragOffset = value.translation.width
                    }
                    .onEnded { value in
                        let translation = value.translation.width
                        let predictedTabChange = Int(round(translation / tabWidth))
                        let targetIndex = max(0, min(tabs.count - 1, selectedIndex + predictedTabChange))
                        
                        withAnimation(.interpolatingSpring(stiffness: 350, damping: 24)) {
                            selectedIndex = targetIndex
                            dragOffset = 0
                            isDragging = false
                            onTabSelected?(targetIndex)
                        }
                    }
            )
        }
        .frame(height: 60)
        .padding(.horizontal, 20)
    }
}
