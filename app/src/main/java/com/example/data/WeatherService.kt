package com.example.data

import android.util.Log
import com.example.model.WeatherSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val WEATHER_TAG = "VestiaWeather"
private const val MAX_WEATHER_BODY_BYTES = 128 * 1024

data class AtelierCity(val name: String, val lat: Double, val lon: Double)

val SupportedAtelierCities = listOf(
    AtelierCity("Milano", 45.4642, 9.1900),
    AtelierCity("Roma", 41.9028, 12.4964),
    AtelierCity("Firenze", 43.7696, 11.2558),
    AtelierCity("Torino", 45.0703, 7.6869),
    AtelierCity("Venezia", 45.4408, 12.3155),
    AtelierCity("Napoli", 40.8518, 14.2681),
    AtelierCity("Bologna", 44.4949, 11.3426)
)

class WeatherService(
    private val client: OkHttpClient = sharedHttpClient
) {
    suspend fun fetchWeatherForCity(cityName: String): WeatherSnapshot = withContext(Dispatchers.IO) {
        val city = SupportedAtelierCities.firstOrNull {
            it.name.equals(cityName.trim(), ignoreCase = true)
        } ?: SupportedAtelierCities.first()

        val url = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=${city.lat}&longitude=${city.lon}" +
            "&current=temperature_2m,weather_code&timezone=Europe%2FRome"

        try {
            val request = Request.Builder().url(url).get().build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("Open-Meteo HTTP ${response.code}")
                }
                val bodySource = response.body?.source() ?: throw IllegalStateException("Empty weather body")
                bodySource.request((MAX_WEATHER_BODY_BYTES + 1).toLong())
                val bytesToRead = minOf(bodySource.buffer.size, MAX_WEATHER_BODY_BYTES.toLong())
                if (bytesToRead <= 0L) throw IllegalStateException("Empty weather body")
                val body = bodySource.buffer.readUtf8(bytesToRead)
                val current = JSONObject(body).getJSONObject("current")
                val temp = current.getDouble("temperature_2m")
                val code = current.optInt("weather_code", 0)
                buildSnapshot(city.name, temp, code, isFallback = false)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(WEATHER_TAG, "Falling back to seasonal baseline for ${city.name}: ${e.message}")
            buildSnapshot(city.name, 14.0, 2, isFallback = true)
        }
    }

    private fun buildSnapshot(
        cityName: String,
        temp: Double,
        wmoCode: Int,
        isFallback: Boolean
    ): WeatherSnapshot {
        val isSnowy = wmoCode in 71..77 || wmoCode in 85..86
        val isRainy = wmoCode in 51..67 || wmoCode in 80..82 || wmoCode in 95..99
        val isCold = temp <= 12.0 || isSnowy
        val isHot = temp >= 25.0
        val description = if (isFallback) {
            "Stima offline (${wmoCodeToItalian(wmoCode).lowercase()})"
        } else {
            wmoCodeToItalian(wmoCode)
        }
        val thermalAdvice = when {
            isSnowy -> "Neve o gelo: privilegiare cappotto pesante, maglieria in lana e calzature resistenti all'acqua."
            isRainy && isCold -> "Pioggia e freddo: privilegiare capospalla strutturato e lana vergine."
            isRainy -> "Precipitazioni previste: preferire gabardine, trench e calzature in pelle protetta."
            isCold -> "Temperatura rigida: stratificazione in cashmere, lana merino e capospalla termico."
            isHot -> "Clima caldo: scegliere lino delavé, popeline leggero e silhouette traspiranti."
            else -> "Clima temperato: ideale per blazer sfoderati, maglieria fine e tessuti quattro stagioni."
        }
        return WeatherSnapshot(
            city = cityName,
            temperatureC = temp,
            conditionDescription = description,
            isCold = isCold,
            isHot = isHot,
            isRainy = isRainy || isSnowy,
            thermalAdvice = thermalAdvice,
            isFallback = isFallback
        )
    }

    private fun wmoCodeToItalian(code: Int): String = when (code) {
        0 -> "Cielo sereno"
        1, 2 -> "Parzialmente nuvoloso"
        3 -> "Cielo coperto"
        45, 48 -> "Foschia o nebbia"
        51, 53, 55 -> "Pioviggine leggera"
        56, 57 -> "Pioviggine gelata"
        61, 63, 65 -> "Pioggia"
        66, 67 -> "Pioggia gelata"
        71, 73, 75, 77 -> "Neve"
        80, 81, 82 -> "Rovesci intermittenti"
        85, 86 -> "Rovesci di neve"
        95, 96, 99 -> "Temporale"
        else -> "Variabile"
    }

    companion object {
        private val sharedHttpClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .writeTimeout(10, TimeUnit.SECONDS)
                .callTimeout(15, TimeUnit.SECONDS)
                .build()
        }
    }
}
