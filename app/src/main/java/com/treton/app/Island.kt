package com.treton.app
import android.accessibilityservice.AccessibilityService
import android.app.Notification
import android.graphics.PixelFormat
import android.service.notification.*
import android.view.*
import android.view.accessibility.AccessibilityEvent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.*
import androidx.savedstate.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow

val latest = MutableStateFlow("")
class NoteService : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!sbn.isOngoing) latest.value = sbn.notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: return
    }
}
class IslandService : AccessibilityService(), SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry get() = saved.savedStateRegistry
    private val scope = MainScope()
    private var view: View? = null

    override fun onCreate() { super.onCreate(); saved.performRestore(null); registry.currentState = Lifecycle.State.RESUMED }
    override fun onServiceConnected() { scope.launch { look().collect { show(it) } } }

    private fun show(l: Look) {
        val wm = getSystemService(WindowManager::class.java)
        view?.let { wm.removeView(it) }; view = null
        if (!l.island) return
        val density = resources.displayMetrics.density
        val cut = wm.currentWindowMetrics.windowInsets.displayCutout?.boundingRectTop
        val top = when (l.camera) {
            0 -> 0
            1 -> cut?.takeIf { !it.isEmpty }?.let { (it.centerY() - 18 * density).toInt() } ?: (8 * density).toInt()
            else -> (4 * density).toInt()
        }
        val v = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@IslandService)
            setViewTreeSavedStateRegistryOwner(this@IslandService)
            setContent { Island(l) }
        }
        val p = WindowManager.LayoutParams(-2, -2, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT)
        p.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        p.y = top + (l.offset * density).toInt()
        p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        wm.addView(v, p); view = v
    }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    override fun onDestroy() {
        view?.let { getSystemService(WindowManager::class.java).removeView(it) }
        scope.cancel(); super.onDestroy()
    }
}
@Composable
fun Island(l: Look) {
    val text by latest.collectAsState()
    LaunchedEffect(text) { delay(5000); latest.value = "" }
    val shape = if (l.camera == 0) RoundedCornerShape(bottomStart = 22.dp, bottomEnd = 22.dp) else RoundedCornerShape(22.dp)
    val fill = when (l.style) { 1 -> Color(0x33000000); 2 -> Color(0x99101828); else -> Color.Black }
    Box(Modifier.animateContentSize(spring(dampingRatio = .65f))
        .background(fill, shape).border(1.dp, Color(0x44FFFFFF), shape)
        .size(if (text.isEmpty()) l.width.dp else 300.dp, if (text.isEmpty()) 36.dp else 72.dp),
        Alignment.Center) {
        if (text.isNotEmpty()) Text(text, Modifier.padding(top = 28.dp, start = 16.dp, end = 16.dp), Color.White, maxLines = 1)
    }
}
