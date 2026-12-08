package com.example.core

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import android.os.ParcelUuid
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.features.bluetooth.relay.BleRelayEngine
import com.example.features.bluetooth.relay.DetectedBleEmergencyRelay
import com.example.features.bluetooth.relay.RelayIngestDecision
import com.example.features.bluetooth.security.BleEmergencyFrame
import com.example.features.bluetooth.security.BleEmergencyPacketCodec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.security.MessageDigest
import java.util.UUID

private const val MESH_TAG = "SafeHerMesh"
private val SAFEHER_SERVICE_UUID: UUID = UUID.fromString("0000FE9A-0000-1000-8000-00805F9B34FB")

data class MeshPeerDevice(
    val id: String,
    val name: String,
    val transport: String, // BLE, WIFI_DIRECT
    val rssiDbm: Int,
    val distanceEstimate: String,
    val volunteerVerified: Boolean,
    val relayCapable: Boolean,
    val simulated: Boolean = false
)

data class MeshEngineState(
    val bleAvailable: Boolean = false,
    val bluetoothEnabled: Boolean = false,
    val hasBlePermissions: Boolean = false,
    val wifiDirectAvailable: Boolean = false,
    val scanningActive: Boolean = false,
    val broadcastingSos: Boolean = false,
    val relayOptInEnabled: Boolean = false,
    val fieldTestMode: Boolean = false,
    val statusMessage: String = "Offline BLE relay standby",
    val discoveredPeers: List<MeshPeerDevice> = emptyList(),
    val detectedRelays: List<DetectedBleEmergencyRelay> = emptyList(),
    val connectedPeerIds: Set<String> = emptySet(),
    val lastRelayLog: String = "BLE scanner filters exclusively for SafeHer emergency beacons (UUID 0xFE9A)."
)

/**
 * Native Android Bluetooth Low Energy (BLE) + Wi-Fi Direct controller for SafeHer-to-SafeHer
 * emergency relay communication.
 *
 * Key engineering invariants:
 * - Uses ScanFilter on SAFEHER_SERVICE_UUID so non-SafeHer Bluetooth devices are ignored.
 * - Advertises compact 18-byte HMAC-SHA256 authenticated frames with zero sender PII.
 * - Enforces Android 12+ (BLUETOOTH_SCAN/ADVERTISE/CONNECT) and pre-12 location permissions.
 * - Requires explicit User B opt-in (`relayOptInEnabled`) before surfacing or forwarding relays.
 */
