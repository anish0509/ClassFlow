import SwiftUI

public struct SearchView: View {
    @Environment(\.colorScheme) private var colorScheme
    @ObservedObject public var store = TimetableStore.shared
    @ObservedObject public var nav = NavigationCoordinator.shared
    @Environment(\.dismiss) private var dismiss
    
    @State private var searchText: String = ""
    @State private var selectedFilter: Int = 0 // 0: All, 1: Courses, 2: Sessions, 3: Tasks, 4: Exams
    @State private var editingTask: TaskItem? = nil
    @State private var editingExam: ExamItem? = nil
    
    private let filterOptions = ["All", "Courses", "Sessions", "Tasks", "Exams"]
    
    public init() {}
    
    public var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                // Category Filter Pills
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(0..<filterOptions.count, id: \.self) { index in
                            let isSelected = selectedFilter == index
                            Button(action: {
                                ThemeManager.shared.triggerHaptic()
                                withAnimation(.spring(response: 0.25, dampingFraction: 0.75)) {
                                    selectedFilter = index
                                }
                            }) {
                                Text(filterOptions[index])
                                    .font(.system(size: 13, weight: isSelected ? .bold : .medium))
                                    .foregroundColor(isSelected ? .white : .primary)
                                    .padding(.horizontal, 14)
                                    .padding(.vertical, 7)
                                    .background(
                                        Capsule().fill(isSelected ? Color.accentColor : Color(uiColor: .secondarySystemFill))
                                    )
                            }
                            .buttonStyle(PlainButtonStyle())
                        }
                    }
                    .padding(.horizontal, 16)
                }
                .padding(.bottom, 14)
                
                // Results List
                let results = store.search(query: searchText)
                
                ScrollView {
                    LazyVStack(spacing: 14) {
                        // 1. Courses Section
                        if (selectedFilter == 0 || selectedFilter == 1) && !results.courses.isEmpty {
                            SectionHeader(title: "Courses (\(results.courses.count))")
                            ForEach(results.courses) { course in
                                CourseSearchCard(course: course) {
                                    nav.selectedCourseForDetail = course
                                    dismiss()
                                }
                            }
                        }
                        
                        // 2. Class Sessions Section
                        if (selectedFilter == 0 || selectedFilter == 2) && !results.classes.isEmpty {
                            SectionHeader(title: "Class Sessions (\(results.classes.count))")
                            ForEach(results.classes) { session in
                                let course = store.course(for: session.courseId)
                                SessionSearchCard(session: session, course: course)
                            }
                        }
                        
                        // 3. Tasks Section
                        if (selectedFilter == 0 || selectedFilter == 3) && !results.tasks.isEmpty {
                            SectionHeader(title: "Tasks & Assignments (\(results.tasks.count))")
                            ForEach(results.tasks) { task in
                                let course = task.courseId != nil ? store.course(for: task.courseId!) : nil
                                TaskSearchCard(task: task, course: course) {
                                    store.toggleTask(id: task.id)
                                }
                                .contentShape(Rectangle())
                                .onTapGesture {
                                    editingTask = task
                                }
                            }
                        }
                        
                        // 4. Exams Section
                        if (selectedFilter == 0 || selectedFilter == 4) && !results.exams.isEmpty {
                            SectionHeader(title: "Exams (\(results.exams.count))")
                            ForEach(results.exams) { exam in
                                let course = exam.courseId != nil ? store.course(for: exam.courseId!) : nil
                                ExamSearchCard(exam: exam, course: course)
                                    .contentShape(Rectangle())
                                    .onTapGesture {
                                        editingExam = exam
                                    }
                            }
                        }
                        
                        // Empty State
                        if results.courses.isEmpty && results.classes.isEmpty && results.tasks.isEmpty && results.exams.isEmpty {
                            VStack(spacing: 12) {
                                Image(systemName: "magnifyingglass")
                                    .font(.system(size: 42))
                                    .foregroundColor(.secondary.opacity(0.6))
                                    .padding(.top, 50)
                                
                                Text(searchText.isEmpty ? "Search your timetable" : "No results for '\(searchText)'")
                                    .font(.system(size: 16, weight: .semibold))
                                    .foregroundColor(.secondary)
                            }
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.bottom, 40)
                }
            }
            .background(CFTheme.screenBackground(colorScheme).ignoresSafeArea())
            .searchable(text: $searchText, placement: .navigationBarDrawer(displayMode: .always), prompt: "Courses, classes, tasks, exams")
            .navigationTitle("Search Timetable")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Done") {
                        dismiss()
                    }
                    .font(.system(size: 16, weight: .semibold))
                }
            }
            .sheet(item: $editingTask) { task in
                AddTaskDialog(editingTask: task)
            }
            .sheet(item: $editingExam) { exam in
                AddExamDialog(editingExam: exam)
            }
        }
    }
}

// MARK: - Subcomponents

private struct SectionHeader: View {
    let title: String
    var body: some View {
        HStack {
            Text(title)
                .font(.system(size: 13, weight: .bold))
                .foregroundColor(.secondary)
                .textCase(.uppercase)
            Spacer()
        }
        .padding(.top, 8)
        .padding(.leading, 4)
    }
}

private struct CourseSearchCard: View {
    let course: Course
    let onTap: () -> Void
    
