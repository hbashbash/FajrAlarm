package com.example.fajralarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        Thread {
            try { FajrScheduler.scheduleAll(context.applicationContext) } catch (_: Exception) {}
            pending.finish()
        }.start()
    }
}
