import CoreImage
import XCTest

final class SettingsWidgetsAnd24hWeekUITests: XCTestCase {

    override func setUpWithError() throws {
        continueAfterFailure = false
    }

    private func attachScreenshot(_ app: XCUIApplication, named name: String) {
        let attachment = XCTAttachment(screenshot: app.screenshot())
        attachment.name = name
        attachment.lifetime = .keepAlways
        add(attachment)
    }

    func testCompactAddMenuDismissesAndReopensAcrossTabs() throws {
        let app = XCUIApplication()
        app.launch()
        let add = app.tabBars.buttons["Add"]
        XCTAssertTrue(add.waitForExistence(timeout: 8))
        add.tap()
        let course = app.buttons["Add Course"]
        XCTAssertTrue(course.waitForExistence(timeout: 5))
        XCTAssertTrue(app.buttons["Add Class Session"].exists)
        XCTAssertGreaterThanOrEqual(course.frame.height, 44)
        XCTAssertTrue(app.buttons["Add Semester"].isHittable)
        attachScreenshot(app, named: "add_menu_liquid_glass")
        app.coordinate(withNormalizedOffset: CGVector(dx: 0.1, dy: 0.3)).tap()
        XCTAssertTrue(course.waitForNonExistence(timeout: 4))
        app.tabBars.buttons["Schedule"].tap()
        XCTAssertTrue(app.staticTexts["weekHeaderTitle"].waitForExistence(timeout: 5))
        let weekAdd = app.tabBars.buttons["Add"]
        XCTAssertTrue(weekAdd.waitForExistence(timeout: 5))
        weekAdd.tap()
        XCTAssertTrue(course.waitForExistence(timeout: 5))
        course.tap()
        XCTAssertTrue(app.navigationBars["Add Course"].waitForExistence(timeout: 5))
    }

    func testClassesBackgroundFollowsAppearanceSwitch() throws {
        let app = XCUIApplication()
        app.launch()
        let settings = app.tabBars.buttons["Settings"]
        XCTAssertTrue(settings.waitForExistence(timeout: 8))
        app.tabBars.buttons["Settings"].tap()
        XCTAssertTrue(app.navigationBars["Settings"].waitForExistence(timeout: 5))
        app.buttons["settingsRowAppearance"].tap()
        let darkMode = app.switches["settingsDarkModeToggle"].firstMatch
        XCTAssertTrue(darkMode.waitForExistence(timeout: 5))
        let initiallyDark = darkMode.value as? String == "1"

        // Switch twice to exercise both appearances and restore the original preference.
        for expectedDark in [!initiallyDark, initiallyDark] {
            usleep(400_000)
            darkMode.tap()
            let actualDark = (darkMode.value as? String == "1")
            XCTAssertEqual(actualDark, expectedDark, "Dark mode toggle should reflect \(expectedDark)")
            app.tabBars.buttons["Courses"].tap()
            XCTAssertTrue(app.navigationBars["My Courses"].waitForExistence(timeout: 5))

            // Sample the page gutter, outside the cards and navigation bars.
            let screenshot = try XCTUnwrap(app.screenshot().image.cgImage)
            let image = CIImage(cgImage: screenshot)
            var pixel = [UInt8](repeating: 0, count: 4)
            CIContext().render(image, toBitmap: &pixel, rowBytes: 4,
                               bounds: CGRect(x: 2, y: image.extent.midY.rounded(), width: 1, height: 1),
                               format: .RGBA8, colorSpace: CGColorSpaceCreateDeviceRGB())
            if expectedDark {
                XCTAssertLessThan(pixel[0], 64, "Classes should have a dark background")
            } else {
                XCTAssertGreaterThan(pixel[0], 192, "Classes should have a light background")
            }

            settings.tap()
            XCTAssertTrue(darkMode.waitForExistence(timeout: 5))
        }
    }

