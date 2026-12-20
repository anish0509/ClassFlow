#if canImport(ActivityKit) && os(iOS)
import ActivityKit
import SwiftUI
import WidgetKit

struct LiveClassActivityWidget: Widget {
    var body: some WidgetConfiguration {
        ActivityConfiguration(for: ClassFlowLiveActivityAttributes.self) { context in
            LiveClassLockScreenView(context: context)
                .widgetURL(deepLink(for: context.attributes.courseId))
        } dynamicIsland: { context in
            let accent = Color.widgetHex(context.state.colorHex)
            return DynamicIsland {
                DynamicIslandExpandedRegion(.leading) {
                    HStack(spacing: 6) {
                        Circle()
                            .fill(accent)
                            .frame(width: 8, height: 8)
                        Text(context.state.courseCode)
                            .font(.system(size: 13, weight: .bold))
                            .foregroundColor(accent)
                    }
                    .padding(.leading, 4)
                }
                DynamicIslandExpandedRegion(.trailing) {
                    if context.isStale || context.state.endDate <= Date() {
                        Text("Ended")
                            .font(.system(size: 13, weight: .bold, design: .rounded))
                            .foregroundColor(.secondary)
                            .padding(.trailing, 4)
                    } else {
                        HStack(spacing: 4) {
                            Text(timerInterval: context.state.startDate...context.state.endDate, countsDown: true)
                                .font(.system(size: 14, weight: .bold, design: .rounded))
                                .monospacedDigit()
                                .foregroundColor(.white)
                            Text("left")
                                .font(.system(size: 11, weight: .medium))
                                .foregroundColor(.secondary)
                        }
                        .padding(.trailing, 4)
                    }
                }
                DynamicIslandExpandedRegion(.center) {
                    Text(context.state.courseTitle)
                        .font(.system(size: 14, weight: .semibold))
                        .lineLimit(1)
                }
                DynamicIslandExpandedRegion(.bottom) {
                    VStack(alignment: .leading, spacing: 6) {
                        ProgressView(
                            timerInterval: context.state.startDate...context.state.endDate,
                            countsDown: false
                        ) {
                            EmptyView()
                        } currentValueLabel: {
                            EmptyView()
                        }
                        .tint(accent)

                        HStack(spacing: 6) {
                            if !context.state.room.isEmpty {
                                Label(context.state.room, systemImage: "mappin.and.ellipse")
                                    .font(.system(size: 11, weight: .medium))
                                    .foregroundColor(.secondary)
                            }
                            Spacer(minLength: 4)
                            Text(nextSummary(for: context.state))
                                .font(.system(size: 11, weight: .semibold))
                                .foregroundColor(.cyan)
                                .lineLimit(1)
                        }
                    }
                    .padding(.horizontal, 4)
                }
            } compactLeading: {
                HStack(spacing: 4) {
                    Circle()
                        .fill(accent)
                        .frame(width: 6, height: 6)
                    Text(context.state.courseCode)
                        .font(.system(size: 11, weight: .bold))
                        .foregroundColor(accent)
                        .lineLimit(1)
                }
            } compactTrailing: {
                if context.isStale || context.state.endDate <= Date() {
                    Text("Done")
                        .font(.system(size: 11, weight: .bold, design: .rounded))
                        .foregroundColor(.secondary)
                } else {
                    Text(timerInterval: context.state.startDate...context.state.endDate, countsDown: true)
                        .font(.system(size: 11, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .foregroundColor(.white)
                        .frame(maxWidth: 46, alignment: .trailing)
                }
            } minimal: {
                Image(systemName: "clock.fill")
                    .font(.system(size: 11, weight: .bold))
                    .foregroundColor(accent)
            }
            .widgetURL(deepLink(for: context.attributes.courseId))
            .keylineTint(accent)
        }
    }

    private func deepLink(for courseId: String) -> URL {
        var components = URLComponents()
        components.scheme = "classflow"
        components.host = "course"
        components.queryItems = [URLQueryItem(name: "id", value: courseId)]
        return components.url ?? URL(string: "classflow://tab/0")!
    }

    private func nextSummary(for state: ClassFlowLiveActivityAttributes.ContentState) -> String {
        if let nextCode = state.nextCourseCode, let nextTime = state.nextStartTime {
            let roomSuffix = (state.nextRoom?.isEmpty == false) ? " • \(state.nextRoom!)" : ""
            return "Next: \(nextCode)\(roomSuffix) at \(nextTime)"
        }
        return "Last class today"
    }
}

private struct LiveClassLockScreenView: View {
    let context: ActivityViewContext<ClassFlowLiveActivityAttributes>

    private var isEnded: Bool {
        context.isStale || context.state.endDate <= Date()
    }

    var body: some View {
        let accent = Color.widgetHex(context.state.colorHex)
        VStack(alignment: .leading, spacing: 8) {
            HStack(alignment: .center, spacing: 8) {
                Capsule()
                    .fill(isEnded ? Color.gray : accent)
                    .frame(width: 4, height: 34)

                VStack(alignment: .leading, spacing: 2) {
                    HStack(spacing: 6) {
                        Text(context.state.courseCode)
                            .font(.system(size: 12, weight: .bold))
                            .foregroundColor(isEnded ? .secondary : accent)
                        if !context.state.room.isEmpty {
                            Text("• \(context.state.room)")
                                .font(.system(size: 12, weight: .medium))
                                .foregroundColor(.secondary)
                        }
                        if let status = context.state.attendanceStatus, !status.isEmpty {
                            Text(status.uppercased())
                                .font(.system(size: 9, weight: .bold))
                                .foregroundColor(statusColor(status))
                                .padding(.horizontal, 6)
                                .padding(.vertical, 2)
                                .background(statusColor(status).opacity(0.16), in: Capsule())
                        }
                    }
                    Text(context.state.courseTitle)
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundColor(.primary)
                        .lineLimit(1)
                }

                Spacer(minLength: 8)

                VStack(alignment: .trailing, spacing: 1) {
                    if isEnded {
                        Text("Ended")
                            .font(.system(size: 15, weight: .bold, design: .rounded))
                            .foregroundColor(.secondary)
                        Text("session finished")
                            .font(.system(size: 10, weight: .medium))
                            .foregroundColor(.secondary)
                    } else {
                        Text(timerInterval: context.state.startDate...context.state.endDate, countsDown: true)
                            .font(.system(size: 16, weight: .bold, design: .rounded))
                            .monospacedDigit()
                            .foregroundColor(.primary)
                        Text("remaining")
                            .font(.system(size: 10, weight: .medium))
                            .foregroundColor(.secondary)
                    }
                }
            }

            if !isEnded {
                ProgressView(
                    timerInterval: context.state.startDate...context.state.endDate,
                    countsDown: false
                ) {
                    EmptyView()
                } currentValueLabel: {
                    EmptyView()
                }
                .tint(accent)
            }

            HStack(spacing: 6) {
                Image(systemName: "arrow.turn.down.right")
                    .font(.system(size: 10, weight: .semibold))
                    .foregroundColor(.cyan)
                if let nextCode = context.state.nextCourseCode, let nextTime = context.state.nextStartTime {
                    let roomPart = (stateNextRoom(context.state).isEmpty) ? "" : " • \(stateNextRoom(context.state))"
                    Text("Next: \(nextCode)\(roomPart) at \(nextTime)")
                        .font(.system(size: 12, weight: .medium))
                        .foregroundColor(.secondary)
                        .lineLimit(1)
                } else {
                    Text("Last class today")
                        .font(.system(size: 12, weight: .medium))
                        .foregroundColor(.secondary)
                }
                Spacer()
            }
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 12)
        .activityBackgroundTint(Color(.secondarySystemBackground).opacity(0.88))
        .activitySystemActionForegroundColor(accent)
    }

    private func stateNextRoom(_ state: ClassFlowLiveActivityAttributes.ContentState) -> String {
        state.nextRoom ?? ""
    }

    private func statusColor(_ status: String) -> Color {
        switch status.lowercased() {
        case "present", "attended": return .green
        case "absent": return .red
        default: return .orange
        }
    }
}
#endif
