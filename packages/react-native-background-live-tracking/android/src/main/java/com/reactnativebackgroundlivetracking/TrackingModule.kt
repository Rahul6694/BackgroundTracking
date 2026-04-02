package com.reactnativebackgroundlivetracking

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.bridge.ReactContextBaseJavaModule
import com.facebook.react.bridge.ReactMethod
import com.facebook.react.module.annotations.ReactModule
import org.json.JSONObject

@ReactModule(name = RNBackgroundLiveTrackingModule.NAME)
class RNBackgroundLiveTrackingModule(
  private val reactContext: ReactApplicationContext,
) : ReactContextBaseJavaModule(reactContext) {

  override fun getName(): String = NAME

  override fun initialize() {
    super.initialize()
    TrackingEventBridge.reactContext = reactContext
  }

  override fun invalidate() {
    TrackingEventBridge.reactContext = null
    super.invalidate()
  }

  @ReactMethod
  fun startTracking(configJson: String, promise: Promise) {
    try {
      if (!hasFineLocation()) {
        promise.reject(
          "E_PERMISSION",
          "ACCESS_FINE_LOCATION is required. Request it from JavaScript before starting.",
        )
        return
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !hasBackgroundLocation()) {
        promise.reject(
          "E_PERMISSION",
          "ACCESS_BACKGROUND_LOCATION is required for tracking when the app is killed (Android 10+).",
        )
        return
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasPostNotifications()) {
        promise.reject(
          "E_PERMISSION",
          "POST_NOTIFICATIONS is required to show the foreground service notification (Android 13+).",
        )
        return
      }

      val json = JSONObject(configJson)
      val driverId = json.getString("driverId")
      val intervalMs = json.getLong("intervalMs")
      val serverUrl = json.getString("serverUrl")
      val socketUrl =
        when {
          !json.has("socketUrl") || json.isNull("socketUrl") -> null
          else -> json.getString("socketUrl").takeIf { it.isNotBlank() }
        }
      val socketTransportJs =
        when {
          !json.has("socketTransport") || json.isNull("socketTransport") -> null
          else -> json.getString("socketTransport").takeIf { it.isNotBlank() }
        }
      val notificationTitle = json.getString("notificationTitle")
      val notificationBody = json.getString("notificationBody")
      val autoStartOnBoot = json.optBoolean("autoStartOnBoot", true)
      val restHeaders =
        if (json.has("restHeaders")) json.getJSONObject("restHeaders").toString() else "{}"

      val notificationMapPreview = json.optBoolean("notificationMapPreview", false)
      val staticMapsApiKey =
        if (json.has("googleStaticMapsApiKey")) {
          json.optString("googleStaticMapsApiKey", "")
        } else {
          ""
        }

      val prefs = TrackingPreferences(reactContext)
      prefs.driverId = driverId
      prefs.intervalMs = intervalMs.coerceAtLeast(1000L)
      prefs.serverUrl = serverUrl
      prefs.socketUrl = socketUrl
      prefs.socketTransport = resolveTransport(socketUrl, socketTransportJs)
      prefs.notificationTitle = notificationTitle
      prefs.notificationBody = notificationBody
      prefs.autoStartOnBoot = autoStartOnBoot
      prefs.restHeadersJson = restHeaders
      prefs.notificationMapPreview = notificationMapPreview
      prefs.staticMapsApiKey = staticMapsApiKey
      if (json.has("pickup") && !json.isNull("pickup")) {
        val pu = json.getJSONObject("pickup")
        prefs.pickupLatitude = pu.getDouble("latitude")
        prefs.pickupLongitude = pu.getDouble("longitude")
        prefs.hasPickup = true
      } else {
        prefs.hasPickup = false
      }
      prefs.isTrackingActive = true

      LocationForegroundService.start(reactContext.applicationContext)
      TrackingEventBridge.emitStatus(true)
      promise.resolve(null)
    } catch (e: Exception) {
      promise.reject("E_START", e.message, e)
    }
  }

  @ReactMethod
  fun stopTracking(promise: Promise) {
    try {
      val prefs = TrackingPreferences(reactContext)
      prefs.clearTrackingFlag()
      LocationForegroundService.stop(reactContext.applicationContext)
      TrackingEventBridge.emitStatus(false)
      promise.resolve(null)
    } catch (e: Exception) {
      promise.reject("E_STOP", e.message, e)
    }
  }

  @ReactMethod
  fun isTracking(promise: Promise) {
    promise.resolve(TrackingPreferences(reactContext).isTrackingActive)
  }

  @ReactMethod
  fun openBatteryOptimizationSettings(promise: Promise) {
    try {
      val intent =
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
          data = Uri.parse("package:${reactContext.packageName}")
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      reactContext.startActivity(intent)
      promise.resolve(null)
    } catch (e: Exception) {
      try {
        val fallback =
          Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", reactContext.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          }
        reactContext.startActivity(fallback)
        promise.resolve(null)
      } catch (e2: Exception) {
        promise.reject("E_BATTERY", e2.message, e2)
      }
    }
  }

  private fun resolveTransport(socketUrl: String?, jsTransport: String?): String {
    if (socketUrl.isNullOrBlank()) return "rest"
    if (!jsTransport.isNullOrBlank()) {
      return when (jsTransport.lowercase()) {
        "socket.io" -> "socket.io"
        "websocket" -> "websocket"
        else -> "websocket"
      }
    }
    return if (
      socketUrl.contains("/socket.io", ignoreCase = true) ||
        socketUrl.contains("socket.io", ignoreCase = true)
    ) {
      "socket.io"
    } else {
      "websocket"
    }
  }

  private fun hasFineLocation(): Boolean {
    return ContextCompat.checkSelfPermission(
      reactContext,
      Manifest.permission.ACCESS_FINE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED
  }

  private fun hasBackgroundLocation(): Boolean {
    return ContextCompat.checkSelfPermission(
      reactContext,
      Manifest.permission.ACCESS_BACKGROUND_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED
  }

  private fun hasPostNotifications(): Boolean {
    return ContextCompat.checkSelfPermission(
      reactContext,
      Manifest.permission.POST_NOTIFICATIONS,
    ) == PackageManager.PERMISSION_GRANTED
  }

  companion object {
    const val NAME = "RNBackgroundLiveTracking"
  }
}
