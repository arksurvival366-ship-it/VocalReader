package com.vocalreader.app

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import com.vocalreader.app.data.db.BookEntity
import com.vocalreader.app.data.db.ParagraphEntity
import com.vocalreader.app.data.db.QwenDatabase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LibraryViewModel(private val repository: LibraryRepository, private val db: QwenDatabase) : ViewModel() {
    val books: StateFlow<List<BookEntity>> = db.qwenDao().observeBooks().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    private val selected = mutableStateOf<Long?>(null)
    val selectedBookId get() = selected.value
    val paragraphs = selected.value?.let { db.qwenDao().observeParagraphs(it) } ?: flowOf(emptyList())
    fun import(uri: Uri) = viewModelScope.launch { repository.importUri(uri) }
    fun select(bookId: Long) { selected.value = bookId }
    fun convert(bookId: Long) = enqueueAudioConversion(repository.context, bookId)
}

class LibraryViewModelFactory(private val context: android.content.Context) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T = LibraryViewModel(LibraryRepository(context), QwenDatabase.getDatabase(context)) as T
}

@Composable
fun LibraryScreen() {
    val context = LocalContext.current
    val vm: LibraryViewModel = viewModel(factory = LibraryViewModelFactory(context))
    val books by vm.books.collectAsState()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::import) }
    var selectedBook by remember { mutableStateOf<BookEntity?>(null) }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column { Text("Bibliothèque", style = MaterialTheme.typography.headlineMedium); Text("PDF, EPUB et TXT — local, sans quota") }
            IconButton(onClick = { picker.launch(arrayOf("application/pdf", "application/epub+zip", "text/plain", "*/*")) }) { Icon(Icons.Default.Add, "Importer") }
        }
        if (books.isEmpty()) Text("Aucun livre importé. Touchez + pour commencer.")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(books, key = { it.bookId }) { book ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(book.title, style = MaterialTheme.typography.titleLarge)
                        Text("${book.format} · ${(book.progress * 100).toInt()} %")
                        LinearProgressIndicator({ book.progress }, Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { selectedBook = book }) { Text("Lire") }
                            Button(onClick = { enqueueAudioConversion(context, book.bookId) }) { Icon(Icons.Default.RecordVoiceOver, null); Text("Convertir") }
                        }
                    }
                }
            }
        }
        selectedBook?.let { book -> ReaderPanel(book, context, onClose = { selectedBook = null }) }
    }
}

@Composable
private fun ReaderPanel(book: BookEntity, context: android.content.Context, onClose: () -> Unit) {
    val paragraphs by QwenDatabase.getDatabase(context).qwenDao().observeParagraphs(book.bookId).collectAsState(emptyList())
    val player = remember { ExoPlayer.Builder(context).build() }
    DisposableEffect(Unit) { onDispose { player.release() } }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(book.title, style = MaterialTheme.typography.headlineSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onClose) { Text("Retour") }
            IconButton(enabled = book.audioPath != null, onClick = { book.audioPath?.let { player.setMediaItem(MediaItem.fromUri(it)); player.prepare(); player.play() } }) { Icon(Icons.Default.PlayArrow, "Lecture") }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) { items(paragraphs, key = { it.paragraphId }) { Text(it.text, style = MaterialTheme.typography.bodyLarge) } }
    }
}
