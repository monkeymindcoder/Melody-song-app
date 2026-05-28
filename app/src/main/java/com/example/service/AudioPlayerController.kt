package com.example.service

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import android.util.Log
import com.example.data.model.Track
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

class AudioPlayerController(private val context: Context) {

    private val tag = "AudioPlayerController"
    private var mediaPlayer: MediaPlayer? = null

    private val _currentTrack = MutableStateFlow<Track?>(null)
    val currentTrack = _currentTrack.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying = _isPlaying.asStateFlow()

    private val _playbackProgress = MutableStateFlow(0L) // in ms
    val playbackProgress = _playbackProgress.asStateFlow()

    private val _playbackDuration = MutableStateFlow(0L) // in ms
    val playbackDuration = _playbackDuration.asStateFlow()

    private val _isShuffle = MutableStateFlow(false)
    val isShuffle = _isShuffle.asStateFlow()

    private val _isRepeat = MutableStateFlow(false)
    val isRepeat = _isRepeat.asStateFlow()

    private var originalQueue = listOf<Track>()
    private var activeQueue = listOf<Track>()
    private var currentQueueIndex = -1

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var progressTrackerJob: Job? = null

    init {
        startProgressTracker()
    }

    fun setQueue(tracks: List<Track>, startWithTrack: Track? = null) {
        if (tracks.isEmpty()) return
        originalQueue = tracks
        activeQueue = if (_isShuffle.value) tracks.shuffled() else tracks
        
        val target = startWithTrack ?: tracks.first()
        currentQueueIndex = activeQueue.indexOfFirst { it.id == target.id }
        if (currentQueueIndex == -1) {
            currentQueueIndex = 0
        }
        playTrack(activeQueue[currentQueueIndex])
    }

    fun updateCurrentTrack(track: Track) {
        if (_currentTrack.value?.id == track.id) {
            _currentTrack.value = track
        }
    }

    fun playTrack(track: Track) {
        stopPlayback()
        _currentTrack.value = track
        
        try {
            val file = File(track.filepath)
            mediaPlayer = MediaPlayer().apply {
                if (file.exists()) {
                    setDataSource(track.filepath)
                } else {
                    // Try to treat as content Uri or file uri as fallback
                    setDataSource(context, Uri.parse(track.filepath))
                }
                prepare()
                _playbackDuration.value = duration.toLong()
                _playbackProgress.value = 0L
                start()
                
                setOnCompletionListener {
                    handleTrackCompletion()
                }
            }
            _isPlaying.value = true
        } catch (e: Exception) {
            Log.e(tag, "Failed to play audio path: ${track.filepath}", e)
            _isPlaying.value = false
        }
    }

    fun togglePlayPause() {
        val player = mediaPlayer ?: return
        if (player.isPlaying) {
            player.pause()
            _isPlaying.value = false
        } else {
            player.start()
            _isPlaying.value = true
        }
    }

    fun seekTo(positionMs: Long) {
        mediaPlayer?.let { player ->
            try {
                player.seekTo(positionMs.toInt())
                _playbackProgress.value = positionMs
            } catch (e: Exception) {
                Log.e(tag, "Seek failed", e)
            }
        }
    }

    fun next() {
        if (activeQueue.isEmpty()) return
        
        if (_isRepeat.value) {
            // Repeat current track
            _currentTrack.value?.let { playTrack(it) }
            return
        }

        currentQueueIndex++
        if (currentQueueIndex >= activeQueue.size) {
            currentQueueIndex = 0 // loop queue back to start
        }
        playTrack(activeQueue[currentQueueIndex])
    }

    fun previous() {
        if (activeQueue.isEmpty()) return
        
        // If track played > 3 seconds, previous clicks restarts the song
        if (_playbackProgress.value > 3000L) {
            seekTo(0L)
            return
        }

        currentQueueIndex--
        if (currentQueueIndex < 0) {
            currentQueueIndex = activeQueue.size - 1 // fold to end
        }
        playTrack(activeQueue[currentQueueIndex])
    }

    fun toggleShuffle() {
        val currVal = !_isShuffle.value
        _isShuffle.value = currVal
        
        val currentSelected = _currentTrack.value
        if (currVal) {
            // shuffle active queue
            val items = originalQueue.toMutableList()
            if (currentSelected != null) {
                items.remove(currentSelected)
            }
            val shuffled = items.shuffled()
            activeQueue = if (currentSelected != null) {
                listOf(currentSelected) + shuffled
            } else {
                shuffled
            }
            currentQueueIndex = 0
        } else {
            // restore simple original order
            activeQueue = originalQueue
            currentQueueIndex = if (currentSelected != null) {
                activeQueue.indexOfFirst { it.id == currentSelected.id }
            } else {
                -1
            }
        }
    }

    fun toggleRepeat() {
        _isRepeat.value = !_isRepeat.value
    }

    private fun handleTrackCompletion() {
        if (_isRepeat.value) {
            _currentTrack.value?.let { playTrack(it) }
        } else {
            next()
        }
    }

    private fun stopPlayback() {
        mediaPlayer?.let { player ->
            try {
                if (player.isPlaying) {
                    player.stop()
                }
                player.release()
            } catch (e: Exception) {
                Log.e(tag, "Release failed", e)
            }
        }
        mediaPlayer = null
        _isPlaying.value = false
    }

    private fun startProgressTracker() {
        progressTrackerJob?.cancel()
        progressTrackerJob = scope.launch {
            while (isActive) {
                delay(200) // check progress every 200ms
                mediaPlayer?.let { player ->
                    try {
                        if (player.isPlaying) {
                            _playbackProgress.value = player.currentPosition.toLong()
                        }
                    } catch (e: Exception) {
                        // ignore transitory failures during transitions
                    }
                }
            }
        }
    }

    fun release() {
        stopPlayback()
        progressTrackerJob?.cancel()
        scope.cancel()
    }
}
