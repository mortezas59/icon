package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_icons")
data class SavedIconEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val appName: String,
    val symbolHint: String = "",
    val filePath: String,
    val shapeKey: String = "SQUIRCLE",
    val sourceType: String = "STUDIO", // "AI" or "STUDIO"
    val bgColorHex: String = "#22211F",
    val createdAt: Long = System.currentTimeMillis(),
    val isInPreview: Boolean = true
)
