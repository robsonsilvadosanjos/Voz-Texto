package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transcriptions")
data class TranscriptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val sourceType: String,
    val sourceLabel: String,
    val detectedLanguage: String,
    val durationMs: Long,
    val summary: String,
    val keyPointsJson: String,
    val fullText: String,
    val segmentsJson: String,
    val createdAt: Long = System.currentTimeMillis(),
)
