#if canImport(ActivityKit) && !os(macOS)
import ActivityKit
import Foundation

public struct ClassFlowLiveActivityAttributes: ActivityAttributes {
    public struct ContentState: Codable, Hashable, Sendable {
        public var courseCode: String
        public var courseTitle: String
        public var room: String
        public var colorHex: String
        public var startDate: Date
        public var endDate: Date
        public var nextCourseCode: String?
        public var nextRoom: String?
        public var nextStartTime: String?
        public var attendanceStatus: String?

        public init(
            courseCode: String,
            courseTitle: String,
            room: String,
            colorHex: String,
            startDate: Date,
            endDate: Date,
            nextCourseCode: String? = nil,
            nextRoom: String? = nil,
            nextStartTime: String? = nil,
            attendanceStatus: String? = nil
        ) {
            self.courseCode = courseCode
            self.courseTitle = courseTitle
            self.room = room
            self.colorHex = colorHex
            self.startDate = startDate
            self.endDate = endDate
            self.nextCourseCode = nextCourseCode
            self.nextRoom = nextRoom
            self.nextStartTime = nextStartTime
            self.attendanceStatus = attendanceStatus
        }
    }

    public var classId: String
    public var courseId: String

    public init(classId: String, courseId: String) {
        self.classId = classId
        self.courseId = courseId
    }
}
#endif
