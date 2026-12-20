package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface SonoraDao {

    // Song metadata (favorites, play counts, last played)
    @Query("SELECT * FROM song_meta")
    fun observeAllSongMeta(): Flow<List<SongMetaEntity>>

    @Query("SELECT * FROM song_meta WHERE songId = :songId LIMIT 1")
    suspend fun getSongMeta(songId: Long): SongMetaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSongMeta(meta: SongMetaEntity)

    @Transaction
    suspend fun recordSongPlayed(songId: Long, nowMs: Long = System.currentTimeMillis()) {
        val existing = getSongMeta(songId)
        val updated = existing?.copy(
            playCount = existing.playCount + 1,
            lastPlayedMs = nowMs
        ) ?: SongMetaEntity(songId = songId, isFavorite = false, playCount = 1, lastPlayedMs = nowMs)
        upsertSongMeta(updated)
        insertPlayHistory(PlayHistoryEntity(songId = songId, playedAtMs = nowMs))
        trimPlayHistory()
    }

    @Transaction
    suspend fun toggleFavorite(songId: Long): Boolean {
        val existing = getSongMeta(songId)
        val newFav = !(existing?.isFavorite ?: false)
        val updated = existing?.copy(isFavorite = newFav)
            ?: SongMetaEntity(songId = songId, isFavorite = newFav)
        upsertSongMeta(updated)
        return newFav
    }

    // Play history
    @Insert
    suspend fun insertPlayHistory(entry: PlayHistoryEntity)

    @Query("DELETE FROM play_history WHERE id NOT IN (SELECT id FROM play_history ORDER BY playedAtMs DESC LIMIT 200)")
    suspend fun trimPlayHistory()

    @Query("SELECT * FROM play_history ORDER BY playedAtMs DESC LIMIT 100")
    fun observeRecentHistory(): Flow<List<PlayHistoryEntity>>

    // Playlists
    @Query("SELECT * FROM playlists ORDER BY createdAtMs DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlist_songs ORDER BY position ASC, addedAtMs ASC")
    fun observeAllPlaylistSongs(): Flow<List<PlaylistSongCrossRef>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, name: String)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("SELECT COALESCE(MAX(position), -1) FROM playlist_songs WHERE playlistId = :playlistId")
    suspend fun getMaxPlaylistPosition(playlistId: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addSongToPlaylistRef(crossRef: PlaylistSongCrossRef)

    @Transaction
    suspend fun addSongToPlaylist(playlistId: Long, songId: Long) {
        val nextPos = getMaxPlaylistPosition(playlistId) + 1
        addSongToPlaylistRef(PlaylistSongCrossRef(playlistId, songId, nextPos))
    }

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long)

    @Query("DELETE FROM playlist_songs WHERE songId = :songId")
    suspend fun deleteSongReferences(songId: Long)

    // Blacklisted folders
    @Query("SELECT * FROM blacklisted_folders ORDER BY displayName ASC")
    fun observeBlacklistedFolders(): Flow<List<BlacklistedFolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addBlacklistedFolder(folder: BlacklistedFolderEntity)

    @Query("DELETE FROM blacklisted_folders WHERE folderPath = :folderPath")
    suspend fun removeBlacklistedFolder(folderPath: String)

    // Saved EQ presets
    @Query("SELECT * FROM eq_presets ORDER BY name ASC")
    fun observeSavedEqPresets(): Flow<List<EqPresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveEqPreset(preset: EqPresetEntity)

    @Query("DELETE FROM eq_presets WHERE name = :name")
    suspend fun deleteEqPreset(name: String)
}