    func testWeekViewSupportsFull24HourTimeline() throws {
        let app = XCUIApplication()
        app.launch()

        let weekTab = app.tabBars.buttons["Schedule"]
        XCTAssertTrue(weekTab.waitForExistence(timeout: 8))
        weekTab.tap()

        XCTAssertTrue(app.buttons["viewModeMenuButton"].waitForExistence(timeout: 5))
        // Default initial scroll frames the morning hours cleanly
        XCTAssertTrue(
            app.staticTexts["07:00"].waitForExistence(timeout: 5)
            || app.staticTexts["08:00"].waitForExistence(timeout: 5)
        )
        attachScreenshot(app, named: "week_24h_initial")

        let scrollArea = app.scrollViews.firstMatch.exists ? app.scrollViews.firstMatch : app
        // Scroll up toward 00:00 (midnight)
        scrollArea.swipeDown(velocity: .fast)
        scrollArea.swipeDown(velocity: .fast)
        XCTAssertTrue(app.staticTexts["00:00"].waitForExistence(timeout: 5))
        XCTAssertTrue(app.staticTexts["01:00"].exists)
        attachScreenshot(app, named: "week_24h_midnight")

        // Scroll down toward 23:00 (end of 24-hour day)
        for _ in 0..<4 {
            scrollArea.swipeUp(velocity: .fast)
        }
        XCTAssertTrue(app.staticTexts["23:00"].waitForExistence(timeout: 5))
        let weekHeader = app.staticTexts["weekHeaderTitle"]
        XCTAssertTrue(weekHeader.exists)
        XCTAssertLessThan(weekHeader.frame.minX, 40, "Week header should remain permanently left-aligned after scrolling: x=\(weekHeader.frame.minX)")
        attachScreenshot(app, named: "week_24h_late_night")
    }

    func testBackupRowMenusOpenQRSheets() {
        let app = XCUIApplication()
        app.launch()
        app.tabBars.buttons["Settings"].tap()
        for (rowID, qrAction, backupAction, sheetTitle) in [
            ("settingsRowShare", "Show QR Code", "Share JSON Backup", "Share QR Code"),
            ("settingsRowImport", "Scan QR Code", "Import File (.json / .cf1)", "Scan QR Code")
        ] {
            let row = app.buttons[rowID]
            for _ in 0..<4 where !row.isHittable { app.swipeUp() }
            row.tap()
            let option = app.buttons[qrAction]
            XCTAssertTrue(option.waitForExistence(timeout: 5))
            XCTAssertTrue(app.buttons[backupAction].exists)
            attachScreenshot(app, named: rowID + "_menu")
            option.tap()
            XCTAssertTrue(app.navigationBars[sheetTitle].waitForExistence(timeout: 5))
            app.buttons["Done"].tap()
        }
    }

