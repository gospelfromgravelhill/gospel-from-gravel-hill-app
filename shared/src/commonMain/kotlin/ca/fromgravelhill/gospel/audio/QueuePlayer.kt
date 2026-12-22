package ca.fromgravelhill.gospel.audio

import ca.fromgravelhill.gospel.AppServices
import ca.fromgravelhill.gospel.data.ItemRef
import ca.fromgravelhill.gospel.data.PlayQueueItem
import ca.fromgravelhill.gospel.data.nowMillis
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

/**
 * The phone's own player for one recording at a time. The iPhone app provides it in Swift
 * (iosApp/iosApp/AudioEngine.swift), with the lock screen and headphone controls.
 * All calls happen on the main thread.
 */
interface AudioEngine {
    /** Opens [url] (a web address, or a file path starting with "/") at [startMs]. */
    fun load(url: String, title: String, album: String, startMs: Long, autoPlay: Boolean)
    fun resume()
    fun pause()
    fun seekTo(ms: Long)
    fun setSpeed(speed: Float)
    fun clear()
    fun positionMs(): Long
    fun durationMs(): Long
    fun isPlaying(): Boolean
    fun isBuffering(): Boolean
    fun hasFailed(): Boolean

    /** Lets the lock screen show or hide the next and previous buttons. */
    fun setQueueInfo(hasPrevious: Boolean, hasNext: Boolean)
    fun setListener(listener: AudioEngineListener?)
}

/** What the phone's player tells the app. */
interface AudioEngineListener {
    fun onEnded()
    fun onRemoteNext()
    fun onRemotePrevious()
}

/**
 * A play queue with resume points, speed and a sleep timer, on top of an [AudioEngine].
 * Works the same way as the Android player: it remembers where each message was stopped.
 */
class QueuePlayer(private val app: AppServices, private val engine: AudioEngine) : AudioPlayer, AudioEngineListener {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val prefs get() = app.prefs
    private var queue: List<PlayQueueItem> = emptyList()
    private var index = 0
    private var speed = 1f
    private var ticker: Job? = null
    private var sleepJob: Job? = null
    private var lastSaved = 0L

    private val _state = MutableStateFlow(PlayerState())
    override val state: StateFlow<PlayerState> = _state.asStateFlow()

    override fun connect() {
        engine.setListener(this)
    }

    override fun play(items: List<PlayQueueItem>, startIndex: Int) {
        if (items.isEmpty()) return
        connect()
        savePosition(force = true)
        queue = items
        index = startIndex.coerceIn(0, items.lastIndex)
        scope.launch {
            ItemRef.parse(items[index].ref)?.let { prefs.setLastListened(it) }
            loadCurrent(autoPlay = true)
        }
    }

    private suspend fun loadCurrent(autoPlay: Boolean, fromStart: Boolean = false) {
        val item = queue.getOrNull(index) ?: return
        val resume = if (fromStart) 0L else prefs.audioPosition(item.url)
        val local = app.offline.localCopy(item.url)
        engine.load(local?.toString() ?: item.url, item.title, item.album, resume, autoPlay)
        engine.setSpeed(speed)
        engine.setQueueInfo(hasPrevious = index > 0, hasNext = index < queue.lastIndex)
        update()
        startTicker()
    }

    override fun toggle() {
        if (queue.isEmpty()) return
        if (engine.isPlaying()) {
            engine.pause()
            savePosition(force = true)
        } else {
            val dur = engine.durationMs()
            if (engine.hasFailed()) {
                scope.launch { loadCurrent(autoPlay = true) }
                return
            }
            if (dur > 0 && engine.positionMs() >= dur - 500) engine.seekTo(0)
            engine.resume()
            engine.setSpeed(speed)
        }
        update()
    }

    override fun seekTo(ms: Long) {
        engine.seekTo(ms.coerceAtLeast(0))
        update()
    }

    override fun back10() = seekTo(engine.positionMs() - 10_000)

    override fun forward30() {
        val dur = engine.durationMs()
        val target = engine.positionMs() + 30_000
        seekTo(if (dur > 0) target.coerceAtMost(dur - 1_000) else target)
    }

    override fun next() {
        if (index >= queue.lastIndex) return
        savePosition(force = true)
        index++
        scope.launch { loadCurrent(autoPlay = true) }
    }

    /** Like most players: back to the start of this message, or to the previous one when near the start. */
    override fun previous() {
        if (queue.isEmpty()) return
        if (engine.positionMs() > 3_000 || index == 0) {
            seekTo(0)
            return
        }
        savePosition(force = true)
        index--
        scope.launch { loadCurrent(autoPlay = true) }
    }

    override fun jumpTo(index: Int) {
        if (index !in queue.indices) return
        savePosition(force = true)
        this.index = index
        scope.launch { loadCurrent(autoPlay = true, fromStart = true) }
    }

    override fun setSpeed(speed: Float) {
        this.speed = speed
        engine.setSpeed(speed)
        update()
    }

    override fun stop() {
        savePosition(force = true)
        engine.clear()
        queue = emptyList()
        index = 0
        ticker?.cancel()
        cancelSleep()
        _state.value = PlayerState(speed = speed)
    }

    override fun sleepIn(minutes: Int) {
        sleepJob?.cancel()
        val at = nowMillis() + minutes * 60_000L
        _state.value = _state.value.copy(sleepAtMs = at)
        sleepJob = scope.launch {
            delay(minutes * 60_000L)
            engine.pause()
            savePosition(force = true)
            _state.value = _state.value.copy(sleepAtMs = 0)
            update()
        }
    }

    override fun cancelSleep() {
        sleepJob?.cancel()
        sleepJob = null
        _state.value = _state.value.copy(sleepAtMs = 0)
    }

    override fun queueItems(): List<PlayQueueItem> = queue

    // The phone's player reports back here (on the main thread).

    override fun onEnded() {
        val item = queue.getOrNull(index) ?: return
        val dur = engine.durationMs()
        // Finished: forget the resume point, then go on to the next message.
        scope.launch { prefs.saveAudioPosition(item.url, dur, dur) }
        if (index < queue.lastIndex) {
            index++
            scope.launch { loadCurrent(autoPlay = true, fromStart = false) }
        } else {
            update()
        }
    }

    override fun onRemoteNext() = next()
    override fun onRemotePrevious() = previous()

    private fun update() {
        val item = queue.getOrNull(index)
        _state.value = _state.value.copy(
            hasMedia = item != null,
            title = item?.title ?: "",
            album = item?.album ?: "",
            ref = item?.ref ?: "",
            url = item?.url ?: "",
            isPlaying = engine.isPlaying(),
            isBuffering = engine.isBuffering(),
            positionMs = engine.positionMs().coerceAtLeast(0),
            durationMs = engine.durationMs().coerceAtLeast(0),
            index = index,
            count = queue.size,
            speed = speed,
            error = if (item != null && engine.hasFailed()) PLAYER_ERROR else null,
        )
    }

    private fun startTicker() {
        if (ticker?.isActive == true) return
        ticker = scope.launch {
            while (isActive && queue.isNotEmpty()) {
                update()
                savePosition(force = false)
                delay(500)
            }
        }
    }

    private fun savePosition(force: Boolean) {
        val item = queue.getOrNull(index) ?: return
        val now = nowMillis()
        if (!force && (now - lastSaved < 5_000 || !engine.isPlaying())) return
        val pos = engine.positionMs()
        val dur = engine.durationMs()
        if (pos <= 0) return
        lastSaved = now
        scope.launch { prefs.saveAudioPosition(item.url, pos, if (dur > 0) dur else 0) }
    }
}
