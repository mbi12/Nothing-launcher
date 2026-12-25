package com.nothing.launcher.widget

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Keyless Open-Meteo weather; no Play Services and no location polling. */
class WeatherRepository(context: Context) {
    data class State(
        val temperature: Int? = null,
        val description: String = "WEATHER UNAVAILABLE",
        val permissionNeeded: Boolean = false,
        val fromCache: Boolean = false
    )

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cache = appContext.getSharedPreferences("weather_cache", Context.MODE_PRIVATE)
    private val mutableState = MutableStateFlow(readCache())
    val state: StateFlow<State> = mutableState

    fun refresh() {
        val permitted = ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!permitted) {
            mutableState.value = State(description = "LOCATION PERMISSION NEEDED", permissionNeeded = true)
            return
        }
        val location = lastKnownLocation()
        if (location == null) {
            mutableState.value = State(description = "LOCATION UNAVAILABLE")
            return
        }
        mutableState.value = State(description = "LOADING WEATHER…")
        scope.launch {
            var connection: HttpURLConnection? = null
            try {
                val url = URL("https://api.open-meteo.com/v1/forecast?latitude=${location.latitude}&longitude=${location.longitude}&current=temperature_2m,weather_code&timezone=auto")
                val active = url.openConnection() as HttpURLConnection
                connection = active
                active.connectTimeout = 8000
                active.readTimeout = 8000
                active.requestMethod = "GET"
                if (active.responseCode !in 200..299) throw IllegalStateException("Weather HTTP ${active.responseCode}")
                val text = active.inputStream.bufferedReader().use { it.readText() }
                val current = JSONObject(text).getJSONObject("current")
                val temperature = current.getDouble("temperature_2m").toInt()
                val description = describe(current.optInt("weather_code", -1))
                cache.edit().putInt("temperature", temperature).putString("description", description)
                    .putLong("timestamp", System.currentTimeMillis()).apply()
                mutableState.value = State(temperature, description)
            } catch (_: Throwable) {
                val cached = readCache()
                mutableState.value = if (cached.temperature != null) cached.copy(fromCache = true)
                else State(description = "WEATHER OFFLINE")
            } finally {
                connection?.disconnect()
            }
        }
    }

    private fun lastKnownLocation(): Location? {
        val manager = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        return try {
            listOf(LocationManager.PASSIVE_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
                .mapNotNull { provider ->
                    try { manager.getLastKnownLocation(provider) } catch (_: SecurityException) { null }
                }
                .maxByOrNull { it.time }
        } catch (_: Throwable) { null }
    }

    private fun readCache(): State {
        val temperature = cache.getInt("temperature", Int.MIN_VALUE)
        return if (temperature == Int.MIN_VALUE) State()
        else State(temperature, cache.getString("description", "WEATHER") ?: "WEATHER", fromCache = true)
    }

    private fun describe(code: Int): String = when (code) {
        0 -> "CLEAR SKY"
        1, 2 -> "PARTLY CLOUDY"
        3 -> "CLOUDY"
        45, 48 -> "FOG"
        51, 53, 55, 56, 57 -> "DRIZZLE"
        61, 63, 65, 66, 67, 80, 81, 82 -> "RAIN"
        71, 73, 75, 77, 85, 86 -> "SNOW"
        95, 96, 99 -> "THUNDERSTORM"
        else -> "CURRENT CONDITIONS"
    }
}
