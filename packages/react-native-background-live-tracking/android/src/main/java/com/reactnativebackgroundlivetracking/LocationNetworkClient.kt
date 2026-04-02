package com.reactnativebackgroundlivetracking

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.net.URI
import java.util.concurrent.TimeUnit
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import io.socket.client.IO
import io.socket.client.Socket

internal class LocationNetworkClient(
  private val appContext: Context,
  private val prefs: TrackingPreferences,
  private val queue: LocationQueueStore,
) {
  private val jsonMedia = "application/json; charset=utf-8".toMediaType()
  private val client =
    OkHttpClient.Builder()
      .connectTimeout(25, TimeUnit.SECONDS)
      .readTimeout(25, TimeUnit.SECONDS)
      .writeTimeout(25, TimeUnit.SECONDS)
      .retryOnConnectionFailure(true)
      .build()

  @Volatile private var webSocket: WebSocket? = null
  @Volatile private var socketIo: Socket? = null

  fun connectSocketsIfNeeded() {
    val url = prefs.socketUrl ?: return
    when (prefs.socketTransport) {
      "websocket" -> connectWebSocket(url)
      "socket.io" -> connectSocketIo(url)
    }
  }

  fun disconnectSockets() {
    try {
      webSocket?.close(1000, "stop")
    } catch (_: Exception) {
    }
    webSocket = null
    try {
      socketIo?.disconnect()
      socketIo?.off()
    } catch (_: Exception) {
    }
    socketIo = null
  }

  fun sendLocationJson(jsonBody: String): Boolean {
    val online = isOnline()
    if (!online) {
      queue.enqueue(jsonBody)
      return false
    }
    connectSocketsIfNeeded()
    val restOk = postRestWithRetry(jsonBody)
    sendOverRealtime(jsonBody)
    if (!restOk) {
      queue.enqueue(jsonBody)
    }
    return restOk
  }

  fun flushQueue(): Int {
    if (!isOnline()) return 0
    connectSocketsIfNeeded()
    return queue.drain { line ->
      val ok = postRestWithRetry(line)
      if (ok) {
        sendOverRealtime(line)
      }
      ok
    }
  }

  private fun sendOverRealtime(jsonBody: String) {
    try {
      webSocket?.send(jsonBody)
      socketIo?.emit("location", JSONObject(jsonBody))
    } catch (_: Exception) {
    }
  }

  private fun postRestWithRetry(body: String): Boolean {
    repeat(3) { attempt ->
      try {
        if (postRestOnce(body)) return true
      } catch (_: Exception) {
      }
      try {
        Thread.sleep((300L * (attempt + 1)).coerceAtMost(2000L))
      } catch (_: InterruptedException) {
        return false
      }
    }
    return false
  }

  private fun postRestOnce(body: String): Boolean {
    val url = prefs.serverUrl
    if (url.isBlank()) return false
    val headersBuilder = Headers.Builder()
    try {
      val headersJson = JSONObject(prefs.restHeadersJson)
      val keys = headersJson.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        headersBuilder.add(k, headersJson.optString(k))
      }
    } catch (_: Exception) {
    }
    val request =
      Request.Builder()
        .url(url)
        .headers(headersBuilder.build())
        .post(body.toRequestBody(jsonMedia))
        .build()
    client.newCall(request).execute().use { response ->
      return response.isSuccessful
    }
  }

  private fun connectWebSocket(rawUrl: String) {
    if (webSocket != null) return
    val wsUrl =
      when {
        rawUrl.startsWith("https://") -> "wss://" + rawUrl.removePrefix("https://")
        rawUrl.startsWith("http://") -> "ws://" + rawUrl.removePrefix("http://")
        else -> rawUrl
      }
    val request = Request.Builder().url(wsUrl).build()
    webSocket =
      client.newWebSocket(
        request,
        object : WebSocketListener() {
          override fun onFailure(
            webSocket: WebSocket,
            t: Throwable,
            response: Response?,
          ) {
            this@LocationNetworkClient.webSocket = null
          }

          override fun onClosed(
            webSocket: WebSocket,
            code: Int,
            reason: String,
          ) {
            this@LocationNetworkClient.webSocket = null
          }
        },
      )
  }

  private fun connectSocketIo(rawUrl: String) {
    if (socketIo?.connected() == true) return
    try {
      socketIo?.disconnect()
      socketIo?.off()
    } catch (_: Exception) {
    }
    try {
      val uri = URI.create(toHttpScheme(rawUrl))
      val opts = IO.Options()
      opts.reconnection = true
      socketIo = IO.socket(uri, opts)
      socketIo?.connect()
    } catch (_: Exception) {
      socketIo = null
    }
  }

  private fun toHttpScheme(url: String): String {
    return when {
      url.startsWith("wss://") -> "https://" + url.removePrefix("wss://")
      url.startsWith("ws://") -> "http://" + url.removePrefix("ws://")
      else -> url
    }
  }

  private fun isOnline(): Boolean {
    val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
  }
}
