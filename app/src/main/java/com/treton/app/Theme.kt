package com.treton.app
import android.content.Context
import android.graphics.*
import android.os.*
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import java.time.*
import java.time.format.DateTimeFormatter as F

val Context.store by preferencesDataStore("treton")
val PENDING = stringPreferencesKey("pending")
val CAMERA = intPreferencesKey("camera")
val OFFSET = floatPreferencesKey("offset")
val brands = listOf("Apple", "Samsung", "Nothing", "Mihir’s Special")
val kinds = listOf("Clock", "Date", "Month", "Battery", "Storage", "Day progress", "Year progress", "Week", "New Year", "Rings", "Weather", "Music", "Reminders")
val colors = listOf(0xFF4AB8FF, 0xFFFF453A, 0xFF30D158, 0xFFFF9F0A, 0xFFBF5AF2, 0xFFFFFFFF)

fun render(c: Context, style: Int, kind: Int, color: Long, w: Int, h: Int, showTime: Boolean): Bitmap {
    val b = Bitmap.createBitmap(w * 2, h * 2, Bitmap.Config.ARGB_8888)
    val g = Canvas(b); g.scale(2f, 2f)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    val box = RectF(1f, 1f, w - 1f, h - 1f)
    val r = listOf(32f, 26f, 22f)[style]
    when (style) {
        0 -> p.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), 0xF01C3F66.toInt(), 0xF0081426.toInt(), Shader.TileMode.CLAMP)
        1 -> p.color = 0xF2202127.toInt()
        else -> p.color = 0xFF111111.toInt()
    }
    g.drawRoundRect(box, r, r, p); p.shader = null
    p.style = Paint.Style.STROKE; p.color = 0x55FFFFFF; g.drawRoundRect(box, r, r, p); p.style = Paint.Style.FILL
    fun text(s: String, x: Float, y: Float, size: Float, col: Long) {
        p.color = col.toInt(); p.textSize = size
        p.typeface = if (style == 2) Typeface.MONOSPACE else Typeface.create("sans-serif-medium", Typeface.NORMAL)
        g.drawText(s, x, y, p)
    }
    fun big(s: String, y: Float) {
        if (style != 2) return text(s, 18f, y, 44f, 0xFFFFFFFF)
        val q = Paint().apply { textSize = 11f; typeface = Typeface.MONOSPACE; this.color = -1 }
        val t = Bitmap.createBitmap(q.measureText(s).toInt() + 1, 12, Bitmap.Config.ARGB_8888)
        Canvas(t).drawText(s, 0f, 9f, q)
        p.color = -1
        for (x in 0 until t.width) for (j in 0 until t.height)
            if (Color.alpha(t.getPixel(x, j)) > 90) g.drawCircle(19f + x * 4.4f, y - 36 + j * 4.4f, 1.9f, p)
    }
    fun bar(title: String, value: String, f: Float) {
        text(title, 18f, 30f, 14f, color); big(value, 86f)
        p.color = 0x33FFFFFF; g.drawRoundRect(18f, h - 32f, w - 18f, h - 20f, 6f, 6f, p)
        p.color = color.toInt(); g.drawRoundRect(18f, h - 32f, 18f + (w - 36) * f, h - 20f, 6f, 6f, p)
    }
    val now = LocalDateTime.now()
    when (kind) {
        0 -> { text(now.format(F.ofPattern("EEE, d MMM")), 18f, 30f, 14f, color); if (showTime) big(now.format(F.ofPattern("HH:mm")), h / 2f + 24) }
        1 -> { text(now.format(F.ofPattern("EEEE")), 18f, 34f, 18f, color); big("${now.dayOfMonth}", 96f); text(now.format(F.ofPattern("MMMM")), 18f, h - 22f, 16f, 0xFFB8C7DA) }
        2 -> {
            text(now.format(F.ofPattern("MMMM")).uppercase(), 16f, 26f, 13f, color)
            val first = now.toLocalDate().withDayOfMonth(1)
            val cw = (w - 28) / 7f; val ch = (h - 46) / 6f
            for (d in 1..first.lengthOfMonth()) {
                val i = d + first.dayOfWeek.value % 7 - 1
                text("$d", 16 + i % 7 * cw, 46 + i / 7 * ch, minOf(ch * .8f, 13f), if (d == now.dayOfMonth) color else 0xFFFFFFFF)
            }
        }
        3 -> { val v = c.getSystemService(BatteryManager::class.java).getIntProperty(4); bar("Battery", "$v%", v / 100f) }
        4 -> { val s = StatFs(Environment.getDataDirectory().path); val used = 1f - s.availableBytes.toFloat() / s.totalBytes
            bar("Storage used", "${(used * 100).toInt()}%", used) }
        5 -> { val f = (now.hour * 60 + now.minute) / 1440f; bar("Today", "${(f * 100).toInt()}%", f) }
        6 -> { val f = now.dayOfYear / now.toLocalDate().lengthOfYear().toFloat(); bar("${now.year}", "${(f * 100).toInt()}%", f) }
        7 -> { text("This week", 16f, 30f, 14f, color)
            val start = now.toLocalDate().minusDays(now.dayOfWeek.value - 1L); val step = (w - 28) / 7f
            for (i in 0..6) { val d = start.plusDays(i.toLong()); val col = if (i == now.dayOfWeek.value - 1) color else 0xFFFFFFFF
                text(d.dayOfWeek.name.take(1), 18 + i * step, h / 2f, 11f, col); text("${d.dayOfMonth}", 16 + i * step, h / 2f + 22, 13f, col) } }
        8 -> { text("Days to New Year", 18f, 30f, 14f, color); big("${now.toLocalDate().lengthOfYear() - now.dayOfYear + 1}", h / 2f + 22) }
        in 10..12 -> { val item = extras[kind] ?: ("…" to "")
            text(kinds[kind], 18f, 30f, 14f, color)
            text(item.first.take(if (kind == 10) 6 else 18), 18f, h / 2f + 16, if (kind == 10) 46f else 18f, 0xFFFFFFFF)
            text(item.second.take(28), 18f, h - 22f, 13f, 0xFFB8C7DA) }
        else -> { val values = listOf(c.getSystemService(BatteryManager::class.java).getIntProperty(4) / 100f, (now.hour * 60 + now.minute) / 1440f, now.dayOfYear / 366f)
            val tones = listOf(color, 0xFF30D158, 0xFFFF453A); p.style = Paint.Style.STROKE; p.strokeWidth = 10f
            values.forEachIndexed { i, v -> val r2 = minOf(w, h) / 2f - 18 - i * 14; p.color = tones[i].toInt()
                g.drawArc(w / 2f - r2, h / 2f - r2, w / 2f + r2, h / 2f + r2, -90f, 360 * v, false, p) } }
    }
    return b
}
