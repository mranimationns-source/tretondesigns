package com.treton.app
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import androidx.datastore.preferences.core.*
import kotlinx.coroutines.launch

val MODE = intPreferencesKey("mode")
val NAME = stringPreferencesKey("name")
val EMAIL = stringPreferencesKey("email")
val ISLAND_ON = booleanPreferencesKey("islandOn")
val LocalDark = compositionLocalOf { true }
const val OWNER = "founder.mihir@gmail.com"

@Composable
fun Sky(content: @Composable () -> Unit) {
    val dark = LocalDark.current
    val twinkle by rememberInfiniteTransition(label = "").animateFloat(0f, 6.28f, infiniteRepeatable(tween(5000, easing = LinearEasing)), label = "")
    val stars = remember { List(110) { Offset(Math.random().toFloat(), Math.random().toFloat()) } }
    val back = if (dark) listOf(Color(0xFF0A0710), Color(0xFF2A1D24)) else listOf(Color(0xFF9FC3E6), Color(0xFFE9F1F8))
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(back))) {
        Canvas(Modifier.fillMaxSize()) {
            stars.forEachIndexed { i, s ->
                val a = .35f + .3f * kotlin.math.sin(twinkle + i)
                var at = Offset(s.x * size.width, s.y * size.height)
                val lens = Offset(size.width / 2, size.height - 48.dp.toPx())
                val d = at - lens
                val inside = kotlin.math.abs(d.y) < 32.dp.toPx() && kotlin.math.abs(d.x) < size.width * .45f
                if (inside) at = lens + Offset(d.x * 1.12f, d.y * 1.5f)
                drawCircle((if (i % 3 == 0) Color(0xFFD6BE78) else Color.White).copy(alpha = a), (1 + i % 3).dp.toPx() * if (inside) 1.3f else .6f, at)
            }
        }
        content()
    }
}
fun mail(c: android.content.Context, subject: String, body: String) = try {
    c.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$OWNER?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}")))
} catch (e: Exception) { Toast.makeText(c, "No email app. Write to $OWNER", Toast.LENGTH_LONG).show() }

