package com.example.data.realtime

import com.example.core.realtime.NetworkConnectivityChecker
import com.example.core.realtime.WeatherProvider
import com.example.core.realtime.WeatherReport
import com.example.core.tools.ToolErrorType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Real-time [WeatherProvider] backed by Open-Meteo Geocoding & Weather Forecast APIs (STEPS 6 & 7).
 *
 * Rules:
 * - Never fabricates weather data.
 * - Checks [NetworkConnectivityChecker] first; if offline, returns `ToolErrorType.NETWORK_ERROR`
 *   with `"Capkidi membutuhkan koneksi internet untuk mendapatkan informasi terbaru."`.
 * - Returns real `temperatureCelsius`, `condition`, `humidityPercent`, `windSpeedKmh`, and `forecastSummary`.
 */
class OpenMeteoWeatherProvider(
    private val networkChecker: NetworkConnectivityChecker,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()
) : WeatherProvider {

    @Volatile
    var weatherEnabled: Boolean = true

    @Volatile
    var webAccessEnabled: Boolean = true

    override val providerName: String = "Open-Meteo Real-Time API"

    override suspend fun getCurrentWeather(location: String): WeatherReport = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        val cleanLocation = location.trim()

        if (cleanLocation.isEmpty()) {
            return@withContext WeatherReport(
                success = false,
                location = "",
                providerName = providerName,
                errorType = ToolErrorType.LOCATION_UNAVAILABLE,
                errorMessage = "Lokasi belum diketahui. Sebutkan nama kota (contoh: 'Cuaca Jakarta sekarang?') atau simpan kota tempat tinggal Anda."
            )
        }

        if (!webAccessEnabled || !weatherEnabled) {
            return@withContext WeatherReport(
                success = false,
                location = cleanLocation,
                providerName = providerName,
                errorType = ToolErrorType.WEATHER_FAILED,
                errorMessage = "Fitur Weather atau Web Access sedang dinonaktifkan di Settings."
            )
        }

        if (!networkChecker.isOnline()) {
            return@withContext WeatherReport(
                success = false,
                location = cleanLocation,
                providerName = providerName,
                errorType = ToolErrorType.NETWORK_ERROR,
                errorMessage = NetworkConnectivityChecker.OFFLINE_USER_MESSAGE
            )
        }

        return@withContext try {
            // 1. Resolve coordinates (known major cities fast-lookup + Open-Meteo Geocoding API)
            val coords = resolveCoordinates(cleanLocation)
                ?: return@withContext WeatherReport(
                    success = false,
                    location = cleanLocation,
                    providerName = providerName,
                    latencyMs = System.currentTimeMillis() - startMs,
                    errorType = ToolErrorType.LOCATION_UNAVAILABLE,
                    errorMessage = "Kota '$cleanLocation' tidak ditemukan pada layanan cuaca."
                )

            // 2. Fetch live current weather & daily forecast from Open-Meteo
            val forecastUrl = "https://api.open-meteo.com/v1/forecast".toHttpUrlOrNull()
                ?.newBuilder()
                ?.addQueryParameter("latitude", coords.first.toString())
                ?.addQueryParameter("longitude", coords.second.toString())
                ?.addQueryParameter("current", "temperature_2m,relative_humidity_2m,weather_code,wind_speed_10m")
                ?.addQueryParameter("daily", "temperature_2m_max,temperature_2m_min,weather_code")
                ?.addQueryParameter("timezone", "auto")
                ?.addQueryParameter("forecast_days", "1")
                ?.build()
                ?: return@withContext WeatherReport(
                    success = false,
                    location = cleanLocation,
                    providerName = providerName,
                    errorType = ToolErrorType.WEATHER_FAILED,
                    errorMessage = "Gagal membentuk URL permintaan cuaca."
                )

            val request = Request.Builder()
                .url(forecastUrl)
                .header("User-Agent", "CapkidiAndroidAssistant/1.0")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                if (!response.isSuccessful) {
                    val errType = if (response.code == 429) ToolErrorType.API_LIMIT else ToolErrorType.WEATHER_FAILED
                    return@withContext WeatherReport(
                        success = false,
                        location = cleanLocation,
                        providerName = providerName,
                        latencyMs = elapsed,
                        errorType = errType,
                        errorMessage = "Layanan cuaca mengembalikan kode HTTP ${response.code}."
                    )
                }

                val body = response.body?.string().orEmpty()
                val root = JSONObject(body)
                val current = root.optJSONObject("current")
                    ?: return@withContext WeatherReport(
                        success = false,
                        location = cleanLocation,
                        providerName = providerName,
                        latencyMs = elapsed,
                        errorType = ToolErrorType.WEATHER_FAILED,
                        errorMessage = "Format respons data cuaca tidak lengkap."
                    )

                val temp = current.optDouble("temperature_2m", Double.NaN)
                if (temp.isNaN()) {
                    return@withContext WeatherReport(
                        success = false,
                        location = cleanLocation,
                        providerName = providerName,
                        latencyMs = elapsed,
                        errorType = ToolErrorType.WEATHER_FAILED,
                        errorMessage = "Data suhu real-time tidak tersedia."
                    )
                }

                val humidity = current.optInt("relative_humidity_2m", 0)
                val windKmh = current.optDouble("wind_speed_10m", 0.0)
                val weatherCode = current.optInt("weather_code", 0)
                val observedTime = current.optString("time", "")
                val conditionDesc = mapWmoWeatherCodeToIndonesian(weatherCode)

                val daily = root.optJSONObject("daily")
                val maxTemps = daily?.optJSONArray("temperature_2m_max")
                val minTemps = daily?.optJSONArray("temperature_2m_min")
                val forecastSummary = if (maxTemps != null && minTemps != null && maxTemps.length() > 0) {
                    val maxT = maxTemps.optDouble(0)
                    val minT = minTemps.optDouble(0)
                    "Prakiraan hari ini: suhu ${minT}°C – ${maxT}°C ($conditionDesc)"
                } else {
                    null
                }

                WeatherReport(
                    success = true,
                    location = coords.third,
                    temperatureCelsius = temp,
                    condition = conditionDesc,
                    humidityPercent = humidity,
                    windSpeedKmh = windKmh,
                    forecastSummary = forecastSummary,
                    providerName = providerName,
                    observedAt = observedTime,
                    latencyMs = elapsed
                )
            }
        } catch (e: Exception) {
            val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            WeatherReport(
                success = false,
                location = cleanLocation,
                providerName = providerName,
                latencyMs = elapsed,
                errorType = ToolErrorType.WEATHER_FAILED,
                errorMessage = "Gagal mengambil data cuaca real-time: ${e.message ?: "kesalahan jaringan"}"
            )
        }
    }

    private fun resolveCoordinates(cityQuery: String): Triple<Double, Double, String>? {
        val lower = cityQuery.trim().lowercase()
        KNOWN_CITY_COORDS[lower]?.let { return it }

        val geocodeUrl = "https://geocoding-api.open-meteo.com/v1/search".toHttpUrlOrNull()
            ?.newBuilder()
            ?.addQueryParameter("name", cityQuery)
            ?.addQueryParameter("count", "1")
            ?.addQueryParameter("language", "id")
            ?.addQueryParameter("format", "json")
            ?.build()
            ?: return null

        val req = Request.Builder()
            .url(geocodeUrl)
            .header("User-Agent", "CapkidiAndroidAssistant/1.0")
            .get()
            .build()

        httpClient.newCall(req).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body?.string().orEmpty()
            val results = JSONObject(body).optJSONArray("results") ?: return null
            if (results.length() == 0) return null
            val first = results.optJSONObject(0) ?: return null
            val lat = first.optDouble("latitude", Double.NaN)
            val lon = first.optDouble("longitude", Double.NaN)
            val name = first.optString("name", cityQuery)
            if (lat.isNaN() || lon.isNaN()) return null
            return Triple(lat, lon, name)
        }
    }

    companion object {
        private val KNOWN_CITY_COORDS: Map<String, Triple<Double, Double, String>> = mapOf(
            "jakarta" to Triple(-6.2088, 106.8456, "Jakarta"),
            "bandung" to Triple(-6.9175, 107.6191, "Bandung"),
            "surabaya" to Triple(-7.2575, 112.7521, "Surabaya"),
            "yogyakarta" to Triple(-7.7956, 110.3695, "Yogyakarta"),
            "jogja" to Triple(-7.7956, 110.3695, "Yogyakarta"),
            "medan" to Triple(3.5952, 98.6722, "Medan"),
            "bali" to Triple(-8.6705, 115.2126, "Denpasar, Bali"),
            "denpasar" to Triple(-8.6705, 115.2126, "Denpasar"),
            "semarang" to Triple(-6.9667, 110.4167, "Semarang"),
            "makassar" to Triple(-5.1477, 119.4327, "Makassar"),
            "malang" to Triple(-7.9666, 112.6326, "Malang"),
            "bogor" to Triple(-6.5971, 106.8060, "Bogor"),
            "depok" to Triple(-6.4025, 106.7942, "Depok"),
            "tangerang" to Triple(-6.1783, 106.6319, "Tangerang"),
            "bekasi" to Triple(-6.2383, 106.9756, "Bekasi")
        )

        fun mapWmoWeatherCodeToIndonesian(code: Int): String = when (code) {
            0 -> "Cerah"
            1, 2 -> "Cerah Berawan"
            3 -> "Berawan"
            45, 48 -> "Berkabut"
            51, 53, 55 -> "Gerimis"
            61, 63, 65 -> "Hujan"
            71, 73, 75 -> "Salju"
            80, 81, 82 -> "Hujan Lebat"
            95, 96, 99 -> "Hujan Petir"
            else -> "Berawan"
        }
    }
}
