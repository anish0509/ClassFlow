import SwiftUI

public struct ClassesView: View {
    @Environment(\.colorScheme) private var colorScheme
    @ObservedObject public var store = TimetableStore.shared
    
    public init() {}

    @available(*, deprecated, message: "onOpenAdd is unused; use init() instead.")
    public init(onOpenAdd: (() -> Void)? = nil) {}
    
    private func ringColor(for percentage: Double, target: Int) -> Color {
        if percentage >= Double(target) {
            return Color(red: 0.20, green: 0.82, blue: 0.48)
        } else if percentage >= Double(max(0, target - 15)) {
            return Color(red: 1.0, green: 0.62, blue: 0.16)
        } else {
            return Color(red: 0.95, green: 0.42, blue: 0.42)
        }
    }
    
    public var body: some View {
        NavigationStack {
            ScrollView(showsIndicators: false) {
                VStack(alignment: .leading, spacing: 16) {
                    if store.courses.isEmpty {
                        VStack(spacing: 12) {
                            Image(systemName: "graduationcap")
                                .font(.system(size: 42))
                                .foregroundColor(.secondary)
                            Text("No Courses Yet")
                                .font(.system(size: 17, weight: .bold))
                                .foregroundColor(.primary)
                            Text("Tap + to add a course or class session to this semester.")
                                .font(.system(size: 13))
                                .foregroundColor(.secondary)
                                .multilineTextAlignment(.center)
                        }
                        .frame(maxWidth: .infinity)
                        .padding(.top, 60)
                        .padding(.horizontal, 24)
                    } else {
                        // Course cards
                        VStack(spacing: 10) {
                            ForEach(Array(store.courses.enumerated()), id: \.element.id) { index, course in
                                let percentage = store.attendancePercentage(for: course.id)
                                let goal = course.minAttendanceRequirement ?? store.minAttendanceGoal
                                let forecast = store.bunkForecast(for: course.id)
                                let breakdown = store.attendanceBreakdown(for: course.id)
                                let hasHeldClasses = breakdown.totalHeld > 0
                                let ringPercentage = hasHeldClasses ? percentage : 0
                                let statusColor = hasHeldClasses
                                    ? ringColor(for: percentage, target: goal)
                                    : Color(red: 0.56, green: 0.56, blue: 0.58)
                                let a11yPct = hasHeldClasses ? "\(Int(round(percentage))) percent attendance" : "no classes held yet"

                                Button(action: {
                                    ThemeManager.shared.triggerHaptic()
                                    NavigationCoordinator.shared.selectedCourseForDetail = course
                                }) {
                                    CourseAttendanceGlassCard(
                                        course: course,
                                        percentage: ringPercentage,
                                        goal: goal,
                                        statusColor: statusColor,
                                        forecast: forecast,
                                        breakdown: breakdown,
                                        staggerDelay: Double(min(index, 8)) * 0.035
                                    )
                                }
                                .buttonStyle(CourseCardPressStyle())
                                .suppressFocusRing()
                                .accessibilityLabel("\(course.name), \(a11yPct), \(statusBadgeLabel(for: forecast, breakdown: breakdown, goal: goal))")
                                .accessibilityHint("Opens course details")
                            }
                        }
                        .padding(.horizontal, 16)
                    }
                    
                    Spacer().frame(height: 120)
                }
                .padding(.top, 6)
            }
            .navigationTitle("My Courses")
            #if os(iOS)
            .toolbarTitleDisplayMode(.inlineLarge)
            #endif
            .background(CFTheme.screenBackground(colorScheme).ignoresSafeArea())
        }
    }

    private func statusBadgeLabel(
        for forecast: (canBunk: Bool, count: Int, message: String),
        breakdown: (attended: Int, missed: Int, cancelled: Int, totalHeld: Int),
        goal: Int
    ) -> String {
        if breakdown.totalHeld == 0 {
            return "target \(goal) percent"
        } else if !forecast.canBunk {
            return "attend next \(forecast.count)"
        } else if forecast.count == 0 {
            return "on target"
        } else {
            return "safe plus \(forecast.count)"
        }
    }
}

private struct CourseAttendanceGlassCard: View {
    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    let course: Course
    let percentage: Double
    let goal: Int
    let statusColor: Color
    let forecast: (canBunk: Bool, count: Int, message: String)
    let breakdown: (attended: Int, missed: Int, cancelled: Int, totalHeld: Int)
    let staggerDelay: Double

    @State private var appeared: Bool = false

