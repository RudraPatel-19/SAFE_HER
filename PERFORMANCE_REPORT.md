# SafeHer — Performance Audit Report (Android & iOS)

**Audit Scope:** Startup path, background services, memory/lifecycle management, Room SQLite queries, image decoding, network calls, GPS/BLE battery profile, UI responsiveness, and ANR/crash risks.  
**Environment Constraint:** Static code analysis + JVM resilience/performance tests (`PerformanceAndResilienceTest`: 10/10 PASSED) + Android Lint (`:app:lintDebug`: 0 errors) executed. Live CPU/RAM/Battery/Frame-jank profiling via Android Profiler, Macrobenchmark, or Xcode Instruments is **NOT TESTED** (no physical device/emulator or macOS host in container).

---

## 1. Performance Audit Findings (B.1 – B.10)

| # | Performance Area | Status | Evidence & Optimizations Applied |
|---|---|---|---|
| **B.1** | App Startup Time | **PASS (Static)** · Cold-start trace **NOT TESTED** | `SafeHerViewModel.bootstrapSession()` runs inside `viewModelScope.launch` (non-blocking) and loads local Room/DataStore state without blocking the main thread on network I/O. Cold-start latency (ms) must be measured on a physical device. |
| **B.2** | Background Operations | **PASS (Static)** · Device **NOT TESTED** | `EmergencyBackgroundService` only runs while an active Normal or Duress emergency is live and dynamically computes Android 14+ permitted foreground service types (`location` / `connectedDevice`) before calling `startForeground`, avoiding `SecurityException` crashes. |
| **B.3** | Memory & Resource Leaks | **FIXED & PASS (Static)** | **Found & Fixed:** `SafetyHardwareMonitor.startMonitoring()` previously called `registerDefaultNetworkCallback()` without tracking registration state, risking callback leaks or `TooManyRequestsException` on repeated calls. Guarded with `AtomicBoolean` (`networkCallbackRegistered`) paired with `stopMonitoring()`. Verified `SafeHerViewModel.onCleared()` cancels `sosTimerJob` & `journeyTimerJob` and stops `hardwareMonitor`, `meshController`, and `voiceAssistant`. Verified iOS `SosViewModel` & `OfflineSyncCoordinator` use `[weak self]` in `Task` and Combine `.sink`. |
| **B.4** | Database Query Efficiency | **FIXED & PASS (Static)** | **Found & Fixed:** All 4 Room entities (`offline_sos_packets`, `local_evidence_items`, `location_breadcrumbs`, `safety_alerts`) lacked SQLite indices on hot query columns (`syncedToCloud`, `createdAtMs`, `timestampMs`), causing full table scans (`SCAN TABLE`). Added 6 targeted `@Entity(indices = [...])` indices in `OfflineEntities.kt` and bumped `SafeHerDatabase` to `version = 2` with a **non-destructive `MIGRATION_1_2`** (`CREATE INDEX IF NOT EXISTS ...`) so upgrading users never lose offline SOS packets or evidence vault entries. |
| **B.5** | Image Loading Optimization | **FIXED & PASS (Static)** | **Found & Fixed:** `ProfileScreen.kt` and `TrustedGuardiansScreen.kt` passed raw photo URIs directly to Coil `AsyncImage`, which could decode full 12MP camera bitmaps for 66dp–70dp circular avatars. Wrapped both in remembered `ImageRequest.Builder(context).data(uri).size(256).crossfade(true).build()` to enforce 256px downsampling and smooth transitions. |
| **B.6** | Unnecessary Network Requests | **PASS (Static)** | All Firestore listeners in `SafeHerViewModel` use `SharingStarted.WhileSubscribed(5000L)`, pausing snapshot listeners 5 seconds after UI stops observing. Offline sync uses deduplicated batch writes (`selectPacketsForCloudSync` + `batchCreateIncidents`) rather than per-item polling loops. |
| **B.7** | Location Update Frequency | **PASS (Static)** · Field test **NOT TESTED** | Idle location refresh uses one-shot `lastLocation` with fallback to `Priority.PRIORITY_BALANCED_POWER_ACCURACY`. Active emergency tracking updates every **30 seconds** (`startActiveEmergencyMonitorLoop`), avoiding continuous 1Hz GPS wakeups. |
| **B.8** | Battery Consumption | **PASS (Static)** · Battery Historian **NOT TESTED** | Accelerometer shake guard uses `SensorManager.SENSOR_DELAY_UI` (low power vs `FASTEST`) and unregisters when disabled or in `onCleared()`. BLE scanning uses hardware `ScanFilter` on SafeHer service UUID `0xFE9A` instead of unfiltered scanning. Real mAh/hour drain must be measured on a physical device. |
| **B.9** | UI Responsiveness | **PASS (Unit / Lint)** · Jankstats **NOT TESTED** | Optimistic UI overlays (`OptimisticGuardiansOverlay`, `OptimisticReportsOverlay`, `OptimisticProfileOverlay`) keep list edits instantaneous with clean rollback on cloud error. `PerformanceAndResilienceTest` (10/10 PASSED) verifies rapid state mutations and concurrent queue operations. |
| **B.10** | ANR & Crash Risks | **PASS (Static / Lint)** | Zero `Thread.sleep` or `GlobalScope` calls in `app/src/main`. MediaRecorder, FileProvider, FusedLocation, and ForegroundService calls are wrapped in defensive permission checks and `try/catch` guards. Fixed `NetworkCallback` double-registration crash risk (`TooManyRequestsException`). |

---

## 2. Executed Performance & Resilience Tests

- **`PerformanceAndResilienceTest`** (`./gradlew :app:testDebugUnitTest`): **10 / 10 PASSED** (`0.337s`)
- **`compile_applet` + Room KSP Schema Generation (v2 with indices)**: **PASSED** (`BUILD SUCCESSFUL`)
- **Android Lint (`:app:lintDebug`)**: **PASSED** (0 errors)

---

## 3. Remaining Physical-Device Performance Checks (NOT TESTED)

1. Cold/warm startup latency (`adb shell am start -W` / Macrobenchmark) on mid-range Android 10–15 hardware.
2. Memory heap dump check (LeakCanary / Android Studio Profiler) across screen rotations and 10-minute active SOS foreground service runs.
3. Battery consumption measurement during 30-minute active SOS (GPS + BLE advertising) vs idle standby.
4. iOS Instruments (Time Profiler, Allocations, Leaks) on physical iPhone.
