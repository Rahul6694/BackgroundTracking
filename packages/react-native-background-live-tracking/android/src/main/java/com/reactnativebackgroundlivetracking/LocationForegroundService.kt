package com.reactnativebackgroundlivetracking

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.graphics.Bitmap
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import java.util.concurrent.Executors
import org.json.JSONObject

class LocationForegroundService : Service() {
  private val executor = Executors.newSingleThreadExecutor()
  private val staticMapExecutor = Executors.newSingleThreadExecutor()
  private val mainHandler = Handler(Looper.getMainLooper())
  private var locationCallback: LocationCallback? = null
  private var networkClient: LocationNetworkClient? = null
  private var queueStore: LocationQueueStore? = null

  private var lastStaticMapFetchMs = 0L
  private val flushRunnable =
    object : Runnable {
      override fun run() {
        executor.execute {
          try {
            networkClient?.flushQueue()
          } catch (_: Exception) {
          }
        }
        mainHandler.postDelayed(this, QUEUE_FLUSH_INTERVAL_MS)
      }
    }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent?.action == ACTION_STOP) {
      shutdown()
      return START_NOT_STICKY
    }

    val prefs = TrackingPreferences(this)
    if (!prefs.isTrackingActive) {
      stopSelf()
      return START_NOT_STICKY
    }

    queueStore = LocationQueueStore(this)
    networkClient = LocationNetworkClient(this, prefs, queueStore!!)
    networkClient?.connectSocketsIfNeeded()

    ensureNotificationChannel(prefs)
    val notification = buildNotification(prefs, mapBitmap = null)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      startForeground(
        NOTIFICATION_ID,
        notification,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
      )
    } else {
      startForeground(NOTIFICATION_ID, notification)
    }

    requestLocationUpdates(prefs)
    mainHandler.removeCallbacks(flushRunnable)
    mainHandler.post(flushRunnable)

    return START_STICKY
  }

  override fun onDestroy() {
    mainHandler.removeCallbacks(flushRunnable)
    shutdownLocationUpdates()
    networkClient?.disconnectSockets()
    super.onDestroy()
  }

  private fun shutdown() {
    mainHandler.removeCallbacks(flushRunnable)
    shutdownLocationUpdates()
    networkClient?.disconnectSockets()
    staticMapExecutor.shutdownNow()
    stopForeground(STOP_FOREGROUND_REMOVE)
    stopSelf()
  }

  private fun useMapStyleChannel(prefs: TrackingPreferences): Boolean {
    return prefs.notificationMapPreview && prefs.staticMapsApiKey.isNotBlank()
  }

  private fun ensureNotificationChannel(prefs: TrackingPreferences) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val nm = getSystemService(NotificationManager::class.java)
    val low =
      NotificationChannel(
        getString(R.string.rn_blt_channel_id),
        getString(R.string.rn_blt_channel_name),
        NotificationManager.IMPORTANCE_LOW,
      )
    nm.createNotificationChannel(low)
    val map =
      NotificationChannel(
        getString(R.string.rn_blt_channel_id_map),
        getString(R.string.rn_blt_channel_name_map),
        NotificationManager.IMPORTANCE_DEFAULT,
      )
    nm.createNotificationChannel(map)
  }

  private fun notificationChannelId(prefs: TrackingPreferences): String {
    return if (useMapStyleChannel(prefs)) {
      getString(R.string.rn_blt_channel_id_map)
    } else {
      getString(R.string.rn_blt_channel_id)
    }
  }

  private fun buildNotification(
    prefs: TrackingPreferences,
    mapBitmap: Bitmap?,
  ): Notification {
    val channelId = notificationChannelId(prefs)
    val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
    val pendingIntent =
      PendingIntent.getActivity(
        this,
        0,
        launchIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    val priority =
      if (useMapStyleChannel(prefs)) {
        NotificationCompat.PRIORITY_DEFAULT
      } else {
        NotificationCompat.PRIORITY_LOW
      }
    val builder =
      NotificationCompat.Builder(this, channelId)
        .setContentTitle(prefs.notificationTitle)
        .setContentText(prefs.notificationBody)
        .setSmallIcon(android.R.drawable.ic_menu_mylocation)
        .setOngoing(true)
        .setContentIntent(pendingIntent)
        .setCategory(NotificationCompat.CATEGORY_SERVICE)
        .setPriority(priority)

    if (mapBitmap != null) {
      builder.setLargeIcon(mapBitmap)
      builder.setStyle(
        NotificationCompat.BigPictureStyle()
          .bigPicture(mapBitmap)
          .setSummaryText(prefs.notificationBody),
      )
    }
    return builder.build()
  }

  private fun requestLocationUpdates(prefs: TrackingPreferences) {
    shutdownLocationUpdates()
    val interval = prefs.intervalMs.coerceIn(1000L, 60_000L)
    val request =
      LocationRequest.Builder(Priority.PRIORITY_BALANCED_POWER_ACCURACY, interval)
        .setMinUpdateIntervalMillis((interval / 2).coerceAtLeast(1000L))
        .setMaxUpdateDelayMillis(interval * 2)
        .setWaitForAccurateLocation(false)
        .build()

    val fused = LocationServices.getFusedLocationProviderClient(this)
    locationCallback =
      object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
          val loc = result.lastLocation ?: return
          executor.execute { handleLocation(loc, prefs) }
        }
      }
    try {
      fused.requestLocationUpdates(
        request,
        locationCallback!!,
        Looper.getMainLooper(),
      )
    } catch (_: SecurityException) {
      stopSelf()
    }
  }

  private fun handleLocation(location: Location, prefs: TrackingPreferences) {
    val ts = System.currentTimeMillis()
    val json =
      JSONObject()
        .put("latitude", location.latitude)
        .put("longitude", location.longitude)
        .put("timestamp", ts)
        .put("driverId", prefs.driverId)
        .put("accuracy", location.accuracy.toDouble())
        .put("speed", location.speed.toDouble())
        .put("bearing", location.bearing.toDouble())
        .toString()

    TrackingEventBridge.emitLocation(
      location.latitude,
      location.longitude,
      ts,
      prefs.driverId,
      location.accuracy,
      location.speed,
      location.bearing,
    )

    networkClient?.sendLocationJson(json)
    maybeRefreshMapNotification(location, prefs)
  }

  /**
   * Android cannot embed a live MapView in a notification (unlike iOS Live Activities). This uses
   * Google Static Maps to show a periodically refreshed image in the expanded notification.
   */
  private fun maybeRefreshMapNotification(location: Location, prefs: TrackingPreferences) {
    if (!prefs.notificationMapPreview || prefs.staticMapsApiKey.isBlank()) return
    staticMapExecutor.execute {
      val now = System.currentTimeMillis()
      if (now - lastStaticMapFetchMs < STATIC_MAP_MIN_INTERVAL_MS) return@execute
      val plat = if (prefs.hasPickup) prefs.pickupLatitude else null
      val plng = if (prefs.hasPickup) prefs.pickupLongitude else null
      val bmp =
        StaticMapFetcher.fetch(
          location.latitude,
          location.longitude,
          plat,
          plng,
          prefs.staticMapsApiKey,
        )
          ?: return@execute
      lastStaticMapFetchMs = System.currentTimeMillis()
      mainHandler.post {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, buildNotification(prefs, bmp))
      }
    }
  }

  private fun shutdownLocationUpdates() {
    locationCallback?.let { cb ->
      try {
        LocationServices.getFusedLocationProviderClient(this).removeLocationUpdates(cb)
      } catch (_: Exception) {
      }
    }
    locationCallback = null
  }

  companion object {
    private const val NOTIFICATION_ID = 90421
    private const val QUEUE_FLUSH_INTERVAL_MS = 30_000L
    /** Limits Static Maps quota / network; expanded notification still updates on this cadence. */
    private const val STATIC_MAP_MIN_INTERVAL_MS = 45_000L
    const val ACTION_STOP = "com.reactnativebackgroundlivetracking.action.STOP"

    fun start(context: Context) {
      val i = Intent(context, LocationForegroundService::class.java)
      ContextCompat.startForegroundService(context, i)
    }

    fun stop(context: Context) {
      val i =
        Intent(context, LocationForegroundService::class.java).apply {
          action = ACTION_STOP
        }
      context.startService(i)
    }
  }
}
