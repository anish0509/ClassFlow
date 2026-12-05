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
                            if selectedSegment == 0 { showingAddTask = true } else { showingAddExam = true }
                        }
                    }
                }
        }
    }

    private var taskList: some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: 20) {
                // Segment Picker
                Picker("View", selection: $selectedSegment) {
                    Text("Tasks (\(store.tasks.count))").tag(0)
                    Text("Exams (\(store.exams.count))").tag(1)
                }
                .pickerStyle(SegmentedPickerStyle())
                .padding(.horizontal, 20)
                
                if selectedSegment == 0 {
                    // Tasks List
                    VStack(spacing: 12) {
                        ForEach(store.tasks) { task in
                            let course = task.courseId != nil ? store.course(for: task.courseId!) : nil
                            
                            HStack(spacing: 14) {
                                // Completion Checkbox persisted directly via SQLite DAO
                                Button(action: {
                                    ThemeManager.shared.triggerHaptic()
                                    store.toggleTask(id: task.id)
                                }) {
                                    Image(systemName: task.status == .completed ? "checkmark.circle.fill" : "circle")
                                        .contentTransition(.symbolEffect(.replace))
                                        .animation(.snappy(duration: 0.22), value: task.status == .completed)
                                        .font(.system(size: 22))
                                        .foregroundColor(task.status == .completed ? .green : .secondary)
                                }
                                .buttonStyle(PlainButtonStyle())
                                
                                VStack(alignment: .leading, spacing: 4) {
                                    Text(task.title)
                                        .font(.system(size: 15, weight: .semibold))
                                        .strikethrough(task.status == .completed)
                                        .foregroundColor(task.status == .completed ? .secondary : .primary)
                                    
                                    HStack(spacing: 8) {
                                        if let course = course {
                                            Text(course.shortName)
                                                .font(.system(size: 11, weight: .bold))
                                                .foregroundColor(course.color)
                                        }
                                        
                                        if let due = task.dueDate {
                                            Text(task.dueTime.map { "Due \(due) • \($0)" } ?? "Due \(due)")
                                                .font(.system(size: 11, weight: .medium))
                                                .foregroundColor(task.isOverdue ? .red : .secondary)
                                        }
                                    }
                                }
                                
                                Spacer()
                                
                                // Priority Tag
                                Text(task.priority.title.uppercased())
                                    .font(.system(size: 10, weight: .bold))
                                    .padding(.horizontal, 8)
                                    .padding(.vertical, 3)
                                    .background(
                                        Capsule().fill(task.priority == .high ? Color.red.opacity(0.18) : Color.blue.opacity(0.15))
                                    )
                                    .foregroundColor(task.priority == .high ? .red : .blue)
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
                                editingTask = task
                            }
                            .contextMenu {
                                Button(action: { store.toggleTask(id: task.id) }) {
                                    Label(task.status == .completed ? "Mark Pending" : "Mark Completed", systemImage: "checkmark.circle")
                                }
                                Button(action: { editingTask = task }) {
                                    Label("Edit Task", systemImage: "pencil")
                                }
                                Button(role: .destructive, action: { taskPendingDelete = task }) {
                                    Label("Delete Task", systemImage: "trash")
                                }
                            }
                        }
                    }
                    .padding(.horizontal, 20)
                } else {
                    // Exams List
                    VStack(spacing: 12) {
                        ForEach(store.exams) { exam in
                            let course = exam.courseId != nil ? store.course(for: exam.courseId!) : nil
                            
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
                                    
                                    Button(action: { store.toggleExamCompleted(id: exam.id) }) {
                                        Image(systemName: exam.isCompleted ? "checkmark.circle.fill" : "circle")
                                            .contentTransition(.symbolEffect(.replace))
                                            .animation(.snappy(duration: 0.22), value: exam.isCompleted)
                                            .font(.system(size: 18))
                                            .foregroundColor(exam.isCompleted ? .green : .secondary)
                                    }
                                    .buttonStyle(PlainButtonStyle())
                                }
                                
                                if let course = course {
                                    Text(course.name)
                                        .font(.system(size: 13, weight: .medium))
                                        .foregroundColor(course.color)
                                }
                                
                                HStack(spacing: 14) {
                                    Label(exam.examTime, systemImage: "clock")
                                        .font(.system(size: 12))
                                        .foregroundColor(.secondary)
                                    
                                    if let loc = exam.location {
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
                                editingExam = exam
                            }
                            .contextMenu {
                                Button(action: { store.toggleExamCompleted(id: exam.id) }) {
                                    Label(exam.isCompleted ? "Mark Pending" : "Mark Completed", systemImage: "checkmark.circle")
                                }
                                Button(action: { editingExam = exam }) {
                                    Label("Edit Exam", systemImage: "pencil")
                                }
                                Button(role: .destructive, action: { examPendingDelete = exam }) {
                                    Label("Delete Exam", systemImage: "trash")
                                }
                            }
                        }
                    }
                    .padding(.horizontal, 20)
                }
                
                Spacer().frame(height: 120)
            }
        }
        .background(CFTheme.screenBackground(colorScheme).ignoresSafeArea())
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
