package com.reactnativebackgroundlivetracking

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.util.concurrent.TimeUnit
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/** Fetches a map bitmap via Google Static Maps API (not an interactive MapView). */
internal object StaticMapFetcher {
  private val client =
    OkHttpClient.Builder()
      .connectTimeout(18, TimeUnit.SECONDS)
      .readTimeout(18, TimeUnit.SECONDS)
      .build()

  fun fetch(
    driverLat: Double,
    driverLng: Double,
    pickupLat: Double?,
    pickupLng: Double?,
    apiKey: String,
  ): Bitmap? {
    if (apiKey.isBlank()) return null
    val urlBuilder =
      "https://maps.googleapis.com/maps/api/staticmap".toHttpUrl().newBuilder()
        .addQueryParameter("center", "$driverLat,$driverLng")
        .addQueryParameter("zoom", "15")
        .addQueryParameter("size", "480x240")
        .addQueryParameter("scale", "2")
        .addQueryParameter("maptype", "roadmap")
        .addQueryParameter(
          "markers",
          "color:0x4285F4|size:mid|$driverLat,$driverLng",
        )
        .addQueryParameter("key", apiKey)

    if (pickupLat != null && pickupLng != null) {
      urlBuilder.addQueryParameter(
        "markers",
        "color:0x0F9D58|label:P|size:mid|$pickupLat,$pickupLng",
      )
    }

    val request = Request.Builder().url(urlBuilder.build()).get().build()
    return try {
      client.newCall(request).execute().use { response ->
        if (!response.isSuccessful) return null
        response.body?.byteStream()?.use { BitmapFactory.decodeStream(it) }
      }
    } catch (_: Exception) {
      null
    }
  }
}
