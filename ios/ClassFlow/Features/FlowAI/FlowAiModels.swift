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


struct FlowAiAttachment: Equatable {
    let fileName: String
    let mimeType: String
    let imageDataList: [Data]
    let extractedText: String?
    let previewSummary: String
}

struct FlowAiScheduleCardItem: Codable, Equatable, Identifiable {
    var id: String { "\(classId)-\(dateStr)" }
    let classId: String
    let courseId: String
    let courseName: String
    let shortName: String
    let colorHex: String
    let startTime: String
    let endTime: String
    let room: String
    let dateStr: String
    var status: String?
}

struct FlowAiTaskCardItem: Codable, Equatable, Identifiable {
    let id: String
    let title: String
    let dueDate: String?
    let priority: String
    let courseName: String?
}

struct FlowAiReadinessCardItem: Codable, Equatable, Identifiable {
    var id: String { courseName }
    let courseName: String
    let colorHex: String
    let examTitle: String?
    let daysUntil: Int?
    let completedTopics: Int
    let totalTopics: Int
    let scheduledRevisions: Int
    let readinessScore: Int
    let statusLabel: String
}

struct FlowAiDayLoad: Codable, Equatable, Identifiable {
    var id: String { dayName }
    let dayName: String
    let classCount: Int
    let totalMinutes: Int
}

struct FlowAiExamCardItem: Codable, Equatable, Identifiable {
    let id: String
    let title: String
    let examType: String
    let examDate: String
    let examTime: String
    let location: String?
    let courseName: String?
    var isCompleted: Bool
}

struct FlowAiHolidayCardItem: Codable, Equatable, Identifiable {
    let id: String
    let date: String
    let reason: String
    let isAcademic: Bool
}

struct FlowAiSyllabusCardItem: Codable, Equatable, Identifiable {
    let id: String
    let unitTitle: String
    let topicTitle: String
    var isCompleted: Bool
    let estimatedMinutes: Int
}

enum FlowAiInlineCard: Codable, Equatable {
    case schedule(dateLabel: String, holidayReason: String?, items: [FlowAiScheduleCardItem])
    case tasks([FlowAiTaskCardItem])
    case exams([FlowAiExamCardItem])
    case holidays([FlowAiHolidayCardItem])
    case guidance(title: String, steps: [String], tabLabel: String?, targetTabIndex: Int?)
    case readiness([FlowAiReadinessCardItem])
    case weeklyAudit(totalHours: Double, peakDay: String?, clashes: [String], bestGap: String?, days: [FlowAiDayLoad])
    case syllabus(courseName: String, completedCount: Int, totalCount: Int, topics: [FlowAiSyllabusCardItem])
}

enum FlowAiUndoAction {
    case deletedClasses([ClassSession], String)
    case cancelledSession(ClassSession, date: String, previousStatus: AttendanceStatus?)
    case addedClass(ClassSession, String)
    case batchAddedClasses([ClassSession], String, createdCourses: [Course], createdSemester: SemesterItem?, previousActiveId: String?)
    case createdSemester(SemesterItem, previousActiveId: String?)
    case switchedSemester(previousActiveId: String, previousName: String, newName: String)
    case rescheduledClass(original: ClassSession, description: String)
    case swappedClasses(first: ClassSession, second: ClassSession, description: String)
    case addedHolidays([HolidayItem], description: String)
    case removedHolidays([HolidayItem], description: String)
    case addedTask(TaskItem)
    case completedTask(TaskItem)
    case deletedTask(TaskItem)
    case updatedCourse(Course)
    case updatedExam(ExamItem)
    case deletedExam(ExamItem)
}

struct FlowAiChatMessage: Identifiable, Codable, Equatable {
    var id: UUID = UUID()
    let isUser: Bool
    let text: String
    var actionBadge: String? = nil
    var suggestions: [String] = []
    var canUndo: Bool = false
    var retryQuery: String? = nil
    var inlineCard: FlowAiInlineCard? = nil
}

