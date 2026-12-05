package com.insanity.sheet

import android.content.ComponentName
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import kotlinx.coroutines.flow.MutableStateFlow

private const val AUDIBLE = "com.audible.application"

data class Playback(
    val pkg: String,
    val title: String?,
    val album: String?,
    val durationMs: Long,
    val positionMs: Long,
    val updatedAt: Long,
    val speed: Float,
    val playing: Boolean,
    val meta: String,
) {
    // Media sessions only report position occasionally; extrapolate between reports
    fun positionNow() =
        if (playing) positionMs + ((SystemClock.elapsedRealtime() - updatedAt) * speed).toLong() else positionMs
}

class AudibleListener : NotificationListenerService() {
    companion object {
        val playback = MutableStateFlow<Playback?>(null)
    }

    private var controller: MediaController? = null
    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = publish()
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onQueueChanged(queue: MutableList<MediaSession.QueueItem>?) = publish()
    }
    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { pick(it) }

    override fun onListenerConnected() {
        val msm = getSystemService(MediaSessionManager::class.java)
        val cn = ComponentName(this, AudibleListener::class.java)
        msm.addOnActiveSessionsChangedListener(sessionsListener, cn)
        pick(msm.getActiveSessions(cn))
    }

    override fun onListenerDisconnected() {
        getSystemService(MediaSessionManager::class.java).removeOnActiveSessionsChangedListener(sessionsListener)
        controller?.unregisterCallback(callback)
        controller = null
    }

    // Prefer Audible; fall back to any other player so the app can be tested without it
    private fun pick(list: List<MediaController>?) {
        val c = list?.firstOrNull { it.packageName == AUDIBLE } ?: list?.firstOrNull()
        if (c?.sessionToken == controller?.sessionToken) return
        controller?.unregisterCallback(callback)
        controller = c
        c?.registerCallback(callback)
        publish()
    }

    private fun publish() {
        val c = controller
        val s = c?.playbackState
        val m = c?.metadata
        playback.value = if (c == null || s == null) null else Playback(
            pkg = c.packageName,
            title = m?.getString(MediaMetadata.METADATA_KEY_TITLE),
            album = m?.getString(MediaMetadata.METADATA_KEY_ALBUM),
            durationMs = m?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0,
            positionMs = s.position,
            updatedAt = s.lastPositionUpdateTime,
            speed = s.playbackSpeed,
            playing = s.state == PlaybackState.STATE_PLAYING,
            meta = buildString {
                // Temporary: dump everything Audible exposes, to find where the chapter lives
                m?.let { mm -> mm.keySet().filterNot { "ART" in it || "ICON" in it }.forEach { append("$it=${mm.getText(it) ?: mm.getLong(it)}\n") } }
                val q = c.queue
                append("queue=${q?.size} active=${s.activeQueueItemId}")
                q?.firstOrNull { it.queueId == s.activeQueueItemId }?.let { append(" -> ${it.description.title} / ${it.description.subtitle}") }
                q?.take(5)?.forEach { append("\n  #${it.queueId} ${it.description.title} / ${it.description.subtitle}") }
                s.extras?.let { e -> e.keySet().forEach { append("\nextra $it=${e.get(it)}") } }
            },
        )
    }
}
