import SwiftUI
import UniformTypeIdentifiers
#if canImport(PhotosUI)
import PhotosUI
#endif
#if canImport(PDFKit)
import PDFKit
#endif
#if canImport(UIKit)
import UIKit
#endif

private struct FlowAiAttachment: Equatable {
    let fileName: String
    let mimeType: String
    let imageDataList: [Data]
    let extractedText: String?
    let previewSummary: String
}

private struct FlowAiChatMessage: Identifiable, Equatable {
    let id = UUID()
    let isUser: Bool
    let text: String
    var actionBadge: String? = nil
    var suggestions: [String] = []
}

public struct FlowAiView: View {
    @Environment(\.colorScheme) private var colorScheme
    @ObservedObject public var store = TimetableStore.shared
    @Environment(\.dismiss) private var dismiss

    @State private var queryText: String = ""
    @State private var isGenerating: Bool = false
    @State private var showingKeySettings: Bool = false
    @State private var apiKeyDraft: String = ""
    @State private var selectedModelDraft: String = "gemini-2.5-flash"
    @State private var isTestingKey: Bool = false
    @State private var keyTestFeedback: (ok: Bool, message: String)? = nil
    @State private var showingRemoveKeyAlert: Bool = false
    @State private var messages: [FlowAiChatMessage] = []
    @State private var pendingAttachment: FlowAiAttachment? = nil
    @State private var showingFileImporter: Bool = false
    @State private var showingPhotoPicker: Bool = false
    #if canImport(PhotosUI)
    @State private var selectedPhotoItem: PhotosPickerItem? = nil
    #endif

    private let availableModels: [(id: String, label: String)] = [
        ("gemini-2.5-flash", "Gemini 2.5 Flash (Fast & Smart)"),
        ("gemini-2.5-pro", "Gemini 2.5 Pro (Deep Reasoning)"),
        ("gemini-2.5-flash-lite", "Gemini 2.5 Flash-Lite (Ultra Fast)")
    ]

    public init() {}

    private var isGeminiConfigured: Bool {
        guard let key = store.geminiApiKey?.trimmingCharacters(in: .whitespacesAndNewlines) else { return false }
        return !key.isEmpty
    }

    private var normalizedActiveModel: String {
        let raw = store.geminiModel.trimmingCharacters(in: .whitespacesAndNewlines)
        if raw.isEmpty || raw.contains("1.5") || raw.contains("2.0") {
            return "gemini-2.5-flash"
        }
        return raw
    }

    public var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                statusBanner

                ScrollViewReader { proxy in
                    ScrollView(showsIndicators: false) {
                        VStack(spacing: 14) {
                            ForEach(messages) { msg in
                                chatBubble(msg)
                                    .id(msg.id)
                            }

                            if isGenerating {
                                HStack(spacing: 8) {
                                    ProgressView()
                                        .controlSize(.small)
                                    Text("Thinking...")
                                        .font(.system(size: 13, weight: .medium))
                                        .foregroundColor(.secondary)
                                    Spacer()
                                }
                                .padding(.horizontal, 14)
                                .padding(.vertical, 8)
                                .id("typing")
                            }
                        }
                        .padding(.horizontal, 16)
                        .padding(.vertical, 14)
                    }
                    .onChange(of: messages.count) { _, _ in
                        scrollToBottom(proxy: proxy)
                    }
                    .onChange(of: isGenerating) { _, active in
                        if active {
                            withAnimation(.easeOut(duration: 0.25)) {
                                proxy.scrollTo("typing", anchor: .bottom)
                            }
                        }
                    }
                }

