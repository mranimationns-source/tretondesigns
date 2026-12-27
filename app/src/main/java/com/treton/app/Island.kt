package com.treton.app
import android.app.*
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.Image
import android.content.Intent
import android.graphics.PixelFormat
import android.view.*
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.*
import androidx.savedstate.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import androidx.datastore.preferences.core.*
class IslandService : Service(), SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry get() = saved.savedStateRegistry
    private val scope = MainScope()
    private var view: View? = null
    override fun onBind(i: Intent?): android.os.IBinder? = null
    override fun onCreate() {
        super.onCreate(); watch(); saved.performRestore(null); registry.currentState = Lifecycle.State.RESUMED
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("i", "Island", NotificationManager.IMPORTANCE_LOW))
        startForeground(1, Notification.Builder(this, "i").setSmallIcon(R.drawable.logo).setContentTitle("Treton Island is on").build())
        scope.launch { store.data.map { it.island() }.distinctUntilChanged().collect { show(it) } }
    }
    private var last: String? = null
    private val power = object : android.content.BroadcastReceiver() {
        override fun onReceive(c: android.content.Context, i: Intent) {
            if (i.action == Intent.ACTION_POWER_CONNECTED) nowAlert.value = Alert("info", "Charging", "Power connected")
            else when (i.getIntExtra("wifi_state", 0)) {
                13 -> nowAlert.value = Alert("info", "Hotspot on", "Network")
                11 -> nowAlert.value = Alert("info", "Hotspot off", "Network")
            }
        }
    }
    private val network = object : android.net.ConnectivityManager.NetworkCallback() {
        private fun say(state: String) { if (last != null && last != state) nowAlert.value = Alert("info", state, "Network"); last = state }
        override fun onCapabilitiesChanged(n: android.net.Network, c: android.net.NetworkCapabilities) {
            if (c.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI)) say("Wi-Fi connected")
            else if (c.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR)) say("Mobile data")
        }
        override fun onLost(n: android.net.Network) = say("Offline")
    }
    private fun watch() {
        registerReceiver(power, android.content.IntentFilter(Intent.ACTION_POWER_CONNECTED).apply { addAction("android.net.wifi.WIFI_AP_STATE_CHANGED") })
        getSystemService(android.net.ConnectivityManager::class.java).registerDefaultNetworkCallback(network, android.os.Handler(mainLooper))
    }
    private fun remove() { view?.let { getSystemService(WindowManager::class.java).removeView(it) }; view = null }
    private fun show(c: Isle) {
        remove()
        val v = ComposeView(this)
        v.setViewTreeLifecycleOwner(this); v.setViewTreeSavedStateRegistryOwner(this)
        v.setContent { Island(c) }
        val p = WindowManager.LayoutParams(-2, -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT)
        p.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        val d = resources.displayMetrics.density
        p.x = (c.x * d).toInt(); p.y = ((listOf(0, 6, 2)[c.camera] + c.y) * d).toInt()
        p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        getSystemService(WindowManager::class.java).addView(v, p); view = v
    }
    override fun onDestroy() { unregisterReceiver(power); getSystemService(android.net.ConnectivityManager::class.java).unregisterNetworkCallback(network); remove(); scope.cancel(); super.onDestroy() }
}
val XOFF = floatPreferencesKey("x")
val WIDE = floatPreferencesKey("w")
val TALL = floatPreferencesKey("h")
val ROUND = floatPreferencesKey("round")
val LOOK = intPreferencesKey("islandLook")
data class Isle(val camera: Int, val x: Float, val y: Float, val w: Float, val h: Float, val round: Float, val look: Int)
fun Preferences.island() = Isle(this[CAMERA] ?: 1, this[XOFF] ?: 0f, this[OFFSET] ?: 0f, this[WIDE] ?: 122f, this[TALL] ?: 36f, this[ROUND] ?: 40f, this[LOOK] ?: 1)

@Composable
fun Bars() {
    val t = rememberInfiniteTransition(label = "")
    Row(Modifier.height(22.dp), Arrangement.spacedBy(2.dp), Alignment.CenterVertically) {
        listOf(420, 300, 520, 360, 460).forEach { ms ->
            val h by t.animateFloat(5f, 21f, infiniteRepeatable(tween(ms), RepeatMode.Reverse), label = "")
            Box(Modifier.size(3.dp, h.dp).background(Color(0xFFFF9F6B), RoundedCornerShape(2.dp)))
        }
    }
}
@Composable
fun Dot(size: Dp, color: Color, label: String) =
    Box(Modifier.size(size).background(color, RoundedCornerShape(size / 3)), Alignment.Center) { Text(label, color = Color.White) }

