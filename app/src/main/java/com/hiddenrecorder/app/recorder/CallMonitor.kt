package com.hiddenrecorder.app.recorder

import android.content.Context
import android.os.Build
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import com.hiddenrecorder.app.data.AppSettings
import com.hiddenrecorder.app.data.NumberStore

/**
 * Listens to call state silently and starts/stops recording.
 * No UI, no popup, no beep during call.
 *
 * - Android 12+ (API 31+): TelephonyCallback
 * - Older: PhoneStateListener (deprecated but still works on API 26-30)
 */
class CallMonitor(
    private val context: Context,
    private val recorder: AudioRecorder
) {

    private var telephony: TelephonyManager? = null
    private var callback: TelephonyCallback? = null
    private var listener: PhoneStateListener? = null

    private var ringingNumber: String? = null
    private var isIncoming: Boolean = false
    private var callActive: Boolean = false

    fun startListening() {
        telephony = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val cb = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                    override fun onCallStateChanged(state: Int, phoneNumber: String) {
                        handleState(state, phoneNumber)
                    }
                }
                callback = cb
                telephony?.registerTelephonyCallback(
                    context.mainExecutor,
                    cb
                )
            } else {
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
            }
        } catch (e: SecurityException) {
            // READ_PHONE_STATE not granted yet
        } catch (e: Exception) {
        }
    }

    fun stopListening() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && callback != null) {
                telephony?.unregisterTelephonyCallback(callback!!)
            } else if (listener != null) {
                @Suppress("DEPRECATION")
                telephony?.listen(listener, PhoneStateListener.LISTEN_NONE)
            }
        } catch (e: Exception) {
        }
        callback = null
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
