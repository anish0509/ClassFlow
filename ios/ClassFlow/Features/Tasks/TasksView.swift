import SwiftUI

public struct TasksView: View {
    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.dismiss) private var dismiss
    @ObservedObject public var store = TimetableStore.shared
    @State private var selectedSegment: Int = 0 // 0: Tasks, 1: Exams
    @State private var showingAddTask: Bool = false
    @State private var showingAddExam: Bool = false
    @State private var editingTask: TaskItem? = nil
    @State private var editingExam: ExamItem? = nil
    @State private var taskPendingDelete: TaskItem? = nil
    @State private var examPendingDelete: ExamItem? = nil
    
    public init() {}

    private var sortedTasks: [TaskItem] {
        store.tasks.sorted { lhs, rhs in
            if lhs.status != rhs.status {
                return lhs.status == .pending
            }
            if lhs.isOverdue != rhs.isOverdue {
                return lhs.isOverdue
            }
            let lhsDate = lhs.dueDate ?? "9999-99-99"
            let rhsDate = rhs.dueDate ?? "9999-99-99"
            if lhsDate != rhsDate { return lhsDate < rhsDate }
            let lhsMins = lhs.dueMinutes ?? Int.max
            let rhsMins = rhs.dueMinutes ?? Int.max
            if lhsMins != rhsMins { return lhsMins < rhsMins }
            return lhs.title.localizedCaseInsensitiveCompare(rhs.title) == .orderedAscending
        }
    }

    private var sortedExams: [ExamItem] {
        store.exams.sorted { lhs, rhs in
            if lhs.isCompleted != rhs.isCompleted {
                return !lhs.isCompleted
            }
            if lhs.examDate != rhs.examDate { return lhs.examDate < rhs.examDate }
            if lhs.startMinutes != rhs.startMinutes { return lhs.startMinutes < rhs.startMinutes }
            return lhs.title.localizedCaseInsensitiveCompare(rhs.title) == .orderedAscending
        }
    }
    
    public var body: some View {
        NavigationStack {
            taskList
                .navigationTitle("Tasks & Exams")
                #if os(iOS)
                .toolbarTitleDisplayMode(.inlineLarge)
                #endif
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button("Done") { dismiss() }
                    }
                    ToolbarItem(placement: .primaryAction) {
                        Button(selectedSegment == 0 ? "Add Task" : "Add Exam", systemImage: "plus") {
                            ThemeManager.shared.triggerHaptic()
                            if selectedSegment == 0 { showingAddTask = true } else { showingAddExam = true }
                        }
                    }
                }
        }
    }

    private var taskList: some View {
        List {
            Section {
                Picker("View", selection: $selectedSegment) {
                    Text("Tasks (\(store.tasks.count))").tag(0)
                    Text("Exams (\(store.exams.count))").tag(1)
                }
                .pickerStyle(.segmented)
                .accessibilityLabel("Show tasks or exams")
                .onChange(of: selectedSegment) { _, _ in
                    ThemeManager.shared.triggerHaptic()
                }
            }
            .listRowBackground(Color.clear)
            .listRowSeparator(.hidden)
            .listRowInsets(EdgeInsets(top: 6, leading: 20, bottom: 10, trailing: 20))

            if selectedSegment == 0 {
                if sortedTasks.isEmpty {
                    ContentUnavailableView(
                        "No Tasks Yet",
                        systemImage: "checklist",
                        description: Text("Tap + to add an assignment, deadline, or study block.")
                    )
                    .padding(.vertical, 48)
                    .listRowBackground(Color.clear)
                    .listRowSeparator(.hidden)
                } else {
                    ForEach(sortedTasks) { task in
                        let course = task.courseId.flatMap { store.course(for: $0) }
                        let courseTint = course.map { CFTheme.readableAccent(forHex: $0.colorHex, in: colorScheme) } ?? .blue

                        HStack(spacing: 14) {
                            Button(action: {
                                ThemeManager.shared.triggerHaptic()
                                store.toggleTask(id: task.id)
                            }) {
                                Image(systemName: task.status == .completed ? "checkmark.circle.fill" : "circle")
                                    .contentTransition(.symbolEffect(.replace))
                                    .animation(.snappy(duration: 0.22), value: task.status == .completed)
                                    .font(.system(size: 22))
                                    .foregroundColor(task.status == .completed ? .green : .secondary)
                                    .frame(width: 40, height: 40)
                                    .contentShape(Rectangle())
                            }
                            .buttonStyle(.plain)
                            .accessibilityLabel(task.status == .completed ? "Mark \(task.title) pending" : "Mark \(task.title) completed")

                            VStack(alignment: .leading, spacing: 4) {
                                Text(task.title)
                                    .font(.system(size: 15, weight: .semibold))
                                    .strikethrough(task.status == .completed)
                                    .foregroundColor(task.status == .completed ? .secondary : .primary)

                                HStack(spacing: 8) {
                                    if let course {
                                        Text(course.shortName)
                                            .font(.system(size: 11, weight: .bold))
                                            .foregroundColor(courseTint)
                                    }

                                    if let due = task.dueDate {
                                        Text(task.dueTime.map { "Due \(due) • \($0)" } ?? "Due \(due)")
                                            .font(.system(size: 11, weight: .medium))
                                            .foregroundColor(task.isOverdue ? .red : .secondary)
                                    }
                                }
                            }

                            Spacer()

                            Text(task.priority.title.uppercased())
                                .font(.system(size: 11, weight: .bold))
                                .padding(.horizontal, 8)
                                .padding(.vertical, 3)
                                .background(
                                    Capsule().fill(task.priority == .high ? Color.red.opacity(0.18) : Color.blue.opacity(0.15))
                                )
                                .foregroundColor(task.priority == .high ? .red : .blue)
                        }
                        .padding(14)
                        .background(
                            RoundedRectangle(cornerRadius: 18, style: .continuous)
                                .fill(CFTheme.groupedCardFill(colorScheme))
                                .overlay(
                                    RoundedRectangle(cornerRadius: 18, style: .continuous)
                                        .strokeBorder(CFTheme.cardBorder(colorScheme), lineWidth: 0.75)
                                )
                        )
                        .contentShape(Rectangle())
                        .onTapGesture {
                            ThemeManager.shared.triggerHaptic()
                            editingTask = task
                        }
                        .swipeActions(edge: .trailing, allowsFullSwipe: false) {
                            Button(role: .destructive) {
                                ThemeManager.shared.triggerHaptic()
                                taskPendingDelete = task
                            } label: {
                                Label("Delete", systemImage: "trash")
                            }
                        }
                        .contextMenu {
                            Button(action: {
                                ThemeManager.shared.triggerHaptic()
                                store.toggleTask(id: task.id)
                            }) {
                                Label(task.status == .completed ? "Mark Pending" : "Mark Completed", systemImage: "checkmark.circle")
                            }
                            Button(action: { editingTask = task }) {
                                Label("Edit Task", systemImage: "pencil")
                            }
                            Button(role: .destructive, action: { taskPendingDelete = task }) {
                                Label("Delete Task", systemImage: "trash")
                            }
                        }
                        .listRowBackground(Color.clear)
                        .listRowSeparator(.hidden)
                        .listRowInsets(EdgeInsets(top: 5, leading: 20, bottom: 5, trailing: 20))
                    }
                }
            } else {
                if sortedExams.isEmpty {
                    ContentUnavailableView(
                        "No Exams Scheduled",
                        systemImage: "doc.text.magnifyingglass",
                        description: Text("Tap + to add quizzes, midterms, finals, or lab exams.")
                    )
                    .padding(.vertical, 48)
                    .listRowBackground(Color.clear)
                    .listRowSeparator(.hidden)
                } else {
                    ForEach(sortedExams) { exam in
                        let course = exam.courseId.flatMap { store.course(for: $0) }
                        let courseTint = course.map { CFTheme.readableAccent(forHex: $0.colorHex, in: colorScheme) } ?? .blue

                        VStack(alignment: .leading, spacing: 8) {
                            HStack {
                                Text(exam.examType.uppercased())
                                    .font(.system(size: 11, weight: .bold))
                                    .foregroundColor(.orange)
                                    .padding(.horizontal, 8)
                                    .padding(.vertical, 3)
                                    .background(Capsule().fill(Color.orange.opacity(0.18)))

                                Spacer()

                                Text(exam.examDate)
                                    .font(.system(size: 13, weight: .bold))
                                    .foregroundColor(.primary)
                            }

                            HStack {
                                Text(exam.title)
                                    .font(.system(size: 16, weight: .bold))
                                    .strikethrough(exam.isCompleted)
                                    .foregroundColor(exam.isCompleted ? .secondary : .primary)

                                Spacer()

                                Button(action: {
                                    ThemeManager.shared.triggerHaptic()
                                    store.toggleExamCompleted(id: exam.id)
                                }) {
                                    Image(systemName: exam.isCompleted ? "checkmark.circle.fill" : "circle")
                                        .contentTransition(.symbolEffect(.replace))
                                        .animation(.snappy(duration: 0.22), value: exam.isCompleted)
                                        .font(.system(size: 20))
                                        .foregroundColor(exam.isCompleted ? .green : .secondary)
                                        .frame(width: 40, height: 40)
                                        .contentShape(Rectangle())
                                }
                                .buttonStyle(.plain)
                                .accessibilityLabel(exam.isCompleted ? "Mark \(exam.title) pending" : "Mark \(exam.title) completed")
                            }

                            if let course {
                                Text(course.name)
                                    .font(.system(size: 13, weight: .medium))
                                    .foregroundColor(courseTint)
                            }

                            HStack(spacing: 14) {
                                Label(exam.examTime, systemImage: "clock")
                                    .font(.system(size: 12))
                                    .foregroundColor(.secondary)

                                if let loc = exam.location, !loc.isEmpty {
                                    Label(loc, systemImage: "mappin.and.ellipse")
                                        .font(.system(size: 12))
                                        .foregroundColor(.secondary)
                                }
                            }
                        }
                        .padding(16)
                        .background(
                            RoundedRectangle(cornerRadius: 18, style: .continuous)
                                .fill(CFTheme.groupedCardFill(colorScheme))
                                .overlay(
                                    RoundedRectangle(cornerRadius: 18, style: .continuous)
                                        .strokeBorder(CFTheme.cardBorder(colorScheme), lineWidth: 0.75)
                                )
                        )
                        .contentShape(Rectangle())
                        .onTapGesture {
                            ThemeManager.shared.triggerHaptic()
                            editingExam = exam
                        }
                        .swipeActions(edge: .trailing, allowsFullSwipe: false) {
                            Button(role: .destructive) {
                                ThemeManager.shared.triggerHaptic()
                                examPendingDelete = exam
                            } label: {
                                Label("Delete", systemImage: "trash")
                            }
                        }
                        .contextMenu {
                            Button(action: {
                                ThemeManager.shared.triggerHaptic()
                                store.toggleExamCompleted(id: exam.id)
                            }) {
                                Label(exam.isCompleted ? "Mark Pending" : "Mark Completed", systemImage: "checkmark.circle")
                            }
                            Button(action: { editingExam = exam }) {
                                Label("Edit Exam", systemImage: "pencil")
                            }
                            Button(role: .destructive, action: { examPendingDelete = exam }) {
                                Label("Delete Exam", systemImage: "trash")
                            }
                        }
                        .listRowBackground(Color.clear)
                        .listRowSeparator(.hidden)
                        .listRowInsets(EdgeInsets(top: 5, leading: 20, bottom: 5, trailing: 20))
                    }
                }
            }
        }
        .listStyle(.plain)
        .scrollContentBackground(.hidden)
        .background(CFTheme.screenBackground(colorScheme).ignoresSafeArea())
        .contentMargins(.bottom, 100, for: .scrollContent)
        .sheet(isPresented: $showingAddTask) {
            AddTaskDialog()
        }
        .sheet(isPresented: $showingAddExam) {
            AddExamDialog()
        }
        .sheet(item: $editingTask) { task in
            AddTaskDialog(editingTask: task)
        }
        .sheet(item: $editingExam) { exam in
            AddExamDialog(editingExam: exam)
        }
        .taskAndExamDeleteAlerts(
            store: store,
            taskPendingDelete: $taskPendingDelete,
            examPendingDelete: $examPendingDelete
        )
    }
}
