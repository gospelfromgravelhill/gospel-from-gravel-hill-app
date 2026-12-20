package ca.fromgravelhill.gospel.audio

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import ca.fromgravelhill.gospel.data.ItemRef
import ca.fromgravelhill.gospel.data.Offline
import ca.fromgravelhill.gospel.data.PlayQueueItem
import ca.fromgravelhill.gospel.data.Prefs
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlayerState(
    val hasMedia: Boolean = false,
    val title: String = "",
    val album: String = "",
    val ref: String = "",
    val url: String = "",
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val index: Int = 0,
    val count: Int = 0,
    val speed: Float = 1f,
    val sleepAtMs: Long = 0,
    val error: String? = null,
)

/** The app's link to the background player. */
class PlayerConnection(private val context: Context, private val prefs: Prefs) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var future: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private val pending = mutableListOf<(MediaController) -> Unit>()
    private var queue: List<PlayQueueItem> = emptyList()
    private var ticker: Job? = null
    private var sleepJob: Job? = null
    private var lastSaved = 0L

    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            update()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) startTicker() else savePosition(force = true)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val c = controller ?: return
            val url = mediaItem?.mediaId ?: return
            scope.launch {
                val saved = prefs.audioPosition(url)
                if (saved > 5_000 && c.currentMediaItem?.mediaId == url && c.currentPosition < 3_000) {
                    c.seekTo(saved)
                }
            }
        }
    }

    fun connect() {
        if (future != null) return
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val f = MediaController.Builder(context, token).buildAsync()
        future = f
        f.addListener({
            val c = runCatching { f.get() }.getOrNull()
            if (c == null) {
                future = null
                return@addListener
            }
            controller = c
            c.addListener(listener)
            if (queue.isEmpty()) queue = restoreQueue(c)
            pending.toList().forEach { it(c) }
            pending.clear()
            update()
            if (c.isPlaying) startTicker()
        }, ContextCompat.getMainExecutor(context))
    }

    private fun withController(action: (MediaController) -> Unit) {
        val c = controller
        if (c != null) action(c) else {
            pending += action
            connect()
        }
    }

    /** Starts playing [items] at [startIndex], picking up where the listener left off. */
    fun play(items: List<PlayQueueItem>, startIndex: Int = 0) {
        if (items.isEmpty()) return
        queue = items
        val start = startIndex.coerceIn(0, items.lastIndex)
        scope.launch {
            val resume = prefs.audioPosition(items[start].url)
            ItemRef.parse(items[start].ref)?.let { prefs.setLastListened(it) }
            withController { c ->
                c.setMediaItems(items.map { toMediaItem(it) }, start, resume)
                c.prepare()
                c.play()
            }
        }
    }

    fun toggle() = withController { c ->
        if (c.isPlaying) c.pause() else {
            if (c.playbackState == Player.STATE_IDLE) c.prepare()
            if (c.playbackState == Player.STATE_ENDED) c.seekTo(0)
            c.play()
        }
    }

    fun seekTo(ms: Long) = withController { it.seekTo(ms) }
    fun back10() = withController { it.seekBack() }
    fun forward30() = withController { it.seekForward() }
    fun next() = withController { if (it.hasNextMediaItem()) it.seekToNextMediaItem() }
    fun previous() = withController { it.seekToPreviousMediaItem() }
    fun jumpTo(index: Int) = withController { if (index in 0 until it.mediaItemCount) it.seekTo(index, 0) }

    fun setSpeed(speed: Float) = withController { it.playbackParameters = PlaybackParameters(speed) }

    fun stop() = withController {
        savePosition(force = true)
        it.stop()
        it.clearMediaItems()
        cancelSleep()
    }

    fun sleepIn(minutes: Int) {
        sleepJob?.cancel()
        val at = System.currentTimeMillis() + minutes * 60_000L
        _state.value = _state.value.copy(sleepAtMs = at)
        sleepJob = scope.launch {
            delay(minutes * 60_000L)
            controller?.pause()
            _state.value = _state.value.copy(sleepAtMs = 0)
        }
    }

    fun cancelSleep() {
        sleepJob?.cancel()
        sleepJob = null
        _state.value = _state.value.copy(sleepAtMs = 0)
    }

    fun queueItems(): List<PlayQueueItem> = queue

    private fun toMediaItem(item: PlayQueueItem): MediaItem {
        val local = Offline.localCopy(context, item.url)
        val uri = if (local != null) Uri.fromFile(local) else Uri.parse(item.url)
        val extras = Bundle().apply { putString(EXTRA_REF, item.ref) }
        return MediaItem.Builder()
            .setMediaId(item.url)
            .setUri(uri)
            .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(uri).build())
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(item.title)
                    .setArtist(item.album)
                    .setAlbumTitle(item.album)
                    .setExtras(extras)
                    .build(),
            )
            .build()
    }

    /** After the app restarts while the player is still going, rebuild the queue from the player. */
    private fun restoreQueue(c: MediaController): List<PlayQueueItem> =
        (0 until c.mediaItemCount).map { i ->
            val item = c.getMediaItemAt(i)
            PlayQueueItem(
                title = item.mediaMetadata.title?.toString() ?: "",
                url = item.mediaId,
                album = item.mediaMetadata.albumTitle?.toString() ?: "",
                ref = item.mediaMetadata.extras?.getString(EXTRA_REF) ?: "",
            )
        }

    private fun update() {
        val c = controller ?: return
        val item = c.currentMediaItem
        val index = c.currentMediaItemIndex
        val q = queue.getOrNull(index)
        _state.value = _state.value.copy(
            hasMedia = item != null,
            title = item?.mediaMetadata?.title?.toString() ?: q?.title ?: "",
            album = item?.mediaMetadata?.albumTitle?.toString() ?: q?.album ?: "",
            ref = q?.ref ?: item?.mediaMetadata?.extras?.getString(EXTRA_REF) ?: "",
            url = item?.mediaId ?: "",
            isPlaying = c.isPlaying,
            isBuffering = c.playbackState == Player.STATE_BUFFERING,
            positionMs = c.currentPosition.coerceAtLeast(0),
            durationMs = c.duration.takeIf { it > 0 } ?: 0,
            index = index,
            count = c.mediaItemCount,
            speed = c.playbackParameters.speed,
            error = c.playerError?.let { "This recording could not be played. Check your connection and try again." },
        )
    }

    private fun startTicker() {
        if (ticker?.isActive == true) return
        ticker = scope.launch {
            while (isActive) {
                update()
                savePosition(force = false)
                if (controller?.isPlaying != true) break
                delay(500)
            }
        }
    }

    private fun savePosition(force: Boolean) {
        val c = controller ?: return
        val url = c.currentMediaItem?.mediaId ?: return
        val now = System.currentTimeMillis()
        if (!force && now - lastSaved < 5_000) return
        lastSaved = now
        val pos = c.currentPosition
        val dur = c.duration
        scope.launch { prefs.saveAudioPosition(url, pos, if (dur > 0) dur else 0) }
    }

    companion object {
        const val EXTRA_REF = "ref"
    }
}
