package com.example.ui

import android.app.Application
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.database.AppDatabase
import com.example.data.model.Playlist
import com.example.data.model.Track
import com.example.data.repository.MusicRepository
import com.example.service.AudioPlayerController
import com.example.utils.AudioSynthesizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.random.Random

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    private val tag = "MusicViewModel"
    private val repository: MusicRepository
    val playerController: AudioPlayerController = AudioPlayerController(application)

    // --- STATES ---
    val allTracks: StateFlow<List<Track>>
    val favoriteTracks: StateFlow<List<Track>>
    val playlists: StateFlow<List<Playlist>>

    private val _selectedPlaylist = MutableStateFlow<Playlist?>(null)
    val selectedPlaylist = _selectedPlaylist.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating = _isGenerating.asStateFlow()

    // Playlist details tracks flow, triggered when selectedPlaylist changes
    val currentPlaylistTracks: StateFlow<List<Track>>

    init {
        val database = AppDatabase.getDatabase(application)
        repository = MusicRepository(database.musicDao())

        // Wire Room flows
        allTracks = repository.allTracks
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        favoriteTracks = repository.favoriteTracks
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        playlists = repository.allPlaylists
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        currentPlaylistTracks = _selectedPlaylist
            .flatMapLatest { playlist ->
                if (playlist == null) {
                    flowOf(emptyList())
                } else {
                    repository.getTracksForPlaylist(playlist.id)
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        // Seed default ambient loops on first launch if empty
        viewModelScope.launch(Dispatchers.IO) {
            if (repository.getTracksCount() == 0) {
                seedDefaultTracks()
            }
        }
    }

    private suspend fun seedDefaultTracks() = withContext(Dispatchers.IO) {
        val context = getApplication<Application>()
        val outputDir = File(context.filesDir, "procedural")
        if (!outputDir.exists()) outputDir.mkdirs()

        val seedSongs = listOf(
            Triple("Mellow Lime Dream", "Forest Ambient", 0),
            Triple("Emerald Brook Harp", "Green Plucks", 1),
            Triple("Deep Mint Canopy", "Canopy Relaxation", 2),
            Triple("Lime Wave Sunset", "Lofi Sunset", 3)
        )

        for ((title, artist, style) in seedSongs) {
            val file = File(outputDir, "seed_${style}_${System.currentTimeMillis()}.wav")
            try {
                AudioSynthesizer.generateWavFile(file, 16.0, style) // 16s loops
                val track = Track(
                    title = title,
                    artist = artist,
                    filepath = file.absolutePath,
                    duration = 16000L,
                    colorSeed = Random.nextInt(360) // hue rotation seed
                )
                repository.insertTrack(track)
            } catch (e: Exception) {
                Log.e(tag, "Failed to seed default track: $title", e)
            }
        }

        // Insert a default playlist to start
        repository.insertPlaylist(
            Playlist(
                name = "Study & Relax",
                description = "Relaxing procedural green lofi loops."
            )
        )
    }

    // --- SEARCH QUERY ---
    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    // --- PLAYLIST OPERATIONS ---
    fun selectPlaylist(playlist: Playlist?) {
        _selectedPlaylist.value = playlist
    }

    fun createPlaylist(name: String, description: String = "") {
        viewModelScope.launch(Dispatchers.IO) {
            if (name.isNotBlank()) {
                repository.insertPlaylist(Playlist(name = name, description = description))
            }
        }
    }

    fun deletePlaylist(playlist: Playlist) {
        viewModelScope.launch(Dispatchers.IO) {
            if (_selectedPlaylist.value?.id == playlist.id) {
                _selectedPlaylist.value = null
            }
            repository.deletePlaylist(playlist)
        }
    }

    fun addTrackToPlaylist(trackId: Int, playlistId: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.addTrackToPlaylist(trackId, playlistId)
        }
    }

    fun removeTrackFromPlaylist(trackId: Int, playlistId: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.removeTrackFromPlaylist(trackId, playlistId)
        }
    }

    // --- TRACK OPERATIONS ---
    fun toggleFavorite(track: Track) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = track.copy(isFavorite = !track.isFavorite)
            repository.updateTrack(updated)
            // Synchronize current playing track state info if it is the same track
            if (playerController.currentTrack.value?.id == track.id) {
                playerController.updateCurrentTrack(updated)
            }
        }
    }

    fun deleteTrack(track: Track) {
        viewModelScope.launch(Dispatchers.IO) {
            // Stop if playing to prevent playing a missing file
            if (playerController.currentTrack.value?.id == track.id) {
                playerController.togglePlayPause() // pauses if playing
            }
            repository.deleteTrack(track)
            
            // Delete actual physical file
            val file = File(track.filepath)
            if (file.exists()) {
                file.delete()
            }
        }
    }

    // --- PROCEDURAL GENERATOR ---
    fun generateProceduralTrack(title: String, artist: String, style: Int, durationSec: Double) {
        _isGenerating.value = true
        viewModelScope.launch(Dispatchers.IO) {
            val context = getApplication<Application>()
            val outputDir = File(context.filesDir, "procedural")
            if (!outputDir.exists()) outputDir.mkdirs()

            val file = File(outputDir, "synth_${style}_${System.currentTimeMillis()}.wav")
            try {
                AudioSynthesizer.generateWavFile(file, durationSec, style)
                val track = Track(
                    title = if (title.isBlank()) "Cosmic Sine #${Random.nextInt(100, 999)}" else title,
                    artist = if (artist.isBlank()) "Sound Lab" else artist,
                    filepath = file.absolutePath,
                    duration = (durationSec * 1000).toLong(),
                    colorSeed = Random.nextInt(360)
                )
                repository.insertTrack(track)
            } catch (e: Exception) {
                Log.e(tag, "Procedural generation failed", e)
            } finally {
                _isGenerating.value = false
            }
        }
    }

    // --- IMPORT DEVICE FILE ---
    fun importUserAudioFile(context: Context, uri: Uri, customTitle: String?, customArtist: String?) {
        viewModelScope.launch(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            var extractedTitle: String? = null
            var extractedArtist: String? = null
            var extractedDuration = 0L

            try {
                retriever.setDataSource(context, uri)
                extractedTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                extractedArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                val durStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                extractedDuration = durStr?.toLongOrNull() ?: 0L
            } catch (e: Exception) {
                Log.e(tag, "Metadata extraction failed", e)
            } finally {
                try {
                    retriever.release()
                } catch (e: Exception) {}
            }

            // Fill final values
            val finalTitle = when {
                !customTitle.isNullOrBlank() -> customTitle
                !extractedTitle.isNullOrBlank() -> extractedTitle
                else -> {
                    // Get file name from Uri as fallback
                    val path = uri.path
                    if (path != null) {
                        val segment = path.substringAfterLast("/")
                        if (segment.isNotBlank()) segment else "Imported Sound"
                    } else {
                        "Imported Sound"
                    }
                }
            }

            val finalArtist = when {
                !customArtist.isNullOrBlank() -> customArtist
                !extractedArtist.isNullOrBlank() -> extractedArtist
                else -> "Local Artist"
            }

            // Copy file to internal storage
            val outputDir = File(context.filesDir, "imported")
            if (!outputDir.exists()) outputDir.mkdirs()

            val destFile = File(outputDir, "imported_${System.currentTimeMillis()}.wav")
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    destFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }

                // If retriever didn't get duration, measure file length as raw fallback (not perfect but safe)
                val finalDuration = if (extractedDuration > 0L) extractedDuration else {
                    // estimate duration of WAV if we can
                    val fileLength = destFile.length()
                    // 16-bit mono 22050Hz = 44100 bytes limit per second
                    val estimatedSeconds = fileLength / 44100.0
                    (estimatedSeconds * 1000).toLong().coerceAtLeast(3000L)
                }

                val track = Track(
                    title = finalTitle,
                    artist = finalArtist,
                    filepath = destFile.absolutePath,
                    duration = finalDuration,
                    colorSeed = Random.nextInt(360)
                )

                repository.insertTrack(track)
            } catch (e: Exception) {
                Log.e(tag, "Failed to copy and import user file", e)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        playerController.release()
    }

    // Factory Provider
    class Factory(private val application: Application) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(MusicViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return MusicViewModel(application) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}
