package com.komikreader.app.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Menyimpan alamat URL katalog server pribadi milik pengguna.
 */
class ServerPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _serverUrl = MutableStateFlow(prefs.getString(KEY_SERVER_URL, "") ?: "")
    val serverUrl: StateFlow<String> = _serverUrl.asStateFlow()

    fun saveServerUrl(url: String) {
        val cleaned = url.trim().trimEnd('/')
        _serverUrl.value = cleaned
        prefs.edit().putString(KEY_SERVER_URL, cleaned).apply()
    }

    companion object {
        private const val PREFS_NAME = "komik_reader_prefs"
        private const val KEY_SERVER_URL = "personal_server_url"
    }
}
