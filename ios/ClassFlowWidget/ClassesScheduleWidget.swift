import SwiftUI
import WidgetKit

struct ClassesTimelineEntry: TimelineEntry {
    let date: Date
    let snapshot: WidgetSnapshot?
    let isPlaceholder: Bool

    init(date: Date, snapshot: WidgetSnapshot?, isPlaceholder: Bool = false) {
        self.date = date
        self.snapshot = snapshot
        self.isPlaceholder = isPlaceholder
    }
}

struct ClassesTimelineProvider: TimelineProvider {
    func placeholder(in context: Context) -> ClassesTimelineEntry {
        ClassesTimelineEntry(date: Date(), snapshot: WidgetSnapshot.samplePreview(), isPlaceholder: true)
    }

    func getSnapshot(in context: Context, completion: @escaping (ClassesTimelineEntry) -> Void) {
        if context.isPreview {
            completion(ClassesTimelineEntry(date: Date(), snapshot: WidgetSnapshotStore.load() ?? WidgetSnapshot.samplePreview(), isPlaceholder: true))
        } else {
            completion(ClassesTimelineEntry(date: Date(), snapshot: WidgetSnapshotStore.load()))
        }
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<ClassesTimelineEntry>) -> Void) {
        let now = Date()
        guard let snap = WidgetSnapshotStore.load() else {
            let retry = Calendar.current.date(byAdding: .minute, value: 30, to: now) ?? now.addingTimeInterval(1800)
            completion(Timeline(entries: [ClassesTimelineEntry(date: now, snapshot: nil)], policy: .after(retry)))
            return
        }

        var entries: [ClassesTimelineEntry] = [ClassesTimelineEntry(date: now, snapshot: snap)]
        let cal = Calendar.current
        let todayStart = cal.startOfDay(for: now)
        let todaySchedule = snap.schedule(for: todayStart)
        for cls in todaySchedule.classes {
            if let startDate = cal.date(byAdding: .minute, value: cls.startMinutes, to: todayStart), startDate > now {
                let countdownStart = cal.date(byAdding: .minute, value: -59, to: startDate) ?? startDate
                if countdownStart > now {
                    entries.append(ClassesTimelineEntry(date: countdownStart, snapshot: snap))
                }
                entries.append(ClassesTimelineEntry(date: startDate, snapshot: snap))
            }
            if let endDate = cal.date(byAdding: .minute, value: cls.endMinutes, to: todayStart), endDate > now {
                entries.append(ClassesTimelineEntry(date: endDate, snapshot: snap))
            }
        }

        if let tomorrowStart = cal.date(byAdding: .day, value: 1, to: todayStart) {
            entries.append(ClassesTimelineEntry(date: tomorrowStart, snapshot: snap))
            let tomorrowSchedule = snap.schedule(for: tomorrowStart)
            for cls in tomorrowSchedule.classes {
                if let startDate = cal.date(byAdding: .minute, value: cls.startMinutes, to: tomorrowStart) {
                    entries.append(ClassesTimelineEntry(date: startDate, snapshot: snap))
                }
                if let endDate = cal.date(byAdding: .minute, value: cls.endMinutes, to: tomorrowStart) {
                    entries.append(ClassesTimelineEntry(date: endDate, snapshot: snap))
                }
            }
            let dayAfterTomorrow = cal.date(byAdding: .day, value: 2, to: todayStart) ?? tomorrowStart.addingTimeInterval(3600 * 24)
            let sorted = entries.sorted { $0.date < $1.date }
            completion(Timeline(entries: sorted, policy: .after(dayAfterTomorrow)))
        } else {
            let nextRefresh = now.addingTimeInterval(3600 * 6)
            let sorted = entries.sorted { $0.date < $1.date }
            completion(Timeline(entries: sorted, policy: .after(nextRefresh)))
        }
    }
}

struct ClassesScheduleWidgetView: View {
    @Environment(\.widgetFamily) private var family
    let entry: ClassesTimelineEntry

    private var isMissingSnapshot: Bool {
        entry.snapshot == nil
    }

    private var isStaleSnapshot: Bool {
        guard let snap = entry.snapshot, !entry.isPlaceholder else { return false }
        return !snap.covers(date: entry.date)
    }

    private var daySchedule: (isHoliday: Bool, holidayReason: String?, classes: [WidgetClassEntry]) {
        entry.snapshot?.schedule(for: entry.date) ?? (false, nil, [])
    }

