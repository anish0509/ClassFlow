import SwiftUI

/// Shared Apple Liquid Glass menu content for marking or rescheduling a class session.
/// Presents Present, Absent, Shift, and Cancel in a consistent order across Today & Week views.
public struct AttendanceActionMenuContent: View {
    public var headerTitle: String?
    public var currentStatus: AttendanceStatus?
    public var isShifted: Bool
    public var isHoliday: Bool
    public var onSelectStatus: ((AttendanceStatus) -> Void)?
    public var onShift: (() -> Void)?
    public var onRestoreShift: (() -> Void)?
    public var onClearAttendance: (() -> Void)?
    public var onSelectCourse: (() -> Void)?
    
    public init(
        headerTitle: String? = nil,
        currentStatus: AttendanceStatus? = nil,
        isShifted: Bool = false,
        isHoliday: Bool = false,
        onSelectStatus: ((AttendanceStatus) -> Void)? = nil,
        onShift: (() -> Void)? = nil,
        onRestoreShift: (() -> Void)? = nil,
        onClearAttendance: (() -> Void)? = nil,
        onSelectCourse: (() -> Void)? = nil
    ) {
        self.headerTitle = headerTitle
        self.currentStatus = currentStatus
        self.isShifted = isShifted
        self.isHoliday = isHoliday
        self.onSelectStatus = onSelectStatus
        self.onShift = onShift
        self.onRestoreShift = onRestoreShift
        self.onClearAttendance = onClearAttendance
        self.onSelectCourse = onSelectCourse
    }
    
    public var body: some View {
        if let headerTitle, !headerTitle.isEmpty {
            Text(headerTitle)
        }
        
        if isHoliday {
            Button {} label: {
                Label("Holiday — Classes Suspended", systemImage: "sun.max.fill")
            }
            .disabled(true)
        } else {
            if let onSelectStatus {
                Toggle(isOn: Binding(
                    get: { currentStatus == .present },
                    set: { isOn in
                        ThemeManager.shared.triggerHaptic()
                        if isOn {
                            onSelectStatus(.present)
                        } else {
                            onClearAttendance?()
                        }
                    }
                )) {
                    Label("Present", systemImage: "checkmark.circle.fill")
                }
                
                Toggle(isOn: Binding(
                    get: { currentStatus == .absent },
                    set: { isOn in
                        ThemeManager.shared.triggerHaptic()
                        if isOn {
                            onSelectStatus(.absent)
                        } else {
                            onClearAttendance?()
                        }
                    }
                )) {
                    Label("Absent", systemImage: "xmark.circle.fill")
                }
            }
            
            if let onShift {
                Toggle(isOn: Binding(
                    get: { isShifted },
                    set: { _ in
                        ThemeManager.shared.triggerHaptic()
                        onShift()
                    }
                )) {
                    Label(isShifted ? "Shift (Reschedule)" : "Shift", systemImage: "calendar.badge.clock")
                }
            }
            
            if let onSelectStatus {
                Toggle(isOn: Binding(
                    get: { currentStatus == .cancelled },
                    set: { isOn in
                        ThemeManager.shared.triggerHaptic()
                        if isOn {
                            onSelectStatus(.cancelled)
                        } else {
                            onClearAttendance?()
                        }
                    }
                )) {
                    Label("Cancel", systemImage: "slash.circle.fill")
                }
            }
            
            if isShifted || currentStatus != nil || onSelectCourse != nil {
                Divider()
            }
            
            if isShifted, let onRestoreShift {
                Button {
                    ThemeManager.shared.triggerHaptic()
                    onRestoreShift()
                } label: {
                    Label("Restore Original Slot", systemImage: "arrow.uturn.backward.circle")
                }
            } else if currentStatus != nil, let onClearAttendance {
                Button(role: .destructive) {
                    ThemeManager.shared.triggerHaptic()
                    onClearAttendance()
                } label: {
                    Label("Reset Attendance", systemImage: "arrow.uturn.backward")
                }
            }
        }
        
        if let onSelectCourse {
            if isHoliday {
                Divider()
            }
            Button {
                ThemeManager.shared.triggerHaptic()
                onSelectCourse()
            } label: {
                Label("Course Details", systemImage: "info.circle")
            }
        }
    }
}

/// Visual status capsule for marking attendance (`Present`, `Absent`, `Shift`, `Cancel`).
public struct AttendanceStatusPill: View {
    public var currentStatus: AttendanceStatus?
    public var isShifted: Bool
    public var isHoliday: Bool
    public var unmarkedTitle: String
    
    public init(
        currentStatus: AttendanceStatus? = nil,
        isShifted: Bool = false,
        isHoliday: Bool = false,
        unmarkedTitle: String = "Mark"
    ) {
        self.currentStatus = currentStatus
        self.isShifted = isShifted
        self.isHoliday = isHoliday
        self.unmarkedTitle = unmarkedTitle
    }
    
