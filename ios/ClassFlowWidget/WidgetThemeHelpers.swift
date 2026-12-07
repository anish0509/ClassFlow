import SwiftUI
import WidgetKit

extension Color {
    static func widgetHex(_ hex: String) -> Color {
        let clean = hex.trimmingCharacters(in: CharacterSet.alphanumerics.inverted)
        var int: UInt64 = 0
        Scanner(string: clean).scanHexInt64(&int)
        let r, g, b: UInt64
        switch clean.count {
        case 6:
            r = (int >> 16) & 0xFF
            g = (int >> 8) & 0xFF
            b = int & 0xFF
        default:
            r = 56
            g = 189
            b = 248
        }
        return Color(.sRGB, red: Double(r) / 255, green: Double(g) / 255, blue: Double(b) / 255, opacity: 1)
    }
}

enum WidgetGlassKind {
    case classes
    case tasks

    var primaryTint: Color {
        switch self {
        case .classes: return .cyan
        case .tasks: return .purple
        }
    }
}

/// Treat the whole widget as one lens; WidgetKit owns the backdrop in accented modes.
struct WidgetLiquidGlassContainerBackground: View {
    @Environment(\.widgetRenderingMode) private var renderingMode
    @Environment(\.accessibilityReduceTransparency) private var reduceTransparency
    let kind: WidgetGlassKind

    var body: some View {
        if renderingMode != .fullColor {
            Color.clear
        } else if reduceTransparency {
            Color(uiColor: .systemBackground)
        } else {
            Color.clear
                .glassEffect(.regular.tint(kind.primaryTint.opacity(0.045)), in: ContainerRelativeShape())
        }
    }
}

struct WidgetGlassRowModifier: ViewModifier {
    @Environment(\.widgetRenderingMode) private var renderingMode
    @Environment(\.accessibilityReduceTransparency) private var reduceTransparency
    let cornerRadius: CGFloat
    let accent: Color

    func body(content: Content) -> some View {
        let shape = RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
        if renderingMode != .fullColor {
            content.background(Color.primary.opacity(0.08), in: shape)
        } else if reduceTransparency {
            content.background(Color(uiColor: .secondarySystemBackground), in: shape)
        } else {
            content.background(accent.opacity(0.08), in: shape)
        }
    }
}

/// Flat chips keep status labels legible without stacking glass on glass.
struct WidgetGlassPillModifier: ViewModifier {
    @Environment(\.widgetRenderingMode) private var renderingMode
    let tint: Color

    func body(content: Content) -> some View {
        let ink = renderingMode == .fullColor ? tint : Color.primary
        content.background(ink.opacity(0.12), in: Capsule())
    }
}

extension View {
    func widgetGlassCard(cornerRadius: CGFloat = 12, accent: Color = .cyan) -> some View {
        modifier(WidgetGlassRowModifier(cornerRadius: cornerRadius, accent: accent))
    }

    func widgetGlassPill(tint: Color = .cyan) -> some View {
        modifier(WidgetGlassPillModifier(tint: tint))
    }
}

struct WidgetGlassHeaderIcon: View {
    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.widgetRenderingMode) private var renderingMode
    let systemName: String
    let tint: Color

    var body: some View {
        let isFullColor = renderingMode == .fullColor
        Image(systemName: systemName)
            .font(.system(size: 10.5, weight: .bold))
            .foregroundColor(tint)
            .widgetAccentable()
            .frame(width: 21, height: 21)
            .background {
                Circle()
                    .fill(isFullColor ? tint.opacity(colorScheme == .dark ? 0.20 : 0.15) : Color.white.opacity(0.16))
                    .overlay {
                        Circle()
                            .strokeBorder(Color.white.opacity(isFullColor ? 0.28 : 0.34), lineWidth: 0.6)
                    }
            }
    }
}

enum WidgetTimeStatus {
    static func currentMinutes(from date: Date = Date()) -> Int {
        let comps = Calendar.current.dateComponents([.hour, .minute], from: date)
        return (comps.hour ?? 0) * 60 + (comps.minute ?? 0)
    }

    static func resolvedSchedule(in snapshot: WidgetSnapshot, at date: Date = Date()) -> (isHoliday: Bool, holidayReason: String?, classes: [WidgetClassEntry]) {
        snapshot.schedule(for: date)
    }

    static func nextRelevantClass(in snapshot: WidgetSnapshot, at date: Date = Date()) -> WidgetClassEntry? {
        let daySchedule = resolvedSchedule(in: snapshot, at: date)
        let nowMins = currentMinutes(from: date)
        if let activeOrUpcoming = daySchedule.classes.first(where: { entry in
            entry.attendanceStatus != "cancelled" && entry.endMinutes > nowMins
        }) {
            return activeOrUpcoming
        }
        return daySchedule.classes.first
    }

    static func rowFill(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? Color.white.opacity(0.08) : Color.black.opacity(0.05)
    }

    static func pillFill(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? Color.white.opacity(0.11) : Color.black.opacity(0.06)
    }

    static func classesBackgroundGradient(_ scheme: ColorScheme) -> [Color] {
        scheme == .dark
            ? [Color(red: 0.04, green: 0.07, blue: 0.13), Color(red: 0.08, green: 0.11, blue: 0.20)]
            : [Color(red: 0.96, green: 0.97, blue: 1.00), Color(red: 0.90, green: 0.93, blue: 0.98)]
    }

    static func tasksBackgroundGradient(_ scheme: ColorScheme) -> [Color] {
        scheme == .dark
            ? [Color(red: 0.08, green: 0.05, blue: 0.14), Color(red: 0.13, green: 0.08, blue: 0.21)]
            : [Color(red: 0.98, green: 0.96, blue: 1.00), Color(red: 0.93, green: 0.90, blue: 0.98)]
    }

    static func badgeLabel(for entry: WidgetClassEntry, at date: Date = Date()) -> (text: String, color: Color) {
        if let status = entry.attendanceStatus {
            switch status.lowercased() {
            case "present": return ("PRESENT", .green)
            case "absent": return ("ABSENT", .red)
            case "cancelled", "holiday": return ("CANCELLED", .orange)
            case "shifted": return ("SHIFTED", .purple)
            default: break
            }
        }
        let nowMins = currentMinutes(from: date)
        if nowMins >= entry.startMinutes && nowMins < entry.endMinutes {
            return ("NOW", .green)
        } else if nowMins < entry.startMinutes {
            let diff = entry.startMinutes - nowMins
            if diff < 60 {
                return ("IN \(diff)M", .cyan)
            }
            return ("NEXT", .cyan)
        }
        return ("DONE", .gray)
    }
}
