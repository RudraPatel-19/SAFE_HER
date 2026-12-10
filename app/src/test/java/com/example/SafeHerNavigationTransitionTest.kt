package com.example

import com.example.core.SafeDeepLinkTarget
import com.example.ui.components.SafeHerTab
import com.example.ui.navigation.SafeHerNavState
import com.example.ui.navigation.SubOverlayScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Exhaustive transition & backstack verification for SafeHer's navigation graph.
 * Covers all 5 top-level tabs, all 13 overlay routes, multi-level overlay backstacks,
 * tab-switch overlay clearing, deep links, FCM notification routes, and Back-to-Home behavior.
 */
class SafeHerNavigationTransitionTest {

    @Test
    fun allFiveTopLevelTabsTransitionAndReturnToHomeOnBack() {
        var state = SafeHerNavState()
        assertEquals(SafeHerTab.HOME, state.selectedTab)
        assertFalse(state.canNavigateBack)

        val (_, rootConsumed) = state.navigateBack()
        assertFalse("System Back from HOME with no overlays should exit cleanly", rootConsumed)

        val nonHomeTabs = SafeHerTab.entries.filter { it != SafeHerTab.HOME }
        assertEquals(4, nonHomeTabs.size)

        for (tab in nonHomeTabs) {
            state = state.selectTab(tab)
            assertEquals(tab, state.selectedTab)
            assertEquals(SubOverlayScreen.NONE, state.currentOverlay)
            assertTrue("Non-Home tab $tab must consume Back to return to HOME", state.canNavigateBack)

            val (afterBack, consumed) = state.navigateBack()
            assertTrue("Back from $tab must be consumed", consumed)
            assertEquals(SafeHerTab.HOME, afterBack.selectedTab)
            assertFalse(afterBack.canNavigateBack)
            state = afterBack
        }
    }

    @Test
    fun everySubOverlayRouteOpensAndPopsCleanlyToParentTab() {
        val allOverlays = SubOverlayScreen.entries.filter { it != SubOverlayScreen.NONE }
        assertEquals(14, allOverlays.size)

        val parentTabByOverlay = mapOf(
            SubOverlayScreen.GUARDIANS to SafeHerTab.HOME,
            SubOverlayScreen.VAULT to SafeHerTab.PROFILE,
            SubOverlayScreen.GUIDES to SafeHerTab.PROFILE,
            SubOverlayScreen.AI_ASSISTANT to SafeHerTab.PROFILE,
            SubOverlayScreen.ONBOARDING_TOUR to SafeHerTab.PROFILE,
            SubOverlayScreen.SAFETY_SCORE to SafeHerTab.HOME,
            SubOverlayScreen.LIVE_TRACKING to SafeHerTab.HOME,
            SubOverlayScreen.OFFLINE_EMERGENCY to SafeHerTab.HOME,
            SubOverlayScreen.OFFLINE_MAPS to SafeHerTab.SAFE_ROUTES,
            SubOverlayScreen.INCIDENT_REPORTING to SafeHerTab.HOME,
            SubOverlayScreen.PRIVACY_POLICY to SafeHerTab.PROFILE,
            SubOverlayScreen.TERMS_AND_CONDITIONS to SafeHerTab.PROFILE,
            SubOverlayScreen.EMAIL_VERIFICATION to SafeHerTab.PROFILE,
            SubOverlayScreen.FEEDBACK_AND_SUPPORT to SafeHerTab.PROFILE
        )

        for (overlay in allOverlays) {
            val parentTab = parentTabByOverlay.getValue(overlay)
            val base = SafeHerNavState().selectTab(parentTab)
            val opened = base.openOverlay(overlay)

            assertEquals(overlay, opened.currentOverlay)
            assertEquals(parentTab, opened.selectedTab)
            assertTrue(opened.canNavigateBack)

            val (popped, consumed) = opened.navigateBack()
            assertTrue("Back from $overlay must be consumed", consumed)
            assertEquals(SubOverlayScreen.NONE, popped.currentOverlay)
            assertEquals(
                "Popping $overlay must preserve parent tab $parentTab",
                parentTab,
                popped.selectedTab
            )
        }
    }

    @Test
    fun multiLevelOverlayBackstackPreservesLiveTrackingToGuardiansChain() {
        // Home -> Live Tracking -> Guardians -> Back -> Live Tracking -> Back -> Home
        var state = SafeHerNavState()
        state = state.openOverlay(SubOverlayScreen.LIVE_TRACKING)
        assertEquals(listOf(SubOverlayScreen.LIVE_TRACKING), state.overlayBackStack)

        state = state.openOverlay(SubOverlayScreen.GUARDIANS)
        assertEquals(
            listOf(SubOverlayScreen.LIVE_TRACKING, SubOverlayScreen.GUARDIANS),
            state.overlayBackStack
        )
        assertEquals(SubOverlayScreen.GUARDIANS, state.currentOverlay)

        val (backToTracking, consumed1) = state.navigateBack()
        assertTrue(consumed1)
        assertEquals(SubOverlayScreen.LIVE_TRACKING, backToTracking.currentOverlay)
        assertEquals(SafeHerTab.HOME, backToTracking.selectedTab)

        val (backToHome, consumed2) = backToTracking.navigateBack()
        assertTrue(consumed2)
        assertEquals(SubOverlayScreen.NONE, backToHome.currentOverlay)
        assertEquals(SafeHerTab.HOME, backToHome.selectedTab)

        val (_, consumed3) = backToHome.navigateBack()
        assertFalse(consumed3)
    }

