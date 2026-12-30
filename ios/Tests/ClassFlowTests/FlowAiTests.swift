import XCTest
@testable import ClassFlow

@MainActor
final class FlowAiTests: XCTestCase {
    private func makeViewWithInMemoryStore() throws -> (FlowAiView, TimetableStore) {
        let db = try TimetableDatabase(inMemory: true)
        let store = TimetableStore(database: db)
        let sem5 = SemesterItem(
            id: "sem-5",
            name: "Semester 5",
            startDate: "2026-08-01",
            endDate: "2026-12-20",
            isActive: true
        )
        store.addSemester(sem5)
        store.addCourse(
            Course(
                id: "c-cs305",
                name: "Artificial Intelligence",
                shortName: "CS-305",
                professor: "Varun Dutt",
                credits: 4,
                room: "A13-1A",
                colorHex: "#00BCD4",
                semesterId: sem5.id
            )
        )
        return (FlowAiView(store: store), store)
    }

    func testSanitizeContextTextStripsControlsAndTruncates() {
        let raw = "CS-305\n\tArtificial\rIntelligence\u{0007} " + String(repeating: "x", count: 250)
        let sanitized = FlowAiView.sanitizeContextText(raw)
        XCTAssertFalse(sanitized.contains("\n"))
        XCTAssertFalse(sanitized.contains("\r"))
        XCTAssertFalse(sanitized.contains("\t"))
        XCTAssertFalse(sanitized.contains("\u{0007}"))
        XCTAssertLessThanOrEqual(sanitized.count, 180)
    }

    func testOfflineShorthandAndSemesterNameExtraction() throws {
        let (view, _) = try makeViewWithInMemoryStore()
        XCTAssertEqual(view.normalizeOfflineShorthand("show tt for tmrw"), "show timetable for tomorrow")
        XCTAssertEqual(view.normalizeOfflineShorthand("check cs-305 attendence"), "check cs-305 attendance")
        XCTAssertEqual(view.normalizeOfflineShorthand("start 8th sem"), "start semester 8")
        XCTAssertEqual(view.extractOfflineSemesterName(from: "create new sem 7"), "Semester 7")
        XCTAssertEqual(view.extractOfflineSemesterName(from: "start 8th sem"), "Semester 8")
        XCTAssertEqual(view.extractOfflineSemesterName(from: "switch to fall 2027"), "Fall 2027")
    }

    func testSemesterToolsCreateListSwitchAndBatchImport() throws {
        let (view, store) = try makeViewWithInMemoryStore()
        XCTAssertEqual(store.semesters.count, 1)

        let listRes = view.executeTool(name: "listSemesters", args: [:])
        XCTAssertEqual(listRes.json["ok"] as? Bool, true)
        XCTAssertEqual((listRes.json["semesters"] as? [[String: Any]])?.count, 1)

        let createRes = view.executeTool(
            name: "createSemester",
            args: ["name": "Semester 7", "makeActive": true]
        )
        XCTAssertEqual(createRes.json["ok"] as? Bool, true)
        XCTAssertEqual(createRes.json["created"] as? Bool, true)
        XCTAssertEqual(store.activeSemester()?.name, "Semester 7")
        XCTAssertNotNil(view.resolveSemester(matching: "sem 7"))
        XCTAssertNotNil(view.resolveSemester(matching: "5th sem"))

        let switchBack = view.executeTool(name: "switchSemester", args: ["name": "sem 5"])
        XCTAssertEqual(switchBack.json["ok"] as? Bool, true)
        XCTAssertEqual(store.activeSemester()?.name, "Semester 5")

        let entriesJson = """
        [{"courseName":"Algorithms","shortName":"CS-701","dayOfWeek":"monday","startTime":"09:00","endTime":"10:00","room":"A13-1A"}]
        """
        let importRes = view.executeTool(
            name: "batchImportTimetable",
            args: [
                "targetSemesterName": "Semester 8",
                "createSemesterIfMissing": true,
                "activateSemester": true,
                "entriesJson": entriesJson
            ]
        )
        XCTAssertEqual(importRes.json["ok"] as? Bool, true)
        XCTAssertEqual(store.activeSemester()?.name, "Semester 8")
        XCTAssertEqual(store.classes.count, 1)
    }

    func testGeminiFunctionDeclarationsIncludeSemesterAndBatchParams() throws {
        let (view, _) = try makeViewWithInMemoryStore()
        let decls = view.geminiFunctionDeclarations()
        let names = Set(decls.compactMap { $0["name"] as? String })
        XCTAssertTrue(names.contains("listSemesters"))
        XCTAssertTrue(names.contains("createSemester"))
        XCTAssertTrue(names.contains("switchSemester"))
        XCTAssertTrue(names.contains("deleteSemester"))
        XCTAssertTrue(names.contains("batchImportTimetable"))

        let batch = try XCTUnwrap(decls.first { ($0["name"] as? String) == "batchImportTimetable" })
        let params = try XCTUnwrap(batch["parameters"] as? [String: Any])
        let props = try XCTUnwrap(params["properties"] as? [String: Any])
        XCTAssertNotNil(props["targetSemesterName"])
        XCTAssertNotNil(props["createSemesterIfMissing"])
        XCTAssertNotNil(props["activateSemester"])
    }

    func testOfflineAssistantParsesSemesterAndMarkdownBlocks() throws {
        let (view, store) = try makeViewWithInMemoryStore()
        let listReply = view.processLocally(for: "show my sems")
        XCTAssertTrue(listReply.reply.contains("Semester 5"))

        let createReply = view.processLocally(for: "create new sem 6")
        XCTAssertTrue(createReply.reply.contains("Semester 6"))
        XCTAssertEqual(store.activeSemester()?.name, "Semester 6")

        let blocks = view.parseMarkdownBlocks("Intro\n---\n---\n```swift\nlet x = 1\n```\nDone")
        XCTAssertEqual(blocks, [
            .text("Intro"),
            .divider,
            .code("let x = 1"),
            .text("Done")
        ])
    }
}