    var body: some View {
        Button(action: onTap) {
            HStack(spacing: 12) {
                RoundedRectangle(cornerRadius: 3, style: .continuous)
                    .fill(course.color)
                    .frame(width: 4, height: 44)
                
                VStack(alignment: .leading, spacing: 3) {
                    HStack {
                        Text(course.shortName)
                            .font(.system(size: 12, weight: .bold))
                            .foregroundColor(course.color)
                        
                        Spacer()
                        
                        Text("\(course.credits) Credits")
                            .font(.system(size: 11, weight: .medium))
                            .foregroundColor(.secondary)
                    }
                    
                    Text(course.name)
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundColor(.primary)
                        .lineLimit(1)
                    
                    HStack(spacing: 10) {
                        Label(course.professor, systemImage: "person.fill")
                            .font(.system(size: 12))
                            .foregroundColor(.secondary)
                        
                        Label(course.room, systemImage: "mappin.and.ellipse")
                            .font(.system(size: 12))
                            .foregroundColor(.secondary)
                    }
                }
                
                Spacer()
                
                Image(systemName: "chevron.right")
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundColor(.secondary.opacity(0.6))
            }
            .padding(14)
            .background(
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .fill(Color(uiColor: .secondarySystemGroupedBackground))
            )
        }
        .buttonStyle(PlainButtonStyle())
    }
}

private struct SessionSearchCard: View {
    let session: ClassSession
    let course: Course?
    
    var body: some View {
        HStack(spacing: 12) {
            RoundedRectangle(cornerRadius: 3, style: .continuous)
                .fill(course?.color ?? Color.blue)
                .frame(width: 4, height: 40)
            
            VStack(alignment: .leading, spacing: 2) {
                Text(course?.name ?? "Class Session")
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundColor(.primary)
                    .lineLimit(1)
                
                HStack(spacing: 8) {
                    Text(session.dayOfWeek.capitalized)
                        .font(.system(size: 12, weight: .bold))
                        .foregroundColor(course?.color ?? Color.blue)
                    
                    Text("\(session.startTime) - \(session.endTime)")
                        .font(.system(size: 12, weight: .medium))
                        .foregroundColor(.secondary)
                    
                    Text("•")
                        .foregroundColor(.secondary)
                    
                    Text(session.room ?? course?.room ?? "")
                        .font(.system(size: 12, weight: .medium))
                        .foregroundColor(.secondary)
                }
            }
            
            Spacer()
        }
        .padding(12)
        .background(
            RoundedRectangle(cornerRadius: 14, style: .continuous)
                .fill(Color(uiColor: .secondarySystemGroupedBackground))
        )
    }
}

private struct TaskSearchCard: View {
    let task: TaskItem
    let course: Course?
    let onToggle: () -> Void
    
    var body: some View {
        HStack(spacing: 12) {
            Button(action: onToggle) {
                Image(systemName: task.status == .completed ? "checkmark.circle.fill" : "circle")
                    .contentTransition(.symbolEffect(.replace))
                    .animation(.snappy(duration: 0.22), value: task.status == .completed)
                    .font(.system(size: 20))
                    .foregroundColor(task.status == .completed ? .green : .secondary)
            }
            .buttonStyle(PlainButtonStyle())
            
            VStack(alignment: .leading, spacing: 2) {
                Text(task.title)
                    .font(.system(size: 14, weight: .medium))
                    .strikethrough(task.status == .completed)
                    .foregroundColor(task.status == .completed ? .secondary : .primary)
                    .lineLimit(1)
                
                HStack(spacing: 8) {
                    if let c = course {
                        Text(c.shortName)
                            .font(.system(size: 11, weight: .bold))
                            .foregroundColor(c.color)
                    }
                    if let due = task.dueDate {
                        Text("Due \(due)")
                            .font(.system(size: 11))
                            .foregroundColor(task.isOverdue ? .red : .secondary)
                    }
                }
            }
            
            Spacer()
            
            Text(task.priority.title.uppercased())
                .font(.system(size: 9, weight: .bold))
                .foregroundColor(task.priority == .high ? .red : .blue)
                .padding(.horizontal, 7)
                .padding(.vertical, 3)
                .background(Capsule().fill((task.priority == .high ? Color.red : Color.blue).opacity(0.15)))
        }
        .padding(12)
        .background(
            RoundedRectangle(cornerRadius: 14, style: .continuous)
                .fill(Color(uiColor: .secondarySystemGroupedBackground))
        )
    }
}

private struct ExamSearchCard: View {
    let exam: ExamItem
    let course: Course?
    
    var body: some View {
        HStack(spacing: 12) {
            Image(systemName: "pencil.and.ruler.fill")
                .font(.system(size: 18))
                .foregroundColor(.orange)
                .frame(width: 36, height: 36)
                .background(Circle().fill(Color.orange.opacity(0.15)))
            
            VStack(alignment: .leading, spacing: 2) {
                Text(exam.title)
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundColor(.primary)
                
                HStack(spacing: 8) {
                    if let c = course {
                        Text(c.shortName)
                            .font(.system(size: 11, weight: .bold))
                            .foregroundColor(c.color)
                    }
                    Text(exam.examDate)
                        .font(.system(size: 11))
                        .foregroundColor(.secondary)
                    if let loc = exam.location {
                        Text("• \(loc)")
                            .font(.system(size: 11))
                            .foregroundColor(.secondary)
                    }
                }
            }
            
            Spacer()
            
            Text(exam.examType)
                .font(.system(size: 10, weight: .bold))
                .padding(.horizontal, 8)
                .padding(.vertical, 4)
                .background(Capsule().fill(Color.orange.opacity(0.18)))
                .foregroundColor(.orange)
        }
        .padding(12)
        .background(
            RoundedRectangle(cornerRadius: 14, style: .continuous)
                .fill(Color(uiColor: .secondarySystemGroupedBackground))
        )
    }
}
