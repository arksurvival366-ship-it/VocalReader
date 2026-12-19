package com.vocalreader.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.qwen.tts.studio.engine.QwenEngine
import com.vocalreader.app.data.db.AudioJobEntity
import com.vocalreader.app.data.db.BookEntity
import com.vocalreader.app.data.db.ParagraphEntity
import com.vocalreader.app.data.db.QwenDatabase
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import nl.siegmann.epublib.epub.EpubReader
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

private const val CHANNEL_ID = "vocalreader_conversion"
private const val NOTIFICATION_ID = 4107

class LibraryRepository(val context: Context) {
    private val dao = QwenDatabase.getDatabase(context).qwenDao()

    suspend fun importUri(uri: Uri): Long {
        val mime = context.contentResolver.getType(uri).orEmpty()
        val name = uri.lastPathSegment?.substringAfterLast('/') ?: "document"
        val format = when {
            mime.contains("pdf") || name.endsWith(".pdf", true) -> "PDF"
            mime.contains("epub") || name.endsWith(".epub", true) -> "EPUB"
            else -> "TXT"
        }
        val bookId = dao.insertBook(BookEntity(title = name.substringBeforeLast('.'), sourceUri = uri.toString(), format = format))
        val paragraphs = parse(uri, format).mapIndexed { index, item ->
            ParagraphEntity(bookId = bookId, chapterTitle = item.first, chapterIndex = item.second, paragraphIndex = index, text = item.third)
        }
        dao.insertParagraphs(paragraphs)
        return bookId
    }

    private fun parse(uri: Uri, format: String): List<Triple<String, Int, String>> {
        val raw = context.contentResolver.openInputStream(uri) ?: return emptyList()
        return raw.use { input ->
            when (format) {
                "PDF" -> parsePdf(input)
                "EPUB" -> parseEpub(input)
                else -> input.bufferedReader().readText().split(Regex("\\n\\s*\\n")).filter { it.isNotBlank() }.map { Triple("Document", 0, it.trim()) }
            }
        }
    }

    private fun parsePdf(input: InputStream): List<Triple<String, Int, String>> {
        PDFBoxResourceLoader.init(context)
        PDDocument.load(input).use { document ->
            val text = com.tom_roush.pdfbox.text.PDFTextStripper().getText(document)
            return text.split(Regex("\\n\\s*\\n")).filter { it.isNotBlank() }.map { Triple("PDF", 0, it.trim()) }
        }
    }

    private fun parseEpub(input: InputStream): List<Triple<String, Int, String>> {
        val book = EpubReader().readEpub(input)
        val result = mutableListOf<Triple<String, Int, String>>()
        book.contents.forEachIndexed { chapter, resource ->
            val html = resource.inputStream.bufferedReader().readText()
            val text = html.replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()
            text.split(Regex("(?<=[.!?])\\s+")).filter { it.isNotBlank() }.forEach { paragraph ->
                result += Triple(resource.title?.ifBlank { "Chapitre ${chapter + 1}" } ?: "Chapitre ${chapter + 1}", chapter, paragraph.trim())
            }
        }
        return result
    }
}

class AudioConversionWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun getForegroundInfo(): ForegroundInfo = ForegroundInfo(NOTIFICATION_ID, conversionNotification("Préparation…", 0, 0))

    override suspend fun doWork(): Result {
        val bookId = inputData.getLong("bookId", -1L)
        if (bookId < 0) return Result.failure()
        val db = QwenDatabase.getDatabase(applicationContext)
        val dao = db.qwenDao()
        val paragraphs = dao.getParagraphs(bookId)
        val book = dao.getBook(bookId) ?: return Result.failure()
        val jobId = dao.insertAudioJob(AudioJobEntity(bookId = bookId, total = paragraphs.size))
        setForeground(getForegroundInfo())
        val output = File(applicationContext.getExternalFilesDir("Audiobooks"), "${book.title}.wav").apply { parentFile?.mkdirs() }
        val pcm = ByteArrayOutputStream()
        var sampleRate = 24_000
        val engine = runCatching { QwenEngine() }.getOrNull()
        try {
            engine?.loadModels(File(applicationContext.filesDir, "qwen3-tts-models").absolutePath)
            paragraphs.forEachIndexed { index, paragraph ->
                if (isStopped) return Result.failure()
                val result = engine?.synthesize(paragraph.text, params = QwenEngine.NativeParams(languageId = 2050, maxAudioTokens = 1024))
                if (result?.success == true && result.audio != null) {
                    sampleRate = result.sampleRate
                    result.audio.forEach { sample ->
                        val value = (sample.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt()
                        pcm.write(value and 0xff); pcm.write((value shr 8) and 0xff)
                    }
                }
                val percent = ((index + 1) * 100 / paragraphs.size.coerceAtLeast(1))
                dao.updateAudioJob(jobId, "running", index + 1, paragraphs.size, null, null)
                setForeground(ForegroundInfo(NOTIFICATION_ID, conversionNotification("Conversion ${percent}%", percent, NOTIFICATION_ID)))
            }
            writeWav(output, pcm.toByteArray(), sampleRate)
            dao.updateAudioJob(jobId, "completed", paragraphs.size, paragraphs.size, 0, output.absolutePath)
            dao.updateBookProgress(bookId, 1f, output.absolutePath)
            applicationContext.sendBroadcast(Intent("com.vocalreader.app.CONVERSION_COMPLETE").setPackage(applicationContext.packageName))
            return Result.success()
        } finally { engine?.close() }
    }

    private fun writeWav(file: File, pcm: ByteArray, rate: Int) {
        file.outputStream().use { out ->
            fun le(v: Int) { out.write(v and 255); out.write(v shr 8 and 255); out.write(v shr 16 and 255); out.write(v shr 24 and 255) }
            out.write("RIFF".toByteArray()); le(36 + pcm.size); out.write("WAVEfmt ".toByteArray()); le(16); out.write(byteArrayOf(1, 0, 1, 0)); le(rate); le(rate * 2); out.write(byteArrayOf(2, 0, 16, 0)); out.write("data".toByteArray()); le(pcm.size); out.write(pcm)
        }
    }
}

fun enqueueAudioConversion(context: Context, bookId: Long) {
    val request = OneTimeWorkRequestBuilder<AudioConversionWorker>().setInputData(androidx.work.workDataOf("bookId" to bookId)).build()
    WorkManager.getInstance(context).enqueue(request)
}

class AudioConversionService : Service() {
    override fun onCreate() { super.onCreate(); createChannel(); startForeground(NOTIFICATION_ID, conversionNotification("Conversion locale VocalReader", 0, 0)) }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_NOT_STICKY
    override fun onBind(intent: Intent?) = null
    private fun createChannel() { if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(CHANNEL_ID, "Conversions VocalReader", NotificationManager.IMPORTANCE_LOW)) }
}

private fun conversionNotification(text: String, percent: Int, id: Int): Notification = NotificationCompat.Builder(AppContextHolder.context, CHANNEL_ID)
    .setSmallIcon(android.R.drawable.stat_sys_download)
    .setContentTitle("VocalReader")
    .setContentText(text)
    .setProgress(100, percent, percent == 0)
    .setOngoing(percent < 100)
    .setContentIntent(PendingIntent.getActivity(AppContextHolder.context, 1, Intent(AppContextHolder.context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
    .build()

object AppContextHolder { lateinit var context: Context }