    private var tintColor: Color {
        if isHoliday { return .green }
        if let currentStatus {
            switch currentStatus {
            case .present: return Color(red: 0.19, green: 0.82, blue: 0.35)
            case .absent: return Color(red: 1.0, green: 0.27, blue: 0.23)
            case .shifted: return Color(red: 0.75, green: 0.35, blue: 0.95)
            case .cancelled: return .orange
            case .holiday: return .green
            }
        }
        if isShifted { return Color(red: 0.75, green: 0.35, blue: 0.95) }
        return Color(red: 0.04, green: 0.52, blue: 1.0)
    }
    
    private var iconName: String {
        if isHoliday { return "sun.max.fill" }
        if let currentStatus {
            switch currentStatus {
            case .present: return "checkmark.circle.fill"
            case .absent: return "xmark.circle.fill"
            case .shifted: return "calendar.badge.clock"
            case .cancelled: return "slash.circle.fill"
            case .holiday: return "sun.max.fill"
            }
        }
        if isShifted { return "calendar.badge.clock" }
        return "checkmark.circle"
    }
    
    private var displayTitle: String {
        if isHoliday { return "Holiday" }
        if let currentStatus {
            switch currentStatus {
            case .cancelled: return "Cancelled"
            default: return currentStatus.title
            }
        }
        if isShifted { return "Shifted" }
        return unmarkedTitle
    }
    
    public var body: some View {
        HStack(spacing: 4) {
            Image(systemName: iconName)
                .font(.system(size: 11.5, weight: .bold))
                .foregroundColor(tintColor)
            
            Text(displayTitle)
                .font(.system(size: 11.5, weight: .bold))
                .foregroundColor(currentStatus != nil || isShifted ? tintColor : .primary)
                .lineLimit(1)
            
            if !isHoliday {
                Image(systemName: "chevron.down")
                    .font(.system(size: 9, weight: .bold))
                    .foregroundColor((currentStatus != nil || isShifted ? tintColor : .secondary).opacity(0.85))
            }
        }
        .padding(.horizontal, 9)
        .padding(.vertical, 4)
        .background(
            Capsule(style: .continuous)
                .fill(tintColor.opacity(currentStatus != nil || isShifted ? 0.16 : 0.12))
                .overlay(
                    Capsule(style: .continuous)
                        .strokeBorder(tintColor.opacity(0.32), lineWidth: 0.75)
                )
        )
        .contentShape(Capsule())
    }
}

/// Tactile Liquid Glass menu trigger pill for marking attendance (`Present`, `Absent`, `Shift`, `Cancel`).
public struct AttendanceStatusMenuButton: View {
    public var currentStatus: AttendanceStatus?
    public var isShifted: Bool
    public var isHoliday: Bool
    public var headerTitle: String?
    public var unmarkedTitle: String
    public var onSelectStatus: ((AttendanceStatus) -> Void)?
    public var onShift: (() -> Void)?
    public var onRestoreShift: (() -> Void)?
    public var onClearAttendance: (() -> Void)?
    public var onSelectCourse: (() -> Void)?
    
    public init(
        currentStatus: AttendanceStatus? = nil,
        isShifted: Bool = false,
        isHoliday: Bool = false,
        headerTitle: String? = nil,
        unmarkedTitle: String = "Mark",
        onSelectStatus: ((AttendanceStatus) -> Void)? = nil,
        onShift: (() -> Void)? = nil,
        onRestoreShift: (() -> Void)? = nil,
        onClearAttendance: (() -> Void)? = nil,
        onSelectCourse: (() -> Void)? = nil
    ) {
        self.currentStatus = currentStatus
        self.isShifted = isShifted
        self.isHoliday = isHoliday
        self.headerTitle = headerTitle
        self.unmarkedTitle = unmarkedTitle
        self.onSelectStatus = onSelectStatus
        self.onShift = onShift
        self.onRestoreShift = onRestoreShift
        self.onClearAttendance = onClearAttendance
        self.onSelectCourse = onSelectCourse
    }
    
    public var body: some View {
        Menu {
            AttendanceActionMenuContent(
                headerTitle: headerTitle,
                currentStatus: currentStatus,
                isShifted: isShifted,
                isHoliday: isHoliday,
                onSelectStatus: onSelectStatus,
                onShift: onShift,
                onRestoreShift: onRestoreShift,
                onClearAttendance: onClearAttendance,
                onSelectCourse: onSelectCourse
            )
        } label: {
            AttendanceStatusPill(
                currentStatus: currentStatus,
                isShifted: isShifted,
                isHoliday: isHoliday,
                unmarkedTitle: unmarkedTitle
            )
        }
        .accessibilityIdentifier("markAttendanceMenuButton")
        .suppressFocusRing()
    }
}
