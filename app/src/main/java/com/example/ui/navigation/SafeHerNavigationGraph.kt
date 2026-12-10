package com.example.ui.navigation

import com.example.core.SafeDeepLinkTarget
import com.example.ui.components.SafeHerTab

/**
 * Canonical overlay destinations in the SafeHer Android navigation graph.
 * Paired with [SafeHerTab] top-level destinations via [SafeHerNavState].
 */
enum class SubOverlayScreen {
    NONE,
    GUARDIANS,
    VAULT,
    GUIDES,
    AI_ASSISTANT,
    ONBOARDING_TOUR,
    SAFETY_SCORE,
    LIVE_TRACKING,
    OFFLINE_EMERGENCY,
    OFFLINE_MAPS,
    INCIDENT_REPORTING,
    PRIVACY_POLICY,
    TERMS_AND_CONDITIONS,
    EMAIL_VERIFICATION,
    FEEDBACK_AND_SUPPORT
}

/**
 * Immutable navigation state & backstack transition engine used by [com.example.MainActivity].
 *
 * Preserves multi-level overlay backstacks (e.g. Home -> LiveTracking -> Guardians -> Back -> LiveTracking -> Back -> Home)
 * and returns non-Home tabs to [SafeHerTab.HOME] on system Back instead of exiting the app immediately.
 */
data class SafeHerNavState(
    val selectedTab: SafeHerTab = SafeHerTab.HOME,
    val overlayBackStack: List<SubOverlayScreen> = emptyList(),
    val alertsInitialSection: Int = 0,
    val reportPrefillCoords: Pair<Float, Float>? = null
) {
    val currentOverlay: SubOverlayScreen
        get() = overlayBackStack.lastOrNull() ?: SubOverlayScreen.NONE

    val canNavigateBack: Boolean
        get() = overlayBackStack.isNotEmpty() || selectedTab != SafeHerTab.HOME

    fun openOverlay(
        target: SubOverlayScreen,
        alertsSection: Int? = null
    ): SafeHerNavState {
        if (target == SubOverlayScreen.NONE) {
            return clearOverlays()
        }
        val nextSection = alertsSection ?: alertsInitialSection
        val nextStack = if (overlayBackStack.lastOrNull() == target) {
            overlayBackStack
        } else {
            overlayBackStack + target
        }
        return copy(
            overlayBackStack = nextStack,
            alertsInitialSection = nextSection
        )
    }

    fun selectTab(tab: SafeHerTab): SafeHerNavState {
        return copy(
            selectedTab = tab,
            overlayBackStack = emptyList()
        )
    }

    fun clearOverlays(): SafeHerNavState {
        return copy(overlayBackStack = emptyList())
    }

    /**
     * Pops the active overlay if present; otherwise returns from a non-Home tab back to [SafeHerTab.HOME].
     * Returns `Pair(nextState, consumed)`.
     */
    fun navigateBack(): Pair<SafeHerNavState, Boolean> {
        return when {
            overlayBackStack.isNotEmpty() -> {
                copy(overlayBackStack = overlayBackStack.dropLast(1)) to true
            }
            selectedTab != SafeHerTab.HOME -> {
                copy(selectedTab = SafeHerTab.HOME) to true
            }
            else -> {
                this to false
            }
        }
    }

    fun applyDeepLink(target: SafeDeepLinkTarget): SafeHerNavState {
        return when (target) {
            SafeDeepLinkTarget.HOME -> selectTab(SafeHerTab.HOME)
            SafeDeepLinkTarget.MAP -> selectTab(SafeHerTab.SAFE_ROUTES)
            SafeDeepLinkTarget.ALERTS -> openOverlay(SubOverlayScreen.INCIDENT_REPORTING, alertsSection = 0)
            SafeDeepLinkTarget.PROFILE -> selectTab(SafeHerTab.PROFILE)
            SafeDeepLinkTarget.GUARDIANS -> openOverlay(SubOverlayScreen.GUARDIANS)
        }
    }

    fun applyNotificationRoute(route: String): SafeHerNavState {
        return when (route.uppercase()) {
            "SOS" -> selectTab(SafeHerTab.SOS)
            "LIVE_TRACKING" -> openOverlay(SubOverlayScreen.LIVE_TRACKING)
            "ALERTS" -> openOverlay(SubOverlayScreen.INCIDENT_REPORTING, alertsSection = 0)
            else -> selectTab(SafeHerTab.HOME)
        }
    }

    fun clearPrefillPin(): SafeHerNavState {
        return copy(reportPrefillCoords = null)
    }
}
