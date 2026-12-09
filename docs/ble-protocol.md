# SafeHer BLE Emergency Relay Protocol (`0xFE9A`)

SafeHer devices exchange compact, authenticated Bluetooth Low Energy (BLE) emergency frames so nearby opted-in SafeHer users can detect and forward emergency alerts when cellular connectivity is unavailable.

## Design Goals

- Fits inside a standard 31-byte legacy BLE 4.x advertisement payload.
- Carries **zero personal PII** (no user name, phone number, email, or home address on the air).
- Filters out non-SafeHer BLE traffic via strict 16-bit Service Data UUID filtering (`0xFE9A`) and HMAC-SHA256 verification.
- Prevents broadcast storms through incident deduplication, TTL expiry, and a strict 5-hop limit.

---

## Wire Format (18 Bytes)

| Byte Offset | Size | Field | Encoding |
|---|---|---|---|
| `0..1` | 2 bytes | Magic Header | ASCII `"SH"` (`0x53`, `0x48`) |
| `2` | 1 byte | Flags & Hops | Bits `7..4` = protocol version (`0x1`); bit `3` = duress flag (`1` = Duress, `0` = Normal); bits `2..0` = `hopCount` (`0..5`) |
| `3..8` | 6 bytes | Incident Token | First 6 bytes of `SHA-256(incidentId)` (12 uppercase hex chars) |
| `9..12` | 4 bytes | Created Timestamp | Unsigned 32-bit big-endian Unix epoch seconds |
| `13` | 1 byte | TTL | Time-to-live in 5-minute units (`1..255` -> `5..1275` minutes; default `60` min = `12`) |
| `14..17` | 4 bytes | Authentication Tag | First 4 bytes of `HMAC-SHA256(protocolKey, bytes[0..13])` |

- **Protocol HMAC Key Derivation:** `SHA-256("SafeHer.BLE.EmergencyRelay.Auth.v1")`
- **Store-and-Forward Envelope Encryption Key Derivation:** `SHA-256("SafeHer.BLE.StoreForward.Enc.v1")` (AES-256-GCM, 12-byte random IV, 128-bit auth tag).

---

## Relay Rules (`BleRelayEngine`)

1. **Authentication:** Reject any frame whose magic bytes, protocol version (`1`), or 4-byte HMAC tag fails constant-time comparison.
2. **Expiry:** Reject any frame where `nowEpochSec > createdAtEpochSec + (ttlMinutes * 60)`.
3. **Hop Limit:** Reject forwarding once `hopCount >= 5` (`MAX_HOPS = 5`).
4. **Deduplication:** Maintain a seen-token cache keyed by `incidentToken`; ignore duplicate broadcasts of the same incident token.
5. **Opt-In & Notification:** Nearby SafeHer users must opt in to relay participation. Upon detecting a valid frame, the app surfaces a local notification and lets the helper accept and forward (`hopCount + 1`) and sync a non-PII `emergency_relay_logs` audit entry when online.

---

## Platform Background Constraints (Android vs. iOS)

| Constraint | Android (BLE API) | iOS (CoreBluetooth) |
|---|---|---|
| Advertising while backgrounded | Supported during active emergency foreground service (`FOREGROUND_SERVICE_CONNECTED_DEVICE`) | iOS strips custom Service Data from background peripheral advertisements; advertising only includes Service UUID in the overflow area while backgrounded, and works fully in foreground |
| Scanning while backgrounded | Supported with explicit `ScanFilter` (`0xFE9A`); subject to OEM battery savers | Requires `bluetooth-central` background mode and explicit service UUID filter (`[CBUUID(string: "FE9A")]`); iOS throttles scan intervals in background |
| Permissions | `BLUETOOTH_SCAN`, `BLUETOOTH_ADVERTISE`, `BLUETOOTH_CONNECT` (API 31+); `BLUETOOTH`, `BLUETOOTH_ADMIN`, `ACCESS_FINE_LOCATION` (API <= 30) | `NSBluetoothAlwaysUsageDescription` in `Info.plist` |

Neither Android nor iOS guarantees uninterrupted infinite background BLE relay across all hardware and battery-saver policies. Both platforms must disclose this honestly to users.
