package com.hiddenrecorder.app.recorder

import android.content.Context
import android.media.AudioManager
import android.media.MediaRecorder
import android.os.Build
import com.hiddenrecorder.app.data.AppSettings
import com.hiddenrecorder.app.util.FileHelper
import java.io.File

/**
 * Call audio recorder.
 *
 * IMPORTANT Android limitation (Android 10+):
 * True two-way call recording via AudioSource.VOICE_CALL is restricted
 * by Google to pre-installed system apps / default dialer. Third-party
 * apps usually get SecurityException or silent/empty audio.
 *
 * This recorder therefore tries in order:
 *  1. VOICE_CALL  (works on rooted devices / older Android / some OEMs)
 *  2. VOICE_COMMUNICATION with speakerphone ON (works on most phones:
 *     mic captures both sides through the speaker — no root needed)
 *
 * No beep, no vibration, no Toast during recording — silent by design.
 */
class AudioRecorder(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var tempFile: File? = null
    private var currentNumber: String? = null
    private var currentDirection: String = "unknown"
    private var audioManager: AudioManager? = null
    private var prevSpeakerOn: Boolean = false

    val isRecording: Boolean get() = recorder != null

    @Synchronized
    fun start(number: String?, direction: String): Boolean {
        if (recorder != null) return true
        currentNumber = number
        currentDirection = direction
        val settings = AppSettings(context)

        val sourcesToTry = when (settings.audioSource) {
            AppSettings.AudioSource.VOICE_CALL -> listOf(MediaRecorder.AudioSource.VOICE_CALL)
            AppSettings.AudioSource.MIC_SPEAKER -> listOf(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                MediaRecorder.AudioSource.MIC
            )
            AppSettings.AudioSource.AUTO -> listOf(
                MediaRecorder.AudioSource.VOICE_CALL,
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                MediaRecorder.AudioSource.MIC
            )
        }

        for (source in sourcesToTry) {
            try {
                if (startWithSource(source, settings)) return true
            } catch (e: Exception) {
                cleanupRecorder()
            }
        }
        return false
    }

    private fun startWithSource(source: Int, settings: AppSettings): Boolean {
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        val tmp = FileHelper.tempFile(context, currentNumber, currentDirection)

        mr.setAudioSource(source)
        mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        when (settings.quality) {
            AppSettings.Quality.LOW -> {
                mr.setAudioSamplingRate(16000)
                mr.setAudioEncodingBitRate(32000)
            }
            AppSettings.Quality.HIGH -> {
                mr.setAudioSamplingRate(44100)
                mr.setAudioEncodingBitRate(128000)
            }
            AppSettings.Quality.MEDIUM -> {
                mr.setAudioSamplingRate(44100)
                mr.setAudioEncodingBitRate(64000)
            }
        }
        mr.setOutputFile(tmp.absolutePath)
        mr.prepare()
        mr.start()

        // Speakerphone ON for MIC mode so both sides are captured.
        // Only for non-VOICE_CALL sources.
        if (source != MediaRecorder.AudioSource.VOICE_CALL && settings.speakerOn) {
            audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            audioManager?.let {
                prevSpeakerOn = it.isSpeakerphoneOn
                it.isSpeakerphoneOn = true
                it.mode = AudioManager.MODE_IN_COMMUNICATION
            }
        }

        recorder = mr
        tempFile = tmp
        return true
    }

    @Synchronized
    fun stop(): String? {
        val mr = recorder ?: return null
        val tmp = tempFile
        try {
            try {
                mr.stop()
            } catch (e: Exception) {
            }
            try {
                mr.reset()
            } catch (e: Exception) {
            }
            mr.release()
        } catch (e: Exception) {
        } finally {
            recorder = null
            // Restore speaker state
            try {
                audioManager?.isSpeakerphoneOn = prevSpeakerOn
            } catch (e: Exception) {
            }
            audioManager = null
        }

        if (tmp != null && tmp.exists() && tmp.length() > 0) {
            val savedName = FileHelper.saveToTarget(context, tmp, currentNumber, currentDirection)
            try {
                tmp.delete()
            } catch (e: Exception) {
            }
            return savedName
        }
        return null
    }

    private fun cleanupRecorder() {
        try {
            recorder?.reset()
            recorder?.release()
        } catch (e: Exception) {
        }
        recorder = null
        tempFile = null
    }
}
