import SwiftUI

/// Crystalline State property wrapper that transparently wraps `SwiftUI.State`
/// while maintaining full compatibility across macOS and iOS toolchains.
@propertyWrapper
public struct CFState<Value>: DynamicProperty {
    private var state: SwiftUI.State<Value>
    
    public init(wrappedValue: Value) {
        self.state = SwiftUI.State(wrappedValue: wrappedValue)
    }
    
    public init(initialValue: Value) {
        self.state = SwiftUI.State(initialValue: initialValue)
    }
    
    public var wrappedValue: Value {
        get { state.wrappedValue }
        nonmutating set { state.wrappedValue = newValue }
    }
    
    public var projectedValue: Binding<Value> {
        state.projectedValue
    }
}
