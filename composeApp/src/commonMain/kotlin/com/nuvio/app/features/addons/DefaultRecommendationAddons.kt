package com.nuvio.app.features.addons

/**
 * Default catalog/recommendation addon manifest URLs for local profiles.
 *
 * Self-hosted lightweight catalog addons (Streaming Catalogs, TMDB, Kitsu/Anime,
 * custom Netflix CSV recommendation addon via stremio-addon-sdk) should run on
 * the always-on low-power Alpine Linux server (Samsung A23 bare metal) rather
 * than on the 2 GB RAM JioSTB or the powered-down i3 Jellyfin server.
 */
data class DefaultAddonEntry(
    val id: String,
    val name: String,
    val category: String,
    val manifestUrl: String,
    val selfHosted: Boolean = false,
)

object DefaultRecommendationAddons {
    /** Base URL of the always-on Samsung A23 (Alpine Linux bare metal) addon host. */
    const val DEFAULT_NAS_ADDON_HOST = "http://192.168.1.5"

    /**
     * Starter manifest list seeded for new local profiles (user can override host or URLs).
     */
    fun entries(nasHost: String = DEFAULT_NAS_ADDON_HOST): List<DefaultAddonEntry> {
        val base = nasHost.trimEnd('/')
        return listOf(
            DefaultAddonEntry(
                id = "streaming-catalogs-nas",
                name = "Streaming Catalogs (Local NAS)",
                category = "home",
                manifestUrl = "$base:7000/manifest.json",
                selfHosted = true,
            ),
            DefaultAddonEntry(
                id = "netflix-seed-recs-nas",
                name = "Profile Recommendations (Local NAS)",
                category = "recommendations",
                manifestUrl = "$base:7001/manifest.json",
                selfHosted = true,
            ),
            DefaultAddonEntry(
                id = "kitsu-anime",
                name = "Kitsu Anime Catalog",
                category = "anime",
                manifestUrl = "https://anime-kitsu.strem.fun/manifest.json",
                selfHosted = false,
            ),
        )
    }

    fun urlsForCategory(
        category: String,
        nasHost: String = DEFAULT_NAS_ADDON_HOST,
    ): List<String> = entries(nasHost)
        .filter { it.category.equals(category, ignoreCase = true) }
        .map { it.manifestUrl }
}