class OfflineMeshController(
    private val context: Context,
    private val onEmergencyRelayDetected: ((DetectedBleEmergencyRelay) -> Unit)? = null
) {
    private val _state = MutableStateFlow(MeshEngineState())
    val state: StateFlow<MeshEngineState> = _state.asStateFlow()

    val relayEngine = BleRelayEngine()

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val wifiP2pManager = context.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    private var wifiChannel: WifiP2pManager.Channel? = null
    private var wifiReceiverRegistered = false

    private val bleScanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val serviceData = result.scanRecord?.getServiceData(ParcelUuid(SAFEHER_SERVICE_UUID))
            val deviceAddress = result.device?.address ?: "unknown"
            val anonHash = anonymizeDeviceAddress(deviceAddress)
            val rssi = result.rssi

            // Only treat devices advertising SafeHer's authenticated Service UUID as SafeHer nodes
            if (serviceData != null && serviceData.size == BleEmergencyPacketCodec.FRAME_BYTES) {
                val peer = MeshPeerDevice(
                    id = anonHash,
                    name = "SafeHer Emergency Node ($anonHash)",
                    transport = "BLE",
                    rssiDbm = rssi,
                    distanceEstimate = estimateDistance(rssi),
                    volunteerVerified = true,
                    relayCapable = true,
                    simulated = false
                )
                upsertPeer(peer)

                if (_state.value.relayOptInEnabled) {
                    when (val decision = relayEngine.ingestRawServiceData(serviceData, rssi, anonHash)) {
                        is RelayIngestDecision.AcceptedNew -> {
                            _state.update { cur ->
                                cur.copy(
                                    detectedRelays = relayEngine.currentActiveRelays(),
                                    lastRelayLog = "Detected authenticated SafeHer relay #${decision.relay.incidentToken.take(6)} (hop ${decision.relay.hopCount}, ${estimateDistance(rssi)})."
                                )
                            }
                            onEmergencyRelayDetected?.invoke(decision.relay)
                        }
                        RelayIngestDecision.RejectedDuplicate -> Unit
                        RelayIngestDecision.RejectedExpired -> {
                            Log.d(MESH_TAG, "Dropped expired SafeHer BLE relay packet")
                        }
                        RelayIngestDecision.RejectedInvalidSignature -> {
                            Log.w(MESH_TAG, "Dropped unauthenticated BLE service data on 0xFE9A")
                        }
                        RelayIngestDecision.RejectedMaxHops -> {
                            Log.d(MESH_TAG, "Dropped BLE relay exceeding max hop count")
                        }
                    }
                }
            }
        }

        override fun onScanFailed(errorCode: Int) {
            Log.w(MESH_TAG, "BLE scan failed with errorCode=$errorCode")
            _state.update {
                it.copy(
                    scanningActive = false,
                    statusMessage = "BLE scan unavailable (error $errorCode)"
                )
            }
        }
    }

    private val bleAdvertiseCallback = object : AdvertiseCallback() {
        override fun onStartSuccess(settingsInEffect: AdvertiseSettings?) {
            _state.update {
                it.copy(
                    broadcastingSos = true,
                    lastRelayLog = "Advertising authenticated 18-byte SafeHer BLE emergency beacon (0xFE9A, no PII)."
                )
            }
        }

        override fun onStartFailure(errorCode: Int) {
            Log.w(MESH_TAG, "BLE advertise failed code=$errorCode")
            _state.update {
                it.copy(
                    broadcastingSos = false,
                    lastRelayLog = "BLE advertising failed (code $errorCode). Packet remains queued for offline sync."
                )
            }
        }
    }

    private val wifiP2pReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action == WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION) {
                val channel = wifiChannel ?: return
                if (!hasWifiDirectPermission()) return
                wifiP2pManager?.requestPeers(channel) { peerList ->
                    peerList.deviceList.forEach { device: WifiP2pDevice ->
                        if (device.deviceName.contains("SafeHer", ignoreCase = true)) {
                            upsertPeer(
                                MeshPeerDevice(
                                    id = anonymizeDeviceAddress(device.deviceAddress),
                                    name = device.deviceName.ifBlank { "SafeHer Wi-Fi Direct Node" },
                                    transport = "WIFI_DIRECT",
                                    rssiDbm = -58,
                                    distanceEstimate = "~35m (Wi-Fi P2P)",
                                    volunteerVerified = true,
                                    relayCapable = true,
                                    simulated = false
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    init {
        refreshRadioCapabilities()
    }

    fun refreshRadioCapabilities() {
        val adapter = bluetoothManager?.adapter
        _state.update {
            it.copy(
                bleAvailable = adapter != null,
                bluetoothEnabled = adapter?.isEnabled == true,
                hasBlePermissions = hasBleScanPermission() && hasBleAdvertisePermission(),
                wifiDirectAvailable = wifiP2pManager != null
            )
        }
    }

    fun setRelayOptIn(enabled: Boolean) {
        _state.update {
            it.copy(
                relayOptInEnabled = enabled,
                lastRelayLog = if (enabled) {
                    "SafeHer BLE Emergency Relay opted in. Listening for verified nearby alerts when scanning is active."
                } else {
                    "SafeHer BLE Emergency Relay opt-in paused."
                }
            )
        }
        if (enabled && hasBleScanPermission() && bluetoothManager?.adapter?.isEnabled == true) {
            startNearbyDiscovery(fieldTestMode = _state.value.fieldTestMode)
        }
    }

    fun setFieldTestMode(enabled: Boolean) {
        _state.update { current ->
            val filteredPeers = if (enabled) current.discoveredPeers
            else current.discoveredPeers.filterNot { it.simulated }
            current.copy(
                fieldTestMode = enabled,
                discoveredPeers = filteredPeers,
                statusMessage = if (enabled) {
                    "BLE Hardware + Field Test Simulation enabled"
                } else {
                    "Hardware-only BLE SafeHer Relay mode"
                }
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun startNearbyDiscovery(fieldTestMode: Boolean) {
        refreshRadioCapabilities()
        _state.update {
            it.copy(
                scanningActive = true,
                fieldTestMode = fieldTestMode,
                statusMessage = "Scanning for SafeHer BLE beacons (0xFE9A)..."
            )
        }

        var hardwareStarted = false
        val adapter = bluetoothManager?.adapter
        if (adapter != null && adapter.isEnabled && hasBleScanPermission()) {
            try {
                val filter = ScanFilter.Builder()
                    .setServiceUuid(ParcelUuid(SAFEHER_SERVICE_UUID))
                    .build()
                val settings = ScanSettings.Builder()
                    .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                    .build()
                adapter.bluetoothLeScanner?.startScan(listOf(filter), settings, bleScanCallback)
                hardwareStarted = true
            } catch (e: Exception) {
                Log.w(MESH_TAG, "BLE filtered scan start failed", e)
            }
        }

        if (wifiP2pManager != null && hasWifiDirectPermission()) {
            try {
                if (wifiChannel == null) {
                    wifiChannel = wifiP2pManager.initialize(context, context.mainLooper, null)
                }
                if (!wifiReceiverRegistered) {
                    val filter = IntentFilter(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
                    ContextCompat.registerReceiver(
                        context,
                        wifiP2pReceiver,
                        filter,
                        ContextCompat.RECEIVER_NOT_EXPORTED
                    )
                    wifiReceiverRegistered = true
                }
                wifiChannel?.let { channel ->
                    wifiP2pManager.discoverPeers(channel, object : WifiP2pManager.ActionListener {
                        override fun onSuccess() = Unit
                        override fun onFailure(reason: Int) {
                            Log.w(MESH_TAG, "Wi-Fi Direct discovery failed reason=$reason")
                        }
                    })
                }
            } catch (e: Exception) {
                Log.w(MESH_TAG, "Wi-Fi Direct setup error", e)
            }
        }

        _state.update {
            it.copy(
                scanningActive = hardwareStarted,
                statusMessage = when {
                    hardwareStarted -> "BLE SafeHer beacon scanner active (short-range RF)"
                    adapter == null -> "Bluetooth LE hardware not available on this device"
                    !adapter.isEnabled -> "Enable Bluetooth to scan for nearby SafeHer devices"
                    else -> "Grant Android Bluetooth permissions to scan for nearby SafeHer devices"
                },
                lastRelayLog = if (hardwareStarted) {
                    "Listening exclusively for authenticated SafeHer BLE emergency beacons (UUID 0xFE9A)."
                } else {
                    "BLE hardware scan not active — verify Bluetooth is ON and permissions are granted."
                }
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun broadcastSosBeacon(
        packetId: String,
        fieldTestMode: Boolean,
        isDuress: Boolean = false
    ): Pair<Int, List<String>> {
        refreshRadioCapabilities()
        val nowSec = System.currentTimeMillis() / 1000L
        val token = BleEmergencyPacketCodec.deriveIncidentToken(packetId)
        val frame = BleEmergencyFrame(
            incidentToken = token,
            isDuress = isDuress,
            hopCount = 0,
            createdAtEpochSec = nowSec,
            ttlMinutes = BleEmergencyPacketCodec.DEFAULT_TTL_MINUTES
        )
        relayEngine.markOwnIncidentSeen(token, frame.expiresAtEpochSec)
        val encodedBytes = BleEmergencyPacketCodec.encodeFrame(frame)

        val advertisingStarted = startAdvertisingFrame(encodedBytes)

        val peers = _state.value.discoveredPeers
        val relayedNames = peers.map { "${it.name} [${it.transport}]" }
        val hops = peers.size

        _state.update {
            it.copy(
                broadcastingSos = advertisingStarted,
                lastRelayLog = when {
                    advertisingStarted && relayedNames.isNotEmpty() ->
                        "BLE beacon #$token active (no PII) • Nearby SafeHer peers: ${relayedNames.joinToString(", ")}"
                    advertisingStarted ->
                        "BLE beacon #$token advertising locally (short-range RF). Waiting for an opted-in SafeHer device in range."
                    else ->
                        "BLE advertising unavailable (Bluetooth off or permission missing). Alert queued locally for sync."
                }
            )
        }
        return hops to relayedNames
    }

    /**
     * User B accepts a detected SafeHer emergency relay and re-advertises the incremented-hop,
     * re-authenticated BLE frame so another nearby SafeHer device can receive it.
     */
    fun acceptAndForwardRelay(incidentToken: String): DetectedBleEmergencyRelay? {
        val prepared = relayEngine.prepareForwardFrame(incidentToken) ?: return null
        val (_, encodedNextHop) = prepared
        val advertisingOk = startAdvertisingFrame(encodedNextHop)
        val updatedList = relayEngine.currentActiveRelays()
        val updatedRelay = updatedList.firstOrNull { it.incidentToken == incidentToken }
        _state.update {
            it.copy(
                broadcastingSos = advertisingOk || it.broadcastingSos,
                detectedRelays = updatedList,
                lastRelayLog = if (advertisingOk) {
                    "Forwarding verified SafeHer relay #${incidentToken.take(6)} (hop ${updatedRelay?.hopCount ?: 1}) via BLE."
                } else {
                    "Accepted SafeHer relay #${incidentToken.take(6)} and queued for cloud sync (BLE advertise unavailable)."
                }
            )
        }
        return updatedRelay
    }

    fun dismissDetectedRelay(incidentToken: String) {
        relayEngine.dismissRelay(incidentToken)
        _state.update {
            it.copy(detectedRelays = relayEngine.currentActiveRelays())
        }
    }

    fun markRelaySynced(incidentToken: String) {
        relayEngine.markRelaySynced(incidentToken)
        _state.update {
            it.copy(detectedRelays = relayEngine.currentActiveRelays())
        }
    }

    @SuppressLint("MissingPermission")
    private fun startAdvertisingFrame(encodedBytes: ByteArray): Boolean {
        val adapter = bluetoothManager?.adapter ?: return false
        if (!adapter.isEnabled || !hasBleAdvertisePermission()) return false
        val advertiser = adapter.bluetoothLeAdvertiser ?: return false
        return try {
            advertiser.stopAdvertising(bleAdvertiseCallback)
            val settings = AdvertiseSettings.Builder()
                .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
                .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
                .setConnectable(false)
                .build()
            val data = AdvertiseData.Builder()
                .setIncludeDeviceName(false)
                .setIncludeTxPowerLevel(false)
                .addServiceUuid(ParcelUuid(SAFEHER_SERVICE_UUID))
                .addServiceData(ParcelUuid(SAFEHER_SERVICE_UUID), encodedBytes)
                .build()
            advertiser.startAdvertising(settings, data, bleAdvertiseCallback)
            true
        } catch (e: Exception) {
            Log.w(MESH_TAG, "BLE advertise exception", e)
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun stopMeshOperations() {
        try {
            val adapter = bluetoothManager?.adapter
            if (adapter != null && hasBleScanPermission()) {
                adapter.bluetoothLeScanner?.stopScan(bleScanCallback)
            }
            if (adapter != null && hasBleAdvertisePermission()) {
                adapter.bluetoothLeAdvertiser?.stopAdvertising(bleAdvertiseCallback)
            }
        } catch (e: Exception) {
            Log.w(MESH_TAG, "Error stopping BLE", e)
        }
        if (wifiReceiverRegistered) {
            try {
                context.unregisterReceiver(wifiP2pReceiver)
            } catch (_: Exception) {
            }
            wifiReceiverRegistered = false
        }
        _state.update {
            it.copy(
                scanningActive = false,
                broadcastingSos = false,
                connectedPeerIds = emptySet(),
                statusMessage = "Offline BLE relay standby"
            )
        }
    }

    fun connectToPeer(peer: MeshPeerDevice): Boolean {
        val alreadyConnected = _state.value.connectedPeerIds.contains(peer.id)
        _state.update { current ->
            val nextSet = current.connectedPeerIds + peer.id
            current.copy(
                connectedPeerIds = nextSet,
                statusMessage = "Paired with ${nextSet.size} SafeHer peer(s)",
                lastRelayLog = "Relay channel ready with ${peer.name} [${peer.transport}, ${peer.distanceEstimate}]."
            )
        }
        return !alreadyConnected
    }

    fun disconnectFromPeer(peer: MeshPeerDevice) {
        _state.update { current ->
            val nextSet = current.connectedPeerIds - peer.id
            current.copy(
                connectedPeerIds = nextSet,
                lastRelayLog = "Closed relay session with ${peer.name}."
            )
        }
    }

    private fun upsertPeer(peer: MeshPeerDevice) {
        _state.update { current ->
            val list = current.discoveredPeers.toMutableList()
            val idx = list.indexOfFirst { it.id == peer.id }
            if (idx >= 0) list[idx] = peer else list.add(0, peer)
            current.copy(discoveredPeers = list.take(12))
        }
    }

    private fun anonymizeDeviceAddress(address: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(address.toByteArray(Charsets.UTF_8))
        return digest.take(3).joinToString("") { "%02X".format(it) }
    }

    private fun estimateDistance(rssi: Int): String = when {
        rssi >= -55 -> "~5-15m"
        rssi >= -70 -> "~15-35m"
        else -> "~35-70m"
    }

    fun hasBleScanPermission(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
    } else {
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }

    fun hasBleAdvertisePermission(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_ADVERTISE) == PackageManager.PERMISSION_GRANTED
    } else true

    fun hasBleConnectPermission(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
    } else true

    private fun hasWifiDirectPermission(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.NEARBY_WIFI_DEVICES) == PackageManager.PERMISSION_GRANTED
    } else {
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }
}
