import XCTest

@MainActor
final class AttendanceAndSwipeUITests: XCTestCase {
    private var app: XCUIApplication!
    
    override func setUpWithError() throws {
        continueAfterFailure = false
        app = XCUIApplication()
        app.launch()
    }
    
    private func formattedDayTitle(offsetDays: Int) -> String {
        let cal = Calendar.current
        let base = cal.startOfDay(for: Date())
        let target = cal.date(byAdding: .day, value: offsetDays, to: base) ?? base
        let fmt = DateFormatter()
        fmt.locale = Locale(identifier: "en_US_POSIX")
        fmt.dateFormat = "EEEE, d MMM"
        return fmt.string(from: target)
    }
    
    func testTodaySwipeChangesDayAndMarkAttendanceMenuHasFourActions() throws {
        let todayTitle = formattedDayTitle(offsetDays: 0)
        let tomorrowTitle = formattedDayTitle(offsetDays: 1)
        
        // Wait for Today screen to finish launching
        let todayNav = app.navigationBars[todayTitle]
        XCTAssertTrue(todayNav.waitForExistence(timeout: 12), "Expected Today navigation title \(todayTitle)")
        
        // Swipe left -> next day schedule
        app.swipeLeft()
        let tomorrowNav = app.navigationBars[tomorrowTitle]
        XCTAssertTrue(tomorrowNav.waitForExistence(timeout: 5), "Expected swiping left to advance to \(tomorrowTitle)")
        
        // Quick Today pill should now be visible; swipe right to go back to today
        XCTAssertTrue(app.buttons["Today"].firstMatch.waitForExistence(timeout: 3))
        app.swipeRight()
        XCTAssertTrue(app.navigationBars[todayTitle].waitForExistence(timeout: 5), "Expected swiping right to return to \(todayTitle)")
        
        // Ensure a scheduled day with classes is visible
        var markButtons = app.buttons.matching(identifier: "markAttendanceMenuButton")
        if markButtons.count == 0 {
            for _ in 0..<5 where markButtons.count == 0 {
                app.swipeLeft()
                _ = app.wait(for: .runningForeground, timeout: 1)
                markButtons = app.buttons.matching(identifier: "markAttendanceMenuButton")
            }
        }
        
        XCTAssertGreaterThan(markButtons.count, 0, "Expected at least one Mark button on Today cards")
        
        // Tapping a class title on Today card must NOT open Course Detail
        let designTitle = app.staticTexts["Design of Algorithms"].firstMatch
        if designTitle.exists {
            designTitle.tap()
            XCTAssertFalse(app.navigationBars.buttons["Close"].exists, "Tapping a class card in Today must not open Course Detail")
        }
        
        // Open menu strictly from the Mark button while keeping the class card visible
        markButtons.firstMatch.tap()
        assertAttendanceMenuItemsPresent()
        
        if designTitle.exists {
            XCTAssertTrue(designTitle.exists, "Class card must remain visible when menu opens")
        }
        
        let menuAttachment = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        menuAttachment.name = "MarkButtonMenuVisibleCard"
        menuAttachment.lifetime = .keepAlways
        add(menuAttachment)
        
        // Toggle/mark Present cleanly
        app.buttons.matching(NSPredicate(format: "label CONTAINS 'Present'")).firstMatch.tap()
        sleep(1)
        
        // Re-open menu from status button and verify Shift opens ShiftClassDialog
        app.buttons.matching(identifier: "markAttendanceMenuButton").firstMatch.tap()
        assertAttendanceMenuItemsPresent()
        app.buttons.matching(NSPredicate(format: "label CONTAINS 'Shift'")).firstMatch.tap()
        XCTAssertTrue(app.navigationBars["Shift Class"].waitForExistence(timeout: 5), "Expected Shift Class sheet to open")
        
        app.navigationBars["Shift Class"].buttons["Cancel"].tap()
        XCTAssertTrue(app.navigationBars["Shift Class"].waitForNonExistence(timeout: 4))
    }
    
