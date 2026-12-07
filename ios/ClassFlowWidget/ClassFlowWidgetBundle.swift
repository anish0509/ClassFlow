import SwiftUI
import WidgetKit

@main
struct ClassFlowWidgetBundle: WidgetBundle {
    var body: some Widget {
        ClassesScheduleWidget()
        TasksStatusWidget()
    }
}
