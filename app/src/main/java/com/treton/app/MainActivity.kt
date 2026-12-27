package com.treton.app
import android.appwidget.AppWidgetManager
import android.content.*
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import kotlinx.coroutines.flow.map
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

val Gold = Color(0xFFD6BE78)
val Brand = FontFamily(Font(R.font.brand))
class MainActivity : ComponentActivity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        setContent {
            val mode by remember { store.data.map { it[MODE] ?: 1 } }.collectAsState(1)
            val dark = mode == 1 || (mode == 2 && isSystemInDarkTheme())
            val ink = if (dark) Color(0xFFF6EFE6) else Color(0xFF14202E)
            var intro by remember { mutableStateOf(true) }
            MaterialTheme(if (dark) darkColorScheme(primary = Gold, onPrimary = Color(0xFF14101A)) else lightColorScheme(primary = Color(0xFF14202E))) {
                CompositionLocalProvider(LocalDark provides (dark || intro), LocalContentColor provides if (intro) Color(0xFFF6EFE6) else ink) {
                    Sky {
                        Crossfade(intro, animationSpec = tween(700), label = "") { if (it) Intro { intro = false } else Home() }
                    }
                }
            }
        }
    }
}
@Composable
fun Intro(done: () -> Unit) {
    val pop = remember { Animatable(0f) }
    var name by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(.5f, 180f)); delay(200); name = true; delay(1500); done() }
    Row(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterVertically) {
        Image(painterResource(R.drawable.logo), null, Modifier.size(92.dp).scale(pop.value))
        AnimatedVisibility(name, enter = expandHorizontally(tween(800)) + fadeIn(tween(800))) {
            Text("Treton", Modifier.padding(start = 16.dp), fontFamily = Brand, fontSize = 38.sp, maxLines = 1)
        }
    }
}
@Composable
fun Glass(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val s = RoundedCornerShape(30.dp)
    Column(modifier.clip(s).background(if (LocalDark.current) Color(0x0FFFFFFF) else Color(0x73FFFFFF)).border(1.dp, LocalContentColor.current.copy(alpha = .25f), s).padding(18.dp), content = content)
}
@Composable
fun Home() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) }
    var brand by remember { mutableIntStateOf(-1) }
    var kind by remember { mutableIntStateOf(-1) }
    var color by remember { mutableLongStateOf(colors[0]) }
    var size by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf(false) }
    fun back() { if (editing) editing = false else if (kind >= 0) kind = -1 else brand = -1 }
    fun toast(s: String) = Toast.makeText(ctx, s, Toast.LENGTH_SHORT).show()
    BackHandler(brand >= 0) { back() }
    val style = brand.coerceIn(0, 2)
    Box(Modifier.fillMaxSize().systemBarsPadding(), Alignment.TopCenter) {
        key(tab, brand, kind) {
        Column(Modifier.widthIn(max = 560.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp).padding(bottom = 90.dp),
            Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
            if (brand >= 0) TextButton({ back() }, Modifier.align(Alignment.Start)) { Text("‹ Back") }
            Text(if (brand < 0) listOf("Themes", "Widgets", "Contact", "Profile", "Ton")[tab] else brands[brand], fontFamily = Brand, fontSize = 26.sp)
            if (tab == 4) Ton() else if (tab == 2) Contact() else if (tab == 3) Profile { tab = 2 } else if (brand < 0) {
                brands.forEachIndexed { i, n ->
                    Glass(Modifier.fillMaxWidth().clickable { if (tab == 1 && i == 3) toast("Mihir’s Special is in the making") else brand = i }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (i == 3) Image(painterResource(R.drawable.logo), null, Modifier.size(52.dp), colorFilter = ColorFilter.tint(LocalContentColor.current))
                            else Box(Modifier.size(52.dp).background(Color.White, CircleShape), Alignment.Center) { Text(n.take(1), color = Color.Black, fontFamily = Brand, fontSize = 22.sp) }
                            Text(n, Modifier.padding(start = 16.dp), fontSize = 20.sp)
                        }
                    }
                }
                if (tab == 0) IslandCard()
            } else if (tab == 0) {
                Glass(Modifier.fillMaxWidth()) {
                    Text("${brands[brand]} theme", fontSize = 22.sp)
                    Text("A full phone theme is coming soon.", Modifier.padding(vertical = 12.dp))
                    Button({ toast("Theme download is coming soon") }, Modifier.fillMaxWidth()) { Text("Download theme") }
                }
            } else if (kind < 0) {
                kinds.forEachIndexed { i, n ->
                    Preview(style, i, colors[0], if (i == 2) 1 else 0, Modifier.clickable { kind = i; color = colors[0]; size = if (i == 2) 1 else 0; editing = false })
                    Text(n)
                }
            } else {
                Preview(style, kind, color, size, Modifier)
                if (!editing) OutlinedButton({ editing = true }, Modifier.fillMaxWidth()) { Text("Edit widget") }
                else Glass(Modifier.fillMaxWidth()) {
                    Text("Colour")
                    Row(Modifier.padding(vertical = 10.dp), Arrangement.spacedBy(10.dp)) {
                        colors.forEach { c -> Box(Modifier.size(36.dp).background(Color(c), CircleShape).border(if (c == color) 4.dp else 0.dp, Color.Gray, CircleShape).clickable { color = c }) }
                    }
                    if (kind == 10) {
                        var city by remember { mutableStateOf("") }
                        OutlinedTextField(city, { city = it }, label = { Text("City") }, singleLine = true)
                        TextButton({ scope.launch { ctx.store.edit { it[CITY] = city }; loadExtras(ctx) } }) { Text("Update weather") }
                    }
                    Text("Size")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Small", "Medium", "Large").forEachIndexed { i, n -> FilterChip(size == i, { size = i }, { Text(n) }) }
                    }
                }
                Button({
                    scope.launch {
                        ctx.store.edit { it[PENDING] = "$style,$kind,$color" }
                        val cls = listOf(Small::class.java, Medium::class.java, Large::class.java)[size]
                        if (!AppWidgetManager.getInstance(ctx).requestPinAppWidget(ComponentName(ctx, cls), null, null)) toast("Add it from your launcher’s widget list")
                    }
                }, Modifier.fillMaxWidth()) { Text("Add to home screen") }
            }
        }
        }
        Row(Modifier.align(Alignment.BottomCenter).padding(14.dp).widthIn(max = 520.dp).fillMaxWidth()
            .background(if (LocalDark.current) Color(0x991B141E) else Color(0x99FFFFFF), CircleShape).border(1.dp, LocalContentColor.current.copy(alpha = .25f), CircleShape).padding(5.dp)) {
            listOf(0 to "Themes", 1 to "Widgets", 4 to "Ton", 2 to "Contact", 3 to "Profile").forEach { (i, n) ->
                TextButton({ tab = i; brand = -1; kind = -1; editing = false }, Modifier.weight(1f).background(if (tab == i) Gold.copy(alpha = .3f) else Color.Transparent, CircleShape),
                    contentPadding = PaddingValues(0.dp)) { Text(n, color = LocalContentColor.current, fontSize = 13.sp) }
            }
        }
    }
}
@Composable
fun Preview(style: Int, kind: Int, color: Long, size: Int, modifier: Modifier) {
    val ctx = LocalContext.current
    val w = if (size == 0) 158 else 320
    val h = if (size == 2) 320 else 158
    LaunchedEffect(Unit) { if (kind >= 10) loadExtras(ctx) }
    val data = extras
    val image = remember(style, kind, color, size, data) { render(ctx, style, kind, color, w, h, true).asImageBitmap() }
    Image(image, kinds[kind], modifier.size(w.dp, h.dp))
}
