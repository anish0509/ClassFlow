import SwiftUI
import WidgetKit

struct TasksTimelineEntry: TimelineEntry {
    let date: Date
    let snapshot: WidgetSnapshot?
}

struct TasksTimelineProvider: TimelineProvider {
    func placeholder(in context: Context) -> TasksTimelineEntry {
        TasksTimelineEntry(date: Date(), snapshot: WidgetSnapshot.samplePreview())
    }

    func getSnapshot(in context: Context, completion: @escaping (TasksTimelineEntry) -> Void) {
        if context.isPreview {
            let snap = WidgetSnapshotStore.load()?.refreshedForDate(Date()) ?? WidgetSnapshot.samplePreview()
            completion(TasksTimelineEntry(date: Date(), snapshot: snap))
        } else {
            completion(TasksTimelineEntry(date: Date(), snapshot: WidgetSnapshotStore.load()?.refreshedForDate(Date())))
        }
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<TasksTimelineEntry>) -> Void) {
        let now = Date()
        let snap = WidgetSnapshotStore.load()?.refreshedForDate(now)
        let refreshDate = Calendar.current.date(byAdding: .minute, value: 30, to: now) ?? now.addingTimeInterval(1800)
        completion(Timeline(entries: [TasksTimelineEntry(date: now, snapshot: snap)], policy: .after(refreshDate)))
    }
}

struct TasksStatusWidgetView: View {
    @Environment(\.widgetFamily) private var family
    let entry: TasksTimelineEntry

    private var tasks: [WidgetTaskEntry] {
        entry.snapshot?.pendingTasks ?? []
    }

