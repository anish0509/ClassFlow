import SwiftUI
import UniformTypeIdentifiers

struct CourseDetailAlertsModifier: ViewModifier {
    let current: Course
    @Binding var sessionPendingDelete: ClassSession?
    @Binding var attachmentPendingDelete: CourseAttachment?
    @Binding var topicPendingDelete: SyllabusTopic?
    @Binding var showingDeleteAlert: Bool
    @Binding var studyPlanStatusMessage: String?
    @ObservedObject var store: TimetableStore
    let onDismissCourse: () -> Void

    func body(content: Content) -> some View {
        content
            .alert("Delete Class Session?", isPresented: Binding(
                get: { sessionPendingDelete != nil },
                set: { if !$0 { sessionPendingDelete = nil } }
            )) {
                Button("Delete", role: .destructive) {
                    if let session = sessionPendingDelete {
                        store.deleteClassSession(id: session.id)
                        sessionPendingDelete = nil
                    }
                }
                Button("Cancel", role: .cancel) { sessionPendingDelete = nil }
            } message: {
                if let session = sessionPendingDelete {
                    Text("Remove \(session.dayOfWeek.capitalized) (\(session.startTime)–\(session.endTime)) from the weekly schedule?")
                }
            }
            .alert("Delete Attachment?", isPresented: Binding(
                get: { attachmentPendingDelete != nil },
                set: { if !$0 { attachmentPendingDelete = nil } }
            )) {
                Button("Delete", role: .destructive) {
                    if let attachment = attachmentPendingDelete {
                        store.deleteAttachment(id: attachment.id)
                        attachmentPendingDelete = nil
                    }
                }
                Button("Cancel", role: .cancel) { attachmentPendingDelete = nil }
            } message: {
                if let attachment = attachmentPendingDelete {
                    Text("Permanently remove \"\(attachment.fileName)\" from this course?")
                }
            }
            .deleteConfirmationAlert(
                item: $topicPendingDelete,
                title: { _ in "Delete Syllabus Topic?" },
                message: { topic in "Remove \"\(topic.topicTitle)\" (\(topic.unitTitle)) from the syllabus checklist?" },
                onDelete: { topic in
                    studyPlanStatusMessage = nil
                    store.deleteSyllabusTopic(id: topic.id)
                }
            )
            .alert("Delete Course?", isPresented: $showingDeleteAlert) {
                Button("Delete", role: .destructive) {
                    store.deleteCourse(id: current.id)
                    onDismissCourse()
                }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("This will permanently remove \(current.name) and all its scheduled sessions and attendance history.")
            }
    }
}

struct CourseDetailSheetsModifier: ViewModifier {
    let current: Course
    let courseExams: [ExamItem]
    @Binding var showingEditCourse: Bool
    @Binding var showingAddSession: Bool
    @Binding var editingSession: ClassSession?
    @Binding var showingAddTask: Bool
    @Binding var editingTask: TaskItem?
    @Binding var showingAddExam: Bool
    @Binding var editingExam: ExamItem?
    @Binding var showingFileImporter: Bool
    @Binding var showingFlowAiFromCourse: Bool
    @Binding var showingAddTopicSheet: Bool
    @Binding var topicUnitDraft: String
    @Binding var topicTitleDraft: String
    @Binding var topicExamIdDraft: String?
    @Binding var topicMinutesDraft: Int
    @Binding var studyPlanStatusMessage: String?
    @ObservedObject var store: TimetableStore
    let onImportAttachment: (Result<[URL], Error>) -> Void

    func body(content: Content) -> some View {
        content
            .sheet(isPresented: $showingEditCourse) { AddCourseDialog(editingCourse: current) }
            .sheet(isPresented: $showingAddSession) { AddClassDialog(preselectedCourseId: current.id) }
            .sheet(item: $editingSession) { session in AddClassDialog(editingSession: session) }
            .sheet(isPresented: $showingAddTask) { AddTaskDialog(preselectedCourseId: current.id) }
            .sheet(item: $editingTask) { task in AddTaskDialog(editingTask: task) }
            .sheet(isPresented: $showingAddExam) { AddExamDialog(preselectedCourseId: current.id) }
            .sheet(item: $editingExam) { exam in AddExamDialog(editingExam: exam) }
            .fileImporter(
                isPresented: $showingFileImporter,
                allowedContentTypes: [.pdf, .image, .item],
                allowsMultipleSelection: false,
                onCompletion: onImportAttachment
            )
            .sheet(isPresented: $showingFlowAiFromCourse) { FlowAiView(initialCourseContext: current) }
            .sheet(isPresented: $showingAddTopicSheet) {
                AddSyllabusTopicSheet(
                    courseId: current.id,
                    courseExams: courseExams,
                    unitDraft: $topicUnitDraft,
                    titleDraft: $topicTitleDraft,
                    examIdDraft: $topicExamIdDraft,
                    minutesDraft: $topicMinutesDraft,
                    onSaved: {
                        studyPlanStatusMessage = nil
                        showingAddTopicSheet = false
                    },
                    onCancel: { showingAddTopicSheet = false },
                    store: store
                )
            }
    }
}

struct AddSyllabusTopicSheet: View {
    let courseId: String
    let courseExams: [ExamItem]
    @Binding var unitDraft: String
    @Binding var titleDraft: String
    @Binding var examIdDraft: String?
    @Binding var minutesDraft: Int
    let onSaved: () -> Void
    let onCancel: () -> Void
    @ObservedObject var store: TimetableStore

    var body: some View {
        let cleanUnit = unitDraft.trimmingCharacters(in: .whitespacesAndNewlines)
        let cleanTitle = titleDraft.trimmingCharacters(in: .whitespacesAndNewlines)
        NavigationStack {
            Form {
                Section("Syllabus Topic") {
                    TextField("Unit (e.g. Unit 1: Graphs)", text: $unitDraft)
                    if cleanUnit.isEmpty {
                        Text("Enter a unit name.").font(.caption).foregroundColor(.red)
                    }
                    TextField("Topic title", text: $titleDraft)
                    if cleanTitle.isEmpty {
                        Text("Enter a topic title.").font(.caption).foregroundColor(.secondary)
                    }
                    Picker("Duration", selection: $minutesDraft) {
                        Text("30 mins").tag(30)
                        Text("45 mins").tag(45)
                        Text("60 mins").tag(60)
                    }
                }
                if !courseExams.isEmpty {
                    Section("Link Exam") {
                        Picker("Exam", selection: $examIdDraft) {
                            Text("None").tag(Optional<String>.none)
                            ForEach(courseExams) { exam in
                                Text("\(exam.title) (\(exam.examDate))").tag(Optional(exam.id))
                            }
                        }
                    }
                }
            }
            .navigationTitle("Add Topic")
            .inlineNavigationTitle()
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel", action: onCancel) }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        guard !cleanUnit.isEmpty, !cleanTitle.isEmpty else { return }
                        _ = store.saveSyllabusTopics(
                            courseId: courseId,
                            entries: [(cleanUnit, cleanTitle, minutesDraft)],
                            linkedExamId: examIdDraft
                        )
                        onSaved()
                    }
                    .disabled(cleanUnit.isEmpty || cleanTitle.isEmpty)
                }
            }
            .keyboardDismissToolbar()
        }
        .presentationDetents([.medium])
    }
}
