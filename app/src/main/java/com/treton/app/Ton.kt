package com.treton.app
import android.Manifest.permission as P
import android.app.NotificationManager
import android.content.*
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract.*
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.Settings
import android.speech.*
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.*
import androidx.datastore.preferences.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import java.net.URL
import java.net.HttpURLConnection
import java.time.LocalDate

val KEY = stringPreferencesKey("gemini")
val NOTES = stringPreferencesKey("notes")

suspend fun gemini(key: String, notes: String, said: String): JSONObject = withContext(Dispatchers.IO) {
    val rules = "You are Ton, a voice assistant made by Mihir. The user mixes English, Hindi and Marathi; reply briefly in their style. Today is ${LocalDate.now()} (${LocalDate.now().dayOfWeek}). " +
        "User's calendar notes (date|text):\n$notes\nReturn only JSON: {\"say\":string,\"action\":\"call|whatsapp_call|message|silent|wifi|data|hotspot|note|none\",\"name\":contact name in Latin letters,\"text\":message or note,\"date\":\"YYYY-MM-DD\"}."
    fun parts(t: String) = JSONObject().put("parts", org.json.JSONArray().put(JSONObject().put("text", t)))
    val body = JSONObject().put("systemInstruction", parts(rules)).put("contents", org.json.JSONArray().put(parts(said)))
        .put("generationConfig", JSONObject().put("responseMimeType", "application/json"))
    val c = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-flash-latest:generateContent").openConnection() as HttpURLConnection
    c.doOutput = true; c.connectTimeout = 15000; c.readTimeout = 30000
    c.setRequestProperty("Content-Type", "application/json"); c.setRequestProperty("x-goog-api-key", key)
    c.outputStream.use { it.write(body.toString().toByteArray()) }
    check(c.responseCode == 200) { "Gemini error ${c.responseCode}" }
    val out = JSONObject(c.inputStream.bufferedReader().readText()).getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts")
    JSONObject((0 until out.length()).joinToString("") { out.getJSONObject(it).optString("text") })
}
fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }.replace(Regex("(.)\\1+"), "$1")
fun find(c: Context, wanted: String): List<Pair<String, String>> {
    val q = norm(wanted); if (q.isEmpty()) return emptyList()
    val found = mutableListOf<Triple<Int, String, String>>()
    c.contentResolver.query(Phone.CONTENT_URI, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER), null, null, null)?.use {
        while (it.moveToNext()) {
            val name = it.getString(0) ?: continue
            val n = norm(name)
            val score = if (n == q) 0 else if (n.startsWith(q)) 1 else if (n.contains(q)) 2 else continue
            found.add(Triple(score, name, it.getString(1) ?: continue))
        }
    }
    val best = found.minOfOrNull { it.first }
    return found.filter { it.first == best }.map { it.second to it.third }.distinctBy { it.first }
}
suspend fun act(c: Context, r: JSONObject): String {
    val say = r.optString("say")
    val text = r.optString("text")
    val action = r.optString("action")
    fun go(i: Intent) = c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    when (action) {
        "call", "whatsapp_call", "message" -> {
            val people = find(c, r.optString("name"))
            if (people.isEmpty()) return "I couldn’t find that contact."
            if (people.size > 1) return "Which one: " + people.take(4).joinToString { it.first } + "?"
            val (name, number) = people[0]
            if (action == "call") go(Intent(Intent.ACTION_CALL, Uri.fromParts("tel", number, null)))
            else if (action == "message") {
                TonHands.sendUntil = android.os.SystemClock.elapsedRealtime() + 15000
                var n = number.filter { it.isDigit() }.trimStart('0'); if (n.length == 10) n = "91$n"
                go(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$n?text=${Uri.encode(text)}")))
            } else {
                val mime = "vnd.android.cursor.item/vnd.com.whatsapp.voip.call"
                val id = c.contentResolver.query(Data.CONTENT_URI, arrayOf(Data._ID), "${Data.MIMETYPE}=? AND ${Data.DISPLAY_NAME}=?", arrayOf(mime, name), null)
                    ?.use { if (it.moveToFirst()) it.getLong(0) else null } ?: return "$name has no WhatsApp call entry."
                go(Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse("content://com.android.contacts/data/$id"), mime).setPackage("com.whatsapp"))
            }
        }
        "silent" -> if (c.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted)
            c.getSystemService(AudioManager::class.java).ringerMode = AudioManager.RINGER_MODE_SILENT
            else { go(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)); return "Allow Do Not Disturb access, then ask again." }
        "wifi" -> TonHands.me?.tile("Wi-Fi", "WLAN") ?: go(Intent(Settings.Panel.ACTION_WIFI))
        "data" -> TonHands.me?.tile("Mobile data") ?: go(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
        "hotspot" -> TonHands.me?.tile("Hotspot") ?: go(Intent(Settings.ACTION_WIRELESS_SETTINGS))
        "note" -> c.store.edit { it[NOTES] = (it[NOTES] ?: "") + "${r.optString("date").ifBlank { LocalDate.now().toString() }}|$text\n" }
    }
    return say
}
@Composable
fun Ton() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val data = remember { ctx.store.data }.collectAsState(null).value ?: return
    var reply by remember { mutableStateOf("Tap the logo, or turn on Hey Ton.") }
    var heard by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var hands by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var awake by remember { mutableStateOf(false) }
    val voice = remember { TextToSpeech(ctx) {} }
    val ear = remember { SpeechRecognizer.createSpeechRecognizer(ctx) }
    fun listen() {
        busy = true
        ear.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN"))
    }
    fun speak(s: String) {
        reply = s
        voice.language = java.util.Locale.forLanguageTag(if (s.any { it in '\u0900'..'\u097F' }) "hi-IN" else "en-IN")
        voice.speak(s, TextToSpeech.QUEUE_FLUSH, null, "ton")
    }
    fun again() {}
    fun ask(said: String) {
        heard = said
        scope.launch {
            busy = true
            val p = ctx.store.data.first()
            val key = p[KEY].orEmpty()
            speak(if (key.isBlank()) "Add your Gemini key below first."
                else try { act(ctx, gemini(key, p[NOTES].orEmpty(), said)) } catch (e: CancellationException) { throw e } catch (e: Exception) { e.message ?: "Something went wrong." })
            busy = false; again()
        }
    }
    DisposableEffect(Unit) {
        ear.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle) {
                busy = false
                val s = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                val wake = Regex("(hey|hi|he)\\s+(ton|tone|tan|done|tun)\\b", RegexOption.IGNORE_CASE).find(s)
                val command = if (wake != null) s.substring(wake.range.last + 1).trim() else s
                if (s.isNotBlank() && command.isNotBlank() && (!hands || awake || wake != null)) { awake = false; ask(command) }
                else { if (wake != null) { awake = true; speak("Yes?") }; again() }
            }
            override fun onError(error: Int) { busy = false; again() }
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rms: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partial: Bundle?) {}
            override fun onEvent(type: Int, params: Bundle?) {}
        })
        onDispose { ear.destroy(); voice.shutdown() }
    }
    val ask4 = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}
    LaunchedEffect(Unit) { ask4.launch(arrayOf(P.RECORD_AUDIO, P.READ_CONTACTS, P.CALL_PHONE)) }
    val pulse by rememberInfiniteTransition(label = "").animateFloat(1f, 1.18f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "")
    Image(painterResource(R.drawable.logo), "Talk to Ton", Modifier.size(120.dp).scale(if (busy) pulse else 1f).clickable { listen() },
        colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(Gold))
    if (heard.isNotBlank()) Text("“$heard”")
    Glass(Modifier.fillMaxWidth()) { Text(reply, fontSize = 18.sp) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Hey Ton everywhere  ")
        Switch(hands, {
            val service = Intent(ctx, TonService::class.java)
            if (!Settings.canDrawOverlays(ctx)) ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")))
            else if (ctx.checkSelfPermission(P.RECORD_AUDIO) == 0) { hands = it; ear.cancel(); if (it) ctx.startForegroundService(service) else ctx.stopService(service) }
        })
    }
    TextButton({ ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) { Text("Allow Ton to tap for you (toggles, WhatsApp send)") }
    Row {
    }
    Glass(Modifier.fillMaxWidth()) {
        Text("Calendar notes", fontSize = 20.sp)
        var date by remember { mutableStateOf(LocalDate.now().toString()) }
        var note by remember { mutableStateOf("") }
        OutlinedTextField(date, { date = it }, label = { Text("Date (YYYY-MM-DD)") })
        OutlinedTextField(note, { note = it }, label = { Text("Note") })
        TextButton({ scope.launch { ctx.store.edit { it[NOTES] = (it[NOTES] ?: "") + "$date|$note\n" }; note = "" } }) { Text("Add") }
        val lines = data[NOTES].orEmpty().lines().filter { it.isNotBlank() }
        lines.sorted().forEach { line ->
            Text(line.replace("|", "  ") + "   ✕", Modifier.clickable { scope.launch { ctx.store.edit { it[NOTES] = (lines - line).joinToString("") { l -> "$l\n" } } } })
        }
    }
    var key by remember { mutableStateOf(data[KEY].orEmpty()) }
    OutlinedTextField(key, { key = it; scope.launch { ctx.store.edit { p -> p[KEY] = it.trim() } } }, Modifier.fillMaxWidth(),
        label = { Text("Gemini API key") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
}
