package com.treton.app
import android.appwidget.AppWidgetManager
import android.content.*
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

val Sky = Color(0xFF5AC8FA)
class MainActivity : ComponentActivity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        setContent {
            MaterialTheme(darkColorScheme(primary = Sky, background = Color(0xFF07111F))) {
                var splash by remember { mutableStateOf(true) }
                Surface(Modifier.fillMaxSize()) { if (splash) Splash { splash = false } else Home() }
            }
        }
    }
}
@Composable
fun Splash(done: () -> Unit) {
    val pop = remember { Animatable(0f) }
    var name by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(.5f, 200f)); name = true; delay(1200); done() }
    Row(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterVertically) {
        Image(painterResource(R.drawable.logo), "Treton", Modifier.size(96.dp).scale(pop.value))
        AnimatedVisibility(name, enter = expandHorizontally(tween(600)) + fadeIn()) {
            Text("Treton", Modifier.padding(start = 16.dp), fontSize = 40.sp)
        }
    }
}
@Composable
fun Glass(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(modifier.clip(shape).background(Color(0x1F5AC8FA)).border(1.dp, Color(0x33FFFFFF), shape).padding(16.dp), content = content)
}
@Composable
fun Home() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by remember { ctx.look() }.collectAsState(null)
    val l = state ?: return
    var tab by remember { mutableIntStateOf(0) }
    fun open(action: String) = ctx.startActivity(Intent(action))
    Box(Modifier.fillMaxSize().systemBarsPadding(), Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp).padding(bottom = 90.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(if (tab == 0) "Themes" else "Widgets", fontSize = 34.sp)
            if (tab == 0) {
                listOf("Apple" to 2, "Nothing" to 3, "Samsung" to 0, "Mihir's Special" to -1).chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        row.forEach { (name, s) ->
                            Glass(Modifier.weight(1f).height(100.dp).clickable {
                                if (s < 0) Toast.makeText(ctx, "Mihir's Special is in the making", Toast.LENGTH_SHORT).show()
                                else scope.launch { ctx.save(STYLE, s) }
                            }) { Text(name, fontSize = 18.sp); Text(if (s < 0) "In the making" else if (l.style == s) "Selected ✓" else "Tap to apply", color = Sky) }
                        }
                    }
                }
                Glass(Modifier.fillMaxWidth()) {
                    Text("Dynamic Island", fontSize = 20.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("U notch", "Punch hole", "Bezel").forEachIndexed { i, n ->
                            FilterChip(l.camera == i, { scope.launch { ctx.save(CAMERA, i) } }, { Text(n) })
                        }
                    }
                    Switch(l.island, { scope.launch { ctx.save(ISLAND, it) } })
                    Knob("Up / down", l.offset, -20f..40f) { ctx.save(OFFSET, it) }
                    Knob("Width", l.width, 80f..220f) { ctx.save(WIDTH, it) }
                    TextButton({ open(Settings.ACTION_ACCESSIBILITY_SETTINGS) }) { Text("1. Allow Accessibility") }
                    TextButton({ open(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) }) { Text("2. Allow Notification Access") }
                    TextButton({ ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:${ctx.packageName}"))) }) { Text("Restricted settings & battery (App info)") }
                }
            } else {
                Glass(Modifier.fillMaxWidth()) {
                    Text("Colour")
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf(0xFF5AC8FA, 0xFFFF453A, 0xFF30D158, 0xFFFFD60A, 0xFFBF5AF2).forEach { c ->
                            Box(Modifier.size(36.dp).background(Color(c), CircleShape).border(if (l.accent == c) 3.dp else 0.dp, Color.White, CircleShape)
                                .clickable { scope.launch { ctx.save(ACCENT, c) } })
                        }
                    }
                    Knob("Opacity", l.opacity, 0f..1f) { ctx.save(OPACITY, it) }
                    Knob("Corner radius", l.radius, 0f..48f) { ctx.save(RADIUS, it) }
                }
                listOf("Apple · Calendar" to AppleReceiver::class.java, "Nothing · Dot date" to NothingReceiver::class.java,
                    "Samsung · Battery" to SamsungReceiver::class.java).forEach { (name, cls) ->
                    Glass(Modifier.fillMaxWidth()) {
                        Text(name, fontSize = 18.sp)
                        Button({ AppWidgetManager.getInstance(ctx).requestPinAppWidget(ComponentName(ctx, cls), null, null) }) { Text("Add to home screen") }
                    }
                }
            }
        }
        Row(Modifier.align(Alignment.BottomCenter).padding(16.dp).background(Color(0xEE12253D), CircleShape).padding(6.dp)) {
            listOf("Themes", "Widgets").forEachIndexed { i, n ->
                TextButton({ tab = i }, Modifier.background(if (tab == i) Color(0x405AC8FA) else Color.Transparent, CircleShape)) { Text(n) }
            }
        }
    }
}
@Composable
fun Knob(label: String, value: Float, range: ClosedFloatingPointRange<Float>, save: suspend (Float) -> Unit) {
    var v by remember(value) { mutableFloatStateOf(value) }
    val scope = rememberCoroutineScope()
    Text(label)
    Slider(v, { v = it }, valueRange = range, onValueChangeFinished = { scope.launch { save(v) } })
}
