import SwiftUI

public struct AttendanceRing: View {
    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    public var percentage: Double
    public var size: CGFloat
    public var strokeWidth: CGFloat
    public var accentColor: Color
    public var animateOnAppear: Bool

    @State private var animatedProgress: Double = 0
    @State private var displayedValue: Double = 0
    @State private var ringScale: CGFloat = 0.94

    public init(
        percentage: Double,
        size: CGFloat = 52,
        strokeWidth: CGFloat = 5,
        accentColor: Color = Color.blue,
        animateOnAppear: Bool = true
    ) {
        self.percentage = percentage
        self.size = size
        self.strokeWidth = strokeWidth
        self.accentColor = accentColor
        self.animateOnAppear = animateOnAppear
    }

    private var targetProgress: Double {
        min(max(percentage / 100.0, 0.0), 1.0)
    }

    private var arcGradient: AngularGradient {
        AngularGradient(
            gradient: Gradient(stops: [
                .init(color: accentColor.opacity(0.75), location: 0.0),
                .init(color: accentColor, location: 0.72),
                .init(color: accentColor.opacity(0.95), location: 1.0)
            ]),
            center: .center,
            startAngle: .degrees(0),
            endAngle: .degrees(360)
        )
    }

    public var body: some View {
        ZStack {
            // Subtle inner glass backing so the percentage reads sharply over translucent cards
            Circle()
                .fill(accentColor.opacity(colorScheme == .dark ? 0.08 : 0.06))
                .padding(strokeWidth * 0.55)

            // Track
            Circle()
                .stroke(
                    accentColor.opacity(colorScheme == .dark ? 0.18 : 0.15),
                    style: StrokeStyle(lineWidth: strokeWidth, lineCap: .round)
                )

            // Active sweeping progress arc with soft iOS glow
            Circle()
                .trim(from: 0, to: CGFloat(animatedProgress))
                .stroke(
                    arcGradient,
                    style: StrokeStyle(lineWidth: strokeWidth, lineCap: .round)
                )
                .rotationEffect(.degrees(-90))
                .shadow(
                    color: accentColor.opacity(colorScheme == .dark ? 0.36 : 0.22),
                    radius: strokeWidth * 0.9,
                    x: 0,
                    y: 0
                )

            // Count-up rounded percentage typography
            RingPercentageLabel(value: displayedValue, size: size)
        }
        .scaleEffect(ringScale)
        .frame(width: size, height: size)
        .onAppear {
            if reduceMotion || !animateOnAppear {
                animatedProgress = targetProgress
                displayedValue = percentage
                ringScale = 1.0
            } else {
                animatedProgress = 0
                displayedValue = 0
                ringScale = 0.88
                withAnimation(.spring(response: 0.78, dampingFraction: 0.72)) {
                    animatedProgress = targetProgress
                    displayedValue = percentage
                    ringScale = 1.0
                }
            }
        }
        .onChange(of: percentage) { _, newValue in
            let nextProgress = min(max(newValue / 100.0, 0.0), 1.0)
            if reduceMotion {
                animatedProgress = nextProgress
                displayedValue = newValue
                ringScale = 1.0
            } else {
                withAnimation(.spring(response: 0.65, dampingFraction: 0.76)) {
                    animatedProgress = nextProgress
                    displayedValue = newValue
                }
            }
        }
    }
}

private struct RingPercentageLabel: View, @preconcurrency Animatable {
    var value: Double
    let size: CGFloat

    var animatableData: Double {
        get { value }
        set { value = newValue }
    }

    var body: some View {
        let intVal = max(0, min(100, Int(round(value))))
        HStack(alignment: .firstTextBaseline, spacing: 0.5) {
            Text("\(intVal)")
                .font(.system(size: size * (intVal >= 100 ? 0.265 : 0.305), weight: .heavy, design: .rounded))
                .monospacedDigit()
                .foregroundColor(.primary)
            Text("%")
                .font(.system(size: size * 0.165, weight: .bold, design: .rounded))
                .foregroundColor(.secondary)
        }
        .lineLimit(1)
        .minimumScaleFactor(0.72)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(intVal)%")
    }
}
