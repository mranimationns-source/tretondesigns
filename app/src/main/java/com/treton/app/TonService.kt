package com.treton.app
import android.accessibilityservice.AccessibilityService
import android.app.*
import android.content.Intent
import android.graphics.PixelFormat
import android.os.*
import android.speech.*
import android.speech.tts.TextToSpeech
import android.view.*
import android.view.accessibility.*
import android.view.animation.*
import android.widget.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

class TonService : Service(), RecognitionListener {
    private val scope = MainScope()
    private var ear: SpeechRecognizer? = null
    private lateinit var voice: TextToSpeech
    private var popup: LinearLayout? = null
    private var label: TextView? = null
    private var awake = false
    override fun onBind(i: Intent?): IBinder? = null
    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("t", "Ton", NotificationManager.IMPORTANCE_LOW))
        startForeground(2, Notification.Builder(this, "t").setSmallIcon(R.drawable.logo).setContentTitle("Ton is listening").build())
        voice = TextToSpeech(this) {}
        ear = SpeechRecognizer.createSpeechRecognizer(this).also { it.setRecognitionListener(this) }
        listen()
    }
    private fun listen() {
        ear?.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN"))
    }
    private fun again() { scope.launch { delay(900); while (voice.isSpeaking) delay(300); if (!awake) hide(); listen() } }
    private fun show(text: String) {
        label?.let { it.text = text; return }
        val logo = ImageView(this).apply { setImageResource(R.drawable.logo) }
        logo.startAnimation(ScaleAnimation(1f, 1.2f, 1f, 1.2f, 1, .5f, 1, .5f).apply { duration = 700; repeatCount = -1; repeatMode = Animation.REVERSE })
        val words = TextView(this).apply { this.text = text; textSize = 20f; setTextColor(-1); gravity = Gravity.CENTER; setPadding(60, 80, 60, 0) }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; addView(logo, 360, 360); addView(words); setOnClickListener { awake = false; hide() } }
        val p = WindowManager.LayoutParams(-1, -1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_DIM_BEHIND, PixelFormat.TRANSLUCENT)
        p.dimAmount = .7f
        if (Build.VERSION.SDK_INT >= 31) { p.flags = p.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND; p.blurBehindRadius = 90 }
        try { getSystemService(WindowManager::class.java).addView(box, p); popup = box; label = words } catch (e: Exception) {}
    }
    private fun hide() { popup?.let { getSystemService(WindowManager::class.java).removeView(it) }; popup = null; label = null }
    private fun speak(s: String) { show(s); voice.speak(s, TextToSpeech.QUEUE_FLUSH, null, "t") }
    override fun onResults(r: Bundle) {
        val s = r.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
        val wake = Regex("(hey|hi|he)\\s+(ton|tone|tan|done|tun)\\b", RegexOption.IGNORE_CASE).find(s)
        val command = if (wake != null) s.substring(wake.range.last + 1).trim() else if (awake) s else ""
        if (command.isNotBlank()) {
            awake = false; show("“$command”")
            scope.launch {
                val p = store.data.first()
                speak(try {
                    if (p[KEY].isNullOrBlank()) "Add your Gemini key in Treton first." else act(this@TonService, gemini(p[KEY]!!, p[NOTES].orEmpty(), command))
                } catch (e: CancellationException) { throw e } catch (e: Exception) { e.message ?: "Something went wrong." })
                delay(1500); again()
            }
        } else { if (wake != null) { awake = true; speak("Yes?") } else awake = false; again() }
    }
    override fun onError(error: Int) { awake = false; again() }
    override fun onReadyForSpeech(params: Bundle?) {}
    override fun onBeginningOfSpeech() {}
    override fun onRmsChanged(rms: Float) {}
    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEndOfSpeech() {}
    override fun onPartialResults(partial: Bundle?) {}
    override fun onEvent(type: Int, params: Bundle?) {}
    override fun onDestroy() { scope.cancel(); ear?.destroy(); voice.shutdown(); hide(); super.onDestroy() }
}

class TonHands : AccessibilityService() {
    companion object { var me: TonHands? = null; var sendUntil = 0L }
    override fun onServiceConnected() { me = this }
    override fun onDestroy() { me = null; super.onDestroy() }
    override fun onInterrupt() {}
    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        if (SystemClock.elapsedRealtime() > sendUntil) return
        val send = rootInActiveWindow?.findAccessibilityNodeInfosByViewId("com.whatsapp:id/send")?.firstOrNull() ?: return
        if (send.performAction(AccessibilityNodeInfo.ACTION_CLICK)) sendUntil = 0
    }
    fun tile(vararg names: String) {
        performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
        val h = Handler(mainLooper)
        fun search(n: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
            if (n == null) return null
            val words = "${n.text} ${n.contentDescription}"
            if (names.any { words.contains(it, true) }) return n
            for (i in 0 until n.childCount) search(n.getChild(i))?.let { return it }
            return null
        }
        h.postDelayed({
            var node = windows.firstNotNullOfOrNull { search(it.root) }
            while (node != null && !node.isClickable) node = node.parent
            node?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            h.postDelayed({ performGlobalAction(GLOBAL_ACTION_BACK) }, 900)
        }, 1000)
    }
}
