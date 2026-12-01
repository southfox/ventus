#if os(iOS)
import Foundation
import UIKit

enum DeviceIdiom {
    static let current: UIUserInterfaceIdiom = {
        if Thread.isMainThread {
            return MainActor.assumeIsolated { UIDevice.current.userInterfaceIdiom }
        }
        return DispatchQueue.main.sync { UIDevice.current.userInterfaceIdiom }
    }()

    static var isPhone: Bool { current == .phone }
    static var isPad: Bool { current == .pad }
}
#endif
