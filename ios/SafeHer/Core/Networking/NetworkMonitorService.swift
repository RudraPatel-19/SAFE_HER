import Combine
import Foundation
import Network

@MainActor
final class NetworkMonitorService: ObservableObject {
    @Published private(set) var isConnected: Bool = true
    @Published private(set) var connectionDescription: String = "Online"

    private let monitor: NWPathMonitor
    private let queue = DispatchQueue(label: "com.safeher.ios.networkmonitor")

    init() {
        self.monitor = NWPathMonitor()
        monitor.pathUpdateHandler = { [weak self] path in
            let online = path.status == .satisfied
            let description: String
            if !online {
                description = "Offline"
            } else if path.usesInterfaceType(.wifi) {
                description = "Online (Wi-Fi)"
            } else if path.usesInterfaceType(.cellular) {
                description = "Online (Cellular)"
            } else {
                description = "Online"
            }
            Task { @MainActor [weak self] in
                self?.isConnected = online
                self?.connectionDescription = description
            }
        }
        monitor.start(queue: queue)
    }

    deinit {
        monitor.cancel()
    }
}
