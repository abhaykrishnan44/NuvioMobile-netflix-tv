package com.nuvio.app.features.profiles

import platform.Foundation.NSUserDefaults

actual object LocalWatchHistoryStorage {
    private const val keyPrefix = "nuvio_local_history_profile_"
    private const val indexKey = "nuvio_local_history_indices"

    actual fun loadProfile(profileIndex: Int): String? =
        NSUserDefaults.standardUserDefaults.stringForKey("$keyPrefix$profileIndex")

    actual fun saveProfile(profileIndex: Int, payload: String) {
        val defaults = NSUserDefaults.standardUserDefaults
        defaults.setObject(payload, forKey = "$keyPrefix$profileIndex")
        val indices = loadAllProfileIndices().toMutableSet()
        indices.add(profileIndex)
        defaults.setObject(indices.sorted().joinToString(","), forKey = indexKey)
    }

    actual fun clearProfile(profileIndex: Int) {
        val defaults = NSUserDefaults.standardUserDefaults
        defaults.removeObjectForKey("$keyPrefix$profileIndex")
        val indices = loadAllProfileIndices().filter { it != profileIndex }
        defaults.setObject(indices.joinToString(","), forKey = indexKey)
    }

    actual fun loadAllProfileIndices(): List<Int> =
        NSUserDefaults.standardUserDefaults.stringForKey(indexKey)
            ?.split(",")
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?.sorted()
            ?: emptyList()
}
