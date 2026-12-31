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


public struct FlowAiView: View {
    @Environment(\.colorScheme) var colorScheme
    @ObservedObject public var store: TimetableStore
    @Environment(\.dismiss) var dismiss

    @State var queryText: String = ""
    @State var isGenerating: Bool = false
    @State var showingKeySettings: Bool = false
    @State var messages: [FlowAiChatMessage] = []
    @State var pendingAttachment: FlowAiAttachment? = nil
    @State var showingFileImporter: Bool = false
    @State var showingPhotoPicker: Bool = false
    @State var undoStack: [FlowAiUndoAction] = []
    @State var activeRequestTask: Task<Void, Never>? = nil
    @State var pendingConfirmationQueue: [PendingDestructiveConfirmation] = []
    @State var isLoadingAttachment: Bool = false
    #if canImport(PhotosUI)
    @State var selectedPhotoItem: PhotosPickerItem? = nil
    #endif

    struct PendingDestructiveConfirmation: Identifiable {
        let id = UUID()
        let title: String
        let detail: String
        let confirmLabel: String
        let onConfirm: @MainActor () -> Void
    }

    static let maxAttachmentBytes = 20 * 1024 * 1024
    static let maxPdfTextPages = 30
    static let maxPdfRenderPages = 4

    static let destructiveToolNames: Set<String> = [
        "deleteClasses", "deleteTask", "deleteExam", "removeHoliday",
        "declareHolidayRange", "batchImportTimetable", "saveSyllabusTopics",
        "updateCourseSettings", "deleteSemester"
    ]

    static let historyStorageKey = "flow_ai_chat_history_v1"

    let availableModels: [(id: String, label: String)] = [
        ("gemini-2.5-flash", "Gemini 2.5 Flash (Fast & Smart)"),
        ("gemini-2.5-pro", "Gemini 2.5 Pro (Deep Reasoning)"),
        ("gemini-2.5-flash-lite", "Gemini 2.5 Flash-Lite (Ultra Fast)")
    ]

    public let initialCourseContext: Course?

    public init(initialCourseContext: Course? = nil, store: TimetableStore = .shared) {
        self.initialCourseContext = initialCourseContext
        self.store = store
    }

    var isGeminiConfigured: Bool {
        guard let key = store.geminiApiKey?.trimmingCharacters(in: .whitespacesAndNewlines) else { return false }
        return !key.isEmpty
    }

