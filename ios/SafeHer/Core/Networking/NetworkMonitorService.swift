import Combine
import Foundation
import Network

@MainActor
final class NetworkMonitorService: ObservableObject {
    @Published private(set) var isConnected: Bool = true
    @Published private(set) var isSimulatedOffline: Bool = false
    @Published private(set) var connectionDescription: String = "Online"

    private var realIsConnected: Bool = true
    private var realConnectionDescription: String = "Online"
    // NWPathMonitor.cancel() is thread-safe; deinit runs exclusively after the last strong reference drops.
    nonisolated(unsafe) private let monitor: NWPathMonitor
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
                guard let self else { return }
                self.realIsConnected = online
                self.realConnectionDescription = description
                if !self.isSimulatedOffline {
                    self.isConnected = online
                    self.connectionDescription = description
                }
            }
        }
        monitor.start(queue: queue)
    }

    func setSimulatedOffline(_ simulated: Bool) {
        isSimulatedOffline = simulated
        if simulated {
            isConnected = false
            connectionDescription = "Simulated Offline (Diagnostic)"
        } else {
            isConnected = realIsConnected
            connectionDescription = realConnectionDescription
        }
    }

    deinit {
        monitor.cancel()
    }
}
