package com.vocalreader.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "voice_profiles")
data class VoiceProfileEntity(
    @PrimaryKey val voiceId: String,
    val name: String,
    val referenceWavPath: String,
    val speakerEmbeddingPath: String,
    val durationMillis: Long,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "generations")
data class GenerationEntity(
    @PrimaryKey(autoGenerate = true) val generationId: Long = 0,
    val text: String,
    val voiceId: String?,
    val voiceName: String,
    val wavPath: String,
    val sampleRate: Int,
    val sampleCount: Int,
    val synthesisMillis: Long,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey(autoGenerate = true) val bookId: Long = 0,
    val title: String,
    val sourceUri: String,
    val format: String,
    val importedAt: Long = System.currentTimeMillis(),
    val progress: Float = 0f,
    val audioPath: String? = null,
)

@Entity(tableName = "paragraphs")
data class ParagraphEntity(
    @PrimaryKey(autoGenerate = true) val paragraphId: Long = 0,
    val bookId: Long,
    val chapterTitle: String,
    val chapterIndex: Int,
    val paragraphIndex: Int,
    val text: String,
    val audioPath: String? = null,
    val startMs: Long = 0,
    val endMs: Long = 0,
)

@Entity(tableName = "audio_jobs")
data class AudioJobEntity(
    @PrimaryKey(autoGenerate = true) val jobId: Long = 0,
    val bookId: Long,
    val status: String = "queued",
    val completed: Int = 0,
    val total: Int = 0,
    val etaSeconds: Long? = null,
    val outputPath: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)
