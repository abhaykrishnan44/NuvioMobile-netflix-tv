package com.nuvio.app.features.profiles

import kotlin.test.Test
import kotlin.test.assertEquals

class NetflixCsvImporterTest {
    @Test
    fun parsesSeriesMoviesLimitedAndAnime() {
        val csv = """
            Title,Date
            "The Exiled Heavy Knight Knows How To Game the System: Existence Evolution","12/16/26"
            "The Exiled Heavy Knight Knows How To Game the System: Raid Quest","12/6/26"
            "Superman","12/13/26"
            "Below: Limited Series: The Unfathering Deep","10/13/26"
            "The Disastrous Life of Saiki K.: Season 2: Episode 2","12/8/26"
            "The Disastrous Life of Saiki K.: Season 1: Episode 4","12/8/26"
            "Good Mythical Morning: 2026: What's the Best Advent Calendar?","12/17/26"
        """.trimIndent()

        val seed = NetflixCsvImporter.parse(csv, profileId = "aa1")
        assertEquals("aa1", seed.profileId)
        assertEquals(7, seed.summary.totalRows)
        assertEquals(4, seed.summary.uniqueSeries)
        assertEquals(1, seed.summary.uniqueMovies)
        assertEquals("2026-10-13", seed.summary.dateMin)
        assertEquals("2026-12-17", seed.summary.dateMax)

        val saiki = seed.series.first { it.title == "The Disastrous Life of Saiki K." }
        assertEquals(listOf(1, 2), saiki.seasonsSeen)
        assertEquals(2, saiki.watchCount)

        val heavyKnight = seed.series.first { it.title == "The Exiled Heavy Knight Knows How To Game the System" }
        assertEquals(2, heavyKnight.watchCount)

        val superman = seed.movies.single()
        assertEquals("Superman", superman.title)
        assertEquals("2026-12-13", superman.lastWatched)
    }

    @Test
    fun normalizesShortDates() {
        assertEquals("2026-12-06", NetflixCsvImporter.normalizeDate("12/6/26"))
        assertEquals("2025-05-31", NetflixCsvImporter.normalizeDate("5/31/25"))
        assertEquals("2024-01-02", NetflixCsvImporter.normalizeDate("1/2/2024"))
    }
}
