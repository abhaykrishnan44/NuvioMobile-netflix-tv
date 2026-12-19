package com.nuvio.app.features.profiles

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Local-only, per-profile Netflix watch history store.
 * Persists imported CSV history via [LocalWatchHistoryStorage] scoped by [profileIndex],
 * ready to link to Stremio/Trakt/Simkl later without requiring any cloud account.
 */
object LocalWatchHistoryStore {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val _seedsByProfile = MutableStateFlow<Map<Int, NetflixWatchHistorySeed>>(emptyMap())
    val seedsByProfile: StateFlow<Map<Int, NetflixWatchHistorySeed>> = _seedsByProfile.asStateFlow()
    private var loadedFromDisk = false

    fun ensureLoaded() {
        if (loadedFromDisk) return
        loadedFromDisk = true
        val loaded = linkedMapOf<Int, NetflixWatchHistorySeed>()
        for (index in LocalWatchHistoryStorage.loadAllProfileIndices()) {
            val raw = LocalWatchHistoryStorage.loadProfile(index) ?: continue
            runCatching { json.decodeFromString<NetflixWatchHistorySeed>(raw) }
                .getOrNull()
                ?.let { loaded[index] = it }
        }
        if (loaded.isNotEmpty()) {
            _seedsByProfile.value = loaded
        }
    }

    fun importCsvForProfile(profileIndex: Int, csvContent: String): NetflixWatchHistorySeed {
        ensureLoaded()
        val seed = NetflixCsvImporter.parse(csvContent, profileId = "profile_$profileIndex")
        _seedsByProfile.value = _seedsByProfile.value + (profileIndex to seed)
        LocalWatchHistoryStorage.saveProfile(profileIndex, json.encodeToString(seed))
        return seed
    }

    fun getSeed(profileIndex: Int): NetflixWatchHistorySeed? {
        ensureLoaded()
        return _seedsByProfile.value[profileIndex]
    }

    fun clearProfile(profileIndex: Int) {
        ensureLoaded()
        _seedsByProfile.value = _seedsByProfile.value - profileIndex
        LocalWatchHistoryStorage.clearProfile(profileIndex)
    }

    fun clearAll() {
        val keys = (_seedsByProfile.value.keys + LocalWatchHistoryStorage.loadAllProfileIndices()).toSet()
        keys.forEach { LocalWatchHistoryStorage.clearProfile(it) }
        _seedsByProfile.value = emptyMap()
        loadedFromDisk = true
    }

    fun exportJson(profileIndex: Int): String? =
        getSeed(profileIndex)?.let { json.encodeToString(it) }
}
