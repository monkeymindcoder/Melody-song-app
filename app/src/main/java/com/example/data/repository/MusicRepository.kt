package com.example.data.repository

import com.example.data.database.MusicDao
import com.example.data.model.Playlist
import com.example.data.model.PlaylistTrackCrossRef
import com.example.data.model.Track
import kotlinx.coroutines.flow.Flow

class MusicRepository(private val musicDao: MusicDao) {

    val allTracks: Flow<List<Track>> = musicDao.getAllTracks()
    val favoriteTracks: Flow<List<Track>> = musicDao.getFavoriteTracks()
    val allPlaylists: Flow<List<Playlist>> = musicDao.getAllPlaylists()

    suspend fun insertTrack(track: Track): Long {
        return musicDao.insertTrack(track)
    }

    suspend fun updateTrack(track: Track) {
        musicDao.updateTrack(track)
    }

    suspend fun deleteTrack(track: Track) {
        // Also remove from any playlist mapping to keep integrity
        musicDao.deleteCrossRefsForTrack(track.id)
        musicDao.deleteTrack(track)
    }

    suspend fun insertPlaylist(playlist: Playlist): Long {
        return musicDao.insertPlaylist(playlist)
    }

    suspend fun deletePlaylist(playlist: Playlist) {
        musicDao.deleteCrossRefsForPlaylist(playlist.id)
        musicDao.deletePlaylist(playlist)
    }

    suspend fun addTrackToPlaylist(trackId: Int, playlistId: Int) {
        val crossRef = PlaylistTrackCrossRef(playlistId = playlistId, trackId = trackId)
        musicDao.insertPlaylistTrackCrossRef(crossRef)
    }

    suspend fun removeTrackFromPlaylist(trackId: Int, playlistId: Int) {
        val crossRef = PlaylistTrackCrossRef(playlistId = playlistId, trackId = trackId)
        musicDao.deletePlaylistTrackCrossRef(crossRef)
    }

    fun getTracksForPlaylist(playlistId: Int): Flow<List<Track>> {
        return musicDao.getTracksForPlaylist(playlistId)
    }

    suspend fun getTracksCount(): Int {
        return musicDao.getTracksCount()
    }

    suspend fun getTrackById(id: Int): Track? {
        return musicDao.getTrackById(id)
    }
}
