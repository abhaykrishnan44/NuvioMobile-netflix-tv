package com.nuvio.app.features.home

import kotlin.test.Test
import kotlin.test.assertEquals

class NetflixCategoryTabsTest {
    private fun catalog(
        key: String,
        type: String,
        name: String,
        addonName: String = "TMDB",
        catalogId: String = key,
        genre: String? = null,
    ) = HomeCatalogDefinition(
        key = key,
        defaultTitle = "$name ($type)",
        catalogName = name,
        addonName = addonName,
        manifestUrl = "https://example.com/manifest.json",
        type = type,
        catalogId = catalogId,
        supportsPagination = true,
        descriptorSignature = "sig-$key",
        genre = genre,
    )

    private val sampleCatalogs = listOf(
        catalog("c1", "movie", "Popular Movies"),
        catalog("c2", "series", "Trending Shows"),
        catalog("c3", "anime", "Top Anime", addonName = "Kitsu"),
        catalog("c4", "series", "Seasonal Anime", addonName = "MyAnime"),
        catalog("c5", "movie", "Hindi Hits"),
        catalog("c6", "series", "Korean Dramas"),
    )

    @Test
    fun homeReturnsAllCatalogs() {
        assertEquals(sampleCatalogs, filterCatalogsByNetflixTab(sampleCatalogs, NetflixCategoryTab.Home))
    }

    @Test
    fun tvShowsExcludesAnime() {
        val keys = filterCatalogsByNetflixTab(sampleCatalogs, NetflixCategoryTab.TvShows).map { it.key }
        assertEquals(listOf("c2", "c6"), keys)
    }

    @Test
    fun moviesReturnsOnlyNonAnimeMovies() {
        val keys = filterCatalogsByNetflixTab(sampleCatalogs, NetflixCategoryTab.Movies).map { it.key }
        assertEquals(listOf("c1", "c5"), keys)
    }

    @Test
    fun animeMatchesTypeAndKeywords() {
        val keys = filterCatalogsByNetflixTab(sampleCatalogs, NetflixCategoryTab.Anime).map { it.key }
        assertEquals(listOf("c3", "c4"), keys)
    }

    @Test
    fun myListReturnsEmptyForLibraryOverride() {
        assertEquals(emptyList(), filterCatalogsByNetflixTab(sampleCatalogs, NetflixCategoryTab.MyList))
    }

    @Test
    fun languagesMatchesRegionalCatalogs() {
        val keys = filterCatalogsByNetflixTab(sampleCatalogs, NetflixCategoryTab.Languages).map { it.key }
        assertEquals(listOf("c5", "c6"), keys)
    }

    @Test
    fun newAndPopularMatchesPopularAndTrending() {
        val keys = filterCatalogsByNetflixTab(sampleCatalogs, NetflixCategoryTab.NewAndPopular).map { it.key }
        assertEquals(listOf("c1", "c2", "c3"), keys)
    }
}
