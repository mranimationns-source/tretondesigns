package com.treton.app
import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.flow.map

val Context.store by preferencesDataStore("treton")
val STYLE = intPreferencesKey("style")      // 0 solid, 1 clear, 2 glass, 3 mono
val ACCENT = longPreferencesKey("accent")
val OPACITY = floatPreferencesKey("opacity")
val RADIUS = floatPreferencesKey("radius")
val ISLAND = booleanPreferencesKey("island")
val CAMERA = intPreferencesKey("camera")    // 0 notch, 1 punch hole, 2 bezel
val OFFSET = floatPreferencesKey("offset")
val WIDTH = floatPreferencesKey("width")

data class Look(val style: Int, val accent: Long, val opacity: Float, val radius: Float,
    val island: Boolean, val camera: Int, val offset: Float, val width: Float) {
    val alpha get() = when (style) { 1 -> 0f; 2 -> opacity * .55f; else -> opacity }
    val bg get() = ((alpha * 255).toLong() shl 24) or (if (style == 3) 0x000000L else 0x0B1E36L)
    val tint get() = if (style == 3) 0xFFFFFFFFL else accent
}
fun Context.look() = store.data.map {
    Look(it[STYLE] ?: 2, it[ACCENT] ?: 0xFF5AC8FA, it[OPACITY] ?: .9f, it[RADIUS] ?: 24f,
        it[ISLAND] ?: false, it[CAMERA] ?: 1, it[OFFSET] ?: 0f, it[WIDTH] ?: 120f)
}
suspend fun <T> Context.save(key: Preferences.Key<T>, value: T) {
    store.edit { it[key] = value }
    AppleWidget().updateAll(this); NothingWidget().updateAll(this); SamsungWidget().updateAll(this)
}
