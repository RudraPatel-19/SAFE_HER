package com.example.core

import java.util.LinkedHashMap
import java.util.Locale

data class FragmentCacheKey(
    val fragmentId: String,
    val locale: String,
    val variant: String = ""
) {
    fun normalized(): FragmentCacheKey = copy(
        fragmentId = fragmentId.trim().lowercase(Locale.ROOT),
        locale = locale.trim().lowercase(Locale.ROOT).ifBlank { "en" },
        variant = variant.trim().lowercase(Locale.ROOT)
    )
}

data class FragmentCacheMetrics(
    val hits: Long = 0L,
    val misses: Long = 0L,
    val invalidations: Long = 0L,
    val currentEntries: Int = 0
) {
    val hitRatePercent: Int
        get() {
            val total = hits + misses
            return if (total == 0L) 0 else ((hits * 100L) / total).toInt()
        }
}

/**
 * Thread-safe, locale-aware LRU + TTL + content-version fragment cache.
 *
 * Caches pre-rendered UI models and shared read-heavy screen fragments (such as localized
 * Safety Guides & Helplines, deterministic vector safe-route geometries, and shared regional
 * AI safety advisories) while keeping personalized sections (active SOS, user profile,
 * active journey status) completely dynamic outside the cache.
 */
class RenderedFragmentCache(
    private val maxEntries: Int = 64,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    private data class CacheEntry(
        val value: Any,
        val expiresAtMs: Long,
        val contentVersion: Long
    )

    private val lock = Any()
    private var contentVersionCounter: Long = 1L
    private var hits: Long = 0L
    private var misses: Long = 0L
    private var invalidations: Long = 0L

    private val lru = object : LinkedHashMap<FragmentCacheKey, CacheEntry>(maxEntries, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<FragmentCacheKey, CacheEntry>?): Boolean {
            return size > maxEntries
        }
    }

    @Suppress("UNCHECKED_CAST")
    fun <T : Any> getOrRender(
        key: FragmentCacheKey,
        ttlMs: Long,
        render: () -> T
    ): T {
        val normalizedKey = key.normalized()
        val now = clockMs()
        synchronized(lock) {
            val existing = lru[normalizedKey]
            if (existing != null && existing.contentVersion == contentVersionCounter && now < existing.expiresAtMs) {
                hits++
                return existing.value as T
            }
            misses++
        }

        val rendered = render()
        val writeTime = clockMs()
        synchronized(lock) {
            lru[normalizedKey] = CacheEntry(
                value = rendered,
                expiresAtMs = writeTime + ttlMs.coerceAtLeast(1_000L),
                contentVersion = contentVersionCounter
            )
        }
        return rendered
    }

    @Suppress("UNCHECKED_CAST")
    fun <T : Any> getIfFresh(key: FragmentCacheKey): T? {
        val normalizedKey = key.normalized()
        val now = clockMs()
        synchronized(lock) {
            val existing = lru[normalizedKey]
            if (existing != null && existing.contentVersion == contentVersionCounter && now < existing.expiresAtMs) {
                hits++
                return existing.value as T
            }
            if (existing != null && (now >= existing.expiresAtMs || existing.contentVersion != contentVersionCounter)) {
                lru.remove(normalizedKey)
            }
            misses++
            return null
        }
    }

    fun <T : Any> put(key: FragmentCacheKey, value: T, ttlMs: Long) {
        val normalizedKey = key.normalized()
        val now = clockMs()
        synchronized(lock) {
            lru[normalizedKey] = CacheEntry(
                value = value,
                expiresAtMs = now + ttlMs.coerceAtLeast(1_000L),
                contentVersion = contentVersionCounter
            )
        }
    }

    /**
     * Invalidates all cached fragments matching [fragmentId] across all locales/variants
     * (e.g., when a new community safety report changes route/area scores).
     */
    fun invalidateFragment(fragmentId: String) {
        val target = fragmentId.trim().lowercase(Locale.ROOT)
        synchronized(lock) {
            val iter = lru.entries.iterator()
            var removed = 0
            while (iter.hasNext()) {
                if (iter.next().key.fragmentId == target) {
                    iter.remove()
                    removed++
                }
            }
            if (removed > 0) invalidations += removed
        }
    }

    /**
     * Bumps the global content version and clears stale rendered fragments on content change.
     */
    fun invalidateAll() {
        synchronized(lock) {
            contentVersionCounter++
            invalidations += lru.size
            lru.clear()
        }
    }

    fun metrics(): FragmentCacheMetrics = synchronized(lock) {
        FragmentCacheMetrics(
            hits = hits,
            misses = misses,
            invalidations = invalidations,
            currentEntries = lru.size
        )
    }

    companion object {
        val shared: RenderedFragmentCache = RenderedFragmentCache(maxEntries = 96)

        const val FRAGMENT_SAFETY_GUIDES = "safety_guides_helplines"
        const val FRAGMENT_VECTOR_ROUTES = "vector_safe_routes"
        const val FRAGMENT_AI_REGIONAL_BRIEF = "ai_regional_brief"
    }
}
