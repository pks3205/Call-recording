package com.hiddenrecorder.app.recorder

import android.content.Context
import android.telephony.PhoneStateListener
import android.telephony.TelephonyManager
import com.hiddenrecorder.app.data.AppSettings
import com.hiddenrecorder.app.data.NumberStore

/**
 * Listens to call state silently and starts/stops recording.
 * No UI, no popup, no beep during call.
 *
 * Uses PhoneStateListener for all API levels (26+). It is deprecated
 * in favour of TelephonyCallback on API 31+, but listen() still
 * delivers LISTEN_CALL_STATE events on modern Android, and its
 * override signature is stable across API levels — unlike
 * TelephonyCallback.CallStateListener whose signature differs
 * between stub versions and broke compilation.
 */
class CallMonitor(
    private val context: Context,
    private val recorder: AudioRecorder
) {

    private var telephony: TelephonyManager? = null
    private var listener: PhoneStateListener? = null

    private var ringingNumber: String? = null
    private var isIncoming: Boolean = false
    private var callActive: Boolean = false

    fun startListening() {
        telephony = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager ?: return
        try {
            @Suppress("DEPRECATION")
            val l = object : PhoneStateListener() {
                @Deprecated("Deprecated in Java")
                override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                    handleState(state, phoneNumber ?: "")
                }
            }
            listener = l
            @Suppress("DEPRECATION")
            telephony?.listen(l, PhoneStateListener.LISTEN_CALL_STATE)
        } catch (e: SecurityException) {
            // READ_PHONE_STATE not granted yet
        } catch (e: Exception) {
        }
    }

    fun stopListening() {
        try {
            if (listener != null) {
                @Suppress("DEPRECATION")
                telephony?.listen(listener, PhoneStateListener.LISTEN_NONE)
            }
        } catch (e: Exception) {
        }
        listener = null
        telephony = null
    }

    private fun handleState(state: Int, phoneNumber: String) {
        when (state) {
            TelephonyManager.CALL_STATE_RINGING -> {
                ringingNumber = phoneNumber.ifBlank { ringingNumber }
                isIncoming = true
                callActive = false
            }
            TelephonyManager.CALL_STATE_OFFHOOK -> {
                if (!callActive) {
                    callActive = true
                    val number = ringingNumber ?: phoneNumber.ifBlank { null }
                    val direction = if (isIncoming) "incoming" else "outgoing"
                    // Check selected-number filter BEFORE recording
                    val settings = AppSettings(context)
                    val store = NumberStore(context)
                    if (store.shouldRecord(number, settings.mode)) {
                        recorder.start(number, direction)
                    }
                }
            }
            TelephonyManager.CALL_STATE_IDLE -> {
                if (callActive || recorder.isRecording) {
                    recorder.stop()
                }
                callActive = false
                ringingNumber = null
                isIncoming = false
            }
        }
    }
}
