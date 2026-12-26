package com.treton.app
import android.content.Context
import android.graphics.*
import android.os.BatteryManager
import androidx.compose.runtime.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.graphics.Color as C
import androidx.glance.*
import androidx.glance.appwidget.*
import androidx.glance.layout.*
import androidx.glance.text.*
import androidx.glance.unit.ColorProvider
import java.time.LocalDate
import java.time.format.DateTimeFormatter

fun card(l: Look, w: Float, h: Float): Bitmap {
    val b = Bitmap.createBitmap((w * 2).toInt().coerceAtLeast(1), (h * 2).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
    val c = Canvas(b); val r = l.radius * 2
    val box = RectF(1f, 1f, b.width - 1f, b.height - 1f)
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = l.bg.toInt() }
    c.drawRoundRect(box, r, r, p)
    if (l.style == 2) { p.style = Paint.Style.STROKE; p.strokeWidth = 2f; p.color = 0x66FFFFFF; c.drawRoundRect(box, r, r, p) }
    return b
}
fun dots(text: String): Bitmap {
    val font = listOf("757","227","717","737","571","747","757","711","757","754")
    val b = Bitmap.createBitmap(text.length * 40, 50, Bitmap.Config.ARGB_8888)
    val c = Canvas(b); val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = -1 }
    // digit rows as 3-bit values; 0..9
    val rows = listOf("75557","26227","71747","71717","55711","74717","74757","71111","75757","75717")
    text.forEachIndexed { i, ch ->
        rows[ch.digitToInt().coerceAtMost(font.lastIndex)].forEachIndexed { y, v ->
            for (x in 0..2) if (v.digitToInt() and (4 shr x) != 0) c.drawCircle(i * 40 + 6f + x * 10, 5f + y * 10, 4.3f, p)
        }
    }
    return b
}
@Composable
fun Shell(l: Look, content: @Composable ColumnScope.() -> Unit) {
    val s = LocalSize.current
    Box(GlanceModifier.fillMaxSize()) {
        Image(ImageProvider(card(l, s.width.value, s.height.value)), null, GlanceModifier.fillMaxSize(), ContentScale.FillBounds)
        Column(GlanceModifier.fillMaxSize().padding(16.dp), content = content)
    }
}
fun style(color: Long, size: Int) = TextStyle(ColorProvider(C(color)), size.sp, FontWeight.Medium)

abstract class TretonWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    @Composable abstract fun Body(context: Context, l: Look)
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val flow = context.look()
        provideContent {
            val l by flow.collectAsState(null)
            l?.let { Body(context, it) }
        }
    }
}
class AppleWidget : TretonWidget() {
    @Composable override fun Body(context: Context, l: Look) = Shell(l) {
        val d = LocalDate.now()
        Text(d.format(DateTimeFormatter.ofPattern("EEEE")).uppercase(), style = style(l.tint, 14))
        Text("${d.dayOfMonth}", style = style(0xFFFFFFFF, 48))
        Text(d.format(DateTimeFormatter.ofPattern("MMMM yyyy")), style = style(0xFFB8C7DA, 13))
    }
}
class NothingWidget : TretonWidget() {
    @Composable override fun Body(context: Context, l: Look) = Shell(l.copy(style = 3)) {
        val d = LocalDate.now()
        Text(d.dayOfWeek.name, style = style(0xFFD71921, 14))
        Spacer(GlanceModifier.height(12.dp))
        Image(ImageProvider(dots("%02d".format(d.dayOfMonth))), "${d.dayOfMonth}", GlanceModifier.size(80.dp, 50.dp))
    }
}
class SamsungWidget : TretonWidget() {
    @Composable override fun Body(context: Context, l: Look) = Shell(l) {
        val level = context.getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        Text("Battery", style = style(0xFFB8C7DA, 14))
        Text("$level%", style = style(0xFFFFFFFF, 36))
        Spacer(GlanceModifier.height(8.dp))
        LinearProgressIndicator(level / 100f, GlanceModifier.fillMaxWidth().height(10.dp), ColorProvider(C(l.tint)), ColorProvider(C(0x33FFFFFF)))
    }
}
class AppleReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = AppleWidget() }
class NothingReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = NothingWidget() }
class SamsungReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = SamsungWidget() }
