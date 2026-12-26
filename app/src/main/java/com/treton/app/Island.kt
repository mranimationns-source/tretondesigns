package com.treton.app
import android.app.*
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

val message = MutableStateFlow("")
class IslandService : Service(), SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry get() = saved.savedStateRegistry
    private val scope = MainScope()
    private var view: View? = null
    override fun onBind(i: Intent?): android.os.IBinder? = null
    override fun onCreate() {
        super.onCreate(); saved.performRestore(null); registry.currentState = Lifecycle.State.RESUMED
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("i", "Island", NotificationManager.IMPORTANCE_LOW))
        startForeground(1, Notification.Builder(this, "i").setSmallIcon(R.drawable.logo).setContentTitle("Treton Island is on").build())
        scope.launch { store.data.map { (it[CAMERA] ?: 1) to (it[OFFSET] ?: 0f) }.distinctUntilChanged().collect { show(it.first, it.second) } }
    }
    private fun remove() { view?.let { getSystemService(WindowManager::class.java).removeView(it) }; view = null }
    private fun show(camera: Int, offset: Float) {
        remove()
        val v = ComposeView(this)
        v.setViewTreeLifecycleOwner(this); v.setViewTreeSavedStateRegistryOwner(this)
        v.setContent {
            val text by message.collectAsState()
            LaunchedEffect(text) { delay(4000); message.value = "" }
            val shape = if (camera == 0) RoundedCornerShape(bottomStart = 22.dp, bottomEnd = 22.dp) else RoundedCornerShape(30.dp)
            Box(Modifier.animateContentSize(spring(dampingRatio = .6f)).background(Color.Black, shape)
                .size(if (text.isEmpty()) 120.dp else 320.dp, if (text.isEmpty()) 34.dp else 86.dp), Alignment.BottomCenter) {
                if (text.isNotEmpty()) Text(text, Modifier.padding(18.dp), Color.White, maxLines = 1)
            }
        }
        val p = WindowManager.LayoutParams(-2, -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT)
        p.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        p.y = ((listOf(0, 6, 2)[camera] + offset) * resources.displayMetrics.density).toInt()
        p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        getSystemService(WindowManager::class.java).addView(v, p); view = v
    }
    override fun onDestroy() { remove(); scope.cancel(); super.onDestroy() }
}
