package com.reactnativebackgroundlivetracking

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

class BootCompletedReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
    val prefs = TrackingPreferences(context.applicationContext)
    if (!prefs.isTrackingActive || !prefs.autoStartOnBoot) return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      // Foreground service from boot: ensure manifest permission is present
    }
    try {
      LocationForegroundService.start(context.applicationContext)
    } catch (_: Exception) {
    }
  }
}
