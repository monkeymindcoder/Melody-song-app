package com.example.data.database

import androidx.room.*
import com.example.data.model.Playlist
import com.example.data.model.PlaylistTrackCrossRef
import com.example.data.model.Track
import kotlinx.coroutines.flow.Flow

@Dao
interface MusicDao {

    // --- TRACKS ---
    @Query("SELECT * FROM tracks ORDER BY addedTimestamp DESC")
    fun getAllTracks(): Flow<List<Track>>

    @Query("SELECT * FROM tracks WHERE id = :id")
    suspend fun getTrackById(id: Int): Track?

    @Query("SELECT * FROM tracks WHERE isFavorite = 1 ORDER BY addedTimestamp DESC")
    fun getFavoriteTracks(): Flow<List<Track>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrack(track: Track): Long

    @Update
    suspend fun updateTrack(track: Track)

    @Delete
    suspend fun deleteTrack(track: Track)

    // --- PLAYLISTS ---
    @Query("SELECT * FROM playlists ORDER BY id DESC")
    fun getAllPlaylists(): Flow<List<Playlist>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: Playlist): Long

    @Delete
    suspend fun deletePlaylist(playlist: Playlist)

    // --- INTERMEDIARY RELATIONSHIPS ---
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlaylistTrackCrossRef(crossRef: PlaylistTrackCrossRef)

    @Delete
    suspend fun deletePlaylistTrackCrossRef(crossRef: PlaylistTrackCrossRef)

    @Query("DELETE FROM playlist_track_cross_ref WHERE playlistId = :playlistId")
    suspend fun deleteCrossRefsForPlaylist(playlistId: Int)

    @Query("DELETE FROM playlist_track_cross_ref WHERE trackId = :trackId")
    suspend fun deleteCrossRefsForTrack(trackId: Int)

    @Query("SELECT * FROM tracks \n" +
"        INNER JOIN playlist_track_cross_ref ON tracks.id = playlist_track_cross_ref.trackId \n" +
"        WHERE playlist_track_cross_ref.playlistId = :playlistId \n" +
"        ORDER BY tracks.addedTimestamp DESC\n" +
"    ")
    fun getTracksForPlaylist(playlistId: Int): Flow<List<Track>>

    @Query("SELECT COUNT(*) FROM tracks")
    suspend fun getTracksCount(): Int
}
