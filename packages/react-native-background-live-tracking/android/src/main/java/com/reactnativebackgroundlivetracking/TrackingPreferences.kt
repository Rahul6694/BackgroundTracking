package com.reactnativebackgroundlivetracking

import android.content.Context

internal class TrackingPreferences(context: Context) {
  private val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

  var isTrackingActive: Boolean
    get() = p.getBoolean(KEY_ACTIVE, false)
    set(value) = p.edit().putBoolean(KEY_ACTIVE, value).apply()

  var autoStartOnBoot: Boolean
    get() = p.getBoolean(KEY_AUTO_BOOT, true)
    set(value) = p.edit().putBoolean(KEY_AUTO_BOOT, value).apply()

  var driverId: String
    get() = p.getString(KEY_DRIVER_ID, "") ?: ""
    set(value) = p.edit().putString(KEY_DRIVER_ID, value).apply()

  var intervalMs: Long
    get() = p.getLong(KEY_INTERVAL_MS, 5000L)
    set(value) = p.edit().putLong(KEY_INTERVAL_MS, value).apply()

  var serverUrl: String
    get() = p.getString(KEY_SERVER_URL, "") ?: ""
    set(value) = p.edit().putString(KEY_SERVER_URL, value).apply()

  var socketUrl: String?
    get() = p.getString(KEY_SOCKET_URL, null)
    set(value) = p.edit().putString(KEY_SOCKET_URL, value).apply()

  /** rest | websocket | socket.io */
  var socketTransport: String
    get() = p.getString(KEY_SOCKET_TRANSPORT, "rest") ?: "rest"
    set(value) = p.edit().putString(KEY_SOCKET_TRANSPORT, value).apply()

  var notificationTitle: String
    get() = p.getString(KEY_NOTIF_TITLE, "Driver tracking") ?: "Driver tracking"
    set(value) = p.edit().putString(KEY_NOTIF_TITLE, value).apply()

  var notificationBody: String
    get() = p.getString(KEY_NOTIF_BODY, "") ?: ""
    set(value) = p.edit().putString(KEY_NOTIF_BODY, value).apply()

  var restHeadersJson: String
    get() = p.getString(KEY_REST_HEADERS, "{}") ?: "{}"
    set(value) = p.edit().putString(KEY_REST_HEADERS, value).apply()

  /** When true, notification expanded view shows a Static Maps image (requires API key). */
  var notificationMapPreview: Boolean
    get() = p.getBoolean(KEY_MAP_PREVIEW, false)
    set(value) = p.edit().putBoolean(KEY_MAP_PREVIEW, value).apply()

  var staticMapsApiKey: String
    get() = p.getString(KEY_STATIC_MAP_KEY, "") ?: ""
    set(value) = p.edit().putString(KEY_STATIC_MAP_KEY, value).apply()

  var hasPickup: Boolean
    get() = p.getBoolean(KEY_HAS_PICKUP, false)
    set(value) = p.edit().putBoolean(KEY_HAS_PICKUP, value).apply()

  var pickupLatitude: Double
    get() =
      java.lang.Double.longBitsToDouble(
        p.getLong(KEY_PICKUP_LAT_BITS, 0L),
      )
    set(value) =
      p.edit().putLong(KEY_PICKUP_LAT_BITS, java.lang.Double.doubleToRawLongBits(value)).apply()

  var pickupLongitude: Double
    get() =
      java.lang.Double.longBitsToDouble(
        p.getLong(KEY_PICKUP_LNG_BITS, 0L),
      )
    set(value) =
      p.edit().putLong(KEY_PICKUP_LNG_BITS, java.lang.Double.doubleToRawLongBits(value)).apply()

  fun clearTrackingFlag() {
    p.edit().putBoolean(KEY_ACTIVE, false).apply()
  }

  companion object {
    private const val PREFS = "rn_blt_prefs"
    private const val KEY_ACTIVE = "tracking_active"
    private const val KEY_AUTO_BOOT = "auto_boot"
    private const val KEY_DRIVER_ID = "driver_id"
    private const val KEY_INTERVAL_MS = "interval_ms"
    private const val KEY_SERVER_URL = "server_url"
    private const val KEY_SOCKET_URL = "socket_url"
    private const val KEY_SOCKET_TRANSPORT = "socket_transport"
    private const val KEY_NOTIF_TITLE = "notif_title"
    private const val KEY_NOTIF_BODY = "notif_body"
    private const val KEY_REST_HEADERS = "rest_headers_json"
    private const val KEY_MAP_PREVIEW = "map_preview"
    private const val KEY_STATIC_MAP_KEY = "static_maps_api_key"
    private const val KEY_HAS_PICKUP = "has_pickup"
    private const val KEY_PICKUP_LAT_BITS = "pickup_lat_bits"
    private const val KEY_PICKUP_LNG_BITS = "pickup_lng_bits"
  }
}
