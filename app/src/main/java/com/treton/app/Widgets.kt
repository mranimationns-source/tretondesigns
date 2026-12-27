package com.treton.app
import android.content.Context
import android.widget.RemoteViews
import androidx.datastore.preferences.core.*
import androidx.glance.*
import androidx.glance.appwidget.*
import androidx.glance.layout.*
import kotlinx.coroutines.flow.first

class TretonWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val key = stringPreferencesKey("w" + GlanceAppWidgetManager(context).getAppWidgetId(id))
        context.store.edit { if (it[key] == null) it[key] = it[PENDING] ?: "0,0,${colors[0]}" }
        val (style, kind, color) = context.store.data.first()[key]!!.split(",")
        loadExtras(context)
        provideContent {
            val s = LocalSize.current
            Box(GlanceModifier.fillMaxSize(), Alignment.Center) {
                Image(ImageProvider(render(context, style.toInt(), kind.toInt(), color.toLong(), s.width.value.toInt().coerceAtLeast(60), s.height.value.toInt().coerceAtLeast(60), false)),
                    kinds[kind.toInt()], GlanceModifier.fillMaxSize(), ContentScale.FillBounds)
                if (kind == "0") AndroidRemoteViews(RemoteViews(context.packageName, R.layout.clock).apply { setTextColor(R.id.clock, -1) })
            }
        }
    }
}
class Small : GlanceAppWidgetReceiver() { override val glanceAppWidget = TretonWidget() }
class Medium : GlanceAppWidgetReceiver() { override val glanceAppWidget = TretonWidget() }
class Large : GlanceAppWidgetReceiver() { override val glanceAppWidget = TretonWidget() }
