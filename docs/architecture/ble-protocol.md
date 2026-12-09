# SafeHer BLE Emergency Relay Protocol (`0xFE9A`)

SafeHer devices exchange compact, authenticated Bluetooth Low Energy (BLE) emergency frames so nearby opted-in SafeHer users can detect and forward emergency alerts when cellular connectivity is unavailable.

## Design Goals

- Fits inside a standard 31-byte legacy BLE 4.x advertisement payload.
- Carries **zero personal PII** (no name, phone number, email, or home address on the air).
- Filters non-SafeHer BLE traffic via 16-bit Service Data UUID `0xFE9A` and truncated HMAC-SHA256 authentication.
- Prevents broadcast storms through incident deduplication, TTL expiry, and a strict 5-hop limit.

---

## Wire Format (18 Bytes)

| Byte Offset | Size | Field | Encoding |
|---|---|---|---|
| `0..1` | 2 bytes | Magic Header | ASCII `"SH"` (`0x53`, `0x48`) |
| `2` | 1 byte | Flags & Hops | Bits `7..4` = protocol version (`0x1`); bit `3` = duress flag (`1` = Duress, `0` = Normal); bits `2..0` = `hopCount` (`0..5`) |
| `3..8` | 6 bytes | Incident Token | First 6 bytes of `SHA-256(incidentId)` (12 uppercase hex chars) |
| `9..12` | 4 bytes | Created Timestamp | Unsigned 32-bit big-endian Unix epoch seconds |
| `13` | 1 byte | TTL | Time-to-live in 5-minute units (`1..255` -> `5..1275` min; default `60` min = `12`) |
| `14..17` | 4 bytes | Authentication Tag | First 4 bytes of `HMAC-SHA256(protocolKey, bytes[0..13])` |

- **Protocol HMAC Key Derivation:** `SHA-256("SafeHer.BLE.EmergencyRelay.Auth.v1")`
- **Store-and-Forward Envelope Encryption Key Derivation:** `SHA-256("SafeHer.BLE.StoreForward.Enc.v1")` (AES-256-GCM, 12-byte random IV, 128-bit auth tag).

---

## Relay Rules

1. **Authentication:** Reject frames failing magic bytes, protocol version (`1`), or constant-time 4-byte HMAC tag verification.
2. **Expiry:** Reject frames where `nowEpochSec > createdAtEpochSec + (ttlMinutes * 60)`.
3. **Hop Limit:** Reject forwarding once `hopCount >= 5` (`MAX_HOPS = 5`).
4. **Deduplication:** Maintain a seen-token cache keyed by `incidentToken`; ignore duplicate broadcasts.
5. **Opt-In & Audit:** Nearby SafeHer users must opt in to relay participation. Forwarding increments `hopCount` and records a non-PII `emergency_relay_logs` document once online.

---

## Platform Constraints (Android vs. iOS)

| Constraint | Android (BLE API) | iOS (CoreBluetooth) |
|---|---|---|
| Background advertising | Supported during active emergency foreground service (`FOREGROUND_SERVICE_CONNECTED_DEVICE`) | iOS strips custom Service Data in background advertisements; full payload advertises in foreground |
| Background scanning | Supported with `ScanFilter` (`0xFE9A`); subject to OEM battery savers | Requires `bluetooth-central` background mode and `[CBUUID(string: "FE9A")]`; iOS throttles intervals |
| Permissions | `BLUETOOTH_SCAN`, `BLUETOOTH_ADVERTISE`, `BLUETOOTH_CONNECT` (API 31+); `ACCESS_FINE_LOCATION` (API <= 30) | `NSBluetoothAlwaysUsageDescription` in `Info.plist` |

Neither platform guarantees uninterrupted background BLE relay across all hardware and battery-saver policies. Real 2-device RF testing is still required before production release.