    var body: some View {
        Group {
            if entry.snapshot == nil {
                VStack(alignment: .leading, spacing: 6) {
                    Image(systemName: "checklist")
                        .font(.system(size: 18, weight: .semibold))
                        .foregroundColor(.purple)
                        .widgetAccentable()
                    Text("Open ClassFlow")
                        .font(.system(size: 13, weight: .bold))
                        .foregroundColor(.primary)
                    Text("Open the app once to sync your pending tasks.")
                        .font(.system(size: 10.5))
                        .foregroundColor(.secondary)
                        .lineLimit(2)
                }
                .padding(10)
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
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
                default:
                    mediumView
                }
            }
        }
        .widgetURL(URL(string: "classflow://tasks"))
        .containerBackground(for: .widget) {
            WidgetLiquidGlassContainerBackground(kind: .tasks)
        }
    }

    private var smallView: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 6) {
                WidgetGlassHeaderIcon(systemName: "checkmark.circle.fill", tint: .purple)
                Text("TASKS")
                    .font(.system(size: 10, weight: .bold))
                    .tracking(0.4)
                    .foregroundColor(.secondary)
                Spacer()
                Text("\(tasks.count)")
                    .font(.system(size: 10.5, weight: .bold, design: .rounded))
                    .foregroundColor(.purple)
                    .widgetAccentable()
                    .padding(.horizontal, 7)
                    .padding(.vertical, 2.5)
                    .widgetGlassPill(tint: .purple)
            }

            if let top = tasks.first {
                let accent = Color.widgetHex(top.courseColorHex ?? "#BF5AF2")
                VStack(alignment: .leading, spacing: 5) {
                    HStack(spacing: 6) {
                        Capsule()
                            .fill(accent)
                            .frame(width: 3, height: 28)
                            .shadow(color: accent.opacity(0.45), radius: 4)
                            .widgetAccentable()
                        VStack(alignment: .leading, spacing: 2) {
                            if let short = top.courseShortName {
                                Text(short)
                                    .font(.system(size: 9.5, weight: .bold))
                                    .foregroundColor(accent)
                                    .widgetAccentable()
                            }
                            Text(top.title)
                                .font(.system(size: 13.5, weight: .bold))
                                .foregroundColor(.primary)
                                .lineLimit(2)
                        }
                    }

                    Spacer(minLength: 0)

                    HStack(spacing: 4) {
                        if let due = top.dueDate {
                            Text(top.dueTime.map { "Due \(due) • \($0)" } ?? "Due \(due)")
                                .font(.system(size: 9.5, weight: .semibold, design: .monospaced))
                                .foregroundColor(top.isOverdue ? .red : .secondary)
                                .widgetAccentable(top.isOverdue)
                                .lineLimit(1)
                        }
                        Spacer(minLength: 2)
                        Text(top.priority.uppercased())
                            .font(.system(size: 8, weight: .bold))
                            .foregroundColor(top.priority == "high" ? .orange : .secondary)
                            .widgetAccentable(top.priority == "high")
                            .padding(.horizontal, 6)
                            .padding(.vertical, 2)
                            .widgetGlassPill(tint: top.priority == "high" ? .orange : .purple)
                    }
                }
                .padding(9)
                .widgetGlassCard(cornerRadius: 13, accent: accent)
            } else {
                Spacer(minLength: 0)
                VStack(alignment: .leading, spacing: 4) {
                    Image(systemName: "sparkles")
                        .font(.system(size: 19))
                        .foregroundColor(.purple)
                        .widgetAccentable()
                    Text("All Caught Up!")
                        .font(.system(size: 14, weight: .bold))
                        .foregroundColor(.primary)
                    Text("No pending tasks")
                        .font(.system(size: 10.5))
                        .foregroundColor(.secondary)
                }
                .padding(10)
                .frame(maxWidth: .infinity, alignment: .leading)
                .widgetGlassCard(cornerRadius: 13, accent: .purple)
                Spacer(minLength: 0)
            }
        }
    }

    private var mediumView: some View {
        tasksListView(limit: 3)
    }

    private var largeView: some View {
        tasksListView(limit: 6)
    }

    private func tasksListView(limit: Int) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                HStack(spacing: 6) {
                    WidgetGlassHeaderIcon(systemName: "checkmark.circle.fill", tint: .purple)
                    Text("Pending Tasks")
                        .font(.system(size: 13.5, weight: .bold))
                        .foregroundColor(.primary)
                }
                Spacer()
                Text("\(tasks.count) pending")
                    .font(.system(size: 10, weight: .bold, design: .rounded))
                    .foregroundColor(.purple)
                    .widgetAccentable()
                    .padding(.horizontal, 8)
                    .padding(.vertical, 3)
                    .widgetGlassPill(tint: .purple)
            }

            if tasks.isEmpty {
                Spacer(minLength: 0)
                HStack(spacing: 10) {
                    Image(systemName: "checkmark.seal.fill")
                        .font(.system(size: 20))
                        .foregroundColor(.green)
                        .widgetAccentable()
                    Text("All tasks completed! You're caught up.")
                        .font(.system(size: 12.5, weight: .medium))
                        .foregroundColor(.secondary)
                }
                .padding(10)
                .frame(maxWidth: .infinity, alignment: .leading)
                .widgetGlassCard(cornerRadius: 13, accent: .green)
                Spacer(minLength: 0)
            } else {
                VStack(spacing: 6) {
                    ForEach(tasks.prefix(limit)) { task in
                        let accent = Color.widgetHex(task.courseColorHex ?? "#BF5AF2")
                        HStack(spacing: 8) {
                            Circle()
                                .strokeBorder(accent, lineWidth: 2)
                                .frame(width: 12, height: 12)
                                .shadow(color: accent.opacity(0.35), radius: 3)
                                .widgetAccentable()

                            VStack(alignment: .leading, spacing: 1.5) {
                                Text(task.title)
                                    .font(.system(size: 11.5, weight: .semibold))
                                    .foregroundColor(.primary)
                                    .lineLimit(1)
                                HStack(spacing: 4) {
                                    if let short = task.courseShortName {
                                        Text(short)
                                            .font(.system(size: 9.5, weight: .bold))
                                            .foregroundColor(accent)
                                            .widgetAccentable()
                                    }
                                    if let due = task.dueDate {
                                        Text(task.dueTime.map { "Due \(due) \($0)" } ?? "Due \(due)")
                                            .font(.system(size: 9.5, design: .monospaced))
                                            .foregroundColor(task.isOverdue ? .red : .secondary)
                                    }
                                }
                            }

                            Spacer(minLength: 4)

                            Text(task.priority.uppercased())
                                .font(.system(size: 8.5, weight: .bold))
                                .foregroundColor(task.priority == "high" ? .orange : .secondary)
                                .widgetAccentable(task.priority == "high")
                                .padding(.horizontal, 7)
                                .padding(.vertical, 2.5)
                                .widgetGlassPill(tint: task.priority == "high" ? .orange : accent)
                        }
                        .padding(.horizontal, 9)
                        .padding(.vertical, 6)
                        .widgetGlassCard(cornerRadius: 12, accent: accent)
                    }
                }
                if limit > 3 {
                    Spacer(minLength: 0)
                }
            }
        }
    }

    private var accessoryRectangularView: some View {
        VStack(alignment: .leading, spacing: 2) {
            Label("\(tasks.count) Pending Tasks", systemImage: "checklist")
                .font(.headline)
                .widgetAccentable()
            if let top = tasks.first {
                Text(top.title)
                    .font(.caption)
                    .lineLimit(1)
            } else {
                Text("All caught up")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
        }
    }
}

public struct TasksStatusWidget: Widget {
    public let kind: String = "TasksStatusWidget"

    public init() {}

    public var body: some WidgetConfiguration {
        StaticConfiguration(kind: kind, provider: TasksTimelineProvider()) { entry in
            TasksStatusWidgetView(entry: entry)
        }
        .configurationDisplayName("Pending Tasks")
        .description("Track upcoming deadlines and priority tasks right from your Home Screen.")
        .supportedFamilies([.systemSmall, .systemMedium, .systemLarge, .accessoryRectangular])
    }
}
