package com.nuvio.app.features.profiles

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class LocalWatchHistoryStoreTest {
    @Test
    fun storesAndIsolatesCsvHistoryPerProfile() {
        LocalWatchHistoryStore.clearAll()

        val csvA = """
            Title,Date
            "Superman","12/13/26"
        """.trimIndent()
        val csvB = """
            Title,Date
            "The Mentalist: Season 1: Pilot","9/5/26"
        """.trimIndent()

        val seedA = LocalWatchHistoryStore.importCsvForProfile(1, csvA)
        val seedB = LocalWatchHistoryStore.importCsvForProfile(2, csvB)

        assertEquals(1, seedA.summary.uniqueMovies)
        assertEquals(1, seedB.summary.uniqueSeries)
        assertEquals("Superman", LocalWatchHistoryStore.getSeed(1)?.movies?.single()?.title)
        assertEquals("The Mentalist", LocalWatchHistoryStore.getSeed(2)?.series?.single()?.title)
        assertNotNull(LocalWatchHistoryStore.exportJson(1))

        LocalWatchHistoryStore.clearProfile(1)
        assertNull(LocalWatchHistoryStore.getSeed(1))
        assertNotNull(LocalWatchHistoryStore.getSeed(2))
    }
}
