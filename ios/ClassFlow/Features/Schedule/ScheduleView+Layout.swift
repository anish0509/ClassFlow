import SwiftUI

// MARK: - Week Timeline Overlap Layout + Task / Exam Block Views

struct WeekPlacedBlock: Identifiable {
    enum Kind {
        case session(ClassSession)
        case exam(ExamItem)
        case task(TaskItem)
    }

    let id: String
    let startMinutes: Int
    let endMinutes: Int
    let orderWeight: Int
    let kind: Kind
    var laneIndex: Int = 0
    var laneCount: Int = 1
}

enum WeekDayLayout {
    static func layout(
        sessions: [ClassSession],
        exams: [ExamItem],
        timedTasks: [TaskItem]
    ) -> [WeekPlacedBlock] {
        var raw: [WeekPlacedBlock] = []

        for s in sessions {
            let start = max(0, min(23 * 60 + 30, s.startMinutes))
            let end = min(24 * 60, max(start + 30, s.endMinutes))
            raw.append(WeekPlacedBlock(
                id: "s_\(s.id)_\(s.startTime)",
                startMinutes: start,
                endMinutes: end,
                orderWeight: 0,
                kind: .session(s)
            ))
        }

        for e in exams {
            let start = max(0, min(23 * 60, e.startMinutes))
            let end = min(24 * 60, start + 75)
            raw.append(WeekPlacedBlock(
                id: "e_\(e.id)",
                startMinutes: start,
                endMinutes: end,
                orderWeight: 1,
                kind: .exam(e)
            ))
        }

        for t in timedTasks {
            guard let dueMins = t.dueMinutes else { continue }
            // Keep late evening deadlines like 23:59 comfortably inside the 24h timeline bottom bound.
            let visualStart = min(23 * 60 + 18, max(0, dueMins))
            let visualEnd = min(24 * 60, visualStart + 42)
            raw.append(WeekPlacedBlock(
                id: "t_\(t.id)",
                startMinutes: visualStart,
                endMinutes: visualEnd,
                orderWeight: 2,
                kind: .task(t)
            ))
        }

        raw.sort { lhs, rhs in
            if lhs.startMinutes != rhs.startMinutes { return lhs.startMinutes < rhs.startMinutes }
            if lhs.endMinutes != rhs.endMinutes { return lhs.endMinutes < rhs.endMinutes }
            return lhs.orderWeight < rhs.orderWeight
        }

        guard !raw.isEmpty else { return [] }

        // Partition into connected overlapping clusters so non-overlapping classes keep full column width.
        var output: [WeekPlacedBlock] = []
        var cluster: [WeekPlacedBlock] = []
        var clusterMaxEnd = -1

        func finalizeCluster(_ items: [WeekPlacedBlock]) {
            guard !items.isEmpty else { return }
            var laneEnds: [Int] = []
            var assigned = items
            for idx in assigned.indices {
                let itemStart = assigned[idx].startMinutes
                if let reusable = laneEnds.firstIndex(where: { $0 <= itemStart }) {
                    assigned[idx].laneIndex = reusable
                    laneEnds[reusable] = assigned[idx].endMinutes
                } else {
                    assigned[idx].laneIndex = laneEnds.count
                    laneEnds.append(assigned[idx].endMinutes)
                }
            }
            let totalLanes = max(1, laneEnds.count)
            for idx in assigned.indices {
                assigned[idx].laneCount = totalLanes
            }
            output.append(contentsOf: assigned)
        }

        for block in raw {
            if cluster.isEmpty || block.startMinutes < clusterMaxEnd {
                cluster.append(block)
                clusterMaxEnd = max(clusterMaxEnd, block.endMinutes)
            } else {
                finalizeCluster(cluster)
                cluster = [block]
                clusterMaxEnd = block.endMinutes
            }
        }
        finalizeCluster(cluster)
        return output
    }
}

struct WeekBlockStyle {
    let accent: Color
    let fill: Color
    let border: Color
    let stripe: Color
    let title: Color
    let expandedTitle: Color
    let subtitle: Color