@Composable
fun Art(song: Playing, size: Dp) {
    val art = song.art
    if (art == null) Dot(size, Color(0xFFB4532A), "♪")
    else Image(art, null, Modifier.size(size).clip(RoundedCornerShape(size / 4)), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
}
private const val GLASS = """
uniform float2 size; uniform float time; uniform float radius;
half4 main(float2 p) {
    float2 q = abs(p - size * .5) - size * .5 + radius;
    float d = length(max(q, 0.)) + min(max(q.x, q.y), 0.) - radius;
    float edge = smoothstep(-22., 0., d);
    float angle = atan(p.y - size.y * .5, p.x - size.x * .5);
    float shine = pow(abs(cos(angle - 1. + sin(time) * .6)), 6.);
    float3 rainbow = .5 + .5 * cos(angle * 2. + time + float3(0., 2.1, 4.2));
    float3 col = mix(float3(1.), rainbow, .45) * edge * edge * (.2 + shine);
    float a = clamp(max(col.r, max(col.g, col.b)), 0., .85);
    return half4(half3(min(col, float3(a))), a);
}
"""
@androidx.annotation.RequiresApi(33)
@Composable
fun Modifier.liquid(radius: Dp): Modifier {
    val shader = remember { android.graphics.RuntimeShader(GLASS) }
    val time by rememberInfiniteTransition(label = "").animateFloat(0f, 6.2832f, infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "")
    return drawWithContent {
        shader.setFloatUniform("size", size.width, size.height)
        shader.setFloatUniform("time", time)
        shader.setFloatUniform("radius", minOf(radius.toPx(), size.minDimension / 2))
        drawRect(androidx.compose.ui.graphics.ShaderBrush(shader))
        drawContent()
    }
}
@Composable
fun Island(c: Isle) {
    val alert by nowAlert.collectAsState()
    val song by nowPlaying.collectAsState()
    var open by remember(alert) { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(0L) }
    LaunchedEffect(alert) { if (alert != null && alert?.kind != "call") { delay(5000); nowAlert.value = null } }
    LaunchedEffect(open) { var t = 0; while (open && t++ < 20) { now = android.os.SystemClock.elapsedRealtime(); delay(500) }; open = false }
    val a = alert
    val m = song
    val big = open && a == null && m != null
    val motion = spring<Dp>(dampingRatio = .72f, stiffness = 320f)
    val w by animateDpAsState(when { big || a?.kind == "call" -> 350.dp; a != null -> 320.dp; m != null -> (c.w + 110).dp; else -> c.w.dp }, motion, label = "")
    val h by animateDpAsState(when { big -> 170.dp; a != null -> 80.dp; else -> c.h.dp }, motion, label = "")
    val r = if (big) 44.dp else c.round.dp
    val shape = if (c.camera == 0) RoundedCornerShape(bottomStart = r, bottomEnd = r) else RoundedCornerShape(r)
    val fill = when (c.look) {
        0 -> Color.Black
        1 -> Color(0xF2050507)
        else -> Color(0x55000000)
    }
    var box = Modifier.size(w, h).clip(shape).background(fill)
    if (c.look != 0) box = if (android.os.Build.VERSION.SDK_INT >= 33) box.liquid(r) else box.border(1.dp, Color(0x66FFFFFF), shape)
    Box(box.clickable { if (a == null && m != null) open = !open }, Alignment.Center) {
        if (a != null) Row(Modifier.fillMaxSize().padding(14.dp), verticalAlignment = Alignment.Bottom) {
            Dot(40.dp, Color(0xFF3A3A44), a.title.take(1))
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(a.title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(a.text, color = Color.Gray, fontSize = 13.sp, maxLines = 1)
            }
            a.actions.take(2).forEach { (label, intent) ->
                Text(label, Modifier.padding(start = 6.dp).background(Color(0xFF3A3A44), RoundedCornerShape(20.dp))
                    .clickable { try { intent?.send() } catch (e: Exception) {} }.padding(10.dp), Color.White, fontSize = 12.sp, maxLines = 1)
            }
        } else if (m != null) {
            val state = m.state
            val on = state == null || state.state == android.media.session.PlaybackState.STATE_PLAYING
            if (big) Column(Modifier.fillMaxSize().padding(20.dp), Arrangement.SpaceBetween, Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Art(m, 54.dp)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(m.title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(m.artist, color = Color.Gray, fontSize = 13.sp, maxLines = 1)
                    }
                    if (on) Bars()
                }
                val position = if (state == null) 0L else state.position + if (on) ((now - state.lastPositionUpdateTime) * state.playbackSpeed).toLong().coerceAtLeast(0) else 0L
                Box(Modifier.fillMaxWidth().height(5.dp).background(Color(0x44FFFFFF), RoundedCornerShape(3.dp))) {
                    Box(Modifier.fillMaxWidth(if (m.duration > 0) (position.toFloat() / m.duration).coerceIn(0f, 1f) else 0f).fillMaxHeight().background(Color.White, RoundedCornerShape(3.dp)))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(48.dp)) {
                    listOf("◀◀", if (on) "❚❚" else "▶", "▶▶").forEachIndexed { i, label ->
                        Text(label, Modifier.clickable {
                            val t = m.control?.transportControls
                            when { i == 0 -> t?.skipToPrevious(); i == 2 -> t?.skipToNext(); on -> t?.pause(); else -> t?.play() }
                        }, Color.White, fontSize = 22.sp)
                    }
                }
            } else Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Art(m, 26.dp)
                if (on) Bars()
            }
        }
    }
}