    func testSettingsRedesignSearchPopupNotificationsAndWidgets() throws {
        let app = XCUIApplication()
        app.launch()

        let settingsTab = app.tabBars.buttons["Settings"]
        XCTAssertTrue(settingsTab.waitForExistence(timeout: 8))
        settingsTab.tap()

        // Wait for Settings navigation title & sections
        XCTAssertTrue(app.navigationBars["Settings"].waitForExistence(timeout: 5))
        // Confirm Minimum Attendance Goal has been completely removed
        XCTAssertFalse(app.staticTexts["Minimum Attendance Goal"].exists)
        XCTAssertFalse(app.staticTexts["Minimum Target"].exists)
        XCTAssertTrue(app.buttons["settingsRowNotifications"].waitForExistence(timeout: 5))
        XCTAssertTrue(app.buttons["settingsRowAppearance"].exists)
        XCTAssertTrue(app.buttons["settingsRowWidgets"].exists)
        // Confirm captions below Settings option titles have been removed
        XCTAssertFalse(app.staticTexts["Create a new academic term"].exists)
        XCTAssertFalse(app.staticTexts["Exclude vacation dates from schedule & alerts"].exists)
        XCTAssertFalse(app.staticTexts["Timetable extraction & smart assistant"].exists)
        XCTAssertFalse(app.staticTexts["Theme preview & Liquid Glass contrast"].exists)

        // Confirm Current Semester opens a Menu list while keeping Current Semester label visible
        let semesterRow = app.buttons["settingsRowSemester"]
        XCTAssertTrue(semesterRow.waitForExistence(timeout: 4))
        XCTAssertTrue(app.staticTexts["Current Semester"].exists)
        semesterRow.tap()
        let addSemesterMenuOption = app.buttons.matching(NSPredicate(format: "identifier == 'semesterMenuAddNew' OR label CONTAINS 'Add New Semester'")).firstMatch
        XCTAssertTrue(addSemesterMenuOption.waitForExistence(timeout: 4), "Expected Current Semester to open a Menu list")
        XCTAssertTrue(app.staticTexts["Current Semester"].exists, "Current Semester text must remain visible when Semester menu is open")
        XCTAssertFalse(app.staticTexts["Select Active Semester"].exists)
        attachScreenshot(app, named: "settings_semester_menu_open")
        // Select active semester to close menu cleanly
        let activeSemesterOption = app.buttons.matching(NSPredicate(format: "label CONTAINS 'Semester 5'")).firstMatch
        if activeSemesterOption.exists {
            activeSemesterOption.tap()
        } else {
            app.coordinate(withNormalizedOffset: CGVector(dx: 0.1, dy: 0.3)).tap()
        }

        attachScreenshot(app, named: "settings_main")

        // Tap trailing Search button on Settings tab -> opens floating searchbox above bottom tab bar
        let searchTabButton = app.buttons["Search"].firstMatch
        XCTAssertTrue(searchTabButton.waitForExistence(timeout: 5))
        searchTabButton.tap()

        let searchField = app.textFields["settingsSearchField"]
        XCTAssertTrue(searchField.waitForExistence(timeout: 5))
        XCTAssertTrue(app.buttons["settingsSearchCloseButton"].exists)
        attachScreenshot(app, named: "settings_search_popup_open")

        // Type query & verify Minimum Attendance Goal cannot be searched
        searchField.tap()
        searchField.typeText("minimum attendance")
        XCTAssertFalse(app.buttons["settingsSearchResult_attendance"].exists)

        if app.buttons["settingsSearchClearButton"].exists {
            app.buttons["settingsSearchClearButton"].tap()
        }
        searchField.tap()
        searchField.typeText("widget")

        let widgetResult = app.buttons["settingsSearchResult_widgets"]
        XCTAssertTrue(widgetResult.waitForExistence(timeout: 5))
        attachScreenshot(app, named: "settings_search_filtered")

        // Tapping filtered result dismisses search popup and opens Widgets subpage
        widgetResult.tap()
        XCTAssertTrue(app.navigationBars["Widgets"].waitForExistence(timeout: 5))
        XCTAssertTrue(app.staticTexts["Today's Classes Widget"].exists || app.staticTexts["TODAY'S CLASSES WIDGET"].exists)
        XCTAssertTrue(app.buttons["settingsRefreshWidgetsButton"].exists)
        app.buttons["settingsRefreshWidgetsButton"].tap()
        XCTAssertTrue(app.buttons["settingsRefreshWidgetsButton"].waitForExistence(timeout: 3))
        attachScreenshot(app, named: "settings_widgets_subpage")

        // Navigate back to Settings Main
        app.navigationBars.buttons.element(boundBy: 0).tap()
        XCTAssertTrue(app.navigationBars["Settings"].waitForExistence(timeout: 5))

        // Open Notifications subpage
        app.buttons["settingsRowNotifications"].tap()
        XCTAssertTrue(app.navigationBars["Notifications"].waitForExistence(timeout: 5))
        XCTAssertTrue(app.switches["settingsNotificationsToggle"].waitForExistence(timeout: 4))
        XCTAssertTrue(app.staticTexts["Task Deadlines"].exists || app.switches.count >= 2)
        XCTAssertTrue(app.staticTexts["Exam Reminders"].exists || app.switches.count >= 3)
        // Confirm Daily Briefing, Send Test Notification, and Upcoming Planned Alerts are removed
        XCTAssertFalse(app.staticTexts["Daily Morning Digest"].exists)
        XCTAssertFalse(app.staticTexts["Delivery Time"].exists)
        XCTAssertFalse(app.buttons["settingsTestNotificationButton"].exists)
        XCTAssertFalse(app.staticTexts.matching(NSPredicate(format: "label CONTAINS 'UPCOMING PLANNED ALERTS'")).firstMatch.exists)
        // Confirm Reminder Buffer is now a Menu list
        let bufferMenu = app.buttons["classReminderBufferMenu"]
        XCTAssertTrue(bufferMenu.waitForExistence(timeout: 4), "Expected Reminder Buffer dropdown Menu")
        bufferMenu.tap()
        let bufferOption = app.buttons.matching(NSPredicate(format: "label CONTAINS '15m before'")).firstMatch
        XCTAssertTrue(bufferOption.waitForExistence(timeout: 4), "Expected 15m before option in Reminder Buffer menu")
        bufferOption.tap()
        XCTAssertTrue(app.buttons["classReminderBufferMenu"].label.contains("15m before"))
        attachScreenshot(app, named: "settings_notifications_subpage")

        // Navigate back to Settings Main -> open Appearance subpage
        app.navigationBars.buttons.element(boundBy: 0).tap()
        XCTAssertTrue(app.navigationBars["Settings"].waitForExistence(timeout: 5))
        app.buttons["settingsRowAppearance"].tap()
        XCTAssertTrue(app.navigationBars["Appearance"].waitForExistence(timeout: 5))
        XCTAssertTrue(app.staticTexts["Light"].exists)
        XCTAssertTrue(app.staticTexts["Dark"].exists)
        attachScreenshot(app, named: "settings_appearance_subpage")
    }

