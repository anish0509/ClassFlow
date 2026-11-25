import SwiftUI

#if canImport(UIKit)
import UIKit
#endif

// MARK: - Native Apple Liquid Glass SDK Convenience Extensions

public extension Glass {
    /// Convenience alias mapping thick to regular native glass
    static var thick: Glass { .regular }
}
