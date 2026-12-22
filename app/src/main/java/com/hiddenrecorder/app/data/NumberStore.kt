package com.hiddenrecorder.app.data

import android.content.Context
import android.content.SharedPreferences

/**
 * Selected numbers list (allowlist / blocklist depending on mode).
 * Numbers are normalized: digits only, last 10 digits compared
 * so +91 / 0 prefixes don't break matching.
 */
class NumberStore(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS = "hidden_recorder_numbers"
        private const val KEY_NUMBERS = "numbers"
    }

    fun getAll(): List<String> =
        prefs.getStringSet(KEY_NUMBERS, emptySet())?.toList()?.sorted() ?: emptyList()

    fun add(number: String) {
        val n = normalize(number)
        if (n.isEmpty()) return
        val set = prefs.getStringSet(KEY_NUMBERS, emptySet())?.toMutableSet() ?: mutableSetOf()
        set.add(n)
        prefs.edit().putStringSet(KEY_NUMBERS, set).apply()
    }

    fun remove(number: String) {
        val n = normalize(number)
        val set = prefs.getStringSet(KEY_NUMBERS, emptySet())?.toMutableSet() ?: mutableSetOf()
        set.remove(n)
        // also try raw variants
        set.remove(number)
        prefs.edit().putStringSet(KEY_NUMBERS, set).apply()
    }

    fun clear() {
        prefs.edit().remove(KEY_NUMBERS).apply()
    }

    fun contains(number: String?): Boolean {
        if (number.isNullOrBlank()) return false
        val n = normalize(number)
        if (n.isEmpty()) return false
        return getAll().any { normalize(it) == n }
    }

    /**
     * Decide whether to record this number given current mode.
     * - ALL: always record
     * - ONLY_SELECTED: record only if number is in list
     * - EXCLUDE_SELECTED: record unless number is in list
     * Unknown/private numbers (empty): recorded only in ALL and EXCLUDE modes.
     */
    fun shouldRecord(number: String?, mode: AppSettings.RecordMode): Boolean {
        return when (mode) {
            AppSettings.RecordMode.ALL -> true
            AppSettings.RecordMode.ONLY_SELECTED -> contains(number)
            AppSettings.RecordMode.EXCLUDE_SELECTED -> !contains(number)
        }
    }

    companion object {
        /** Keep digits only; compare on last 10 digits (Indian numbers). */
        fun normalize(raw: String?): String {
            if (raw.isNullOrBlank()) return ""
            val digits = raw.filter { it.isDigit() }
            return if (digits.length > 10) digits.takeLast(10) else digits
        }

        fun display(raw: String): String = raw.trim()
    }
}
