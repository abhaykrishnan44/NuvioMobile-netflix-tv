package com.nuvio.app.features.profiles

/**
 * Platform-backed persistence for [LocalWatchHistoryStore], scoped per profile index.
 */
internal expect object LocalWatchHistoryStorage {
    fun loadProfile(profileIndex: Int): String?
    fun saveProfile(profileIndex: Int, payload: String)
    fun clearProfile(profileIndex: Int)
    fun loadAllProfileIndices(): List<Int>
}