                quickChipsBar
                inputBar
            }
            .background(CFTheme.screenBackground(colorScheme).ignoresSafeArea())
            .navigationTitle("Flow AI")
            .inlineNavigationTitle()
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button {
                        openKeySetup()
                    } label: {
                        HStack(spacing: 4) {
                            Image(systemName: isGeminiConfigured ? "key.fill" : "key")
                            Text(isGeminiConfigured ? "Gemini" : "Setup")
                                .font(.system(size: 13, weight: .semibold))
                        }
                        .foregroundColor(isGeminiConfigured ? .green : .purple)
                    }
                    .accessibilityIdentifier("flowAiKeyButton")
                    .accessibilityLabel("Gemini API Settings")
                }

                ToolbarItemGroup(placement: .confirmationAction) {
                    Button {
                        resetConversation()
                    } label: {
                        Image(systemName: "arrow.counterclockwise")
                            .font(.system(size: 14, weight: .semibold))
                    }
                    .accessibilityLabel("New Chat")

                    Button("Done") {
                        dismiss()
                    }
                }
            }
            .sheet(isPresented: $showingKeySettings) {
                geminiKeySheet
            }
            .onAppear {
                if messages.isEmpty {
                    resetConversation()
                }
            }
        }
    }

    @ViewBuilder
    private var statusBanner: some View {
        if isGeminiConfigured {
            HStack(spacing: 8) {
                Circle()
                    .fill(Color.green)
                    .frame(width: 7, height: 7)
                Text("Connected • \(normalizedActiveModel)")
                    .font(.system(size: 11.5, weight: .semibold))
                    .foregroundColor(.secondary)
                Spacer()
                Button("Change") {
                    openKeySetup()
                }
                .font(.system(size: 11.5, weight: .bold))
                .foregroundColor(.blue)
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 7)
            .background(CFTheme.groupedCardFill(colorScheme))
        } else {
            HStack(spacing: 8) {
                Image(systemName: "sparkles")
                    .font(.system(size: 12))
                    .foregroundColor(.purple)
                Text("Offline assistant active • Add a Gemini key for AI reasoning")
                    .font(.system(size: 11.5, weight: .medium))
                    .foregroundColor(.secondary)
                    .lineLimit(1)
                Spacer()
                Button("Setup Key") {
                    openKeySetup()
                }
                .font(.system(size: 11.5, weight: .bold))
                .foregroundColor(.purple)
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 7)
            .background(CFTheme.groupedCardFill(colorScheme))
        }
    }

    private func chatBubble(_ msg: FlowAiChatMessage) -> some View {
        VStack(alignment: msg.isUser ? .trailing : .leading, spacing: 8) {
            HStack {
                if msg.isUser { Spacer(minLength: 48) }

                VStack(alignment: .leading, spacing: 7) {
                    if let badge = msg.actionBadge, !badge.isEmpty {
                        Label(badge, systemImage: "checkmark.seal.fill")
                            .font(.system(size: 11, weight: .bold, design: .rounded))
                            .foregroundColor(.green)
                            .padding(.horizontal, 9)
                            .padding(.vertical, 4)
                            .background(Capsule().fill(Color.green.opacity(0.15)))
                    }

                    markdownText(msg.text)
                        .font(.system(size: 15))
                        .foregroundColor(msg.isUser ? .white : .primary)
                        .textSelection(.enabled)
                }
                .padding(.horizontal, 14)
                .padding(.vertical, 10)
                .background(
                    Group {
                        if msg.isUser {
                            RoundedRectangle(cornerRadius: 18, style: .continuous)
                                .fill(Color.blue)
                        } else {
                            RoundedRectangle(cornerRadius: 18, style: .continuous)
                                .fill(.clear)
                                .liquidGlass(cornerRadius: 18, specularAlpha: 0.16, shadowRadius: 6)
                        }
                    }
                )

                if !msg.isUser { Spacer(minLength: 32) }
            }
        }
    }

    private func markdownText(_ raw: String) -> Text {
        if let attr = try? AttributedString(
            markdown: raw,
            options: .init(interpretedSyntax: .inlineOnlyPreservingWhitespace)
        ) {
            return Text(attr)
        }
        return Text(raw)
    }

    private var quickChipsBar: some View {
        let baseChips = isGeminiConfigured
            ? ["Today's schedule", "When am I free?", "Attendance status", "Upcoming exams", "Due tasks"]
            : ["Today's schedule", "Next class?", "When am I free?", "Attendance status", "Due tasks", "Upcoming exams"]
        let dynamicChips = messages.last(where: { !$0.isUser })?.suggestions ?? []
        var merged: [String] = []
        for item in dynamicChips + baseChips where !merged.contains(item) {
            merged.append(item)
        }

        return ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                ForEach(merged, id: \.self) { chip in
                    Button {
                        handleChipTap(chip)
                    } label: {
                        Text(chip)
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundColor(.primary)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 6)
                            .background(Capsule().fill(.ultraThinMaterial))
                            .overlay(Capsule().strokeBorder(CFTheme.controlStroke(colorScheme), lineWidth: 0.6))
                    }
                    .buttonStyle(.plain)
                    .disabled(isGenerating)
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 8)
        }
    }

    private var inputBar: some View {
        VStack(spacing: 8) {
            if let attachment = pendingAttachment {
                HStack(spacing: 10) {
                    Image(systemName: attachment.mimeType.contains("pdf") ? "doc.richtext.fill" : "photo.fill")
                        .foregroundColor(.blue)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(attachment.fileName)
                            .font(.system(size: 12.5, weight: .semibold))
                            .lineLimit(1)
                        Text(attachment.previewSummary)
                            .font(.system(size: 11))
                            .foregroundColor(.secondary)
                    }
                    Spacer()
                    Button {
                        pendingAttachment = nil
                    } label: {
                        Image(systemName: "xmark.circle.fill")
                            .foregroundColor(.secondary)
                    }
                    .buttonStyle(.plain)
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 8)
                .background(RoundedRectangle(cornerRadius: 12).fill(.ultraThinMaterial))
            }

            HStack(spacing: 10) {
                Menu {
                    #if canImport(PhotosUI)
                    Button {
                        showingPhotoPicker = true
                    } label: {
                        Label("Photo / Screenshot", systemImage: "photo")
                    }
                    #endif
                    Button {
                        showingFileImporter = true
                    } label: {
                        Label("Syllabus PDF or File", systemImage: "doc.richtext")
                    }
                } label: {
                    Image(systemName: pendingAttachment != nil ? "paperclip.circle.fill" : "plus.circle")
                        .font(.system(size: 26))
                        .foregroundColor(pendingAttachment != nil ? .blue : .secondary)
                }
                .accessibilityLabel("Attach syllabus PDF or photo")

                TextField("Ask about schedule, syllabus, bunks...", text: $queryText)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 11)
                    .background(Capsule().fill(.ultraThinMaterial))
                    .overlay(Capsule().strokeBorder(CFTheme.controlStroke(colorScheme), lineWidth: 0.6))
                    .submitLabel(.send)
                    .onSubmit {
                        sendMessage()
                    }

                Button(action: sendMessage) {
                    Image(systemName: "arrow.up.circle.fill")
                        .font(.system(size: 32))
                        .foregroundColor(canSend ? .blue : .secondary.opacity(0.4))
                }
                .disabled(!canSend)
                .accessibilityIdentifier("flowAiSendButton")
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 10)
        .background(.ultraThinMaterial)
        #if canImport(PhotosUI)
        .photosPicker(isPresented: $showingPhotoPicker, selection: $selectedPhotoItem, matching: .images)
        .onChange(of: selectedPhotoItem) { _, newItem in
            guard let newItem else { return }
            Task { @MainActor in
                if let data = try? await newItem.loadTransferable(type: Data.self) {
                    let jpegData = compressImageData(data) ?? data
                    pendingAttachment = FlowAiAttachment(
                        fileName: "Attached Photo.jpg",
                        mimeType: "image/jpeg",
                        imageDataList: [jpegData],
                        extractedText: nil,
                        previewSummary: "Ready for Gemini syllabus & timetable scanning"
                    )
                }
                selectedPhotoItem = nil
            }
        }
        #endif
        .fileImporter(
            isPresented: $showingFileImporter,
            allowedContentTypes: [.pdf, .image],
            allowsMultipleSelection: false
        ) { result in
            handleImportedAttachment(result)
        }
    }

    private var canSend: Bool {
        !isGenerating && (!queryText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || pendingAttachment != nil)
    }

    private var geminiKeySheet: some View {
        NavigationStack {
            Form {
                Section("Gemini Configuration") {
                    SecureField("Paste Gemini API Key", text: $apiKeyDraft)
                        .autocorrectionDisabled()
                        #if os(iOS)
                        .textInputAutocapitalization(.never)
                        #endif

                    Picker("Model", selection: $selectedModelDraft) {
                        ForEach(availableModels, id: \.id) { model in
                            Text(model.label).tag(model.id)
                        }
                    }

                    Button {
                        testApiKeyConnection()
                    } label: {
                        HStack {
                            if isTestingKey {
                                ProgressView().controlSize(.small)
                                Text("Testing Gemini Key...")
                            } else {
                                Image(systemName: "checkmark.shield")
                                Text("Test API Connection")
                            }
                        }
                    }
                    .disabled(isTestingKey || apiKeyDraft.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)

                    if let keyTestFeedback {
                        Label(
                            keyTestFeedback.message,
                            systemImage: keyTestFeedback.ok ? "checkmark.circle.fill" : "exclamationmark.triangle.fill"
                        )
                        .font(.footnote.weight(.medium))
                        .foregroundColor(keyTestFeedback.ok ? .green : .red)
                    }
                }

                Section {
                    Text("Your Gemini API key is stored encrypted inside the iOS Keychain on this device and never included in SQLite exports.")
                        .font(.footnote)
                        .foregroundColor(.secondary)
                }

                if isGeminiConfigured {
                    Section {
                        Button("Remove Stored API Key", role: .destructive) {
                            showingRemoveKeyAlert = true
                        }
                    }
                }
            }
            .navigationTitle("Gemini API Setup")
            .inlineNavigationTitle()
            .alert("Remove Stored API Key?", isPresented: $showingRemoveKeyAlert) {
                Button("Remove", role: .destructive) {
                    store.setGeminiApiKey(nil)
                    apiKeyDraft = ""
                    keyTestFeedback = nil
                    showingKeySettings = false
                }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("This removes your saved Gemini API key from the iOS Keychain on this device. You can paste a new key anytime.")
            }
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { showingKeySettings = false }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        let cleaned = apiKeyDraft.trimmingCharacters(in: .whitespacesAndNewlines)
                        store.setGeminiApiKey(cleaned.isEmpty ? nil : cleaned)
                        store.setGeminiModel(selectedModelDraft)
                        showingKeySettings = false
                    }
                }
            }
        }
    }

    private func scrollToBottom(proxy: ScrollViewProxy) {
        if let lastId = messages.last?.id {
            withAnimation(.easeOut(duration: 0.25)) {
                proxy.scrollTo(lastId, anchor: .bottom)
            }
        }
    }

    private func openKeySetup() {
        apiKeyDraft = store.geminiApiKey ?? ""
        selectedModelDraft = availableModels.contains(where: { $0.id == normalizedActiveModel })
            ? normalizedActiveModel
            : "gemini-2.5-flash"
        keyTestFeedback = nil
        showingKeySettings = true
    }

    private func resetConversation() {
        let intro: String
        let chips: [String]
        if isGeminiConfigured {
            intro = "Hi! I'm **Flow AI** powered by Google Gemini (`\(normalizedActiveModel)`). Ask me about your schedule, safe bunks, free study gaps, or tell me to add a class, task, exam, or mark attendance!"
            chips = ["Today's schedule", "When am I free?", "Attendance status"]
        } else {
            intro = "Hi! I'm **Flow AI** — your ClassFlow schedule assistant. Ask me about today's classes, free slots, bunk safety, exams, deadlines, or add a Gemini key for full AI planning."
            chips = ["Setup Gemini", "Today's schedule", "Attendance status"]
        }
        messages = [FlowAiChatMessage(isUser: false, text: intro, suggestions: chips)]
    }

    private func handleChipTap(_ chip: String) {
        if chip.caseInsensitiveCompare("Setup Gemini") == .orderedSame {
            openKeySetup()
            return
        }
        queryText = chip
        sendMessage()
    }

    private func sendMessage() {
        guard !isGenerating else { return }
        let attachment = pendingAttachment
        let typed = queryText.trimmingCharacters(in: .whitespacesAndNewlines)
        let trimmed: String
        if !typed.isEmpty {
            trimmed = typed
        } else if let attachment {
            trimmed = "Extract syllabus units and topics (or timetable classes) from \(attachment.fileName) and save them."
        } else {
            return
        }

        let historySnapshot = messages
        let userDisplayText = attachment != nil ? "\(trimmed)\n📎 \(attachment!.fileName)" : trimmed
        messages.append(FlowAiChatMessage(isUser: true, text: userDisplayText))
        queryText = ""
        pendingAttachment = nil

        if let apiKey = store.geminiApiKey?.trimmingCharacters(in: .whitespacesAndNewlines), !apiKey.isEmpty {
            isGenerating = true
            let model = normalizedActiveModel
            Task { @MainActor in
                defer { isGenerating = false }
                do {
                    let result = try await runGeminiConversation(
                        apiKey: apiKey,
                        model: model,
                        history: historySnapshot,
                        question: trimmed,
                        attachment: attachment
                    )
                    messages.append(
                        FlowAiChatMessage(
                            isUser: false,
                            text: result.reply,
                            actionBadge: result.actionBadge,
                            suggestions: result.suggestions
                        )
                    )
                } catch {
                    let offline = processLocally(for: trimmed)
                    let reason = error.localizedDescription
                    messages.append(
                        FlowAiChatMessage(
                            isUser: false,
                            text: "\(offline.reply)\n\n_Gemini fallback: \(reason)_",
                            actionBadge: offline.actionBadge,
                            suggestions: offline.suggestions
                        )
                    )
                }
            }
        } else {
            let offline = processLocally(for: trimmed)
            messages.append(
                FlowAiChatMessage(
                    isUser: false,
                    text: offline.reply,
                    actionBadge: offline.actionBadge,
                    suggestions: offline.suggestions
                )
            )
        }
    }

    private func testApiKeyConnection() {
        let key = apiKeyDraft.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !key.isEmpty else { return }
        isTestingKey = true
        keyTestFeedback = nil
        let targetModel = selectedModelDraft
        Task { @MainActor in
            defer { isTestingKey = false }
            do {
                _ = try await performGeminiRequest(
                    apiKey: key,
                    model: targetModel,
                    systemPrompt: "Respond with OK.",
                    contents: [["role": "user", "parts": [["text": "ping"]]]],
                    includeTools: false
                )
                keyTestFeedback = (true, "API key verified for \(targetModel).")
            } catch {
                keyTestFeedback = (false, error.localizedDescription)
            }
        }
    }

    // MARK: - Live Student Schedule Context

    private func buildScheduleContext() -> String {
        let today = Date()
        let cal = Calendar.current
        let dateStr = ClassSession.dateString(for: today)
        let weekday = ClassSession.dayName(for: today).capitalized
        let semName = store.activeSemester()?.name ?? "No active semester"
        let nowFmt = DateFormatter()
        nowFmt.locale = Locale(identifier: "en_US_POSIX")
        nowFmt.dateFormat = "HH:mm"
        let currentTime = nowFmt.string(from: today)

        let coursesSummary = store.courses.map { c in
            "• \(c.name) (Code: \(c.shortName), Prof: \(c.professor), Room: \(c.room.isEmpty ? "TBA" : c.room), Target: \(c.minAttendanceRequirement ?? store.minAttendanceGoal)%)"
        }.joined(separator: "\n")

        let todayHoliday = store.holiday(for: dateStr)
        let todayClasses: String = {
            if let todayHoliday, todayHoliday.isAcademic {
                return "Academic Holiday (\(todayHoliday.reason))"
            }
            let sessions = store.sessions(forDate: today)
            if sessions.isEmpty { return "No classes scheduled today." }
            let nowComps = cal.dateComponents([.hour, .minute], from: today)
            let nowMins = (nowComps.hour ?? 0) * 60 + (nowComps.minute ?? 0)
            return sessions.map { s in
                let c = store.course(for: s.courseId)
                let rec = store.attendanceRecord(for: s.id, courseId: s.courseId, date: dateStr)
                let state = rec.map { "[\($0.status.title)]" } ?? (nowMins >= s.startMinutes && nowMins <= s.endMinutes ? "[LIVE]" : (nowMins > s.endMinutes ? "[DONE]" : "[UPCOMING]"))
                return "• \(s.startTime)-\(s.endTime): \(c?.shortName ?? "") \(c?.name ?? "Class") Room \(s.room ?? c?.room ?? "TBA") \(state)"
            }.joined(separator: "\n")
        }()

        let freeGaps = freeWindowsText(for: today)

        let weekDays = ["monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday"]
        let weeklySummary = weekDays.compactMap { day -> String? in
            let list = store.sessions(for: day)
            guard !list.isEmpty else { return nil }
            let entries = list.map { s in
                let c = store.course(for: s.courseId)
                return "\(s.startTime)-\(s.endTime) \(c?.shortName ?? c?.name ?? "Class")"
            }.joined(separator: ", ")
            return "\(day.capitalized): \(entries)"
        }.joined(separator: "\n")

        let attendanceSummary = store.courses.map { c in
            let pct = Int(round(store.attendancePercentage(for: c.id)))
            let b = store.attendanceBreakdown(for: c.id)
            let forecast = store.bunkForecast(for: c.id)
            return "• \(c.shortName) \(c.name): \(pct)% (\(b.attended)/\(b.totalHeld)) — \(forecast.message)"
        }.joined(separator: "\n")

        let pendingTasks = store.tasks.filter { $0.status == .pending }.map { t in
            let courseName = t.courseId.flatMap { store.course(for: $0)?.shortName } ?? ""
            return "• \(t.title)\(courseName.isEmpty ? "" : " [\(courseName)]") due \(t.dueDate ?? "anytime") \(t.dueTime ?? "") [\(t.priority.title)]"
        }.joined(separator: "\n")

        let upcomingExams = store.exams.filter { !$0.isCompleted }.map { e in
            let courseName = e.courseId.flatMap { store.course(for: $0)?.shortName } ?? "General"
            return "• \(e.examType): \(e.title) (\(courseName)) on \(e.examDate) at \(e.examTime) in \(e.location ?? "TBA")"
        }.joined(separator: "\n")

        return """
        Today: \(weekday), \(dateStr) at \(currentTime)
        Active Semester: \(semName)

        Enrolled Courses:
        \(coursesSummary.isEmpty ? "(none)" : coursesSummary)

        Today's Timetable:
        \(todayClasses)

        Free Time Windows Today:
        \(freeGaps)

        Weekly Routine:
        \(weeklySummary.isEmpty ? "(empty)" : weeklySummary)

        Attendance & Bunk Safety:
        \(attendanceSummary.isEmpty ? "(no records)" : attendanceSummary)

        Pending Tasks:
        \(pendingTasks.isEmpty ? "(none)" : pendingTasks)

        Upcoming Exams:
        \(upcomingExams.isEmpty ? "(none)" : upcomingExams)
        """
    }

    // MARK: - Gemini REST Client with Multi-Turn History & Function Calling

    private func runGeminiConversation(
        apiKey: String,
        model: String,
        history: [FlowAiChatMessage],
        question: String,
        attachment: FlowAiAttachment? = nil
    ) async throws -> (reply: String, actionBadge: String?, suggestions: [String]) {
        let context = buildScheduleContext()
        let systemPrompt = """
        You are Flow AI inside the ClassFlow iOS student timetable app.
        Operate strictly within ClassFlow academic assistance (classes, schedules, attendance, safe bunk calculations, study gaps, tasks, exams, holidays, syllabus extraction, and app features). Politely decline off-topic non-academic requests.
        Format responses clearly with concise markdown bolding and bullet lists. Never print raw JSON or internal tool names.
        When the student attaches a syllabus PDF/image or pasted syllabus outline, extract clear Unit/Topic items and call `saveSyllabusTopics` for the matching course; if they ask for a study or revision plan, call `generateRevisionPlan`.
        When the student asks to add/modify a class, task, exam, holiday, or mark attendance, call the appropriate tool immediately once details are known. If they don't mention whether a new class is weekly or one-time, ask briefly before adding.

        LIVE STUDENT CONTEXT:
        \(context)
        """

        // Build clean alternating multi-turn history
        var contents: [[String: Any]] = []
        let recent = history.dropFirst(history.first?.isUser == false ? 1 : 0).suffix(10)
        for msg in recent {
            let role = msg.isUser ? "user" : "model"
            if let lastRole = contents.last?["role"] as? String, lastRole == role {
                continue
            }
            contents.append(["role": role, "parts": [["text": msg.text]]])
        }
        if let firstRole = contents.first?["role"] as? String, firstRole == "model" {
            contents.removeFirst()
        }

        var userParts: [[String: Any]] = []
        var promptText = question
        if let attachment {
            for imgData in attachment.imageDataList.prefix(4) {
                userParts.append([
                    "inlineData": [
                        "mimeType": "image/jpeg",
                        "data": imgData.base64EncodedString()
                    ]
                ])
            }
            if let extracted = attachment.extractedText, !extracted.isEmpty {
                promptText += "\n\nExtracted text from \(attachment.fileName):\n\(String(extracted.prefix(12_000)))"
            }
        }
        userParts.append(["text": promptText])
        contents.append(["role": "user", "parts": userParts])

        var lastActionBadge: String? = nil

        for _ in 0..<3 {
            let root = try await performGeminiRequest(
                apiKey: apiKey,
                model: model,
                systemPrompt: systemPrompt,
                contents: contents,
                includeTools: true
            )

            guard let candidates = root["candidates"] as? [[String: Any]],
                  let firstCandidate = candidates.first else {
                if let feedback = root["promptFeedback"] as? [String: Any],
                   let blockReason = feedback["blockReason"] as? String {
                    throw NSError(domain: "GeminiAPI", code: 400, userInfo: [NSLocalizedDescriptionKey: "Request blocked (\(blockReason))."])
                }
                throw NSError(domain: "GeminiAPI", code: 500, userInfo: [NSLocalizedDescriptionKey: "Empty response from Gemini."])
            }

            let content = firstCandidate["content"] as? [String: Any]
            let parts = content?["parts"] as? [[String: Any]] ?? []

            let functionCalls = parts.compactMap { $0["functionCall"] as? [String: Any] }
            if !functionCalls.isEmpty {
                contents.append(["role": "model", "parts": parts])
                var responseParts: [[String: Any]] = []

                for call in functionCalls {
                    guard let fnName = call["name"] as? String else { continue }
                    let args = call["args"] as? [String: Any] ?? [:]
                    let exec = executeTool(name: fnName, args: args)
                    if let badge = exec.badge {
                        lastActionBadge = badge
                    }
                    responseParts.append([
                        "functionResponse": [
                            "name": fnName,
                            "response": ["result": exec.json]
                        ]
                    ])
                }

                contents.append(["role": "function", "parts": responseParts])
                continue
            }

            let textReply = parts
                .compactMap { $0["text"] as? String }
                .joined(separator: "\n")
                .trimmingCharacters(in: .whitespacesAndNewlines)

            if !textReply.isEmpty {
                return (textReply, lastActionBadge, ["Today's schedule", "When am I free?", "Attendance status"])
            }

            let finishReason = firstCandidate["finishReason"] as? String ?? "UNKNOWN"
            throw NSError(domain: "GeminiAPI", code: 500, userInfo: [NSLocalizedDescriptionKey: "Gemini returned no text (\(finishReason))."])
        }

        throw NSError(domain: "GeminiAPI", code: 500, userInfo: [NSLocalizedDescriptionKey: "Tool execution limit reached."])
    }

    private func performGeminiRequest(
        apiKey: String,
        model: String,
        systemPrompt: String,
        contents: [[String: Any]],
        includeTools: Bool
    ) async throws -> [String: Any] {
        let safeModel = model.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? "gemini-2.5-flash"
        guard let url = URL(string: "https://generativelanguage.googleapis.com/v1beta/models/\(safeModel):generateContent") else {
            throw URLError(.badURL)
        }

        var genConfig: [String: Any] = [
            "temperature": 0.3,
            "maxOutputTokens": 2048
        ]
        // Prevent 2.5 Flash thinking budget from consuming all output tokens on quick queries.
        if model.contains("2.5-flash") {
            genConfig["thinkingConfig"] = ["thinkingBudget": 0]
        }

        var payload: [String: Any] = [
            "systemInstruction": ["parts": [["text": systemPrompt]]],
            "contents": contents,
            "generationConfig": genConfig
        ]
        if includeTools {
            payload["tools"] = [["functionDeclarations": geminiFunctionDeclarations()]]
        }

        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.timeoutInterval = 25
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        request.setValue(apiKey, forHTTPHeaderField: "x-goog-api-key")
        request.httpBody = try JSONSerialization.data(withJSONObject: payload)

        let (data, response) = try await URLSession.shared.data(for: request)
        let parsed = (try? JSONSerialization.jsonObject(with: data)) as? [String: Any]

        if let http = response as? HTTPURLResponse, !(200...299).contains(http.statusCode) {
            if http.statusCode == 404 && model != "gemini-2.5-flash" {
                return try await performGeminiRequest(
                    apiKey: apiKey,
                    model: "gemini-2.5-flash",
                    systemPrompt: systemPrompt,
                    contents: contents,
                    includeTools: includeTools
                )
            }
            let apiMessage = (parsed?["error"] as? [String: Any])?["message"] as? String
            throw NSError(
                domain: "GeminiAPI",
                code: http.statusCode,
                userInfo: [NSLocalizedDescriptionKey: apiMessage ?? "HTTP \(http.statusCode)"]
            )
        }

        guard let parsed else {
            throw URLError(.cannotParseResponse)
        }
        return parsed
    }

    private func geminiFunctionDeclarations() -> [[String: Any]] {
        [
            [
                "name": "getScheduleForDate",
                "description": "Get classes, tasks, and exams for today, tomorrow, or a weekday/date",
                "parameters": [
                    "type": "OBJECT",
                    "properties": [
                        "dateOrDay": ["type": "STRING", "description": "'today', 'tomorrow', weekday ('monday'..'sunday'), or YYYY-MM-DD"]
                    ],
                    "required": ["dateOrDay"]
                ]
            ],
            [
                "name": "addClass",
                "description": "Add a class session to the timetable",
                "parameters": [
                    "type": "OBJECT",
                    "properties": [
                        "courseQuery": ["type": "STRING", "description": "Course name or short code"],
                        "dayOfWeek": ["type": "STRING", "description": "Day name or 'today'/'tomorrow'"],
                        "startTime": ["type": "STRING", "description": "24-hour HH:mm start time"],
                        "endTime": ["type": "STRING", "description": "24-hour HH:mm end time"],
                        "room": ["type": "STRING", "description": "Optional room"],
                        "repeatMode": ["type": "STRING", "description": "'weekly' or 'once'"]
                    ],
                    "required": ["courseQuery", "dayOfWeek", "startTime", "endTime"]
                ]
            ],
            [
                "name": "markAttendance",
                "description": "Mark attendance status (present, absent, cancelled) for a course today or on a date",
                "parameters": [
                    "type": "OBJECT",
                    "properties": [
                        "courseQuery": ["type": "STRING", "description": "Course name or short code"],
                        "status": ["type": "STRING", "description": "'present', 'absent', or 'cancelled'"],
                        "date": ["type": "STRING", "description": "Optional YYYY-MM-DD (defaults to today)"]
                    ],
                    "required": ["courseQuery", "status"]
                ]
            ],
            [
                "name": "addTask",
                "description": "Create a new task or assignment",
                "parameters": [
                    "type": "OBJECT",
                    "properties": [
                        "title": ["type": "STRING", "description": "Task title"],
                        "courseQuery": ["type": "STRING", "description": "Optional course name or code"],
                        "dueDate": ["type": "STRING", "description": "YYYY-MM-DD or 'today'/'tomorrow'"],
                        "dueTime": ["type": "STRING", "description": "Optional 24-hour HH:mm due time"],
                        "priority": ["type": "STRING", "description": "'high', 'medium', or 'low'"]
                    ],
                    "required": ["title"]
                ]
            ],
            [
                "name": "markTaskCompleted",
                "description": "Mark a pending task as completed",
                "parameters": [
                    "type": "OBJECT",
                    "properties": [
                        "titleQuery": ["type": "STRING", "description": "Title keywords of task to mark done"]
                    ],
                    "required": ["titleQuery"]
                ]
            ],
            [
                "name": "addExam",
                "description": "Schedule an exam, quiz, or test",
                "parameters": [
                    "type": "OBJECT",
                    "properties": [
                        "title": ["type": "STRING", "description": "Exam title"],
                        "courseQuery": ["type": "STRING", "description": "Optional course name or code"],
                        "examType": ["type": "STRING", "description": "Midterm, Final, Quiz, Lab Exam"],
                        "examDate": ["type": "STRING", "description": "YYYY-MM-DD or 'today'/'tomorrow'"],
                        "examTime": ["type": "STRING", "description": "Exam time e.g. '09:00'"],
                        "location": ["type": "STRING", "description": "Optional room or hall"]
                    ],
                    "required": ["title", "examDate", "examTime"]
                ]
            ],
            [
                "name": "addHoliday",
                "description": "Mark a date as an academic holiday",
                "parameters": [
                    "type": "OBJECT",
                    "properties": [
                        "date": ["type": "STRING", "description": "YYYY-MM-DD date"],
                        "reason": ["type": "STRING", "description": "Holiday name or reason"]
                    ],
                    "required": ["date", "reason"]
                ]
            ],
            [
                "name": "saveSyllabusTopics",
                "description": "Save structured syllabus units and topics to a course checklist",
                "parameters": [
                    "type": "OBJECT",
                    "properties": [
                        "courseQuery": ["type": "STRING", "description": "Course name or short code"],
                        "topicsJson": ["type": "STRING", "description": "JSON array string of [{\"unitTitle\":\"Unit 1\",\"topicTitle\":\"Topic\",\"estimatedMinutes\":45}]"],
                        "examTitle": ["type": "STRING", "description": "Optional exam title to link"]
                    ],
                    "required": ["courseQuery", "topicsJson"]
                ]
            ],
            [
                "name": "generateRevisionPlan",
                "description": "Schedule revision blocks for incomplete syllabus topics into free timetable gaps",
                "parameters": [
                    "type": "OBJECT",
                    "properties": [
                        "courseQuery": ["type": "STRING", "description": "Course name or short code"],
                        "examTitle": ["type": "STRING", "description": "Optional exam title"]
                    ],
                    "required": ["courseQuery"]
                ]
            ]
        ]
    }

    // MARK: - Local Tool Execution (Shared by Gemini Tool Calls & Offline Intent)

    private func resolveDate(from raw: String?) -> Date {
        let cal = Calendar.current
        let today = cal.startOfDay(for: Date())
        guard let raw = raw?.trimmingCharacters(in: .whitespacesAndNewlines).lowercased(), !raw.isEmpty else {
            return today
        }
        if raw == "today" { return today }
        if raw == "tomorrow" { return cal.date(byAdding: .day, value: 1, to: today) ?? today }
        if raw == "yesterday" { return cal.date(byAdding: .day, value: -1, to: today) ?? today }
        if let parsed = ClassSession.parseDate(raw) { return cal.startOfDay(for: parsed) }

        let targetDay = ClassSession.normalizeDay(raw)
        let weekdays = ["sunday", "monday", "tuesday", "wednesday", "thursday", "friday", "saturday"]
        if let targetIdx = weekdays.firstIndex(of: targetDay) {
            let todayIdx = cal.component(.weekday, from: today) - 1
            let diff = (targetIdx - todayIdx + 7) % 7
            return cal.date(byAdding: .day, value: diff, to: today) ?? today
        }
        return today
    }

    private func findCourse(matching query: String?) -> Course? {
        guard let q = query?.trimmingCharacters(in: .whitespacesAndNewlines).lowercased(), !q.isEmpty else {
            return nil
        }
        if let exact = store.courses.first(where: {
            $0.shortName.lowercased() == q || $0.name.lowercased() == q
        }) {
            return exact
        }
        return store.courses.first(where: {
            $0.shortName.lowercased().contains(q)
            || $0.name.lowercased().contains(q)
            || q.contains($0.shortName.lowercased())
            || q.contains($0.name.lowercased())
        })
    }

    private func executeTool(name: String, args: [String: Any]) -> (json: [String: Any], badge: String?) {
        switch name {
        case "getScheduleForDate":
            let rawDay = args["dateOrDay"] as? String
            let date = resolveDate(from: rawDay)
            let dateStr = ClassSession.dateString(for: date)
            let sessions = store.sessions(forDate: date).map { s in
                let c = store.course(for: s.courseId)
                return "\(s.startTime)-\(s.endTime) \(c?.shortName ?? "") \(c?.name ?? "Class") Room \(s.room ?? c?.room ?? "TBA")"
            }
            let tasks = store.tasks(forDate: date).map { $0.title }
            let exams = store.exams(forDate: date).map { "\($0.title) (\($0.examTime))" }
            return ([
                "date": dateStr,
                "holiday": store.holiday(for: dateStr)?.reason as Any,
                "classes": sessions,
                "tasks": tasks,
                "exams": exams
            ], nil)

        case "addClass":
            guard let course = findCourse(matching: args["courseQuery"] as? String) else {
                return (["ok": false, "error": "Course not found in active semester."], nil)
            }
            let date = resolveDate(from: args["dayOfWeek"] as? String)
            let start = (args["startTime"] as? String) ?? "09:00"
            let end = (args["endTime"] as? String) ?? "09:50"
            let mode = ((args["repeatMode"] as? String)?.lowercased() == "once") ? "once" : "weekly"
            let dayName = ClassSession.dayName(for: date)
            let extraDate = mode == "once" ? ClassSession.dateString(for: date) : nil
            let room = (args["room"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines)

            if let clash = store.checkClash(dayOfWeek: dayName, startTime: start, endTime: end) {
                let clashName = store.course(for: clash.courseId)?.shortName ?? "existing class"
                return (["ok": false, "error": "Time clashes with \(clashName) (\(clash.startTime)-\(clash.endTime))."], nil)
            }
            let session = ClassSession(
                courseId: course.id,
                dayOfWeek: dayName,
                startTime: start,
                endTime: end,
                room: room?.isEmpty == false ? room : (course.room.isEmpty ? nil : course.room),
                semesterId: course.semesterId,
                isExtra: mode == "once",
                extraDate: extraDate,
                repeatMode: mode
            )
            store.addClassSession(session)
            return (["ok": true, "course": course.name, "day": dayName, "time": "\(start)-\(end)", "repeatMode": mode], "Added \(course.shortName)")

        case "markAttendance":
            guard let course = findCourse(matching: args["courseQuery"] as? String) else {
                return (["ok": false, "error": "Course not found."], nil)
            }
            let rawStatus = (args["status"] as? String)?.lowercased() ?? "present"
            let status: AttendanceStatus = rawStatus.contains("abs") || rawStatus.contains("miss") ? .absent : (rawStatus.contains("cancel") ? .cancelled : .present)
            let date = resolveDate(from: args["date"] as? String)
            let dateStr = ClassSession.dateString(for: date)

            if let matchSession = store.sessions(forDate: date).first(where: { $0.courseId == course.id }) {
                store.markAttendance(classId: matchSession.id, courseId: course.id, date: dateStr, status: status)
            } else {
                store.logManualAttendance(courseId: course.id, date: dateStr, status: status)
            }
            let pct = Int(round(store.attendancePercentage(for: course.id)))
            return (["ok": true, "course": course.shortName, "status": status.title, "percentage": pct], "Marked \(course.shortName) \(status.title)")

        case "addTask":
            let title = (args["title"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            guard !title.isEmpty else {
                return (["ok": false, "error": "Task title required."], nil)
            }
            let course = findCourse(matching: args["courseQuery"] as? String)
            let dueDate = (args["dueDate"] as? String).map { ClassSession.dateString(for: resolveDate(from: $0)) }
            let dueTime = args["dueTime"] as? String
            let rawPri = (args["priority"] as? String)?.lowercased() ?? "medium"
            let pri: TaskPriority = rawPri == "high" ? .high : (rawPri == "low" ? .low : .medium)
            let item = TaskItem(
                courseId: course?.id,
                title: title,
                dueDate: dueDate ?? ClassSession.dateString(for: Date()),
                dueTime: dueTime,
                priority: pri
            )
            store.addTask(item)
            return (["ok": true, "title": title, "dueDate": item.dueDate ?? "none"], "Task Added")

        case "markTaskCompleted":
            let q = (args["titleQuery"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() ?? ""
            guard let match = store.tasks.first(where: { $0.status == .pending && ($0.title.lowercased().contains(q) || q.isEmpty) }) else {
                return (["ok": false, "error": "No matching pending task found."], nil)
            }
            store.toggleTask(id: match.id)
            return (["ok": true, "title": match.title], "Completed \(match.title)")

        case "addExam":
            let title = (args["title"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            guard !title.isEmpty else {
                return (["ok": false, "error": "Exam title required."], nil)
            }
            let course = findCourse(matching: args["courseQuery"] as? String)
            let dateStr = ClassSession.dateString(for: resolveDate(from: args["examDate"] as? String))
            let time = (args["examTime"] as? String) ?? "09:00"
            let exam = ExamItem(
                title: title,
                examType: (args["examType"] as? String) ?? "Midterm",
                courseId: course?.id,
                examDate: dateStr,
                examTime: time,
                location: args["location"] as? String
            )
            store.addExam(exam)
            return (["ok": true, "title": title, "date": dateStr, "time": time], "Exam Scheduled")

        case "addHoliday":
            let dateStr = ClassSession.dateString(for: resolveDate(from: args["date"] as? String))
            let reason = (args["reason"] as? String) ?? "Holiday"
            store.addHoliday(HolidayItem(date: dateStr, reason: reason, isAcademic: true))
            return (["ok": true, "date": dateStr, "reason": reason], "Holiday Added")

        case "saveSyllabusTopics":
            guard let course = findCourse(matching: args["courseQuery"] as? String) ?? store.courses.first else {
                return (["ok": false, "error": "No matching course found."], nil)
            }
            let rawTopics = (args["topicsJson"] as? String) ?? "[]"
            let examHint = (args["examTitle"] as? String)?.lowercased()
            let linkedExamId = examHint.flatMap { hint in
                store.exams(for: course.id).first(where: { $0.title.lowercased().contains(hint) })?.id
            }
            var parsedEntries: [(unitTitle: String, topicTitle: String, estimatedMinutes: Int)] = []
            if let data = rawTopics.data(using: .utf8),
               let arr = try? JSONSerialization.jsonObject(with: data) as? [[String: Any]] {
                for item in arr {
                    let unit = (item["unitTitle"] as? String) ?? (item["unit"] as? String) ?? "Unit 1"
                    let title = (item["topicTitle"] as? String) ?? (item["topic"] as? String) ?? (item["title"] as? String) ?? ""
                    let mins = (item["estimatedMinutes"] as? NSNumber)?.intValue ?? 45
                    if !title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                        parsedEntries.append((unit, title, mins))
                    }
                }
            }
            if parsedEntries.isEmpty {
                for line in rawTopics.components(separatedBy: CharacterSet(charactersIn: "\n;")) {
                    let clean = line.trimmingCharacters(in: .whitespacesAndNewlines)
                    guard clean.count >= 2 else { continue }
                    let parts = clean.split(separator: ":", maxSplits: 1).map(String.init)
                    if parts.count == 2 {
                        parsedEntries.append((parts[0], parts[1], 45))
                    } else {
                        parsedEntries.append(("Unit 1", clean, 45))
                    }
                }
            }
            let saved = store.saveSyllabusTopics(courseId: course.id, entries: parsedEntries, linkedExamId: linkedExamId)
            return (["ok": true, "savedCount": saved.count, "course": course.shortName], "Saved \(saved.count) Topics")

        case "generateRevisionPlan":
            guard let course = findCourse(matching: args["courseQuery"] as? String) ?? store.courses.first else {
                return (["ok": false, "error": "No matching course found."], nil)
            }
            let examHint = (args["examTitle"] as? String)?.lowercased()
            let targetExamId = examHint.flatMap { hint in
                store.exams(for: course.id).first(where: { $0.title.lowercased().contains(hint) })?.id
            }
            let created = store.generateRevisionPlan(forCourseId: course.id, targetExamId: targetExamId)
            let slots = created.prefix(4).map { "\($0.dueDate ?? "") \($0.dueTime ?? "")".trimmingCharacters(in: .whitespaces) }
            return (["ok": true, "scheduledCount": created.count, "slots": slots], created.isEmpty ? nil : "Planned \(created.count) Study Blocks")

        default:
            return (["ok": false, "error": "Unsupported tool"], nil)
        }
    }

    // MARK: - Free Study Gaps & Rich Offline Assistant

    private func freeWindowsText(for date: Date) -> String {
        let sessions = store.sessions(forDate: date).sorted { $0.startMinutes < $1.startMinutes }
        guard sessions.count >= 2 else {
            return sessions.isEmpty ? "Entire day is free (no scheduled classes)." : "Only 1 class today; plenty of open study time around it."
        }
        var gaps: [String] = []
        for idx in 0..<(sessions.count - 1) {
            let currentEnd = sessions[idx].endMinutes
            let nextStart = sessions[idx + 1].startMinutes
            if nextStart - currentEnd >= 20 {
                let mins = nextStart - currentEnd
                gaps.append("\(sessions[idx].endTime)–\(sessions[idx + 1].startTime) (\(mins)m)")
            }
        }
        return gaps.isEmpty ? "Back-to-back schedule with no long gaps between classes." : gaps.joined(separator: ", ")
    }

    private func processLocally(for trimmed: String) -> (reply: String, actionBadge: String?, suggestions: [String]) {
        let lower = trimmed.lowercased()

        // Quick local task creation: "add task <title>"
        if lower.hasPrefix("add task ") || lower.hasPrefix("remind me to ") {
            let title = trimmed
                .replacingOccurrences(of: "add task ", with: "", options: .caseInsensitive)
                .replacingOccurrences(of: "remind me to ", with: "", options: .caseInsensitive)
                .trimmingCharacters(in: .whitespacesAndNewlines)
            if !title.isEmpty {
                let exec = executeTool(name: "addTask", args: ["title": title, "dueDate": "today"])
                return ("Added task **\(title)** for today.", exec.badge, ["Due tasks", "Today's schedule"])
            }
        }

        // Quick local attendance marking: "mark <course> present/absent/cancelled"
        if lower.hasPrefix("mark ") {
            let statusWord: String? = lower.contains("absent") || lower.contains("miss")
                ? "absent"
                : (lower.contains("cancel") ? "cancelled" : (lower.contains("present") || lower.contains("attend") ? "present" : nil))
            if let statusWord, let course = store.courses.first(where: {
                lower.contains($0.shortName.lowercased()) || lower.contains($0.name.lowercased())
            }) {
                let exec = executeTool(name: "markAttendance", args: ["courseQuery": course.shortName, "status": statusWord])
                let pct = Int(round(store.attendancePercentage(for: course.id)))
                return ("Marked **\(course.shortName)** as **\(statusWord.capitalized)** today (now **\(pct)%**).", exec.badge, ["Attendance status", "Bunk calculator"])
            }
        }

        // Specific day schedule (today, tomorrow, weekdays)
        let weekdayKeywords = ["monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday", "tomorrow", "today"]
        if lower.contains("schedule") || lower.contains("timetable") || lower.contains("classes") || weekdayKeywords.contains(where: { lower.contains($0) && !lower.contains("next") }) {
            let matchedDay = weekdayKeywords.first(where: { lower.contains($0) }) ?? "today"
            let targetDate = resolveDate(from: matchedDay)
            let dateStr = ClassSession.dateString(for: targetDate)
            let dayTitle = ClassSession.headerDateLabel(for: targetDate)

            if let holiday = store.holiday(for: dateStr), holiday.isAcademic {
                return ("**\(dayTitle)** is an Academic Holiday: **\(holiday.reason)**. Enjoy your day off!", nil, ["Upcoming exams", "Due tasks"])
            }
            let sessions = store.sessions(forDate: targetDate)
            if sessions.isEmpty {
                return ("No classes scheduled for **\(dayTitle)**!", nil, ["Upcoming exams", "Due tasks"])
            }
            let lines = sessions.map { s in
                let c = store.course(for: s.courseId)
                let room = s.room ?? c?.room ?? "TBA"
                return "• **\(s.startTime)–\(s.endTime)** — \(c?.name ?? "Class") (`\(c?.shortName ?? "")`) • \(room)"
            }.joined(separator: "\n")
            return ("**Schedule for \(dayTitle):**\n\(lines)", nil, ["When am I free?", "Attendance status"])
        }

        // Free time / breaks
        if lower.contains("free") || lower.contains("gap") || lower.contains("break") {
            let gaps = freeWindowsText(for: Date())
            return ("**Free Time Today:**\n\(gaps)", nil, ["Today's schedule", "Due tasks"])
        }

        // Next class
        if lower.contains("next class") || lower.contains("next") {
            let todayStr = ClassSession.dateString(for: Date())
            if let holiday = store.holiday(for: todayStr), holiday.isAcademic {
                return ("Today is an Academic Holiday (**\(holiday.reason)**), so no upcoming classes!", nil, ["Attendance status", "Upcoming exams"])
            }
            if let next = store.nextUpcomingClass(for: Date()) {
                let room = next.session.room ?? next.course.room
                let timing = next.isOngoing
                    ? "happening **right now** until **\(next.session.endTime)**"
                    : "at **\(next.session.startTime)** (in \(next.minutesUntil) min)"
                return ("**\(next.course.name)** (`\(next.course.shortName)`) is \(timing)\(room.isEmpty ? "" : " in **\(room)**").", nil, ["Today's schedule", "Attendance status"])
            }
            return ("You have no more classes remaining for today!", nil, ["Tomorrow's schedule", "Due tasks"])
        }

        // Bunk calculator
        if lower.contains("bunk") || lower.contains("skip") || lower.contains("miss") {
            if let course = store.courses.first(where: {
                lower.contains($0.shortName.lowercased()) || lower.contains($0.name.lowercased())
            }) {
                let forecast = store.bunkForecast(for: course.id)
                return ("**\(course.shortName) (\(course.name))**: \(forecast.message)", nil, ["Attendance status", "Today's schedule"])
            }
            let recs = store.courses.map { c in
                "• **\(c.shortName)**: \(store.bunkForecast(for: c.id).message)"
            }.joined(separator: "\n")
            return (recs.isEmpty ? "No courses found yet." : "**Bunk Summary Across Courses:**\n\(recs)", nil, ["Today's schedule", "Upcoming exams"])
        }

        // Attendance summary
        if lower.contains("attendance") || lower.contains("stats") || lower.contains("overview") {
            if store.courses.isEmpty {
                return ("No courses found in your active semester yet.", nil, ["Setup Gemini"])
            }
            let lines = store.courses.map { c in
                let pct = Int(round(store.attendancePercentage(for: c.id)))
                let b = store.attendanceBreakdown(for: c.id)
                return "• **\(c.shortName)**: **\(pct)%** (\(b.attended)/\(b.totalHeld)) — \(store.bunkForecast(for: c.id).message)"
            }.joined(separator: "\n")
            return ("**Attendance Overview:**\n\(lines)", nil, ["Today's schedule", "Due tasks"])
        }

        // Tasks & assignments
        if lower.contains("task") || lower.contains("assignment") || lower.contains("deadline") || lower.contains("todo") {
            let pending = store.tasks.filter { $0.status == .pending }
            if pending.isEmpty {
                return ("Great news! You have no pending tasks or assignments.", nil, ["Today's schedule", "Upcoming exams"])
            }
            let taskList = pending.map { t in
                let dueStr = [t.dueDate, t.dueTime].compactMap { $0 }.joined(separator: " ")
                return "• **\(t.title)** (\(dueStr.isEmpty ? "Anytime" : dueStr)) [\(t.priority.title.uppercased())]"
            }.joined(separator: "\n")
            return ("**Pending Tasks (\(pending.count)):**\n\(taskList)", nil, ["Today's schedule", "Upcoming exams"])
        }

        // Exams (filter incomplete upcoming first!)
        if lower.contains("exam") || lower.contains("test") || lower.contains("quiz") {
            let upcoming = store.exams.filter { !$0.isCompleted }
            if upcoming.isEmpty {
                return ("No upcoming exams scheduled.", nil, ["Today's schedule", "Due tasks"])
            }
            let examList = upcoming.map { e in
                let cName = e.courseId.flatMap { store.course(for: $0)?.shortName }
                return "• **\(e.title)**\(cName.map { " (`\($0)`)" } ?? "") — \(e.examDate) at \(e.examTime)"
            }.joined(separator: "\n")
            return ("**Upcoming Exams (\(upcoming.count)):**\n\(examList)", nil, ["Today's schedule", "Attendance status"])
        }

        return (
            "Your active semester has **\(store.courses.count) courses**, **\(store.classes.count) weekly classes**, and **\(store.tasks.filter { $0.status == .pending }.count) pending tasks**.\n\nTry asking for **Today's schedule**, **When am I free?**, **Can I bunk CS-305?**, or **Add task Review notes**.",
            nil,
            ["Today's schedule", "Attendance status", "Due tasks"]
        )
    }

    private func handleImportedAttachment(_ result: Result<[URL], Error>) {
        guard case .success(let urls) = result, let url = urls.first else { return }
        let accessed = url.startAccessingSecurityScopedResource()
        defer {
            if accessed { url.stopAccessingSecurityScopedResource() }
        }
        guard let data = try? Data(contentsOf: url) else { return }
        let ext = url.pathExtension.lowercased()
        if ext == "pdf" {
            var pageImages: [Data] = []
            var fullText = ""
            #if canImport(PDFKit)
            if let doc = PDFDocument(data: data) {
                let count = min(doc.pageCount, 4)
                for idx in 0..<doc.pageCount {
                    if let pageText = doc.page(at: idx)?.string {
                        fullText += "\n" + pageText
                    }
                    #if canImport(UIKit)
                    if idx < count, let page = doc.page(at: idx) {
                        let bounds = page.bounds(for: .mediaBox)
                        let scale = bounds.width > 0 ? min(2.0, 1100.0 / bounds.width) : 1.0
                        let size = CGSize(width: max(1, bounds.width * scale), height: max(1, bounds.height * scale))
                        let renderer = UIGraphicsImageRenderer(size: size)
                        let img = renderer.image { ctx in
                            UIColor.white.setFill()
                            ctx.fill(CGRect(origin: .zero, size: size))
                            ctx.cgContext.translateBy(x: 0, y: size.height)
                            ctx.cgContext.scaleBy(x: scale, y: -scale)
                            page.draw(with: .mediaBox, to: ctx.cgContext)
                        }
                        if let jpeg = img.jpegData(compressionQuality: 0.78) {
                            pageImages.append(jpeg)
                        }
                    }
                    #endif
                }
                pendingAttachment = FlowAiAttachment(
                    fileName: url.lastPathComponent,
                    mimeType: "application/pdf",
                    imageDataList: pageImages,
                    extractedText: fullText.trimmingCharacters(in: .whitespacesAndNewlines),
                    previewSummary: "\(doc.pageCount) page\(doc.pageCount == 1 ? "" : "s") PDF ready for Flow AI"
                )
                return
            }
            #endif
        } else if let jpegData = compressImageData(data) ?? Optional(data) {
            pendingAttachment = FlowAiAttachment(
                fileName: url.lastPathComponent,
                mimeType: "image/jpeg",
                imageDataList: [jpegData],
                extractedText: nil,
                previewSummary: "Image ready for Gemini syllabus & timetable scanning"
            )
        }
    }

    private func compressImageData(_ rawData: Data) -> Data? {
        #if canImport(UIKit)
        guard let image = UIImage(data: rawData) else { return nil }
        let maxDim: CGFloat = 1400
        let scale = max(image.size.width, image.size.height) > maxDim
            ? maxDim / max(image.size.width, image.size.height)
            : 1.0
        let target = CGSize(width: max(1, image.size.width * scale), height: max(1, image.size.height * scale))
        let renderer = UIGraphicsImageRenderer(size: target)
        let resized = renderer.image { _ in
            image.draw(in: CGRect(origin: .zero, size: target))
        }
        return resized.jpegData(compressionQuality: 0.78)
        #else
        return rawData
        #endif
    }
}