    var normalizedActiveModel: String {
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
                GeminiSetupSheet(store: store)
            }
            .onAppear {
                if messages.isEmpty {
                    let restored = loadPersistedMessages()
                    if restored.isEmpty {
                        resetConversation()
                    } else {
                        messages = restored
                    }
                }
            }
            .onChange(of: messages) { _, newValue in
                persistMessages(newValue)
            }
            .onAppear {
                if let course = initialCourseContext, queryText.isEmpty {
                    queryText = "Extract syllabus units and topics for \(course.shortName) (\(course.name)): "
                }
            }
            .onDisappear {
                activeRequestTask?.cancel()
                activeRequestTask = nil
                pendingConfirmationQueue.removeAll()
            }
            .alert(
                pendingConfirmationQueue.first?.title ?? "Confirm Action",
                isPresented: Binding(
                    get: { !pendingConfirmationQueue.isEmpty },
                    set: { shown in if !shown && !pendingConfirmationQueue.isEmpty { pendingConfirmationQueue.removeFirst() } }
                )
            ) {
                Button(pendingConfirmationQueue.first?.confirmLabel ?? "Confirm", role: .destructive) {
                    guard !pendingConfirmationQueue.isEmpty else { return }
                    let pending = pendingConfirmationQueue.removeFirst()
                    pending.onConfirm()
                }
                Button("Cancel", role: .cancel) {
                    if !pendingConfirmationQueue.isEmpty {
                        pendingConfirmationQueue.removeFirst()
                    }
                    appendAssistantMessage(text: "Cancelled — no changes were made.")
                }
            } message: {
                Text(pendingConfirmationQueue.first?.detail ?? "")
            }
        }
    }

    @ViewBuilder
    var statusBanner: some View {
        if !isGeminiConfigured {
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

    func chatBubble(_ msg: FlowAiChatMessage) -> some View {
        VStack(alignment: msg.isUser ? .trailing : .leading, spacing: 8) {
            HStack {
                if msg.isUser { Spacer(minLength: 48) }

                VStack(alignment: .leading, spacing: 7) {
                    if !msg.isUser, (msg.actionBadge != nil || msg.canUndo || msg.retryQuery != nil) {
                        HStack(spacing: 8) {
                            if let badge = msg.actionBadge, !badge.isEmpty {
                                Label(badge, systemImage: "checkmark.seal.fill")
                                    .font(.system(size: 11, weight: .bold, design: .rounded))
                                    .foregroundColor(.green)
                                    .padding(.horizontal, 9)
                                    .padding(.vertical, 4)
                                    .background(Capsule().fill(Color.green.opacity(0.15)))
                            }
                            if msg.canUndo, !undoStack.isEmpty {
                                Button {
                                    triggerUndoFromCard()
                                } label: {
                                    Label("Undo", systemImage: "arrow.uturn.backward")
                                        .font(.system(size: 11, weight: .bold, design: .rounded))
                                        .foregroundColor(.blue)
                                        .padding(.horizontal, 9)
                                        .padding(.vertical, 4)
                                        .background(Capsule().fill(Color.blue.opacity(0.14)))
                                }
                                .buttonStyle(.plain)
                            }
                            if let retry = msg.retryQuery {
                                Button {
                                    queryText = retry
                                    sendMessage()
                                } label: {
                                    Label("Retry", systemImage: "arrow.clockwise")
                                        .font(.system(size: 11, weight: .bold, design: .rounded))
                                        .foregroundColor(.pink)
                                        .padding(.horizontal, 9)
                                        .padding(.vertical, 4)
                                        .background(Capsule().fill(Color.pink.opacity(0.14)))
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }

                    markdownBlocks(msg.text, isUser: msg.isUser)
                        .textSelection(.enabled)

                    if let card = msg.inlineCard, !msg.isUser {
                        inlineCardView(card)
                            .padding(.top, 4)
                    }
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

    @ViewBuilder
    func markdownBlocks(_ raw: String, isUser: Bool) -> some View {
        let blocks = parseMarkdownBlocks(raw)
        VStack(alignment: .leading, spacing: 8) {
            ForEach(Array(blocks.enumerated()), id: \.offset) { _, block in
                switch block {
                case .divider:
                    Divider()
                        .opacity(isUser ? 0.35 : 0.6)
                case .code(let code):
                    Text(code)
                        .font(.system(size: 13, design: .monospaced))
                        .foregroundColor(isUser ? .white : .primary)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.horizontal, 10)
                        .padding(.vertical, 8)
                        .background(
                            RoundedRectangle(cornerRadius: 10, style: .continuous)
                                .fill(Color.primary.opacity(isUser ? 0.16 : 0.08))
                        )
                case .text(let text):
                    markdownText(text)
                        .font(.system(size: 15))
                        .foregroundColor(isUser ? .white : .primary)
                }
            }
        }
    }

    enum MarkdownBlock: Equatable {
        case text(String)
        case code(String)
        case divider
    }

    func parseMarkdownBlocks(_ raw: String) -> [MarkdownBlock] {
        var blocks: [MarkdownBlock] = []
        var textLines: [String] = []
        var codeLines: [String] = []
        var inCodeFence = false

        func flushText() {
            let joined = textLines.joined(separator: "\n")
                .trimmingCharacters(in: CharacterSet.newlines)
            if !joined.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                blocks.append(.text(joined))
            }
            textLines.removeAll()
        }

        for line in raw.components(separatedBy: .newlines) {
            let trimmed = line.trimmingCharacters(in: .whitespaces)
            if trimmed.hasPrefix("```") {
                if inCodeFence {
                    blocks.append(.code(codeLines.joined(separator: "\n")))
                    codeLines.removeAll()
                    inCodeFence = false
                } else {
                    flushText()
                    inCodeFence = true
                }
                continue
            }
            if inCodeFence {
                codeLines.append(line)
                continue
            }
            let ruleChars = trimmed.replacingOccurrences(of: " ", with: "")
            if ruleChars.count >= 3, Set(ruleChars).count == 1, let ch = ruleChars.first, "-*_".contains(ch) {
                flushText()
                if case .divider? = blocks.last {
                    // collapse duplicate rules
                } else {
                    blocks.append(.divider)
                }
                continue
            }
            textLines.append(line)
        }
        if inCodeFence && !codeLines.isEmpty {
            blocks.append(.code(codeLines.joined(separator: "\n")))
        } else {
            flushText()
        }
        return blocks
    }

    func markdownText(_ raw: String) -> Text {
        if let attr = try? AttributedString(
            markdown: raw,
            options: .init(interpretedSyntax: .inlineOnlyPreservingWhitespace)
        ) {
            return Text(attr)
        }
        return Text(raw)
    }

    var quickChipsBar: some View {
        let baseChips = proactiveBaseChips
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

    var inputBar: some View {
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

                Button {
                    if isGenerating {
                        stopGeneration()
                    } else {
                        sendMessage()
                    }
                } label: {
                    Image(systemName: isGenerating ? "stop.circle.fill" : "arrow.up.circle.fill")
                        .font(.system(size: 32))
                        .foregroundColor(isGenerating ? .pink : (canSend ? .blue : .secondary.opacity(0.4)))
                }
                .disabled(!isGenerating && !canSend)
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

    var canSend: Bool {
        !isGenerating && (!queryText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || pendingAttachment != nil)
    }

    func scrollToBottom(proxy: ScrollViewProxy) {
        if let lastId = messages.last?.id {
            withAnimation(.easeOut(duration: 0.25)) {
                proxy.scrollTo(lastId, anchor: .bottom)
            }
        }
    }

    func openKeySetup() {
        showingKeySettings = true
    }

    func resetConversation() {
        activeRequestTask?.cancel()
        activeRequestTask = nil
        isGenerating = false
        UserDefaults.standard.removeObject(forKey: Self.historyStorageKey)
        let chips = proactiveBaseChips
        let intro: String
        if isGeminiConfigured {
            intro = "Hi! I'm **Flow AI** powered by Google Gemini (`\(normalizedActiveModel)`). Ask for a **Daily briefing**, **Exam readiness**, **Analyze my week**, scan a timetable or syllabus PDF, or manage your schedule!"
        } else {
            intro = "Hi! I'm **Flow AI** — your ClassFlow schedule assistant. Ask about **Daily briefing**, **Exam readiness**, **Analyze my week**, safe bunks, what-if skips, or connect a Gemini key for PDF & photo scanning."
        }
        messages = [FlowAiChatMessage(isUser: false, text: intro, suggestions: Array(chips.prefix(4)))]
    }

    func stopGeneration() {
        activeRequestTask?.cancel()
        activeRequestTask = nil
        if isGenerating {
            isGenerating = false
            messages.append(FlowAiChatMessage(isUser: false, text: "Generation stopped.", suggestions: Array(proactiveBaseChips.prefix(4))))
        }
    }

    func handleChipTap(_ chip: String) {
        if chip.caseInsensitiveCompare("Setup Gemini") == .orderedSame {
            openKeySetup()
            return
        }
        queryText = chip
        sendMessage()
    }

    func sendMessage() {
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
        let userDisplayText: String
        if let attachment {
            userDisplayText = "\(trimmed)\n📎 \(attachment.fileName)"
        } else {
            userDisplayText = trimmed
        }
        messages.append(FlowAiChatMessage(isUser: true, text: userDisplayText))
        queryText = ""
        pendingAttachment = nil

        if let apiKey = store.geminiApiKey?.trimmingCharacters(in: .whitespacesAndNewlines), !apiKey.isEmpty {
            isGenerating = true
            let model = normalizedActiveModel
            activeRequestTask?.cancel()
            activeRequestTask = Task { @MainActor in
                defer {
                    isGenerating = false
                    activeRequestTask = nil
                }
                do {
                    let result = try await runGeminiConversation(
                        apiKey: apiKey,
                        model: model,
                        history: historySnapshot,
                        question: trimmed,
                        attachment: attachment
                    )
                    if Task.isCancelled { return }
                    appendAssistantMessage(
                        text: result.reply,
                        actionBadge: result.actionBadge,
                        suggestions: result.suggestions,
                        canUndo: result.canUndo,
                        inlineCard: result.inlineCard
                    )
                } catch is CancellationError {
                    return
                } catch {
                    if attachment != nil {
                        appendAssistantMessage(
                            text: "Could not process attachment: \(error.localizedDescription)",
                            suggestions: ["Today's schedule", "Daily briefing"],
                            retryQuery: trimmed
                        )
                    } else {
                        let offline = processLocally(for: trimmed)
                        appendAssistantMessage(
                            text: "\(offline.reply)\n\n_Gemini fallback: \(error.localizedDescription)_",
                            actionBadge: offline.actionBadge,
                            suggestions: offline.suggestions,
                            canUndo: offline.canUndo,
                            retryQuery: trimmed,
                            inlineCard: offline.inlineCard
                        )
                    }
                }
            }
        } else {
            if let attachment {
                appendAssistantMessage(
                    text: "📄 Received **\(attachment.fileName)**. Connect a Gemini API key in Setup (top left) to scan timetable photos and syllabus PDFs automatically.",
                    suggestions: ["Setup Gemini", "Daily briefing", "Today's schedule"]
                )
                return
            }
            let offline = processLocally(for: trimmed)
            appendAssistantMessage(
                text: offline.reply,
                actionBadge: offline.actionBadge,
                suggestions: offline.suggestions,
                canUndo: offline.canUndo,
                inlineCard: offline.inlineCard
            )
        }
    }

}

public struct GeminiSetupSheet: View {
    @ObservedObject public var store: TimetableStore
    @Environment(\.dismiss) private var dismiss

    @State private var apiKeyDraft: String = ""
    @State private var showApiKey: Bool = false
    @State private var selectedModelDraft: String = "gemini-2.5-flash"
    @State private var isTestingKey: Bool = false
    @State private var keyTestFeedback: (ok: Bool, message: String)? = nil
    @State private var showingRemoveKeyAlert: Bool = false

    private let availableModels: [(id: String, label: String)] = [
        ("gemini-2.5-flash", "2.5 Flash"),
        ("gemini-2.5-pro", "2.5 Pro"),
        ("gemini-2.5-flash-lite", "2.5 Flash-Lite")
    ]

    private var hasSavedKey: Bool {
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

    public init(store: TimetableStore = .shared) {
        self.store = store
    }

    public var body: some View {
        NavigationStack {
            Form {
                Section("Gemini Configuration") {
                    HStack(spacing: 10) {
                        Group {
                            if showApiKey {
                                TextField("Paste Gemini API Key", text: $apiKeyDraft)
                            } else {
                                SecureField("Paste Gemini API Key", text: $apiKeyDraft)
                            }
                        }
                        .autocorrectionDisabled()
                        #if os(iOS)
                        .textInputAutocapitalization(.never)
                        #endif
                        .onChange(of: apiKeyDraft) { _, _ in
                            keyTestFeedback = nil
                        }

                        if !apiKeyDraft.isEmpty {
                            Button {
                                showApiKey.toggle()
                            } label: {
                                Image(systemName: showApiKey ? "eye.slash" : "eye")
                                    .foregroundColor(.secondary)
                            }
                            .buttonStyle(.plain)
                            .accessibilityLabel(showApiKey ? "Hide API Key" : "Show API Key")

                            Button {
                                apiKeyDraft = ""
                                keyTestFeedback = nil
                            } label: {
                                Image(systemName: "xmark.circle.fill")
                                    .foregroundColor(.secondary)
                            }
                            .buttonStyle(.plain)
                            .accessibilityLabel("Clear API Key")
                        }
                    }

                    Picker("Model", selection: $selectedModelDraft) {
                        ForEach(availableModels, id: \.id) { model in
                            Text(model.label).tag(model.id)
                        }
                    }

                    Button {
                        testApiKeyConnection()
                    } label: {
                        HStack(spacing: 8) {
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
                    if let studioURL = URL(string: "https://aistudio.google.com/app/apikey") {
                        Link(destination: studioURL) {
                            HStack {
                                Text("Get a free key at Google AI Studio")
                                    .foregroundColor(.blue)
                                Spacer()
                                Image(systemName: "arrow.up.right.square")
                                    .foregroundColor(.blue)
                            }
                        }
                    }
                } footer: {
                    Text("Your Gemini API key is stored encrypted inside the iOS Keychain on this device and never included in backups or exports. Without a key, Flow AI runs with offline timetable tools.")
                }

                if hasSavedKey {
                    Section {
                        Button("Remove Stored API Key", role: .destructive) {
                            showingRemoveKeyAlert = true
                        }
                    }
                }
            }
            .navigationTitle("Gemini API Setup")
            .inlineNavigationTitle()
            .onAppear {
                apiKeyDraft = store.geminiApiKey ?? ""
                selectedModelDraft = availableModels.contains(where: { $0.id == normalizedActiveModel })
                    ? normalizedActiveModel
                    : "gemini-2.5-flash"
                keyTestFeedback = nil
            }
            .alert("Remove Stored API Key?", isPresented: $showingRemoveKeyAlert) {
                Button("Remove", role: .destructive) {
                    store.setGeminiApiKey(nil)
                    apiKeyDraft = ""
                    keyTestFeedback = nil
                    dismiss()
                }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("This removes your saved Gemini API key from the iOS Keychain on this device. You can paste a new key anytime.")
            }
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        let cleaned = apiKeyDraft.trimmingCharacters(in: .whitespacesAndNewlines)
                        store.setGeminiApiKey(cleaned.isEmpty ? nil : cleaned)
                        store.setGeminiModel(selectedModelDraft)
                        dismiss()
                    }
                }
            }
        }
    }

    private func testApiKeyConnection() {
        let key = apiKeyDraft.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !key.isEmpty else { return }
        isTestingKey = true
        keyTestFeedback = nil
        let targetModel = selectedModelDraft
        let tester = FlowAiView(store: store)
        Task { @MainActor in
            defer { isTestingKey = false }
            do {
                _ = try await tester.performGeminiRequest(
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
}
