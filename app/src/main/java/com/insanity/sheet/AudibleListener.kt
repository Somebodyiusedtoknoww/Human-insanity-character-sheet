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

private const val EXTRA = "com.audible.application.mediacommon"

data class Playback(
    val book: String?,
    val chapter: String?,
    val chapterIndex: Long,
    val durationMs: Long,
    val bookDurationMs: Long,
    val positionMs: Long,
    val bookOffsetMs: Long?, // chapter start within the book (null if the player doesn't report it)
    val chapters: List<String>, // chapter titles from the player's queue
    val updatedAt: Long,
    val speed: Float,
    val playing: Boolean,
) {
    // Media sessions only report position occasionally; extrapolate between reports
    fun positionNow() =
        if (playing) positionMs + ((SystemClock.elapsedRealtime() - updatedAt) * speed).toLong() else positionMs
}

class AudibleListener : NotificationListenerService() {
    companion object {
        val playback = MutableStateFlow<Playback?>(null)
        var controls: MediaController.TransportControls? = null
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
        controls = null
    }

    // Prefer Audible; fall back to any other player so the app can be tested without it
    private fun pick(list: List<MediaController>?) {
        val c = list?.firstOrNull { it.packageName == AUDIBLE } ?: list?.firstOrNull()
        if (c?.sessionToken == controller?.sessionToken) return
        controller?.unregisterCallback(callback)
        controller = c
        controls = c?.transportControls
        c?.registerCallback(callback)
        publish()
    }

    private fun publish() {
        val c = controller
        val s = c?.playbackState
        val m = c?.metadata
        val bookPos = s?.extras?.getLong("$EXTRA.playbackstate.TITLE_BASED_POSITION", -1) ?: -1
        playback.value = if (c == null || s == null) null else Playback(
            book = m?.getString(MediaMetadata.METADATA_KEY_TITLE),
            chapter = c.queue?.firstOrNull { it.queueId == s.activeQueueItemId }?.description?.title?.toString(),
            chapterIndex = s.activeQueueItemId,
            durationMs = m?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0,
            bookDurationMs = m?.getLong("$EXTRA.METADATA_KEY_MEDIA_TITLE_DURATION") ?: 0,
            positionMs = s.position,
            bookOffsetMs = if (bookPos >= 0) bookPos - s.position else null,
            chapters = c.queue?.map { it.description.title.toString() }.orEmpty(),
            updatedAt = s.lastPositionUpdateTime,
            speed = s.playbackSpeed,
            playing = s.state == PlaybackState.STATE_PLAYING,
        )
    }
}