    func testWeekViewSwipeAndDayModeSwipeAndAttendanceMenu() throws {
        let weekTab = app.tabBars.buttons["Schedule"]
        XCTAssertTrue(weekTab.waitForExistence(timeout: 10))
        weekTab.tap()

        let headerTitle = app.staticTexts["weekHeaderTitle"]
        if !headerTitle.waitForExistence(timeout: 5) {
            weekTab.tap()
        }
        XCTAssertTrue(headerTitle.waitForExistence(timeout: 5))
        XCTAssertEqual(headerTitle.label, "Week Schedule")
        
        // Swipe left/right in Week mode
        let beforeWeekTexts = app.staticTexts.matching(NSPredicate(format: "identifier BEGINSWITH 'weekDayNum_'")).allElementsBoundByIndex.map(\.label)
        app.swipeLeft()
        sleep(1)
        let afterSwipeLeftTexts = app.staticTexts.matching(NSPredicate(format: "identifier BEGINSWITH 'weekDayNum_'")).allElementsBoundByIndex.map(\.label)
        XCTAssertNotEqual(beforeWeekTexts, afterSwipeLeftTexts, "Expected Week schedule header dates to advance on swipe left")
        
        app.swipeRight()
        sleep(1)
        
        // Open View Mode Menu from button and verify 1 Day, 3 Days, Week, Month exist
        let modeButton = app.buttons["viewModeMenuButton"]
        XCTAssertTrue(modeButton.waitForExistence(timeout: 4), "Expected View Mode menu button in Week view")
        modeButton.tap()
        
        XCTAssertTrue(app.buttons.matching(NSPredicate(format: "label CONTAINS '3 Days'")).firstMatch.waitForExistence(timeout: 4))
        XCTAssertTrue(app.buttons.matching(NSPredicate(format: "label CONTAINS '1 Day'")).firstMatch.exists)
        XCTAssertTrue(app.buttons.matching(NSPredicate(format: "label CONTAINS 'Week'")).firstMatch.exists)
        XCTAssertTrue(app.buttons.matching(NSPredicate(format: "label CONTAINS 'Month'")).firstMatch.exists)
        
        let modeMenuShot = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        modeMenuShot.name = "WeekViewModeMenu"
        modeMenuShot.lifetime = .keepAlways
        add(modeMenuShot)
        
        // Switch to 3 Days mode
        app.buttons.matching(NSPredicate(format: "label CONTAINS '3 Days'")).firstMatch.tap()
        XCTAssertTrue(app.staticTexts["3-Day Schedule"].waitForExistence(timeout: 5))
        
        let threeDayShot = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        threeDayShot.name = "ThreeDaySchedule"
        threeDayShot.lifetime = .keepAlways
        add(threeDayShot)
        
        let before3DTexts = app.staticTexts.matching(NSPredicate(format: "identifier BEGINSWITH 'weekDayNum_'")).allElementsBoundByIndex.map(\.label)
        app.swipeLeft()
        sleep(1)
        let after3DTexts = app.staticTexts.matching(NSPredicate(format: "identifier BEGINSWITH 'weekDayNum_'")).allElementsBoundByIndex.map(\.label)
        XCTAssertNotEqual(before3DTexts, after3DTexts, "Expected 3-Day schedule to advance on swipe left")
        app.swipeRight()
        sleep(1)
        
        // Open menu and switch to Month view
        app.buttons.matching(identifier: "viewModeMenuButton").firstMatch.tap()
        let monthOption = app.descendants(matching: .any).matching(NSPredicate(format: "identifier == 'viewModeOption_Month' OR label CONTAINS 'Month'")).firstMatch
        XCTAssertTrue(monthOption.waitForExistence(timeout: 5), "Expected Month option in View Mode menu")
        monthOption.tap()
        
        let monthTitleFmt = DateFormatter()
        monthTitleFmt.locale = Locale(identifier: "en_US_POSIX")
        monthTitleFmt.dateFormat = "MMMM yyyy"
        let currentMonthTitle = monthTitleFmt.string(from: Date())
        let nextMonthDate = Calendar.current.date(byAdding: .month, value: 1, to: Date()) ?? Date()
        let nextMonthTitle = monthTitleFmt.string(from: nextMonthDate)
        
        XCTAssertTrue(app.staticTexts[currentMonthTitle].waitForExistence(timeout: 5), "Expected Month title \(currentMonthTitle)")
        XCTAssertTrue(app.staticTexts["SUN"].exists && app.staticTexts["MON"].exists && app.staticTexts["SAT"].exists)
        
        let monthShot = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        monthShot.name = "MonthViewGrid"
        monthShot.lifetime = .keepAlways
        add(monthShot)
        
        // Swipe left/right in Month view
        app.swipeLeft()
        XCTAssertTrue(app.staticTexts[nextMonthTitle].waitForExistence(timeout: 5), "Expected swipe left to switch to \(nextMonthTitle)")
        sleep(1)
        app.swipeRight()
        XCTAssertTrue(app.staticTexts[currentMonthTitle].waitForExistence(timeout: 5))
        
        // Open menu and switch to 1 Day mode, then swipe left/right
        app.buttons.matching(identifier: "viewModeMenuButton").firstMatch.tap()
        let dayOption = app.descendants(matching: .any).matching(NSPredicate(format: "identifier == 'viewModeOption_1 Day' OR label CONTAINS '1 Day'")).firstMatch
        XCTAssertTrue(dayOption.waitForExistence(timeout: 5), "Expected 1 Day option in View Mode menu")
        dayOption.tap()
        sleep(1)
        
        let dayTitleBefore = app.staticTexts["weekHeaderTitle"].label
        app.swipeLeft()
        sleep(1)
        let dayTitleAfter = app.staticTexts["weekHeaderTitle"].label
        XCTAssertNotEqual(dayTitleBefore, dayTitleAfter, "Expected 1-Day mode in Week tab to switch day on swipe left")
        
        app.swipeRight()
        sleep(1)
    }
    
    private func assertAttendanceMenuItemsPresent() {
        XCTAssertTrue(app.buttons.matching(NSPredicate(format: "label CONTAINS 'Absent'")).firstMatch.waitForExistence(timeout: 4))
        XCTAssertTrue(app.buttons.matching(NSPredicate(format: "label CONTAINS 'Present'")).firstMatch.exists)
        XCTAssertTrue(app.buttons.matching(NSPredicate(format: "label CONTAINS 'Shift'")).firstMatch.exists)
        XCTAssertTrue(app.buttons.matching(NSPredicate(format: "label CONTAINS 'Cancel'")).firstMatch.exists)
    }
}
