import SwiftUI
import WidgetKit

@main
struct ClassFlowWidgetBundle: WidgetBundle {
    var body: some Widget {
        ClassesScheduleWidget()
        TasksStatusWidget()
        #if canImport(ActivityKit) && os(iOS)
        LiveClassActivityWidget()
        #endif
    }
}
