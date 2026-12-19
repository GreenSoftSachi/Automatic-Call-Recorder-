package com.greensoft.callrecorder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat

class CallStateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return

        val prefs = context.getSharedPreferences("call_rec_prefs", Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean("auto_record_enabled", true)
        if (!enabled) return

        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        @Suppress("DEPRECATION")
        val incomingNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)

        if (!incomingNumber.isNullOrBlank()) {
            prefs.edit().putString("last_number", incomingNumber).apply()
        }

        when (state) {
            TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                val number = incomingNumber ?: prefs.getString("last_number", "Unknown") ?: "Unknown"
                val svc = Intent(context, CallRecorderService::class.java).apply {
                    action = CallRecorderService.ACTION_START
                    putExtra(CallRecorderService.EXTRA_PHONE_NUMBER, number)
                }
                ContextCompat.startForegroundService(context, svc)
            }
            TelephonyManager.EXTRA_STATE_IDLE -> {
                val svc = Intent(context, CallRecorderService::class.java).apply {
                    action = CallRecorderService.ACTION_STOP
                }
                context.startService(svc)
            }
        }
    }
}
