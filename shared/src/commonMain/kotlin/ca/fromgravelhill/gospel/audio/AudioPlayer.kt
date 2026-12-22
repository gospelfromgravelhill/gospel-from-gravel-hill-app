package ca.fromgravelhill.gospel.audio

import ca.fromgravelhill.gospel.data.PlayQueueItem
import kotlinx.coroutines.flow.StateFlow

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

/**
 * What the screens ask of the player. Android uses Media3 (app/.../PlayerConnection.kt);
 * iPhone uses [QueuePlayer] with Apple's AVPlayer underneath (iosApp/iosApp/AudioEngine.swift).
 */
interface AudioPlayer {
    val state: StateFlow<PlayerState>

    fun connect()

    /** Starts playing [items] at [startIndex], picking up where the listener left off. */
    fun play(items: List<PlayQueueItem>, startIndex: Int = 0)
    fun toggle()
    fun seekTo(ms: Long)
    fun back10()
    fun forward30()
    fun next()
    fun previous()
    fun jumpTo(index: Int)
    fun setSpeed(speed: Float)
    fun stop()
    fun sleepIn(minutes: Int)
    fun cancelSleep()
    fun queueItems(): List<PlayQueueItem>
}

const val PLAYER_ERROR = "This recording could not be played. Check your connection and try again."