    func testCompactHeadersAndLightModeAcrossAllScreens() throws {
        let app = XCUIApplication()
        app.launch()

        // 1. Check Today compact header (no session count subtitle or semester dropdown)
        let todayNav = app.navigationBars.firstMatch
        XCTAssertTrue(todayNav.waitForExistence(timeout: 8))
        let todayTitle = todayNav.staticTexts.firstMatch
        XCTAssertTrue(todayTitle.waitForExistence(timeout: 4))
        XCTAssertLessThan(todayTitle.frame.minY, 130, "Today header title has too much top padding: y=\(todayTitle.frame.minY)")
        XCTAssertFalse(todayNav.staticTexts.matching(NSPredicate(format: "label CONTAINS 'class'")).firstMatch.exists)
        XCTAssertFalse(todayNav.buttons.matching(NSPredicate(format: "label CONTAINS 'Semester'")).firstMatch.exists)
        XCTAssertFalse(app.buttons["homeTasksButton"].exists, "Tasks button should be removed from Today header")
        XCTAssertFalse(app.buttons["homeSearchButton"].exists, "Search button should be removed from Today header")
        XCTAssertTrue(app.buttons["homeAiButton"].exists, "Flow AI button should remain on Today header")
        XCTAssertFalse(app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH 'FIRST CLASS' OR label == 'HAPPENING NOW' OR label BEGINSWITH 'NEXT CLASS IN'")).firstMatch.exists, "Top duplicate live/first-class hero card should be removed")
        attachScreenshot(app, named: "header_dark_today")

        // 2. Check Week compact header & toolbar view mode menu (no arrow buttons or date/semester subtitle)
        app.tabBars.buttons["Schedule"].tap()
        XCTAssertTrue(app.buttons["viewModeMenuButton"].waitForExistence(timeout: 5))
        let weekTitle = app.staticTexts["weekHeaderTitle"]
        XCTAssertTrue(weekTitle.waitForExistence(timeout: 5))
        XCTAssertEqual(weekTitle.label, "Week Schedule")
        XCTAssertLessThan(weekTitle.frame.minY, 130, "Week header title has too much top padding: y=\(weekTitle.frame.minY)")
        XCTAssertLessThan(weekTitle.frame.minX, 40, "Week header title should be left-aligned: x=\(weekTitle.frame.minX)")
        let visibleSemesterLabels = app.staticTexts
            .matching(NSPredicate(format: "label CONTAINS 'Semester'"))
            .allElementsBoundByIndex
            .filter(\.isHittable)
        XCTAssertTrue(visibleSemesterLabels.isEmpty, "Week header should not show a Semester subtitle")
        XCTAssertFalse(app.buttons.matching(NSPredicate(format: "identifier IN {'chevron.left', 'chevron.right'}")).firstMatch.exists)
        let weekScroll = app.scrollViews.firstMatch.exists ? app.scrollViews.firstMatch : app
        weekScroll.swipeUp()
        XCTAssertLessThan(weekTitle.frame.minX, 40, "Week header title should stay left-aligned on vertical scroll: x=\(weekTitle.frame.minX)")
        attachScreenshot(app, named: "header_dark_week")

        // 3. Check Courses compact header (no course count subtitle)
        let classesTab = app.tabBars.buttons["Courses"]
        XCTAssertTrue(classesTab.waitForExistence(timeout: 5))
        classesTab.tap()
        let classesNav = app.navigationBars["My Courses"]
        XCTAssertTrue(classesNav.waitForExistence(timeout: 5))
        let classesTitle = classesNav.staticTexts["My Courses"]
        if classesTitle.exists {
            XCTAssertLessThan(classesTitle.frame.minY, 130, "Classes header title has too much top padding: y=\(classesTitle.frame.minY)")
        }
        XCTAssertFalse(classesNav.staticTexts.matching(NSPredicate(format: "label CONTAINS 'course'")).firstMatch.exists)
        XCTAssertFalse(app.buttons["classesTasksButton"].exists, "Tasks button should be removed from Courses header")
        XCTAssertFalse(app.buttons["classesSearchButton"].exists, "Search button should be removed from Courses header")
        attachScreenshot(app, named: "header_dark_classes")

        // 4. Switch to Light Mode in Settings -> Appearance and verify all screens + background luminance
        let settingsTab = app.tabBars.buttons["Settings"]
        XCTAssertTrue(settingsTab.waitForExistence(timeout: 5))
        settingsTab.tap()
        if !app.navigationBars["Settings"].waitForExistence(timeout: 5) {
            settingsTab.tap()
        }
        XCTAssertTrue(app.navigationBars["Settings"].waitForExistence(timeout: 5))
        attachScreenshot(app, named: "header_dark_settings")
        app.buttons["settingsRowAppearance"].tap()
        XCTAssertTrue(app.buttons["Light"].waitForExistence(timeout: 5))
        app.buttons["Light"].tap()

        // Back to Settings in Light Mode
        app.navigationBars.buttons.element(boundBy: 0).tap()
        XCTAssertTrue(app.navigationBars["Settings"].waitForExistence(timeout: 5))
        attachScreenshot(app, named: "header_light_settings")

        // Verify Home in Light Mode
        app.tabBars.buttons["Home"].tap()
        XCTAssertTrue(app.navigationBars.firstMatch.waitForExistence(timeout: 5))
        attachScreenshot(app, named: "header_light_today")

        // Verify Week in Light Mode
        app.tabBars.buttons["Schedule"].tap()
        XCTAssertTrue(app.buttons["viewModeMenuButton"].waitForExistence(timeout: 5))
        attachScreenshot(app, named: "header_light_week")

        // Verify Classes in Light Mode
        app.tabBars.buttons["Courses"].tap()
        XCTAssertTrue(app.navigationBars["My Courses"].waitForExistence(timeout: 5))
        attachScreenshot(app, named: "header_light_classes")

        // Restore Dark Mode cleanly
        app.tabBars.buttons["Settings"].tap()
        XCTAssertTrue(app.navigationBars["Settings"].waitForExistence(timeout: 5))
        app.buttons["settingsRowAppearance"].tap()
        XCTAssertTrue(app.buttons["Dark"].waitForExistence(timeout: 5))
        app.buttons["Dark"].tap()
    }

    func testTodayAndWeekDisplayTaskAndExamCardsByTime() throws {
        let app = XCUIApplication()
        app.launchArguments = ["--uitesting-reset-demo"]
        app.launch()

        // Seeded demo task due today renders cleanly on Today screen with inline task menu & checkbox
        let todayNav = app.navigationBars.firstMatch
        XCTAssertTrue(todayNav.waitForExistence(timeout: 8))
        XCTAssertFalse(app.buttons["homeTasksButton"].exists)
        XCTAssertFalse(app.buttons["homeSearchButton"].exists)

        let taskMenu = app.buttons["taskCardMenuButton"].firstMatch
        XCTAssertTrue(taskMenu.waitForExistence(timeout: 6), "Expected task card timed entry on Today screen")
        attachScreenshot(app, named: "today_task_cards")

        // Inline Task Menu exposes completion and editing directly on Today screen
        taskMenu.tap()
        let markCompleted = app.buttons.matching(NSPredicate(format: "label CONTAINS 'Mark Completed' OR label CONTAINS 'Mark Pending'")).firstMatch
        XCTAssertTrue(markCompleted.waitForExistence(timeout: 4), "Expected Task card menu action on Today screen")
        markCompleted.tap()

        // Week screen 24h timeline displays task/exam blocks at scheduled hours
        app.tabBars.buttons["Schedule"].tap()
        XCTAssertTrue(app.staticTexts["weekHeaderTitle"].waitForExistence(timeout: 5))
        let afternoonScroll = app.scrollViews.firstMatch
        if afternoonScroll.exists {
            afternoonScroll.swipeUp()
        }
        XCTAssertTrue(
            app.staticTexts.matching(NSPredicate(format: "label CONTAINS 'Review Heuristic' OR label CONTAINS 'Mid-Term' OR label CONTAINS 'Lab 5'")).firstMatch.waitForExistence(timeout: 5)
        )
        attachScreenshot(app, named: "week_task_exam_blocks")

        // Courses screen displays upgraded Course cards with animated Percentage Rings
        app.tabBars.buttons["Courses"].tap()
        XCTAssertTrue(app.navigationBars["My Courses"].waitForExistence(timeout: 5))
        usleep(900_000)
        attachScreenshot(app, named: "courses_animated_rings")
    }

    func testAddClassDialogOpensCleanlyWithNoInitialClashAndSupportsNewCourse() throws {
        let app = XCUIApplication()
        app.launchArguments = ["--uitesting-reset-demo"]
        app.launch()

        let addTab = app.tabBars.buttons.matching(NSPredicate(format: "identifier == 'plus' OR label == 'Add'")).firstMatch
        XCTAssertTrue(addTab.waitForExistence(timeout: 8))
        addTab.tap()

        let addClassAction = app.buttons["Add Class Session"]
        XCTAssertTrue(addClassAction.waitForExistence(timeout: 5))
        addClassAction.tap()

        XCTAssertTrue(app.navigationBars["Add Class"].waitForExistence(timeout: 5))
        XCTAssertTrue(app.buttons["addClassSaveButton"].isEnabled, "Save should be enabled with preselected course and valid open slot")
        XCTAssertFalse(app.staticTexts.matching(NSPredicate(format: "label CONTAINS 'Clashes with'")).firstMatch.exists, "Initial Add Class slot should pick a non-clashing open time")
        XCTAssertTrue(app.textFields["addClassRoomField"].exists, "Expected labeled Room field in Location section")
        attachScreenshot(app, named: "add_class_dialog_default")

        // Switch Repeat to Once and confirm Day picker hides while Date picker appears
        let repeatPicker = app.buttons["addClassRepeatPicker"]
        XCTAssertTrue(repeatPicker.waitForExistence(timeout: 4))
        repeatPicker.tap()
        let onceOption = app.buttons.matching(NSPredicate(format: "label CONTAINS 'Once'")).firstMatch
        if onceOption.waitForExistence(timeout: 3) {
            onceOption.tap()
            XCTAssertFalse(app.buttons["addClassDayPicker"].exists, "Day picker should hide in Once repeat mode")
        }

        // Save new class cleanly and verify dialog dismisses
        app.buttons["addClassSaveButton"].tap()
        XCTAssertTrue(app.navigationBars["Add Class"].waitForNonExistence(timeout: 5))
    }

    func testAboutHelpAndFlowAiFeatures() throws {
        let app = XCUIApplication()
        app.launchArguments = ["--uitesting-reset-demo"]
        app.launch()

        // 1. Open Flow AI from Today and verify live assistant & free-time/attendance responses
        let aiButton = app.buttons["homeAiButton"]
        XCTAssertTrue(aiButton.waitForExistence(timeout: 8))
        aiButton.tap()

        XCTAssertTrue(app.navigationBars["Flow AI"].waitForExistence(timeout: 5))
        XCTAssertTrue(app.buttons["Daily briefing"].waitForExistence(timeout: 4))

        let aiInput = app.textFields["Ask about schedule, syllabus, bunks..."]
        XCTAssertTrue(aiInput.waitForExistence(timeout: 4))
        aiInput.tap()
        aiInput.typeText("Attendance status")
        app.buttons["flowAiSendButton"].tap()
        XCTAssertTrue(
            app.staticTexts.matching(NSPredicate(format: "label CONTAINS 'Attendance Overview'")).firstMatch.waitForExistence(timeout: 5)
        )

        let freeChip = app.buttons["When am I free?"].firstMatch
        if freeChip.exists {
            freeChip.tap()
        } else {
            aiInput.tap()
            aiInput.typeText("When am I free?")
            app.buttons["flowAiSendButton"].tap()
        }
        XCTAssertTrue(
            app.staticTexts.matching(NSPredicate(format: "label CONTAINS 'Free Time Today'")).firstMatch.waitForExistence(timeout: 5)
        )
        attachScreenshot(app, named: "flow_ai_assistant")
        app.navigationBars["Flow AI"].buttons["Done"].tap()
        XCTAssertTrue(app.navigationBars["Flow AI"].waitForNonExistence(timeout: 4))

        // 2. Open Settings -> About ClassFlow (Android-matching Resources & Developer links)
        let settingsTab = app.tabBars.buttons["Settings"]
        settingsTab.tap()
        if !app.navigationBars["Settings"].waitForExistence(timeout: 5) {
            settingsTab.tap()
        }

        let scrollView = app.scrollViews.firstMatch
        let aboutRow = app.buttons["settingsRowAbout"]
        for _ in 0..<4 where !aboutRow.isHittable {
            scrollView.swipeUp()
        }
        XCTAssertTrue(aboutRow.waitForExistence(timeout: 4))
        aboutRow.tap()

        XCTAssertTrue(app.navigationBars["About ClassFlow"].waitForExistence(timeout: 5))
        XCTAssertTrue(app.staticTexts["Source Code & Docs"].exists)
        XCTAssertTrue(app.staticTexts["Anish Kumar"].exists)
        XCTAssertTrue(app.staticTexts["Instagram"].exists)
        XCTAssertTrue(app.staticTexts["LinkedIn"].exists)
        XCTAssertTrue(app.staticTexts["Email"].exists)
        attachScreenshot(app, named: "about_page")

        app.navigationBars.buttons.element(boundBy: 0).tap()
        XCTAssertTrue(app.navigationBars["Settings"].waitForExistence(timeout: 5))

        // 3. Open Help & User Guide (Handbook banner, live search, & accordion sections)
        let helpRow = app.buttons["settingsRowHelp"]
        for _ in 0..<3 where !helpRow.isHittable {
            scrollView.swipeUp()
        }
        XCTAssertTrue(helpRow.waitForExistence(timeout: 4))
        helpRow.tap()

        XCTAssertTrue(app.navigationBars["Help & User Guide"].waitForExistence(timeout: 5))
        let guideSearch = app.textFields["Search guide topics..."]
        XCTAssertTrue(guideSearch.waitForExistence(timeout: 4))
        XCTAssertTrue(app.staticTexts["Getting Started & Quick Add"].exists)
        guideSearch.tap()
        guideSearch.typeText("slider")
        XCTAssertTrue(app.staticTexts["My Courses, Goal Slider & Safe Bunk"].waitForExistence(timeout: 4))
        attachScreenshot(app, named: "help_guide_page")
        app.navigationBars["Help & User Guide"].buttons["Done"].tap()
    }

    func testCourseGoalSliderNoQuickLogAndDeleteConfirmationAlerts() throws {
        let app = XCUIApplication()
        app.launchArguments = ["--uitesting-reset-demo"]
        app.launch()

        // 1. Verify deleting a Task from Today asks for confirmation alert before removing
        let todayScroll = app.scrollViews.firstMatch
        XCTAssertTrue(todayScroll.waitForExistence(timeout: 8))
        let taskMenuBtn = app.buttons["taskCardMenuButton"].firstMatch
        for _ in 0..<5 where !taskMenuBtn.isHittable {
            todayScroll.swipeUp()
        }
        if taskMenuBtn.waitForExistence(timeout: 4) {
            taskMenuBtn.tap()
            let deleteTaskBtn = app.buttons["Delete Task"].firstMatch
            if deleteTaskBtn.waitForExistence(timeout: 3) {
                deleteTaskBtn.tap()
                let alert = app.alerts["Delete Task?"]
                XCTAssertTrue(alert.waitForExistence(timeout: 4), "Deleting a task should show confirmation alert")
                attachScreenshot(app, named: "delete_task_confirmation_alert")
                alert.buttons["Cancel"].tap()
                XCTAssertTrue(alert.waitForNonExistence(timeout: 3))
            }
        }

        // 2. Open Courses tab -> Course Details -> verify Goal Menu badge, no Quick Attendance Log or Attendance History, and Delete Session alert
        let classesTab = app.tabBars.buttons["Courses"]
        XCTAssertTrue(classesTab.waitForExistence(timeout: 6))
        classesTab.tap()

        let aiCourse = app.staticTexts["Artificial Intelligence"].firstMatch
        XCTAssertTrue(aiCourse.waitForExistence(timeout: 6))
        aiCourse.tap()

        XCTAssertTrue(app.staticTexts["Attendance Status"].waitForExistence(timeout: 5))
        let goalBadge = app.buttons["courseGoalBadge"]
        XCTAssertTrue(goalBadge.waitForExistence(timeout: 4), "Course Detail should display an interactive Attendance Goal menu badge")
        goalBadge.tap()

        let preset85 = app.buttons.matching(NSPredicate(format: "label == '85%' OR label CONTAINS '85%'")).firstMatch
        XCTAssertTrue(preset85.waitForExistence(timeout: 4))
        preset85.tap()
        XCTAssertTrue(
            app.buttons.matching(NSPredicate(format: "identifier == 'courseGoalBadge' AND label CONTAINS '85%'")).firstMatch.waitForExistence(timeout: 4)
                || app.staticTexts.matching(NSPredicate(format: "label CONTAINS 'Goal: 85%'")).firstMatch.waitForExistence(timeout: 4),
            "Course Goal badge should update live when selecting 85%"
        )
        attachScreenshot(app, named: "course_detail_goal_slider")

        // Verify Quick Attendance Log and Attendance History are completely removed
        let detailScroll = app.scrollViews.firstMatch
        for _ in 0..<4 {
            XCTAssertFalse(app.staticTexts["Quick Attendance Log"].exists, "Quick Attendance Log should be removed")
            XCTAssertFalse(
                app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH 'Attendance History'")).firstMatch.exists,
                "Attendance History should be removed"
            )
            detailScroll.swipeUp()
        }

        // Scroll back up to Weekly Schedule and verify deleting a session shows confirmation alert
        for _ in 0..<4 where !app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Delete '")).firstMatch.isHittable {
            detailScroll.swipeDown()
        }
        let deleteSessionBtn = app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Delete ' AND label ENDSWITH 'session'")).firstMatch
        XCTAssertTrue(deleteSessionBtn.waitForExistence(timeout: 4), "Expected Delete session trash icon")
        deleteSessionBtn.tap()
        let sessionAlert = app.alerts["Delete Class Session?"]
        XCTAssertTrue(sessionAlert.waitForExistence(timeout: 4), "Deleting a class session must show a confirmation alert")
        sessionAlert.buttons["Cancel"].tap()
        XCTAssertTrue(sessionAlert.waitForNonExistence(timeout: 3))
    }
}
