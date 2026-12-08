package com.example.fajralarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val svc = Intent(context, AlarmService::class.java)
            .putExtra("offset", intent.getIntExtra("offset", 0))
        ContextCompat.startForegroundService(context, svc)
    }
}