    var body: some View {
        Group {
            if isMissingSnapshot {
                promptView(icon: "calendar.badge.plus", title: "Open ClassFlow", subtitle: "Sync your timetable to populate this widget.", tint: .cyan)
            } else if isStaleSnapshot {
                promptView(icon: "arrow.clockwise.circle", title: "Schedule Outdated", subtitle: "Open ClassFlow to refresh your upcoming week.", tint: .orange)
            } else {
                switch family {
                case .systemSmall:
                    smallView
                case .systemMedium:
                    mediumView
                case .systemLarge:
                    largeView
                case .accessoryRectangular:
                    accessoryRectangularView
                case .accessoryCircular:
                    accessoryCircularView
                default:
                    mediumView
                }
            }
        }
        .widgetURL(URL(string: "classflow://tab/0"))
        .containerBackground(for: .widget) {
            WidgetLiquidGlassContainerBackground(kind: .classes)
        }
    }

    private func promptView(icon: String, title: String, subtitle: String, tint: Color) -> some View {
        VStack(alignment: family == .accessoryCircular ? .center : .leading, spacing: 6) {
            Image(systemName: icon)
                .font(.system(size: 18, weight: .semibold))
                .foregroundColor(tint)
                .widgetAccentable()
            if family != .accessoryCircular {
                Text(title)
                    .font(.system(size: 13, weight: .bold))
                    .foregroundColor(.primary)
                Text(subtitle)
                    .font(.system(size: 10.5))
                    .foregroundColor(.secondary)
                    .lineLimit(2)
            }
        }
        .padding(10)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: family == .accessoryCircular ? .center : .leading)
    }

    private var smallView: some View {
        let sched = daySchedule
        return VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 6) {
                WidgetGlassHeaderIcon(systemName: "calendar.badge.clock", tint: .cyan)
                Text("CLASSES")
                    .font(.system(size: 10, weight: .bold))
                    .tracking(0.4)
                    .foregroundColor(.secondary)
                Spacer()
                Text("\(sched.classes.count)")
                    .font(.system(size: 10.5, weight: .bold, design: .rounded))
                    .foregroundColor(.cyan)
                    .widgetAccentable()
                    .padding(.horizontal, 7)
                    .padding(.vertical, 2.5)
                    .widgetGlassPill(tint: .cyan)
            }

            if sched.isHoliday {
                Spacer(minLength: 0)
                VStack(alignment: .leading, spacing: 4) {
                    Image(systemName: "sun.max.fill")
                        .font(.system(size: 19))
                        .foregroundColor(.green)
                        .widgetAccentable()
                    Text("Holiday")
                        .font(.system(size: 14, weight: .bold))
                        .foregroundColor(.primary)
                    Text(sched.holidayReason ?? "Academic Break")
                        .font(.system(size: 10.5))
                        .foregroundColor(.secondary)
                        .lineLimit(2)
                }
                .padding(10)
                .frame(maxWidth: .infinity, alignment: .leading)
                .widgetGlassCard(cornerRadius: 13, accent: .green)
                Spacer(minLength: 0)
            } else if let snap = entry.snapshot, let nextClass = WidgetTimeStatus.nextRelevantClass(in: snap, at: entry.date) {
                let badge = WidgetTimeStatus.badgeLabel(for: nextClass, at: entry.date)
                let accent = Color.widgetHex(nextClass.colorHex)
                VStack(alignment: .leading, spacing: 6) {
                    HStack(spacing: 7) {
                        Capsule()
                            .fill(accent)
                            .frame(width: 3, height: 34)
                            .shadow(color: accent.opacity(0.45), radius: 4)
                            .widgetAccentable()
                        VStack(alignment: .leading, spacing: 2) {
                            Text(badge.text)
                                .font(.system(size: 8.5, weight: .heavy))
                                .foregroundColor(badge.color)
                                .widgetAccentable()
                                .padding(.horizontal, 6)
                                .padding(.vertical, 1.5)
                                .widgetGlassPill(tint: badge.color)
                            Text(nextClass.shortName)
                                .font(.system(size: 15, weight: .bold))
                                .foregroundColor(.primary)
                                .lineLimit(1)
                        }
                    }

                    Text(nextClass.courseName)
                        .font(.system(size: 10.5, weight: .medium))
                        .foregroundColor(.secondary)
                        .lineLimit(1)

                    Spacer(minLength: 0)

                    HStack(spacing: 4) {
                        Text("\(nextClass.startTime)–\(nextClass.endTime)")
                            .font(.system(size: 9.5, weight: .semibold, design: .monospaced))
                            .foregroundColor(.primary.opacity(0.88))
                        Spacer(minLength: 2)
                        if !nextClass.room.isEmpty {
                            Text(nextClass.room)
                                .font(.system(size: 9.5, weight: .medium))
                                .foregroundColor(.secondary)
                                .lineLimit(1)
                        }
                    }
                }
                .padding(9)
                .widgetGlassCard(cornerRadius: 13, accent: accent)
            } else {
                Spacer(minLength: 0)
                VStack(alignment: .leading, spacing: 4) {
                    Image(systemName: "checkmark.seal.fill")
                        .font(.system(size: 19))
                        .foregroundColor(.green)
                        .widgetAccentable()
                    Text("Free Day")
                        .font(.system(size: 14, weight: .bold))
                        .foregroundColor(.primary)
                    Text("No classes scheduled")
                        .font(.system(size: 10.5))
                        .foregroundColor(.secondary)
                }
                .padding(10)
                .frame(maxWidth: .infinity, alignment: .leading)
                .widgetGlassCard(cornerRadius: 13, accent: .green)
                Spacer(minLength: 0)
            }
        }
    }

    private var mediumView: some View {
        let sched = daySchedule
        return VStack(alignment: .leading, spacing: 8) {
            HStack {
                HStack(spacing: 6) {
                    WidgetGlassHeaderIcon(systemName: "calendar.badge.clock", tint: .cyan)
                    Text("Today's Classes")
                        .font(.system(size: 13.5, weight: .bold))
                        .foregroundColor(.primary)
                }
                Spacer()
                Text(entry.snapshot?.semesterName ?? "ClassFlow")
                    .font(.system(size: 10, weight: .bold, design: .rounded))
                    .foregroundColor(.cyan)
                    .widgetAccentable()
                    .lineLimit(1)
                    .padding(.horizontal, 8)
                    .padding(.vertical, 3)
                    .widgetGlassPill(tint: .cyan)
            }

            if sched.isHoliday {
                Spacer(minLength: 0)
                HStack(spacing: 10) {
                    Image(systemName: "sun.max.fill")
                        .font(.system(size: 22))
                        .foregroundColor(.green)
                        .widgetAccentable()
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Academic Holiday")
                            .font(.system(size: 14, weight: .bold))
                            .foregroundColor(.green)
                        Text(sched.holidayReason ?? "No classes scheduled today.")
                            .font(.system(size: 11.5))
                            .foregroundColor(.secondary)
                    }
                }
                .padding(10)
                .frame(maxWidth: .infinity, alignment: .leading)
                .widgetGlassCard(cornerRadius: 13, accent: .green)
                Spacer(minLength: 0)
            } else if sched.classes.isEmpty {
                Spacer(minLength: 0)
                HStack(spacing: 10) {
                    Image(systemName: "checkmark.seal.fill")
                        .font(.system(size: 20))
                        .foregroundColor(.green)
                        .widgetAccentable()
                    Text("No classes scheduled today.")
                        .font(.system(size: 12.5, weight: .medium))
                        .foregroundColor(.secondary)
                }
                .padding(10)
                .frame(maxWidth: .infinity, alignment: .leading)
                .widgetGlassCard(cornerRadius: 13, accent: .green)
                Spacer(minLength: 0)
            } else {
                VStack(spacing: 6) {
                    ForEach(sched.classes.prefix(3)) { item in
                        classRow(item)
                    }
                }
            }
        }
    }

    private var largeView: some View {
        let sched = daySchedule
        return VStack(alignment: .leading, spacing: 8) {
            HStack {
                HStack(spacing: 6) {
                    WidgetGlassHeaderIcon(systemName: "calendar.badge.clock", tint: .cyan)
                    Text("Today's Schedule")
                        .font(.system(size: 15, weight: .bold))
                        .foregroundColor(.primary)
                }
                Spacer()
                Text("\(sched.classes.count) Classes")
                    .font(.system(size: 10.5, weight: .bold, design: .rounded))
                    .foregroundColor(.cyan)
                    .widgetAccentable()
                    .padding(.horizontal, 8)
                    .padding(.vertical, 3)
                    .widgetGlassPill(tint: .cyan)
            }

            if sched.isHoliday {
                Spacer(minLength: 0)
                HStack(spacing: 10) {
                    Image(systemName: "sun.max.fill")
                        .font(.system(size: 20))
                        .foregroundColor(.green)
                        .widgetAccentable()
                    Text(sched.holidayReason ?? "Academic Holiday")
                        .font(.system(size: 13.5, weight: .medium))
                        .foregroundColor(.secondary)
                }
                .padding(12)
                .frame(maxWidth: .infinity, alignment: .leading)
                .widgetGlassCard(cornerRadius: 14, accent: .green)
                Spacer(minLength: 0)
            } else if sched.classes.isEmpty {
                Spacer(minLength: 0)
                HStack(spacing: 10) {
                    Image(systemName: "checkmark.seal.fill")
                        .font(.system(size: 20))
                        .foregroundColor(.green)
                        .widgetAccentable()
                    Text("No classes today.")
                        .font(.system(size: 13.5, weight: .medium))
                        .foregroundColor(.secondary)
                }
                .padding(12)
                .frame(maxWidth: .infinity, alignment: .leading)
                .widgetGlassCard(cornerRadius: 14, accent: .green)
                Spacer(minLength: 0)
            } else {
                VStack(spacing: 6) {
                    ForEach(sched.classes.prefix(6)) { item in
                        classRow(item)
                    }
                }
                Spacer(minLength: 0)
            }
        }
    }

    private var accessoryRectangularView: some View {
        let sched = daySchedule
        return VStack(alignment: .leading, spacing: 2) {
            if sched.isHoliday {
                Label("Holiday Today", systemImage: "sun.max.fill")
                    .font(.headline)
                    .widgetAccentable()
                Text(sched.holidayReason ?? "No classes")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            } else if let snap = entry.snapshot, let next = WidgetTimeStatus.nextRelevantClass(in: snap, at: entry.date) {
                Label(next.shortName, systemImage: "graduationcap.fill")
                    .font(.headline)
                    .widgetAccentable()
                Text("\(next.startTime)–\(next.endTime) • \(next.room.isEmpty ? next.courseName : next.room)")
                    .font(.caption)
                    .lineLimit(1)
            } else {
                Label("ClassFlow", systemImage: "checkmark.circle")
                    .font(.headline)
                    .widgetAccentable()
                Text("No classes left today")
                    .font(.caption)
            }
        }
    }

    private var accessoryCircularView: some View {
        let sched = daySchedule
        return ZStack {
            AccessoryWidgetBackground()
            VStack(spacing: 1) {
                Text("\(sched.classes.count)")
                    .font(.system(size: 18, weight: .bold, design: .rounded))
                    .widgetAccentable()
                Text("CLS")
                    .font(.system(size: 8, weight: .bold))
            }
        }
    }

    private func classRow(_ item: WidgetClassEntry) -> some View {
        let badge = WidgetTimeStatus.badgeLabel(for: item, at: entry.date)
        let accent = Color.widgetHex(item.colorHex)
        return HStack(spacing: 7) {
            VStack(alignment: .trailing, spacing: 0.5) {
                Text(item.startTime)
                    .font(.system(size: 10.5, weight: .bold, design: .monospaced))
                    .foregroundColor(.primary)
                Text(item.endTime)
                    .font(.system(size: 8.5, weight: .medium, design: .monospaced))
                    .foregroundColor(.secondary)
            }
            .frame(width: 34, alignment: .trailing)

            Capsule()
                .fill(accent)
                .frame(width: 3, height: 24)
                .shadow(color: accent.opacity(0.45), radius: 3)
                .widgetAccentable()

            VStack(alignment: .leading, spacing: 1) {
                Text("\(item.shortName) • \(item.courseName)")
                    .font(.system(size: 11.5, weight: .semibold))
                    .foregroundColor(.primary)
                    .lineLimit(1)
                if !item.room.isEmpty {
                    Text(item.room)
                        .font(.system(size: 9.5))
                        .foregroundColor(.secondary)
                        .lineLimit(1)
                }
            }

            Spacer(minLength: 4)

            Text(badge.text)
                .font(.system(size: 8, weight: .bold))
                .foregroundColor(badge.color)
                .widgetAccentable()
                .padding(.horizontal, 6.5)
                .padding(.vertical, 2.5)
                .widgetGlassPill(tint: badge.color)
        }
        .padding(.horizontal, 8)
        .padding(.vertical, 5.5)
        .widgetGlassCard(cornerRadius: 12, accent: accent)
    }
}

public struct ClassesScheduleWidget: Widget {
    public let kind: String = "ClassesScheduleWidget"

    public init() {}

    public var body: some WidgetConfiguration {
        StaticConfiguration(kind: kind, provider: ClassesTimelineProvider()) { entry in
            ClassesScheduleWidgetView(entry: entry)
        }
        .configurationDisplayName("Today's Classes")
        .description("View today's timetable, upcoming class room, and attendance status.")
        .supportedFamilies([.systemSmall, .systemMedium, .systemLarge, .accessoryRectangular, .accessoryCircular])
    }
}