    @Test
    fun multiLevelOverlayBackstackPreservesOfflineEmergencyBranches() {
        // Profile -> Offline Emergency -> Offline Maps -> Back -> Offline Emergency -> Guardians -> Back -> Offline Emergency -> Back -> Profile -> Back -> Home
        var state = SafeHerNavState().selectTab(SafeHerTab.PROFILE)
        state = state.openOverlay(SubOverlayScreen.OFFLINE_EMERGENCY)
        state = state.openOverlay(SubOverlayScreen.OFFLINE_MAPS)
        assertEquals(SubOverlayScreen.OFFLINE_MAPS, state.currentOverlay)

        state = state.navigateBack().first
        assertEquals(SubOverlayScreen.OFFLINE_EMERGENCY, state.currentOverlay)

        state = state.openOverlay(SubOverlayScreen.GUARDIANS)
        assertEquals(SubOverlayScreen.GUARDIANS, state.currentOverlay)

        state = state.navigateBack().first
        assertEquals(SubOverlayScreen.OFFLINE_EMERGENCY, state.currentOverlay)

        state = state.navigateBack().first
        assertEquals(SubOverlayScreen.NONE, state.currentOverlay)
        assertEquals(SafeHerTab.PROFILE, state.selectedTab)

        val (homeState, backToHomeConsumed) = state.navigateBack()
        assertTrue(backToHomeConsumed)
        assertEquals(SafeHerTab.HOME, homeState.selectedTab)
    }

    @Test
    fun duplicateConsecutiveOverlayPushDoesNotDuplicateStackFrame() {
        val state = SafeHerNavState()
            .openOverlay(SubOverlayScreen.GUARDIANS)
            .openOverlay(SubOverlayScreen.GUARDIANS)

        assertEquals(listOf(SubOverlayScreen.GUARDIANS), state.overlayBackStack)
        val (afterBack, consumed) = state.navigateBack()
        assertTrue(consumed)
        assertEquals(SubOverlayScreen.NONE, afterBack.currentOverlay)
    }

    @Test
    fun selectingTabFromNestedOverlayClearsOverlayStack() {
        // Home -> Live Tracking -> Guardians -> jump to Safe Routes tab
        val nested = SafeHerNavState()
            .openOverlay(SubOverlayScreen.LIVE_TRACKING)
            .openOverlay(SubOverlayScreen.GUARDIANS)

        val switched = nested.selectTab(SafeHerTab.SAFE_ROUTES)
        assertEquals(SafeHerTab.SAFE_ROUTES, switched.selectedTab)
        assertEquals(SubOverlayScreen.NONE, switched.currentOverlay)
        assertTrue(switched.overlayBackStack.isEmpty())
    }

    @Test
    fun alertsOverlaySectionsAndPrefillPinResetProperly() {
        val state = SafeHerNavState(reportPrefillCoords = 0.4f to 0.6f)
            .openOverlay(SubOverlayScreen.INCIDENT_REPORTING, alertsSection = 2)

        assertEquals(SubOverlayScreen.INCIDENT_REPORTING, state.currentOverlay)
        assertEquals(2, state.alertsInitialSection)

        val clearedPin = state.clearPrefillPin()
        assertNull(clearedPin.reportPrefillCoords)

        val notificationsView = clearedPin.openOverlay(SubOverlayScreen.INCIDENT_REPORTING, alertsSection = 0)
        assertEquals(0, notificationsView.alertsInitialSection)
        assertEquals(listOf(SubOverlayScreen.INCIDENT_REPORTING), notificationsView.overlayBackStack)
    }

    @Test
    fun deepLinksAndNotificationRoutesTransitionToExpectedTargets() {
        val base = SafeHerNavState()

        assertEquals(SafeHerTab.HOME, base.applyDeepLink(SafeDeepLinkTarget.HOME).selectedTab)
        assertEquals(SafeHerTab.SAFE_ROUTES, base.applyDeepLink(SafeDeepLinkTarget.MAP).selectedTab)
        assertEquals(SafeHerTab.PROFILE, base.applyDeepLink(SafeDeepLinkTarget.PROFILE).selectedTab)

        val alertsDeepLink = base.applyDeepLink(SafeDeepLinkTarget.ALERTS)
        assertEquals(SubOverlayScreen.INCIDENT_REPORTING, alertsDeepLink.currentOverlay)
        assertEquals(0, alertsDeepLink.alertsInitialSection)

        val guardiansDeepLink = base.applyDeepLink(SafeDeepLinkTarget.GUARDIANS)
        assertEquals(SubOverlayScreen.GUARDIANS, guardiansDeepLink.currentOverlay)

        assertEquals(SafeHerTab.SOS, base.applyNotificationRoute("sos").selectedTab)
        assertEquals(SubOverlayScreen.LIVE_TRACKING, base.applyNotificationRoute("LIVE_TRACKING").currentOverlay)
        assertEquals(SubOverlayScreen.INCIDENT_REPORTING, base.applyNotificationRoute("ALERTS").currentOverlay)

        val fallback = base.openOverlay(SubOverlayScreen.VAULT).applyNotificationRoute("UNKNOWN_ROUTE")
        assertEquals(SafeHerTab.HOME, fallback.selectedTab)
        assertEquals(SubOverlayScreen.NONE, fallback.currentOverlay)
    }
}
