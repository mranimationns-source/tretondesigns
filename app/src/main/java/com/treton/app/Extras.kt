package com.treton.app
import android.content.Context
import androidx.compose.runtime.*
import androidx.datastore.preferences.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import java.net.URL
import java.net.URLEncoder

val CITY = stringPreferencesKey("city")
var extras by mutableStateOf(mapOf<Int, Pair<String, String>>())

suspend fun loadExtras(c: Context) {
    val p = c.store.data.first()
    val city = p[CITY]?.ifBlank { null } ?: "Mumbai"
    val weather = withContext(Dispatchers.IO) {
        try {
            val place = JSONObject(URL("https://geocoding-api.open-meteo.com/v1/search?count=1&name=${URLEncoder.encode(city, "UTF-8")}").readText()).getJSONArray("results").getJSONObject(0)
            val w = JSONObject(URL("https://api.open-meteo.com/v1/forecast?latitude=${place.getDouble("latitude")}&longitude=${place.getDouble("longitude")}&current=temperature_2m&daily=temperature_2m_max,temperature_2m_min&timezone=auto").readText())
            val d = w.getJSONObject("daily")
            "${w.getJSONObject("current").getDouble("temperature_2m").toInt()}°" to "$city  H:${d.getJSONArray("temperature_2m_max").getDouble(0).toInt()}° L:${d.getJSONArray("temperature_2m_min").getDouble(0).toInt()}°"
        } catch (e: Exception) { "--" to "$city: no data" }
    }
    val song = nowPlaying.value
    val next = p[NOTES].orEmpty().lines().filter { it.contains("|") && it >= java.time.LocalDate.now().toString() }.minOrNull()
    extras = mapOf(10 to weather, 11 to ((song?.title ?: "Not playing") to (song?.artist ?: "")),
        12 to ((next?.substringAfter("|") ?: "No reminders") to (next?.substringBefore("|") ?: "")))
}
