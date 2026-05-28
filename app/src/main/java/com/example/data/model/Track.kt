package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tracks")
data class Track(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val artist: String,
    val filepath: String,
    val duration: Long,
    val isFavorite: Boolean = false,
    val colorSeed: Int = 0, // Used for procedurally generating custom vinyl/canvas colors
    val addedTimestamp: Long = System.currentTimeMillis()
)
