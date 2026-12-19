package com.nuvio.app.features.profiles

import android.content.Context
import android.content.SharedPreferences

actual object LocalWatchHistoryStorage {
    private const val preferencesName = "nuvio_local_watch_history"
    private const val keyPrefix = "profile_history_"

    private var preferences: SharedPreferences? = null

    fun initialize(context: Context) {
        preferences = context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
    }

    actual fun loadProfile(profileIndex: Int): String? =
        preferences?.getString("$keyPrefix$profileIndex", null)

    actual fun saveProfile(profileIndex: Int, payload: String) {
        preferences
            ?.edit()
            ?.putString("$keyPrefix$profileIndex", payload)
            ?.apply()
    }

    actual fun clearProfile(profileIndex: Int) {
        preferences
            ?.edit()
            ?.remove("$keyPrefix$profileIndex")
            ?.apply()
    }

    actual fun loadAllProfileIndices(): List<Int> =
        preferences?.all?.keys
            ?.filter { it.startsWith(keyPrefix) }
            ?.mapNotNull { it.removePrefix(keyPrefix).toIntOrNull() }
            ?.sorted()
            ?: emptyList()
}
