package com.komikreader.app.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Menyimpan konfigurasi server comic-api (URL dasar + source aktif).
 */
class ApiPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _baseUrl = MutableStateFlow(prefs.getString(KEY_BASE_URL, null)?.takeIf { it.isNotBlank() } ?: DEFAULT_BASE_URL)
    val baseUrl: StateFlow<String> = _baseUrl.asStateFlow()

    private val _source = MutableStateFlow(prefs.getString(KEY_SOURCE, null)?.takeIf { it.isNotBlank() } ?: "shinigami")
    val source: StateFlow<String> = _source.asStateFlow()

    fun saveBaseUrl(url: String) {
        val cleaned = url.trim().trimEnd('/').ifBlank { DEFAULT_BASE_URL }
        _baseUrl.value = cleaned
        prefs.edit().putString(KEY_BASE_URL, cleaned).apply()
    }

    fun saveSource(source: String) {
        val cleaned = source.trim().ifBlank { "shinigami" }
        _source.value = cleaned
        prefs.edit().putString(KEY_SOURCE, cleaned).apply()
    }

    companion object {
        private const val PREFS_NAME = "komik_reader_prefs"
        private const val KEY_BASE_URL = "comic_api_base_url"
        private const val KEY_SOURCE = "comic_api_source"

        /** Emulator Android memetakan 10.0.2.2 ke localhost komputer. Untuk HP fisik ganti ke IP LAN. */
        const val DEFAULT_BASE_URL = "http://10.0.2.2:4100"
    }
}
