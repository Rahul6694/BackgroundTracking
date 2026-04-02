package com.reactnativebackgroundlivetracking

import android.os.Handler
import android.os.Looper
import com.facebook.react.bridge.Arguments
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.modules.core.DeviceEventManagerModule

internal object TrackingEventBridge {
  @Volatile
  var reactContext: ReactApplicationContext? = null

  private val mainHandler = Handler(Looper.getMainLooper())

  fun emitLocation(
    latitude: Double,
    longitude: Double,
    timestamp: Long,
    driverId: String,
    accuracy: Float,
    speed: Float,
    bearing: Float,
  ) {
    val ctx = reactContext ?: return
    val map =
      Arguments.createMap().apply {
        putDouble("latitude", latitude)
        putDouble("longitude", longitude)
        putDouble("timestamp", timestamp.toDouble())
        putString("driverId", driverId)
        putDouble("accuracy", accuracy.toDouble())
        putDouble("speed", speed.toDouble())
        putDouble("bearing", bearing.toDouble())
      }
    mainHandler.post {
      try {
        ctx
          .getJSModule(DeviceEventManagerModule.RCTDeviceEventEmitter::class.java)
          .emit("RNBackgroundLiveTracking_location", map)
      } catch (_: Exception) {
        // Bridge may be torn down
      }
    }
  }

  fun emitStatus(active: Boolean) {
    val ctx = reactContext ?: return
    val map = Arguments.createMap().apply { putBoolean("active", active) }
    mainHandler.post {
      try {
        ctx
          .getJSModule(DeviceEventManagerModule.RCTDeviceEventEmitter::class.java)
          .emit("RNBackgroundLiveTracking_status", map)
      } catch (_: Exception) {
      }
    }
  }
}
