package com.example.data.repository

import com.example.data.local.TranscriptionDao
import com.example.data.local.TranscriptionEntity
import com.example.data.model.JsonCodec
import com.example.data.model.SourceType
import com.example.data.model.TranscriptionRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class TranscriptionRepository(private val dao: TranscriptionDao) {

    val allRecords: Flow<List<TranscriptionRecord>> =
        dao.getAll().map { entities -> entities.map { it.toDomain() } }

    fun observeRecord(id: Long): Flow<TranscriptionRecord?> =
        dao.observeById(id).map { it?.toDomain() }

    suspend fun getRecord(id: Long): TranscriptionRecord? =
        dao.getById(id)?.toDomain()

    suspend fun getLatestSttRecord(): TranscriptionRecord? =
        dao.getLatestStt()?.toDomain()

    suspend fun save(record: TranscriptionRecord): Long =
        dao.insert(record.toEntity())

    suspend fun update(record: TranscriptionRecord) {
        dao.update(record.toEntity())
    }

    suspend fun deleteById(id: Long) {
        dao.deleteById(id)
    }

    suspend fun deleteAll() {
        dao.deleteAll()
    }

    private fun TranscriptionEntity.toDomain(): TranscriptionRecord = TranscriptionRecord(
        id = id,
        title = title,
        sourceType = SourceType.fromName(sourceType),
        sourceLabel = sourceLabel,
        detectedLanguage = detectedLanguage,
        durationMs = durationMs,
        summary = summary,
        keyPoints = JsonCodec.decodeStringList(keyPointsJson),
        fullText = fullText,
        segments = JsonCodec.decodeSegments(segmentsJson),
        createdAt = createdAt,
    )

    private fun TranscriptionRecord.toEntity(): TranscriptionEntity = TranscriptionEntity(
        id = id,
        title = title,
        sourceType = sourceType.name,
        sourceLabel = sourceLabel,
        detectedLanguage = detectedLanguage,
        durationMs = durationMs,
        summary = summary,
        keyPointsJson = JsonCodec.encodeStringList(keyPoints),
        fullText = fullText,
        segmentsJson = JsonCodec.encodeSegments(segments),
        createdAt = createdAt,
    )
}
