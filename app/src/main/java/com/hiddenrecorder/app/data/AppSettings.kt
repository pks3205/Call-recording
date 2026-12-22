package com.hiddenrecorder.app.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri

/**
 * App settings: folder, stealth, PIN, recording mode.
 * Simple SharedPreferences — no database needed.
 */
class AppSettings(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS = "hidden_recorder_settings"
        private const val KEY_FOLDER_URI = "folder_uri"
        private const val KEY_AUTO_RECORD = "auto_record"
        private const val KEY_STEALTH = "stealth"
        private const val KEY_DISGUISE = "disguise" // "none" | "calculator" | "notes"
        private const val KEY_PIN = "pin"
        private const val KEY_PIN_ENABLED = "pin_enabled"
        private const val KEY_MODE = "mode" // ALL | ONLY_SELECTED | EXCLUDE_SELECTED
        private const val KEY_AUDIO_SOURCE = "audio_source" // AUTO | VOICE_CALL | MIC_SPEAKER
        private const val KEY_BOOT_START = "boot_start"
        private const val KEY_SPEAKER_ON = "speaker_on"
        private const val KEY_QUALITY = "quality" // LOW | MEDIUM | HIGH
    }

    enum class RecordMode { ALL, ONLY_SELECTED, EXCLUDE_SELECTED }
    enum class AudioSource { AUTO, VOICE_CALL, MIC_SPEAKER }
    enum class Quality { LOW, MEDIUM, HIGH }

    // ---- Folder (SAF tree URI chosen by user) ----
    var folderUri: Uri?
        get() = prefs.getString(KEY_FOLDER_URI, null)?.let { Uri.parse(it) }
        set(value) = prefs.edit().putString(KEY_FOLDER_URI, value?.toString()).apply()

    // ---- Toggles ----
    var autoRecord: Boolean
        get() = prefs.getBoolean(KEY_AUTO_RECORD, true)
        set(v) = prefs.edit().putBoolean(KEY_AUTO_RECORD, v).apply()

    var stealth: Boolean
        get() = prefs.getBoolean(KEY_STEALTH, false)
        set(v) = prefs.edit().putBoolean(KEY_STEALTH, v).apply()

    var disguise: String
        get() = prefs.getString(KEY_DISGUISE, "calculator") ?: "calculator"
        set(v) = prefs.edit().putString(KEY_DISGUISE, v).apply()

    var bootStart: Boolean
        get() = prefs.getBoolean(KEY_BOOT_START, false)
        set(v) = prefs.edit().putBoolean(KEY_BOOT_START, v).apply()

    var speakerOn: Boolean
        get() = prefs.getBoolean(KEY_SPEAKER_ON, true)
        set(v) = prefs.edit().putBoolean(KEY_SPEAKER_ON, v).apply()

    // ---- PIN ----
    var pinEnabled: Boolean
        get() = prefs.getBoolean(KEY_PIN_ENABLED, false)
        set(v) = prefs.edit().putBoolean(KEY_PIN_ENABLED, v).apply()

    var pin: String?
        get() = prefs.getString(KEY_PIN, null)
        set(v) = prefs.edit().putString(KEY_PIN, v).apply()

    // ---- Mode / source / quality ----
    var mode: RecordMode
        get() = try {
            RecordMode.valueOf(prefs.getString(KEY_MODE, "ALL") ?: "ALL")
        } catch (e: Exception) {
            RecordMode.ALL
        }
        set(v) = prefs.edit().putString(KEY_MODE, v.name).apply()

    var audioSource: AudioSource
        get() = try {
            AudioSource.valueOf(prefs.getString(KEY_AUDIO_SOURCE, "AUTO") ?: "AUTO")
        } catch (e: Exception) {
            AudioSource.AUTO
        }
        set(v) = prefs.edit().putString(KEY_AUDIO_SOURCE, v.name).apply()

    var quality: Quality
        get() = try {
            Quality.valueOf(prefs.getString(KEY_QUALITY, "MEDIUM") ?: "MEDIUM")
        } catch (e: Exception) {
            Quality.MEDIUM
        }
        set(v) = prefs.edit().putString(KEY_QUALITY, v.name).apply()
}
