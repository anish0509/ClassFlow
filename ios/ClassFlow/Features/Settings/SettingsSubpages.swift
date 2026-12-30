import SwiftUI

public enum SettingsSubpage: Hashable {
    case notifications
    case appearance
    case widgets
    case licenses
    case privacy
    case about
}

// MARK: - Shared Android/iOS Settings Chrome Components

struct SettingsSectionHeader: View {
    let title: String

    init(_ title: String) {
        self.title = title
    }

    var body: some View {
        Text(title)
            .font(.headline)
            .foregroundColor(.secondary)
            .padding(.horizontal, 14)
            .padding(.bottom, 6)
    }
}

struct SettingsGroupCard<Content: View>: View {
    @Environment(\.colorScheme) private var colorScheme
    let content: () -> Content

    init(@ViewBuilder content: @escaping () -> Content) {
        self.content = content
    }

    var body: some View {
        VStack(spacing: 0) {
            content()
        }
        .background(
            RoundedRectangle(cornerRadius: 18, style: .continuous)
                .fill(CFTheme.groupedCardFill(colorScheme))
                .overlay(
                    RoundedRectangle(cornerRadius: 18, style: .continuous)
                        .strokeBorder(
                            CFTheme.cardBorder(colorScheme),
                            lineWidth: 0.75
                        )
                )
        )
        .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
    }
}

struct SettingsIconBadge: View {
    let systemImage: String
    let color: Color

    var body: some View {
        RoundedRectangle(cornerRadius: 8, style: .continuous)
            .fill(color.gradient)
            .frame(width: 32, height: 32)
            .overlay {
                Image(systemName: systemImage)
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundColor(.white)
            }
    }
}

struct SettingsDivider: View {
    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        Rectangle()
            .fill(colorScheme == .dark ? Color.white.opacity(0.08) : Color.black.opacity(0.08))
            .frame(height: 0.5)
            .padding(.leading, 56)
    }
}

struct SettingsRowContent: View {
    let icon: String
    let iconColor: Color
    let title: String
    var subtitle: String? = nil
    var statusValue: String? = nil
    var statusColor: Color = .secondary
    var isDestructive: Bool = false
    var accessoryIcon: String? = "chevron.right"

    var body: some View {
        HStack(spacing: 12) {
            SettingsIconBadge(systemImage: icon, color: iconColor)

            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.system(size: 16, weight: .medium))
                    .foregroundColor(isDestructive ? .red : .primary)
                    .lineLimit(1)

                if let subtitle, !subtitle.isEmpty {
                    Text(subtitle)
                        .font(.system(size: 12))
                        .foregroundColor(.secondary)
                        .lineLimit(1)
                }
            }

            Spacer(minLength: 8)

            if let statusValue, !statusValue.isEmpty {
                Text(statusValue)
                    .font(.system(size: 14, weight: .medium))
                    .foregroundColor(statusColor)
                    .lineLimit(1)
            }

            if let accessoryIcon {
                Image(systemName: accessoryIcon)
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundColor(.secondary.opacity(0.65))
            }
        }
        .padding(.horizontal, 14)
        .padding(.vertical, subtitle == nil ? 12 : 10)
        .contentShape(Rectangle())
    }
}

struct SettingsNavigationRow: View {
    let icon: String
    let iconColor: Color
    let title: String
    var subtitle: String? = nil
    var statusValue: String? = nil
    var statusColor: Color = .secondary
    var isDestructive: Bool = false
    var showChevron: Bool = true
    var accessibilityId: String? = nil
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            SettingsRowContent(
                icon: icon,
                iconColor: iconColor,
                title: title,
                subtitle: subtitle,
                statusValue: statusValue,
                statusColor: statusColor,
                isDestructive: isDestructive,
                accessoryIcon: showChevron ? "chevron.right" : nil
            )
        }
        .buttonStyle(.plain)
        .optionalAccessibilityIdentifier(accessibilityId)
    }
}
