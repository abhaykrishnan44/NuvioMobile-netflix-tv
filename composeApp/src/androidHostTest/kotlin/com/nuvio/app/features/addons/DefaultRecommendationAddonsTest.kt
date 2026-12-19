package com.nuvio.app.features.addons

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DefaultRecommendationAddonsTest {
    @Test
    fun buildsEntriesUsingCustomNasHost() {
        val entries = DefaultRecommendationAddons.entries("http://10.0.0.12/")
        val selfHosted = entries.filter { it.selfHosted }
        assertEquals(1, selfHosted.size)
        assertTrue(selfHosted.all { it.manifestUrl.startsWith("http://10.0.0.12:") })
    }

    @Test
    fun filtersUrlsByCategory() {
        val animeUrls = DefaultRecommendationAddons.urlsForCategory("anime")
        assertEquals(listOf("https://anime-kitsu.strem.fun/manifest.json"), animeUrls)
    }
}
