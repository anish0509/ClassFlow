import SwiftUI


public struct CourseDetailView: View {
    public var course: Course
    @ObservedObject public var store = TimetableStore.shared
    @Environment(\.colorScheme) var colorScheme
    @Environment(\.dismiss) private var dismiss
    @Environment(\.openURL) var openURL
    
    @State var showingDeleteAlert: Bool = false
    @State var sessionPendingDelete: ClassSession? = nil
    @State var attachmentPendingDelete: CourseAttachment? = nil
    @State var topicPendingDelete: SyllabusTopic? = nil
    @State private var showingEditCourse: Bool = false
    @State var showingAddSession: Bool = false
    @State var editingSession: ClassSession? = nil
    @State var showingAddTask: Bool = false
    @State var editingTask: TaskItem? = nil
    @State var showingAddExam: Bool = false
    @State var editingExam: ExamItem? = nil
    @State var showingFileImporter: Bool = false
    @State var attachmentError: String? = nil
    @State var showingAddTopicSheet: Bool = false
    @State var topicUnitDraft: String = "Unit 1"
    @State var topicTitleDraft: String = ""
    @State var topicExamIdDraft: String? = nil
    @State var topicMinutesDraft: Int = 45
    @State var studyPlanStatusMessage: String? = nil
    @State var showingFlowAiFromCourse: Bool = false
    
    public init(course: Course) {
        self.course = course
    }
    
    private var liveCourse: Course {
        store.course(for: course.id) ?? course
    }
    
    private var targetGoal: Int {
        liveCourse.minAttendanceRequirement ?? store.minAttendanceGoal
    }
    
