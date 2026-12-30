package com.example.platform.android

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import com.example.domain.platform.ClockProvider
import com.example.domain.platform.WeatherGateway
import com.example.domain.platform.WeatherSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/**
 * Weather from Open-Meteo (free, no account or key) at the device's approximate location.
 * Only runs after the user turns weather on and grants location. Coordinates are rounded to
 * two decimals (about 1 km) before they leave the device; nothing else is sent.
 */
class AndroidWeatherService(
    private val context: Context,
    private val clock: ClockProvider
) : WeatherGateway {

    override fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    override suspend fun fetchCurrent(): WeatherSnapshot? = withContext(Dispatchers.IO) {
        if (!hasLocationPermission()) return@withContext null
        val location = currentLocation() ?: return@withContext null
        val fahrenheit = Locale.getDefault().country in FAHRENHEIT_COUNTRIES
        val lat = String.format(Locale.US, "%.2f", location.latitude)
        val lon = String.format(Locale.US, "%.2f", location.longitude)
        val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,weather_code,is_day" +
            "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
            "&forecast_days=1&timezone=auto" +
            if (fahrenheit) "&temperature_unit=fahrenheit" else ""
        runCatching {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("User-Agent", "LifeApp")
            }
            try {
                if (connection.responseCode != 200) return@runCatching null
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                parse(JSONObject(body), if (fahrenheit) "F" else "C")
            } finally {
                connection.disconnect()
            }
        }.getOrNull()
    }

    private fun parse(root: JSONObject, unit: String): WeatherSnapshot {
        val current = root.getJSONObject("current")
        val daily = root.getJSONObject("daily")
        val chance = daily.optJSONArray("precipitation_probability_max")
            ?.let { if (it.isNull(0)) null else it.getInt(0) }
        return WeatherSnapshot(
            temperatureNow = current.getDouble("temperature_2m").roundToInt(),
            high = daily.getJSONArray("temperature_2m_max").getDouble(0).roundToInt(),
            low = daily.getJSONArray("temperature_2m_min").getDouble(0).roundToInt(),
            weatherCode = current.getInt("weather_code"),
            isDay = current.optInt("is_day", 1) == 1,
            precipitationChance = chance,
            unit = unit,
            fetchedAtMillis = clock.currentTimeMillis()
        )
    }

    @SuppressLint("MissingPermission") // checked in fetchCurrent()
    private suspend fun currentLocation(): Location? {
        val manager = context.getSystemService(LocationManager::class.java) ?: return null
        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
        }.filter { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }

        val lastKnown = providers
            .mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
        if (lastKnown != null && clock.currentTimeMillis() - lastKnown.time < FRESH_LOCATION_MS) return lastKnown
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return lastKnown

        for (provider in providers.filter { it != LocationManager.PASSIVE_PROVIDER }) {
            val fresh = withTimeoutOrNull(8_000L) {
                suspendCancellableCoroutine<Location?> { cont ->
                    val signal = CancellationSignal()
                    cont.invokeOnCancellation { signal.cancel() }
                    runCatching {
                        manager.getCurrentLocation(provider, signal, context.mainExecutor) { cont.resume(it) }
                    }.onFailure { if (cont.isActive) cont.resume(null) }
                }
            }
            if (fresh != null) return fresh
        }
        return lastKnown
    }

    override fun encode(snapshot: WeatherSnapshot): String = JSONObject().apply {
        put("t", snapshot.temperatureNow)
        put("hi", snapshot.high)
        put("lo", snapshot.low)
        put("code", snapshot.weatherCode)
        put("day", snapshot.isDay)
        put("rain", snapshot.precipitationChance ?: JSONObject.NULL)
        put("unit", snapshot.unit)
        put("at", snapshot.fetchedAtMillis)
    }.toString()

    override fun decode(json: String?): WeatherSnapshot? = runCatching {
        val o = JSONObject(json ?: return null)
        WeatherSnapshot(
            temperatureNow = o.getInt("t"),
            high = o.getInt("hi"),
            low = o.getInt("lo"),
            weatherCode = o.getInt("code"),
            isDay = o.optBoolean("day", true),
            precipitationChance = if (o.isNull("rain")) null else o.getInt("rain"),
            unit = o.optString("unit", "C"),
            fetchedAtMillis = o.getLong("at")
        )
    }.getOrNull()

    private companion object {
        const val FRESH_LOCATION_MS = 3 * 60 * 60 * 1000L
        val FAHRENHEIT_COUNTRIES = setOf("US", "LR", "MM", "BS", "BZ", "KY", "PW", "FM", "MH")
    }
}
