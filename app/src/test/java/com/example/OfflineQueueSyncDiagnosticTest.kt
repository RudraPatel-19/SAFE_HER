package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.DiagnosticStepResult
import com.example.core.OfflineQueueDiagnosticRunner
import com.example.core.OfflineSyncDiagnosticState
import com.example.core.SafetyHardwareMonitor
import com.example.data.local.OfflineSosPacketEntity
import com.example.data.local.SafeHerDatabase
import com.example.data.local.SecurityPreferences
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.SafeHerTheme
import com.example.workers.OfflineSyncCoordinator
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OfflineQueueSyncDiagnosticTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: SafeHerDatabase
    private lateinit var hardwareMonitor: SafetyHardwareMonitor

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, SafeHerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        hardwareMonitor = SafetyHardwareMonitor(context)
        OfflineSyncCoordinator.simulatedOfflineMode = false
    }

    @After
    fun tearDown() {
        OfflineSyncCoordinator.simulatedOfflineMode = false
        hardwareMonitor.simulateOfflineToggle(false)
        db.close()
    }

    @Test
    fun simulatedOfflineToggleHoldsOfflineStateAndClearsOnRestore() {
        hardwareMonitor.simulateOfflineToggle(true)
        assertFalse(hardwareMonitor.status.value.online)
        assertTrue(hardwareMonitor.status.value.simulatedOffline)

        hardwareMonitor.simulateOfflineToggle(false)
        assertFalse(hardwareMonitor.status.value.simulatedOffline)
    }

    @Test
    fun diagnosticRunnerVerifiesOfflineQueuePersistenceSyncAndProbeCleanup() = runTest {
        val dao = db.safeHerDao()
        val realPacket = OfflineSosPacketEntity(
            packetId = "SOS-REAL-001",
            senderLabel = "SafeHer User",
            triggerType = "MANUAL_SOS",
            silentMode = false,
            latitude = 23.0225,
            longitude = 72.5714,
            locationLabel = "Ahmedabad",
            batteryPercent = 80,
            transport = "STORE_AND_FORWARD",
            hopCount = 0,
            maxHops = 5,
            deliveryStatus = "QUEUED_OFFLINE",
            relayedPeers = "",
            syncedToCloud = false
        )
        dao.upsertSosPacket(realPacket)

        val observedOfflineStates = mutableListOf<Boolean>()
        var flushInvoked = false
        val runner = OfflineQueueDiagnosticRunner(dao = dao, hardwareMonitor = hardwareMonitor)

        val result = runner.runDiagnostic(
            isCloudSignedIn = true,
            onSimulatedOfflineChanged = { observedOfflineStates += it },
            onFlushRealPendingQueue = {
                flushInvoked = true
                dao.markPacketSynced("SOS-REAL-001")
            }
        )

        assertTrue("Expected all diagnostic steps to pass: ${result.steps}", result.passed)
        assertEquals(listOf(true, false), observedOfflineStates)
        assertEquals(1, result.queueCountBefore)
        assertEquals(2, result.queueCountDuringOffline)
        assertFalse(OfflineSyncCoordinator.simulatedOfflineMode)
        assertFalse(hardwareMonitor.status.value.simulatedOffline)

        val remainingPackets = dao.getUnsyncedSosPackets()
        assertTrue(
            "Diagnostic probe must never remain in Room after run",
            remainingPackets.none { it.triggerType == OfflineSyncCoordinator.DIAGNOSTIC_SYNC_TRIGGER_TYPE }
        )

        if (result.realInternetAvailable) {
            assertTrue("Real pending queue flush should run when online & signed in", flushInvoked)
            assertEquals(0, result.queueCountAfter)
        } else {
            assertEquals(1, result.queueCountAfter)
        }
    }

    @Test
    fun settingsDiagnosticControlsTriggerCallbacksAndRenderReport() {
        var simulateToggledTo: Boolean? = null
        var diagnosticClicked = false
        var cleared = false

        val completedState = OfflineSyncDiagnosticState.Completed(
            passed = true,
            summary = "Passed — offline queue & sync verified (0 real pending).",
            steps = listOf(
                DiagnosticStepResult("Simulate Offline Network State", true, "Connectivity forced offline."),
                DiagnosticStepResult("Local Room Emergency Queue Write", true, "Queued probe in SQLite."),
                DiagnosticStepResult("Reconnect & Sync Pipeline Check", true, "Probe cleaned up with zero guardian alerts."),
                DiagnosticStepResult("Live Connectivity & Real Queue Status", true, "0 real emergency packets pending.")
            ),
            queueCountBefore = 0,
            queueCountDuringOffline = 1,
            queueCountAfter = 0,
            realInternetAvailable = true,
            cloudSignedIn = true
        )

        composeRule.setContent {
            SafeHerTheme {
                ProfileScreen(
                    isHindi = false,
                    profile = null,
                    prefs = SecurityPreferences(),
                    guardiansCount = 2,
                    evidenceCount = 1,
                    onUpdateProfile = { _, _, _, _, _, _ -> },
                    onUpdatePhotoUri = {},
                    onOpenGuardians = {},
                    onOpenSosTab = {},
                    onOpenVault = {},
                    onOpenGuides = {},
                    onOpenPinSetup = {},
                    onToggleBiometric = {},
                    onToggleLanguage = {},
                    onToggleNotifications = {},
                    onSignOut = {},
                    onDeleteAccount = {},
                    isOnline = true,
                    isSimulatedOffline = false,
                    pendingOfflineSosCount = 0,
                    pendingOfflineSyncCount = 0,
                    offlineSyncDiagnosticState = completedState,
                    onToggleSimulatedOffline = { simulateToggledTo = it },
                    onRunOfflineQueueSyncDiagnostic = { diagnosticClicked = true },
                    onResetOfflineSyncDiagnostic = { cleared = true }
                )
            }
        }

        composeRule.waitForIdle()
        val listNode = composeRule.onNode(androidx.compose.ui.test.hasScrollAction())
        listNode.performScrollToNode(androidx.compose.ui.test.hasTestTag("settings_simulate_offline_switch"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_simulate_offline_switch")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        assertEquals(true, simulateToggledTo)

        listNode.performScrollToNode(androidx.compose.ui.test.hasTestTag("settings_offline_sync_diagnostic_button"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_offline_sync_diagnostic_button")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        assertTrue(diagnosticClicked)

        listNode.performScrollToNode(androidx.compose.ui.test.hasTestTag("settings_offline_sync_diagnostic_result"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_offline_sync_diagnostic_result")
            .assertIsDisplayed()

        listNode.performScrollToNode(androidx.compose.ui.test.hasTestTag("settings_offline_sync_diagnostic_clear"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_offline_sync_diagnostic_clear")
            .performClick()
        composeRule.waitForIdle()
        assertTrue(cleared)
    }
}
