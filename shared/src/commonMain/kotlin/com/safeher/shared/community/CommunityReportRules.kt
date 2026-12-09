package com.safeher.shared.community

import com.safeher.shared.firebase.FirebaseSchemaContract

/**
 * Shared community safety report policy & validation helpers.
 */
object CommunityReportRules {
    const val DEFAULT_VISIBILITY = "COMMUNITY"
    const val MAX_DESCRIPTION_LENGTH = 500
    const val MAX_LOCATION_LABEL_LENGTH = 140

    fun normalizeCategory(rawCategory: String): String =
        FirebaseSchemaContract.normalizeCommunityCategory(rawCategory)

    fun normalizeSeverity(rawSeverity: String): String =
        FirebaseSchemaContract.normalizeSeverity(rawSeverity)

    fun isDescriptionValid(description: String): Boolean {
        val trimmed = description.trim()
        return trimmed.length in 5..MAX_DESCRIPTION_LENGTH
    }
}
