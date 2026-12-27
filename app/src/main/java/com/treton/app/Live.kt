package com.treton.app
import android.app.*
import android.content.ComponentName
import android.media.MediaMetadata
import android.media.session.*
import android.service.notification.*
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import androidx.glance.appwidget.updateAll

data class Playing(val title: String, val artist: String, val art: ImageBitmap?, val state: PlaybackState?, val duration: Long, val control: MediaController?)
data class Alert(val kind: String, val title: String, val text: String, val actions: List<Pair<String, PendingIntent?>> = emptyList(), val key: String = "")
val nowPlaying = MutableStateFlow<Playing?>(null)
val nowAlert = MutableStateFlow<Alert?>(null)

class NoteService : NotificationListenerService() {
    private var current: MediaController? = null
    private val changes = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = publish()
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onSessionDestroyed() { current = null; publish() }
    }
    private val sessions = MediaSessionManager.OnActiveSessionsChangedListener { pick(it.orEmpty()) }
    private fun pick(list: List<MediaController>) {
        current?.unregisterCallback(changes)
        current = list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: list.firstOrNull()
        current?.registerCallback(changes); publish()
    }
    private fun publish() {
        val c = current
        val m = c?.metadata
        val s = c?.playbackState
        nowPlaying.value = if (m == null || s == null || s.state == PlaybackState.STATE_STOPPED || s.state == PlaybackState.STATE_NONE) null else Playing(
            m.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "Unknown",
            m.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: "",
            (m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: m.getBitmap(MediaMetadata.METADATA_KEY_ART))?.asImageBitmap(),
            s, m.getLong(MediaMetadata.METADATA_KEY_DURATION), c)
        kotlinx.coroutines.MainScope().launch { loadExtras(this@NoteService); TretonWidget().updateAll(this@NoteService) }
    }
    override fun onListenerConnected() {
        val manager = getSystemService(MediaSessionManager::class.java)
        val me = ComponentName(this, NoteService::class.java)
        manager.addOnActiveSessionsChangedListener(sessions, me)
        pick(manager.getActiveSessions(me))
    }
    override fun onListenerDisconnected() {
        getSystemService(MediaSessionManager::class.java).removeOnActiveSessionsChangedListener(sessions)
        current?.unregisterCallback(changes); current = null; nowPlaying.value = null
    }
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val n = sbn.notification
        if (sbn.packageName == packageName) return
        val title = n.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: return
        val text = n.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
        if (n.category == Notification.CATEGORY_CALL)
            nowAlert.value = Alert("call", title, text, n.actions?.map { it.title.toString() to it.actionIntent } ?: emptyList(), sbn.key)
        else if (!sbn.isOngoing && n.flags and Notification.FLAG_GROUP_SUMMARY == 0 && nowAlert.value?.kind != "call")
            nowAlert.value = Alert("msg", title, text, key = sbn.key)
    }
    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (nowAlert.value?.key == sbn.key) nowAlert.value = null
    }
}