    private var statusBadge: (text: String, icon: String, color: Color) {
        if breakdown.totalHeld == 0 {
            return ("Target \(goal)%", "target", .secondary)
        } else if !forecast.canBunk {
            return ("Attend \(forecast.count)", "exclamationmark.triangle.fill", Color(red: 0.95, green: 0.36, blue: 0.36))
        } else if forecast.count == 0 {
            return ("On Target", "checkmark.circle.fill", Color(red: 1.0, green: 0.62, blue: 0.16))
        } else {
            return ("Safe +\(forecast.count)", "checkmark.shield.fill", Color(red: 0.20, green: 0.82, blue: 0.48))
        }
    }

    private let uniformCardMinHeight: CGFloat = 98

    var body: some View {
        HStack(spacing: 10) {
            VStack(alignment: .leading, spacing: 3) {
                // Code + Safe/Target Forecast Badges
                HStack(spacing: 5) {
                    if !course.shortName.isEmpty {
                        Text(course.shortName)
                            .font(.system(size: 10.5, weight: .bold, design: .rounded))
                            .foregroundColor(CFTheme.readableAccent(forHex: course.colorHex, in: colorScheme))
                            .padding(.horizontal, 7.5)
                            .padding(.vertical, 2.5)
                            .background(
                                Capsule(style: .continuous)
                                    .fill(course.color.opacity(0.18))
                                    .overlay(
                                        Capsule(style: .continuous)
                                            .strokeBorder(course.color.opacity(0.32), lineWidth: 0.6)
                                    )
                            )
                    }

                    Label(statusBadge.text, systemImage: statusBadge.icon)
                        .font(.system(size: 10.5, weight: .bold, design: .rounded))
                        .foregroundColor(statusBadge.color)
                        .padding(.horizontal, 7.5)
                        .padding(.vertical, 2.5)
                        .background(
                            Capsule(style: .continuous)
                                .fill(statusBadge.color.opacity(0.14))
                                .overlay(
                                    Capsule(style: .continuous)
                                        .strokeBorder(statusBadge.color.opacity(0.26), lineWidth: 0.6)
                                )
                        )
                        .lineLimit(1)
                }

                // Full Course Title (2-line wrap so titles don't cut off early)
                Text(course.name)
                    .font(.system(size: 15, weight: .bold))
                    .foregroundColor(.primary)
                    .multilineTextAlignment(.leading)
                    .lineLimit(2)

                // Professor + Held Classes Ratio
                HStack(spacing: 8) {
                    if !course.professor.isEmpty {
                        Label(course.professor, systemImage: "person.crop.circle.fill")
                            .font(.system(size: 11.5, weight: .medium))
                            .symbolRenderingMode(.hierarchical)
                            .foregroundColor(.secondary)
                            .lineLimit(1)
                            .layoutPriority(0)
                    }

                    if breakdown.totalHeld > 0 {
                        Label("\(breakdown.attended)/\(breakdown.totalHeld) attended", systemImage: "checkmark.circle")
                            .font(.system(size: 11.5, weight: .medium))
                            .monospacedDigit()
                            .foregroundColor(.secondary)
                            .lineLimit(1)
                            .layoutPriority(1)
                    }
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)

            HStack(spacing: 5) {
                AttendanceRing(
                    percentage: percentage,
                    size: 52,
                    strokeWidth: 5,
                    accentColor: statusColor
                )

                Image(systemName: "chevron.right")
                    .font(.system(size: 11, weight: .semibold))
                    .foregroundColor(.secondary.opacity(0.45))
            }
        }
        .padding(.leading, 29)
        .padding(.trailing, 16)
        .padding(.vertical, 10)
        .frame(maxWidth: .infinity, minHeight: uniformCardMinHeight, alignment: .center)
        .overlay(alignment: .leading) {
            // Left Vertical Course Accent Stripe (uniform inset clear of 32pt continuous corners)
            RoundedRectangle(cornerRadius: 2.5, style: .continuous)
                .fill(
                    LinearGradient(
                        colors: [course.color, course.color.opacity(0.70)],
                        startPoint: .top,
                        endPoint: .bottom
                    )
                )
                .frame(width: 4)
                .padding(.vertical, 14)
                .padding(.leading, 14)
                .shadow(color: course.color.opacity(0.40), radius: 4, x: 0, y: 0)
        }
        .liquidGlass(cornerRadius: 32, specularAlpha: 0.24, shadowRadius: 10)
        .contentShape(RoundedRectangle(cornerRadius: 32, style: .continuous))
        .opacity(appeared ? 1 : 0)
        .offset(y: appeared ? 0 : 8)
        .onAppear {
            guard !appeared else { return }
            if reduceMotion {
                appeared = true
            } else {
                withAnimation(.spring(response: 0.45, dampingFraction: 0.82).delay(staggerDelay)) {
                    appeared = true
                }
            }
        }
    }
}

private struct CourseCardPressStyle: ButtonStyle {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.98 : 1.0)
            .animation(reduceMotion ? nil : .spring(response: 0.24, dampingFraction: 0.72), value: configuration.isPressed)
    }
}
