import SwiftUI

public struct ShiftTarget: Identifiable, Equatable {
    public let session: ClassSession
    public let originalDate: Date
    public let existingShift: Attendance?
    
    public var id: String {
        "\(session.id)_\(ClassSession.dateString(for: originalDate))"
    }
    
    public init(session: ClassSession, originalDate: Date, existingShift: Attendance? = nil) {
        self.session = session
        self.originalDate = originalDate
        self.existingShift = existingShift
    }
}

public struct ShiftClassDialog: View {
    public let target: ShiftTarget
    @ObservedObject public var store = TimetableStore.shared
    @Environment(\.dismiss) private var dismiss
    
    @State private var newDate: Date
    @State private var startTimeDate: Date
    @State private var endTimeDate: Date
    @State private var room: String
    
    public init(target: ShiftTarget) {
        self.target = target
        let initialDate: Date = {
            if let shiftDateStr = target.existingShift?.shiftedToDate,
               let parsed = ClassSession.parseDate(shiftDateStr) {
                return parsed
            }
            return target.originalDate
        }()
        let startStr = target.existingShift?.shiftedStartTime ?? target.session.startTime
        let endStr = target.existingShift?.shiftedEndTime ?? target.session.endTime
        let defaultRoom = target.existingShift?.shiftedRoom ?? target.session.room ?? ""
        
        _newDate = State(initialValue: initialDate)
        _startTimeDate = State(initialValue: Self.date(fromTime: startStr, on: initialDate))
        _endTimeDate = State(initialValue: Self.date(fromTime: endStr, on: initialDate))
        _room = State(initialValue: defaultRoom)
    }
    
    private var course: Course? {
        store.course(for: target.session.courseId)
    }
    
    private var formattedStartTime: String {
        Self.timeString(from: startTimeDate)
    }
    
    private var formattedEndTime: String {
        Self.timeString(from: endTimeDate)
    }
    
    private var hasValidTimeRange: Bool {
        let sMins = Self.minutes(from: startTimeDate)
        let eMins = Self.minutes(from: endTimeDate)
        return eMins > sMins
    }
    
    private var clashingSession: ClassSession? {
        store.checkDateClash(
            date: newDate,
            startTime: formattedStartTime,
            endTime: formattedEndTime,
            excludeClassId: target.session.id
        )
    }
    
    public var body: some View {
        NavigationStack {
            Form {
                Section("Class to Reschedule") {
                    HStack(spacing: 12) {
                        RoundedRectangle(cornerRadius: 4, style: .continuous)
                            .fill(course?.color ?? .purple)
                            .frame(width: 6, height: 38)
                        
                        VStack(alignment: .leading, spacing: 3) {
                            Text(course?.name ?? "Class Session")
                                .font(.system(size: 16, weight: .bold))
                                .foregroundColor(.primary)
                            
                            Text("\(course?.shortName ?? "") • \(target.session.startTime) – \(target.session.endTime)")
                                .font(.system(size: 12, weight: .medium))
                                .foregroundColor(.secondary)
                        }
                    }
                    .padding(.vertical, 4)
                }
                
                Section("New Schedule & Venue") {
                    DatePicker("New Date", selection: $newDate, displayedComponents: .date)
                    
                    DatePicker("Start Time", selection: $startTimeDate, displayedComponents: .hourAndMinute)
                    
                    DatePicker("End Time", selection: $endTimeDate, displayedComponents: .hourAndMinute)
                    
                    TextField(
                        (course?.room.isEmpty == false) ? "Room (Default: \(course?.room ?? ""))" : "Venue / Room (e.g., LH-101)",
                        text: $room
                    )
                    
                    if !store.recentRooms.isEmpty {
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 8) {
                                ForEach(store.recentRooms, id: \.self) { recent in
                                    Button(recent) {
                                        ThemeManager.shared.triggerHaptic()
                                        room = recent
                                    }
                                    .font(.system(size: 11, weight: .semibold))
                                    .padding(.horizontal, 10)
                                    .padding(.vertical, 5)
                                    .background(Capsule().fill(Color.purple.opacity(0.16)))
                                    .foregroundColor(.purple)
                                    .buttonStyle(PlainButtonStyle())
                                }
                            }
                        }
                    }
                }
                
                if !hasValidTimeRange {
                    Section {
                        Label("End time must be after start time.", systemImage: "exclamationmark.triangle.fill")
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundColor(.red)
                    }
                } else if let clash = clashingSession {
                    let clashCourse = store.course(for: clash.courseId)
                    Section {
                        Label(
                            "Overlaps with \(clashCourse?.shortName ?? "existing class") (\(clash.startTime)–\(clash.endTime)) on this date.",
                            systemImage: "exclamationmark.triangle.fill"
                        )
                        .font(.system(size: 13, weight: .medium))
                        .foregroundColor(.orange)
                    }
                }
                
                if target.existingShift != nil {
                    Section {
                        Button(role: .destructive) {
                            ThemeManager.shared.triggerHaptic()
                            store.restoreShift(
                                classId: target.session.id,
                                courseId: target.session.courseId,
                                onDate: target.originalDate
                            )
                            dismiss()
                        } label: {
                            Label("Restore Original Slot", systemImage: "arrow.uturn.backward.circle")
                                .font(.system(size: 15, weight: .semibold))
                        }
                    }
                }
            }
            .navigationTitle("Shift Class")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel", systemImage: "xmark") { dismiss() }
                        .labelStyle(.iconOnly)
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Confirm") {
                        ThemeManager.shared.triggerHaptic()
                        store.shiftClassSession(
                            session: target.session,
                            originalDate: target.originalDate,
                            newDate: newDate,
                            startTime: formattedStartTime,
                            endTime: formattedEndTime,
                            room: room.isEmpty ? (course?.room ?? "") : room
                        )
                        dismiss()
                    }
                    .disabled(!hasValidTimeRange)
                    .fontWeight(.semibold)
                }
            }
        }
    }
    
    private static func date(fromTime value: String, on day: Date) -> Date {
        let cal = Calendar.current
        var comps = cal.dateComponents([.year, .month, .day], from: day)
        let parts = value.trimmingCharacters(in: .whitespacesAndNewlines).split(separator: ":").compactMap { Int($0) }
        comps.hour = parts.first ?? 9
        comps.minute = parts.count > 1 ? parts[1] : 0
        return cal.date(from: comps) ?? day
    }
    
    private static func timeString(from date: Date) -> String {
        let cal = Calendar.current
        let hour = cal.component(.hour, from: date)
        let minute = cal.component(.minute, from: date)
        return String(format: "%02d:%02d", hour, minute)
    }
    
    private static func minutes(from date: Date) -> Int {
        let cal = Calendar.current
        return cal.component(.hour, from: date) * 60 + cal.component(.minute, from: date)
    }
}