@Composable
fun Contact() {
    val ctx = LocalContext.current
    var subject by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    Glass(Modifier.fillMaxWidth()) {
        Text(OWNER)
        OutlinedTextField(subject, { subject = it }, Modifier.fillMaxWidth(), label = { Text("Subject") })
        OutlinedTextField(body, { body = it }, Modifier.fillMaxWidth(), label = { Text("Message") }, minLines = 4)
        Button({ mail(ctx, subject, body) }, Modifier.fillMaxWidth().padding(top = 10.dp)) { Text("Open in email app") }
    }
}
@Composable
fun Profile(contact: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by remember { ctx.store.data }.collectAsState(null)
    val data = prefs ?: return
    var page by remember { mutableStateOf("") }
    Glass(Modifier.fillMaxWidth()) {
        Text("Your account", fontSize = 20.sp)
        listOf("Name" to NAME, "Email" to EMAIL).forEach { (label, key) ->
            var v by remember { mutableStateOf(data[key] ?: "") }
            OutlinedTextField(v, { v = it; scope.launch { ctx.store.edit { p -> p[key] = v } } }, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true)
        }
        Text("Saved only on this phone.", fontSize = 12.sp)
        TextButton({ scope.launch { ctx.store.edit { it.remove(NAME); it.remove(EMAIL) }; page = "" } }) { Text("Delete my name and email") }
    }
    Glass(Modifier.fillMaxWidth()) {
        Text("Appearance", fontSize = 20.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Light", "Dark", "System").forEachIndexed { i, n -> FilterChip((data[MODE] ?: 1) == i, { scope.launch { ctx.store.edit { it[MODE] = i } } }, { Text(n) }) }
        }
        Text("Settings", Modifier.padding(top = 12.dp), fontSize = 20.sp)
        TextButton({ ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))) }) { Text("Permissions and battery") }
        TextButton(contact) { Text("Contact us") }
        val pages = mapOf(
            "Info" to "Treton. Designed and made by Mihir. Version 0.5.",
            "Terms" to "Treton is provided as is, for personal use. Features may differ between phones. Do not misuse the app or copy it without Mihir’s permission. Apple, Samsung and Nothing are trademarks of their owners; Treton is not affiliated with them.",
            "Privacy policy" to "Your name, email and settings stay on this phone. With Notification Access, Treton reads notifications and music details to show them on the Island; they are not stored or sent. Ton uses the microphone and your contacts when you ask it. Speech is processed by your phone’s speech service. What you say to Ton and your calendar notes are sent to Google Gemini using your key. With Hey Ton on, the microphone listens through your phone’s speech service until you turn it off. With tap access, Ton reads the screen only to press the switch or Send button you asked for. The weather city is sent to Open-Meteo. Nothing is sent to us. If you email us, we receive what you write and your email address. Permission to display over other apps is used for the Island. Ask $OWNER about your data.")
        pages.forEach { (title, text) ->
            TextButton({ page = if (page == title) "" else title }) { Text(title) }
            if (page == title) Text(text, fontSize = 14.sp)
        }
    }
}
@Composable
fun IslandCard() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by remember { ctx.store.data }.collectAsState(null)
    val data = prefs ?: return
    val c = data.island()
    val on = data[ISLAND_ON] == true && Settings.canDrawOverlays(ctx)
    fun <T> put(k: Preferences.Key<T>, v: T) { scope.launch { ctx.store.edit { it[k] = v } } }
    LaunchedEffect(on) { if (on) ctx.startForegroundService(Intent(ctx, IslandService::class.java)) }
    Glass(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Dynamic Island", Modifier.weight(1f), fontSize = 20.sp)
            Switch(on, {
                val service = Intent(ctx, IslandService::class.java)
                if (!Settings.canDrawOverlays(ctx)) ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")))
                else { put(ISLAND_ON, it); if (it) ctx.startForegroundService(service) else ctx.stopService(service) }
            })
        }
        listOf(Triple(CAMERA, c.camera, listOf("U notch", "Dot", "Bezel")), Triple(LOOK, c.look, listOf("Black", "Liquid", "Clear"))).forEach { (key, now, names) ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                names.forEachIndexed { i, n -> FilterChip(now == i, { put(key, i) }, { Text(n) }) }
            }
        }
        listOf(
            Triple("Left / right", XOFF, c.x) to -120f..120f, Triple("Up / down", OFFSET, c.y) to -30f..60f,
            Triple("Width", WIDE, c.w) to 70f..220f, Triple("Height", TALL, c.h) to 24f..50f, Triple("Corner radius", ROUND, c.round) to 0f..50f
        ).forEach { (item, range) ->
            val (label, key, value) = item
            var v by remember(value) { mutableFloatStateOf(value) }
            Text(label)
            Slider(v, { v = it }, valueRange = range, onValueChangeFinished = { put(key, v) })
        }
        TextButton({ ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }) { Text("Allow Notification Access (music, messages, calls)") }
        Text("Play music or get a message to see it. Tap the music island to expand. Demo buttons:", fontSize = 12.sp)
        Row {
            TextButton({ nowAlert.value = Alert("msg", "Mihir", "Hey! Welcome to Treton") }, enabled = on) { Text("Message") }
            TextButton({ nowPlaying.value = Playing("Demo Song", "Treton", null, null, 0, null) }, enabled = on) { Text("Music") }
            TextButton({ nowAlert.value = Alert("call", "Mihir", "Demo call", listOf("Decline" to null, "Answer" to null)) }, enabled = on) { Text("Call") }
            TextButton({ nowAlert.value = null; nowPlaying.value = null }, enabled = on) { Text("Clear") }
        }
    }
}