    static func make(
        hex: String,
        isDark: Bool,
        isSuspended: Bool,
        isEmphasizedBorder: Bool = false,
        isExam: Bool = false
    ) -> WeekBlockStyle {
        let (r, g, b) = parseRGB(hex: hex)
        let (h, s, v) = rgbToHSV(r: r, g: g, b: b)
        let isChromatic = s > 0.12

        if isDark {
            let accentSat = isChromatic ? min(0.92, max(0.58, s * 1.06)) : s
            let accentVal = max(0.96, v)
            let (ar, ag, ab) = hsvToRGB(h: h, s: accentSat, v: accentVal)
            let accent = Color(red: ar, green: ag, blue: ab)
            let fillAlpha: Double = isSuspended ? 0.16 : (isExam ? 0.38 : 0.32)
            let fill = accent.opacity(fillAlpha)
            let borderAlpha: Double = isEmphasizedBorder ? 0.78 : (isSuspended ? 0.22 : (isExam ? 0.48 : 0.38))
            let title = Color(
                red: ar + (1.0 - ar) * 0.56,
                green: ag + (1.0 - ag) * 0.56,
                blue: ab + (1.0 - ab) * 0.56
            ).opacity(isSuspended ? 0.62 : 1.0)
            let subtitle = Color(
                red: ar + (1.0 - ar) * 0.76,
                green: ag + (1.0 - ag) * 0.76,
                blue: ab + (1.0 - ab) * 0.76
            ).opacity(isSuspended ? 0.48 : 0.88)
            return WeekBlockStyle(
                accent: accent,
                fill: fill,
                border: accent.opacity(borderAlpha),
                stripe: accent.opacity(isSuspended ? 0.50 : 0.96),
                title: title,
                expandedTitle: Color.white.opacity(isSuspended ? 0.64 : 0.98),
                subtitle: subtitle
            )
        } else {
            let accentSat = isChromatic ? min(0.92, max(0.50, s * 1.05)) : s
            let accentVal = min(0.88, v)
            let (ar, ag, ab) = hsvToRGB(h: h, s: accentSat, v: accentVal)
            let accent = Color(red: ar, green: ag, blue: ab)
            let fillAlpha: Double = isSuspended ? 0.11 : (isExam ? 0.26 : 0.21)
            let fill = accent.opacity(fillAlpha)
            let borderAlpha: Double = isEmphasizedBorder ? 0.62 : (isSuspended ? 0.18 : (isExam ? 0.34 : 0.26))
            let titleSat = isChromatic ? max(0.68, s) : s
            let titleVal = min(0.42, v)
            let (tr, tg, tb) = hsvToRGB(h: h, s: titleSat, v: titleVal)
            let title = Color(red: tr, green: tg, blue: tb).opacity(isSuspended ? 0.58 : 1.0)
            let darkBase = 24.0 / 255.0
            let subtitle = Color(
                red: tr + (darkBase - tr) * 0.28,
                green: tg + (darkBase - tg) * 0.28,
                blue: tb + (darkBase - tb) * 0.28
            ).opacity(isSuspended ? 0.46 : 0.82)
            return WeekBlockStyle(
                accent: accent,
                fill: fill,
                border: accent.opacity(borderAlpha),
                stripe: accent.opacity(isSuspended ? 0.45 : 0.95),
                title: title,
                expandedTitle: Color(red: 17.0 / 255.0, green: 17.0 / 255.0, blue: 19.0 / 255.0).opacity(isSuspended ? 0.58 : 0.96),
                subtitle: subtitle
            )
        }
    }

    private static func parseRGB(hex: String) -> (Double, Double, Double) {
        let clean = hex.trimmingCharacters(in: CharacterSet.alphanumerics.inverted)
        var value: UInt64 = 0
        Scanner(string: clean).scanHexInt64(&value)
        switch clean.count {
        case 3:
            return (
                Double((value >> 8) * 17) / 255.0,
                Double(((value >> 4) & 0xF) * 17) / 255.0,
                Double((value & 0xF) * 17) / 255.0
            )
        case 6, 8:
            return (
                Double((value >> 16) & 0xFF) / 255.0,
                Double((value >> 8) & 0xFF) / 255.0,
                Double(value & 0xFF) / 255.0
            )
        default:
            return (10.0 / 255.0, 132.0 / 255.0, 1.0)
        }
    }

    private static func rgbToHSV(r: Double, g: Double, b: Double) -> (Double, Double, Double) {
        let maxC = max(r, max(g, b))
        let minC = min(r, min(g, b))
        let delta = maxC - minC
        var h: Double = 0
        if delta > 0.0001 {
            if maxC == r {
                h = ((g - b) / delta).truncatingRemainder(dividingBy: 6)
            } else if maxC == g {
                h = ((b - r) / delta) + 2
            } else {
                h = ((r - g) / delta) + 4
            }
            h *= 60
            if h < 0 { h += 360 }
        }
        let s = maxC > 0.0001 ? delta / maxC : 0
        return (h, s, maxC)
    }

    private static func hsvToRGB(h: Double, s: Double, v: Double) -> (Double, Double, Double) {
        let c = v * s
        let x = c * (1 - abs((h / 60).truncatingRemainder(dividingBy: 2) - 1))
        let m = v - c
        let (r1, g1, b1): (Double, Double, Double)
        switch h {
        case 0..<60: (r1, g1, b1) = (c, x, 0)
        case 60..<120: (r1, g1, b1) = (x, c, 0)
        case 120..<180: (r1, g1, b1) = (0, c, x)
        case 180..<240: (r1, g1, b1) = (0, x, c)
        case 240..<300: (r1, g1, b1) = (x, 0, c)
        default: (r1, g1, b1) = (c, 0, x)
        }
        return (r1 + m, g1 + m, b1 + m)
    }
}
