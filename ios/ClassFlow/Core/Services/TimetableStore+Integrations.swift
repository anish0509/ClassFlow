import Foundation

extension TimetableStore {
    // MARK: - Persistent Settings
    
    public func setMinAttendanceGoal(_ goal: Int) {
        let clamped = min(100, max(60, goal))
        minAttendanceGoal = clamped
        do {
            try database.settingsDao.setInt(SettingsDao.Keys.minAttendanceGoal, value: clamped)
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func setNotificationsEnabled(_ enabled: Bool) {
        notificationsEnabled = enabled
        do {
            try database.settingsDao.setBool(SettingsDao.Keys.notificationsEnabled, value: enabled)
            if syncSystemIntegrations && hasCompletedInit {
                syncExternalIntegrations()
            }
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func setClassReminderBuffer(_ minutes: Int) {
        let valid = max(0, min(120, minutes))
        classReminderBuffer = valid
        do {
            try database.settingsDao.setInt(SettingsDao.Keys.classReminderBuffer, value: valid)
            if syncSystemIntegrations && hasCompletedInit {
                syncExternalIntegrations()
            }
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func setTaskReminderEnabled(_ enabled: Bool) {
        taskReminderEnabled = enabled
        do {
            try database.settingsDao.setBool(SettingsDao.Keys.taskReminderEnabled, value: enabled)
            if syncSystemIntegrations && hasCompletedInit {
                syncExternalIntegrations()
            }
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func setTaskReminderBuffer(_ minutes: Int) {
        let valid = max(5, min(1440, minutes))
        taskReminderBuffer = valid
        do {
            try database.settingsDao.setInt(SettingsDao.Keys.taskReminderBuffer, value: valid)
            if syncSystemIntegrations && hasCompletedInit {
                syncExternalIntegrations()
            }
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func setExamReminderEnabled(_ enabled: Bool) {
        examReminderEnabled = enabled
        do {
            try database.settingsDao.setBool(SettingsDao.Keys.examReminderEnabled, value: enabled)
            if syncSystemIntegrations && hasCompletedInit {
                syncExternalIntegrations()
            }
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func setDailyDigestEnabled(_ enabled: Bool) {
        dailyDigestEnabled = enabled
        do {
            try database.settingsDao.setBool(SettingsDao.Keys.dailyDigestEnabled, value: enabled)
            if syncSystemIntegrations && hasCompletedInit {
                syncExternalIntegrations()
            }
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func setDailyDigestTime(hour: Int, minute: Int) {
        let h = max(0, min(23, hour))
        let m = max(0, min(59, minute))
        dailyDigestHour = h
        dailyDigestMinute = m
        do {
            try database.settingsDao.setInt(SettingsDao.Keys.dailyDigestHour, value: h)
            try database.settingsDao.setInt(SettingsDao.Keys.dailyDigestMinute, value: m)
            if syncSystemIntegrations && hasCompletedInit {
                syncExternalIntegrations()
            }
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }

    public func setLiveActivityEnabled(_ enabled: Bool) {
        liveActivityEnabled = enabled
        do {
            try database.settingsDao.setBool(SettingsDao.Keys.liveActivityEnabled, value: enabled)
            if syncSystemIntegrations && hasCompletedInit {
                syncExternalIntegrations()
            }
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }

    public func setAutoBackupEnabled(_ enabled: Bool) {
        autoBackupEnabled = enabled
        try? database.settingsDao.setBool(SettingsDao.Keys.autoBackupEnabled, value: enabled)
        if enabled {
            _ = runAutoBackupNow()
        }
    }

    @discardableResult
    public func setAutoBackupFolder(url: URL?) -> Bool {
        guard let url else {
            try? database.settingsDao.remove(SettingsDao.Keys.autoBackupFolderBookmark)
            try? database.settingsDao.remove(SettingsDao.Keys.autoBackupFolderName)
            autoBackupFolderName = nil
            return true
        }
        let accessed = url.startAccessingSecurityScopedResource()
        defer { if accessed { url.stopAccessingSecurityScopedResource() } }
        do {
            #if os(macOS)
            let bookmarkOptions: URL.BookmarkCreationOptions = [.withSecurityScope]
            #else
            let bookmarkOptions: URL.BookmarkCreationOptions = .minimalBookmark
            #endif
            let bookmark = try url.bookmarkData(
                options: bookmarkOptions,
                includingResourceValuesForKeys: nil,
                relativeTo: nil
            )
            let b64 = bookmark.base64EncodedString()
            try database.settingsDao.setString(SettingsDao.Keys.autoBackupFolderBookmark, value: b64)
            try database.settingsDao.setString(SettingsDao.Keys.autoBackupFolderName, value: url.lastPathComponent)
            autoBackupFolderName = url.lastPathComponent
            lastErrorMessage = nil
            _ = runAutoBackupNow()
            return true
        } catch {
            lastErrorMessage = "Could not save auto-backup folder permission: \(error.localizedDescription)"
            print("[TimetableStore] setAutoBackupFolder failed: \(error.localizedDescription)")
            return false
        }
    }

    @discardableResult
    public func runAutoBackupNow() -> Bool {
        do {
            let json = try database.exportJSON()
            let cf1 = try AutoBackupManager.compressCF1(json)
            let bookmark = try? database.settingsDao.getString(SettingsDao.Keys.autoBackupFolderBookmark)
            let result = try AutoBackupManager.writeSnapshotDetailed(
                cf1Payload: cf1,
                customFolderBookmarkBase64: bookmark
            )
            let nowTs = Date().timeIntervalSince1970
            lastAutoBackupAt = nowTs
            try? database.settingsDao.setString(SettingsDao.Keys.lastAutoBackupAt, value: String(nowTs))
            if let mirrorError = result.mirrorError {
                lastErrorMessage = mirrorError.localizedDescription
            }
            return true
        } catch {
            lastErrorMessage = "Auto-backup failed: \(error.localizedDescription)"
            print("[TimetableStore] runAutoBackupNow failed: \(error.localizedDescription)")
            return false
        }
    }
    
    private func widgetClassEntries(for date: Date) -> [WidgetClassEntry] {
        let dateStr = ClassSession.dateString(for: date)
        return sessions(forDate: date).map { session in
            let course = self.course(for: session.courseId)
            let record = attendanceRecord(for: session.id, courseId: session.courseId, date: dateStr)
            let shiftIn = shiftInRecord(for: session.id, onDate: dateStr)
            return WidgetClassEntry(
                id: session.id,
                courseId: session.courseId,
                courseName: course?.name ?? "Unknown Course",
                shortName: (course?.shortName.isEmpty == false ? course!.shortName : course?.name) ?? "CLASS",
                professor: course?.professor ?? "",
                startTime: session.startTime,
                endTime: session.endTime,
                room: (session.room?.isEmpty == false ? session.room : course?.room) ?? "",
                colorHex: course?.colorHex ?? "#0088FF",
                attendanceStatus: record?.status.rawValue,
                isShifted: shiftIn != nil || record?.status == .shifted
            )
        }
    }

    public func buildWidgetSnapshot(for date: Date = Date()) -> WidgetSnapshot {
        let cal = Calendar.current
        let anchorDay = cal.startOfDay(for: date)
        let dateStr = ClassSession.dateString(for: anchorDay)
        let todayHoliday = holiday(for: dateStr)
        let classEntries = widgetClassEntries(for: anchorDay)

        let rollingDays: [WidgetDaySchedule] = (0..<7).compactMap { offset in
            guard let dayDate = cal.date(byAdding: .day, value: offset, to: anchorDay) else { return nil }
            let dayStr = ClassSession.dateString(for: dayDate)
            let dayHoliday = holiday(for: dayStr)
            return WidgetDaySchedule(
                dateString: dayStr,
                isHoliday: dayHoliday?.isAcademic == true,
                holidayReason: dayHoliday?.reason,
                classes: widgetClassEntries(for: dayDate)
            )
        }
        
        let taskEntries: [WidgetTaskEntry] = tasks
            .filter { $0.status == .pending }
            .sorted { lhs, rhs in
                let d1 = lhs.dueDate ?? "9999-99-99"
                let d2 = rhs.dueDate ?? "9999-99-99"
                if d1 != d2 { return d1 < d2 }
                let m1 = lhs.dueMinutes ?? Int.max
                let m2 = rhs.dueMinutes ?? Int.max
                if m1 != m2 { return m1 < m2 }
                let p1 = Self.priorityWeight(lhs.priority)
                let p2 = Self.priorityWeight(rhs.priority)
                if p1 != p2 { return p1 > p2 }
                return lhs.title.localizedCaseInsensitiveCompare(rhs.title) == .orderedAscending
            }
            .prefix(12)
            .map { task in
                let course = task.courseId.flatMap { self.course(for: $0) }
                return WidgetTaskEntry(
                    id: task.id,
                    title: task.title,
                    courseShortName: course.map { $0.shortName.isEmpty ? String($0.name.prefix(6)) : $0.shortName },
                    courseColorHex: course?.colorHex,
                    dueDate: task.dueDate,
                    dueTime: task.dueTime,
                    priority: task.priority.rawValue,
                    isOverdue: task.isOverdue
                )
            }
        
        return WidgetSnapshot(
            updatedAt: date,
            dateString: dateStr,
            semesterName: activeSemester()?.name ?? "All Semesters",
            isHolidayToday: todayHoliday?.isAcademic == true,
            holidayReason: todayHoliday?.reason,
            todayClasses: classEntries,
            pendingTasks: taskEntries,
            rollingDays: rollingDays
        )
    }

    func scheduleDebouncedSync() {
        syncDebounceTask?.cancel()
        syncDebounceTask = Task { @MainActor [weak self] in
            try? await Task.sleep(for: .milliseconds(150))
            guard !Task.isCancelled, let self else { return }
            self.syncExternalIntegrations()
        }
    }
    
    public func syncExternalIntegrations() {
        syncDebounceTask?.cancel()
        let snapshot = buildWidgetSnapshot(for: Date())
        WidgetSnapshotStore.save(snapshot, reloadTimelines: true)
        Task { @MainActor in
            await NotificationManager.shared.syncFromStore(self)
            await LiveClassActivityManager.shared.sync(with: self)
        }
        if autoBackupEnabled && (!courses.isEmpty || !semesters.isEmpty) {
            let nowTs = Date().timeIntervalSince1970
            if nowTs - lastAutoBackupAt >= 300 {
                let db = self.database
                autoBackupTask?.cancel()
                autoBackupTask = Task.detached(priority: .utility) { [weak self] in
                    guard !Task.isCancelled else { return }
                    do {
                        let bookmark = try? db.settingsDao.getString(SettingsDao.Keys.autoBackupFolderBookmark)
                        let json = try db.exportJSON()
                        guard !Task.isCancelled else { return }
                        let cf1 = try AutoBackupManager.compressCF1(json)
                        guard !Task.isCancelled else { return }
                        let result = try AutoBackupManager.writeSnapshotDetailed(
                            cf1Payload: cf1,
                            customFolderBookmarkBase64: bookmark
                        )
                        guard !Task.isCancelled else { return }
                        let completedTs = Date().timeIntervalSince1970
                        try? db.settingsDao.setString(SettingsDao.Keys.lastAutoBackupAt, value: String(completedTs))
                        await MainActor.run { [weak self] in
                            guard let self else { return }
                            self.lastAutoBackupAt = completedTs
                            if let mirrorError = result.mirrorError {
                                self.lastErrorMessage = mirrorError.localizedDescription
                            }
                        }
                    } catch {
                        if !Task.isCancelled {
                            print("[TimetableStore] Background auto-backup failed: \(error.localizedDescription)")
                            await MainActor.run { [weak self] in
                                self?.lastErrorMessage = "Auto-backup failed: \(error.localizedDescription)"
                            }
                        }
                    }
                }
            }
        }
    }
    
    public func addRecentRoom(_ room: String) {
        let trimmed = room.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        let updated = ([trimmed] + recentRooms.filter { $0.caseInsensitiveCompare(trimmed) != .orderedSame }).prefix(5)
        let list = Array(updated)
        do {
            try database.settingsDao.setStringList(SettingsDao.Keys.recentRooms, value: list)
            reloadFromDatabase()
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func setGeminiApiKey(_ key: String?) {
        let cleaned = key?.trimmingCharacters(in: .whitespacesAndNewlines)
        if let cleaned, !cleaned.isEmpty {
            KeychainStore.setString(cleaned, forKey: SettingsDao.Keys.geminiApiKey)
        } else {
            KeychainStore.remove(forKey: SettingsDao.Keys.geminiApiKey)
        }
        try? database.settingsDao.remove(SettingsDao.Keys.geminiApiKey)
        self.hasLoadedGeminiKey = true
        self.geminiApiKey = (cleaned?.isEmpty == false) ? cleaned : nil
    }

    public func setGeminiModel(_ model: String) {
        let cleaned = model.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !cleaned.isEmpty else { return }
        self.geminiModel = cleaned
        do {
            try database.settingsDao.setString(SettingsDao.Keys.geminiModel, value: cleaned)
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
}
