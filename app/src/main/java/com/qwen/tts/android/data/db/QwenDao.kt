package com.vocalreader.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface QwenDao {
    @Query("SELECT * FROM books ORDER BY importedAt DESC")
    fun observeBooks(): Flow<List<BookEntity>>

    @Insert
    suspend fun insertBook(book: BookEntity): Long

    @Query("SELECT * FROM books WHERE bookId = :bookId")
    suspend fun getBook(bookId: Long): BookEntity?

    @Query("UPDATE books SET progress = :progress, audioPath = :audioPath WHERE bookId = :bookId")
    suspend fun updateBookProgress(bookId: Long, progress: Float, audioPath: String? = null)

    @Query("SELECT * FROM paragraphs WHERE bookId = :bookId ORDER BY chapterIndex, paragraphIndex")
    fun observeParagraphs(bookId: Long): Flow<List<ParagraphEntity>>

    @Query("SELECT * FROM paragraphs WHERE bookId = :bookId ORDER BY chapterIndex, paragraphIndex")
    suspend fun getParagraphs(bookId: Long): List<ParagraphEntity>

    @Insert
    suspend fun insertParagraphs(paragraphs: List<ParagraphEntity>)

    @Insert
    suspend fun insertAudioJob(job: AudioJobEntity): Long

    @Query("UPDATE audio_jobs SET status = :status, completed = :completed, total = :total, etaSeconds = :etaSeconds, outputPath = :outputPath, updatedAt = :updatedAt WHERE jobId = :jobId")
    suspend fun updateAudioJob(jobId: Long, status: String, completed: Int, total: Int, etaSeconds: Long?, outputPath: String?, updatedAt: Long = System.currentTimeMillis())

    @Query("SELECT * FROM voice_profiles ORDER BY createdAt DESC")
    fun observeVoices(): Flow<List<VoiceProfileEntity>>

    @Insert
    suspend fun insertVoice(voice: VoiceProfileEntity)

    @Delete
    suspend fun deleteVoice(voice: VoiceProfileEntity)

    @Query("SELECT * FROM generations ORDER BY createdAt DESC")
    fun observeGenerations(): Flow<List<GenerationEntity>>

    @Insert
    suspend fun insertGeneration(generation: GenerationEntity): Long

    @Query("SELECT * FROM generations WHERE generationId = :generationId")
    suspend fun getGeneration(generationId: Long): GenerationEntity?

    @Delete
    suspend fun deleteGeneration(generation: GenerationEntity)
}