    public var body: some View {
        let current = liveCourse
        let activeGoal = min(100, max(60, targetGoal))
        let percentage = store.attendancePercentage(for: current.id)
        let breakdown = store.attendanceBreakdown(for: current.id)
        let forecast = store.bunkForecast(for: current.id, customTargetGoal: activeGoal)
        let courseSessions = store.classes.filter { $0.courseId == current.id }
        let courseTasks = store.tasks(for: current.id)
        let courseExams = store.exams(for: current.id)
        let courseAttachments = store.attachments(for: current.id)
        let syllabusTopics = store.syllabusTopics(for: current.id)
        let syllabusStats = store.syllabusCompletion(for: current.id)
        let accentTextColor = CFTheme.readableAccent(forHex: current.colorHex, in: colorScheme)
        
        NavigationStack {
            ScrollView(showsIndicators: false) {
                VStack(alignment: .leading, spacing: 20) {
                    heroSection(current: current, accentTextColor: accentTextColor)
                    
                    // 2. Attendance Status & Ring Gauge Card
                    attendanceSection(
                        current: current,
                        activeGoal: activeGoal,
                        percentage: percentage,
                        breakdown: breakdown,
                        forecast: forecast,
                        accentTextColor: accentTextColor
                    )
                    scheduleSection(
                        current: current,
                        courseSessions: courseSessions,
                        accentTextColor: accentTextColor
                    )
                    
                    assignmentsSection(courseTasks: courseTasks)
                    examsSection(courseExams: courseExams)
                    attachmentsSection(courseAttachments: courseAttachments, accentTextColor: accentTextColor)
                    
                    syllabusSection(
                        current: current,
                        courseExams: courseExams,
                        syllabusTopics: syllabusTopics,
                        syllabusStats: syllabusStats,
                        accentTextColor: accentTextColor
                    )

                    // 10. Delete Course Button
                    Button(action: { showingDeleteAlert = true }) {
                        HStack {
                            Spacer()
                            Image(systemName: "trash")
                            Text("Delete Course")
                            Spacer()
                        }
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundColor(.red)
                        .padding(.vertical, 14)
                        .background(
                            RoundedRectangle(cornerRadius: 16, style: .continuous)
                                .fill(Color.red.opacity(0.12))
                        )
                    }
                    .padding(.top, 10)
                    .padding(.bottom, 30)
                }
                .padding(.horizontal, 16)
                .padding(.top, 10)
            }
            .background(CFTheme.screenBackground(colorScheme).ignoresSafeArea())
            .navigationTitle(current.shortName)
            .inlineNavigationTitle()
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Close") { dismiss() }
                }
                ToolbarItem(placement: .primaryAction) {
                    Button("Edit") {
                        showingEditCourse = true
                    }
                }
            }
            .modifier(CourseDetailAlertsModifier(
                current: current,
                sessionPendingDelete: $sessionPendingDelete,
                attachmentPendingDelete: $attachmentPendingDelete,
                topicPendingDelete: $topicPendingDelete,
                showingDeleteAlert: $showingDeleteAlert,
                studyPlanStatusMessage: $studyPlanStatusMessage,
                store: store,
                onDismissCourse: { dismiss() }
            ))
            .modifier(CourseDetailSheetsModifier(
                current: current,
                courseExams: courseExams,
                showingEditCourse: $showingEditCourse,
                showingAddSession: $showingAddSession,
                editingSession: $editingSession,
                showingAddTask: $showingAddTask,
                editingTask: $editingTask,
                showingAddExam: $showingAddExam,
                editingExam: $editingExam,
                showingFileImporter: $showingFileImporter,
                showingFlowAiFromCourse: $showingFlowAiFromCourse,
                showingAddTopicSheet: $showingAddTopicSheet,
                topicUnitDraft: $topicUnitDraft,
                topicTitleDraft: $topicTitleDraft,
                topicExamIdDraft: $topicExamIdDraft,
                topicMinutesDraft: $topicMinutesDraft,
                studyPlanStatusMessage: $studyPlanStatusMessage,
                store: store,
                onImportAttachment: { importAttachmentResult($0, courseId: current.id) }
            ))
            .onChange(of: syllabusTopics.count) { _, _ in
                studyPlanStatusMessage = nil
            }
        }
    }

    private static let maxAttachmentBytes = 50 * 1024 * 1024

    static func mailtoURL(for email: String) -> URL? {
        var components = URLComponents()
        components.scheme = "mailto"
        components.path = email
        return components.url
    }

    private func importAttachmentResult(_ result: Result<[URL], Error>, courseId: String) {
        switch result {
        case .success(let urls):
            guard let sourceURL = urls.first else { return }
            let maxBytes = Self.maxAttachmentBytes
            Task {
                let copyResult = await Task.detached(priority: .userInitiated) { () -> Result<CourseAttachment, Error> in
                    let accessed = sourceURL.startAccessingSecurityScopedResource()
                    defer {
                        if accessed { sourceURL.stopAccessingSecurityScopedResource() }
                    }
                    do {
                        let resourceValues = try? sourceURL.resourceValues(forKeys: [.fileSizeKey])
                        if let size = resourceValues?.fileSize, size > maxBytes {
                            return .failure(NSError(
                                domain: "ClassFlow.Attachment",
                                code: 1,
                                userInfo: [NSLocalizedDescriptionKey: "File exceeds the 50 MB attachment limit."]
                            ))
                        }
                        let attachmentsDir = TimetableDatabase.defaultStorageDirectory()
                            .appendingPathComponent("Attachments", isDirectory: true)
                        try FileManager.default.createDirectory(at: attachmentsDir, withIntermediateDirectories: true)

                        let rawName = sourceURL.lastPathComponent
                        let safeName = rawName.isEmpty ? "attachment" : rawName.replacingOccurrences(of: "/", with: "_")
                        let destURL = attachmentsDir.appendingPathComponent("\(UUID().uuidString)_\(safeName)")
                        try FileManager.default.copyItem(at: sourceURL, to: destURL)

                        let copiedAttrs = try? FileManager.default.attributesOfItem(atPath: destURL.path)
                        if let copiedSize = copiedAttrs?[.size] as? Int, copiedSize > maxBytes {
                            try? FileManager.default.removeItem(at: destURL)
                            return .failure(NSError(
                                domain: "ClassFlow.Attachment",
                                code: 1,
                                userInfo: [NSLocalizedDescriptionKey: "File exceeds the 50 MB attachment limit."]
                            ))
                        }

                        let ext = sourceURL.pathExtension.lowercased()
                        let fileType: String = ext == "pdf" ? "pdf" : (["png", "jpg", "jpeg", "heic", "webp"].contains(ext) ? "image" : "other")
                        let now = Date()
                        let attachment = CourseAttachment(
                            courseId: courseId,
                            fileName: safeName,
                            localPath: destURL.path,
                            fileType: fileType,
                            attachedDate: ClassSession.dateString(for: now),
                            attachedTime: ClassSession.format24Hour(
                                (Calendar.current.component(.hour, from: now) * 60) +
                                Calendar.current.component(.minute, from: now)
                            )
                        )
                        return .success(attachment)
                    } catch {
                        return .failure(error)
                    }
                }.value

                await MainActor.run {
                    switch copyResult {
                    case .success(let attachment):
                        store.addAttachment(attachment)
                        attachmentError = nil
                    case .failure(let error):
                        attachmentError = "Could not attach file: \(error.localizedDescription)"
                    }
                }
            }
        case .failure(let error):
            let nsErr = error as NSError
            if nsErr.domain == NSCocoaErrorDomain && nsErr.code == NSUserCancelledError { return }
            attachmentError = error.localizedDescription
        }
    }

    func updateGoal(_ newGoal: Int) {
        var updated = liveCourse
        updated.minAttendanceRequirement = newGoal
        store.updateCourse(updated)
    }
}
