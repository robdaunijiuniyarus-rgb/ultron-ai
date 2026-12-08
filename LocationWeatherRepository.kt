package com.ultron.assistant.data.repository

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import kotlin.coroutines.resume

class LocationWeatherRepository(private val context: Context) {

    private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
    private val httpClient = OkHttpClient()

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocationAndWeather(): String? = withContext(Dispatchers.IO) {
        try {
            val location = suspendCancellableCoroutine { cont ->
                val cts = CancellationTokenSource()
                fusedLocationClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
                    .addOnSuccessListener { loc -> cont.resume(loc) }
                    .addOnFailureListener { cont.resume(null) }
            } ?: return@withContext null

            val lat = location.latitude
            val lon = location.longitude

            val cityName = try {
                @Suppress("DEPRECATION")
                val addresses = Geocoder(context, Locale.getDefault()).getFromLocation(lat, lon, 1)
                addresses?.firstOrNull()?.locality ?: addresses?.firstOrNull()?.subAdminArea ?: "Unknown City"
            } catch (_: Exception) {
                "Lat: $lat, Lon: $lon"
            }

            val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current_weather=true"
            val request = Request.Builder().url(url).build()
            val response = httpClient.newCall(request).execute()
            val body = response.body?.string()

            if (response.isSuccessful && !body.isNullOrBlank()) {
                val json = JSONObject(body)
                val current = json.getJSONObject("current_weather")
                val temp = current.getDouble("temperature")
                val windSpeed = current.getDouble("windspeed")
                "Location: $cityName ($lat, $lon) | Current Weather: ${temp}°C, Wind: ${windSpeed} km/h"
            } else {
                "Location: $cityName ($lat, $lon)"
            }
        } catch (_: Exception) {
            null
        }
    }
}
