import SwiftUI
import WidgetKit

extension Color {
    static func widgetHex(_ hex: String) -> Color {
        let clean = hex.trimmingCharacters(in: CharacterSet.alphanumerics.inverted)
        var int: UInt64 = 0
        guard !clean.isEmpty, Scanner(string: clean).scanHexInt64(&int) else {
            return Color(.sRGB, red: 56.0 / 255.0, green: 189.0 / 255.0, blue: 248.0 / 255.0, opacity: 1)
        }
        let a, r, g, b: UInt64
        switch clean.count {
        case 3:
            (a, r, g, b) = (255, (int >> 8) * 17, (int >> 4 & 0xF) * 17, (int & 0xF) * 17)
        case 6:
            (a, r, g, b) = (255, (int >> 16) & 0xFF, (int >> 8) & 0xFF, int & 0xFF)
        case 8:
            (a, r, g, b) = ((int >> 24) & 0xFF, (int >> 16) & 0xFF, (int >> 8) & 0xFF, int & 0xFF)
        default:
            (a, r, g, b) = (255, 56, 189, 248)
        }
        return Color(.sRGB, red: Double(r) / 255, green: Double(g) / 255, blue: Double(b) / 255, opacity: Double(a) / 255)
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

/// Simple transparent widget backdrop (zero glass tint/refraction overlay).
struct WidgetLiquidGlassContainerBackground: View {
    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.widgetRenderingMode) private var renderingMode
    @Environment(\.accessibilityReduceTransparency) private var reduceTransparency
    let kind: WidgetGlassKind

    var body: some View {
        if renderingMode != .fullColor {
            Color.clear
        } else if reduceTransparency {
            Color(uiColor: .systemBackground)
        } else {
            colorScheme == .dark ? Color.black.opacity(0.28) : Color.white.opacity(0.55)
        }
    }
}

struct WidgetGlassRowModifier: ViewModifier {
    @Environment(\.colorScheme) private var colorScheme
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
            content.background(
                colorScheme == .dark ? Color.black.opacity(0.24) : Color.white.opacity(0.45),
                in: shape
            )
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
                    .fill(isFullColor ? tint.opacity(colorScheme == .dark ? 0.18 : 0.14) : Color.white.opacity(0.16))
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
        guard !daySchedule.isHoliday else { return nil }
        let nowMins = currentMinutes(from: date)
        return daySchedule.classes.first(where: { entry in
            let status = entry.attendanceStatus?.lowercased()
            return status != "cancelled" && status != "holiday" && status != "shifted" && entry.endMinutes > nowMins
        })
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
                return ("<1H", .cyan)
            }
            return ("NEXT", .cyan)
        }
        return ("DONE", .gray)
    }
}
