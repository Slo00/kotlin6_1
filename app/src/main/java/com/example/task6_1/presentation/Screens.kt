package com.example.task6_1.presentation

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.compose.AsyncImage
import com.example.task6_1.data.PhotoRepositoryImpl
import com.example.task6_1.domain.DownloadPhotoUseCase
import com.example.task6_1.domain.GetPhotoByIdUseCase
import com.example.task6_1.domain.GetPhotosUseCase
import com.example.task6_1.domain.Photo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// --------- UI state -----------

sealed interface PhotoListUiState {
    data object Loading : PhotoListUiState
    data class Success(val photos: List<Photo>) : PhotoListUiState
    data class Error(val message: String) : PhotoListUiState
}

sealed interface PhotoDetailUiState {
    data object Loading : PhotoDetailUiState
    data class Success(val photo: Photo) : PhotoDetailUiState
    data class Error(val message: String) : PhotoDetailUiState
}

// --------- ViewModel-ы (вручную создаём UseCases — без DI ради простоты) -----------

class PhotoListViewModel : ViewModel() {
    private val repo = PhotoRepositoryImpl()
    private val getPhotos = GetPhotosUseCase(repo)

    private val _state = MutableStateFlow<PhotoListUiState>(PhotoListUiState.Loading)
    val state: StateFlow<PhotoListUiState> = _state.asStateFlow()

    init { load() }

    fun load() {
        _state.value = PhotoListUiState.Loading
        viewModelScope.launch {
            try {
                val photos = getPhotos()
                _state.value = PhotoListUiState.Success(photos)
            } catch (t: Throwable) {
                _state.value = PhotoListUiState.Error(t.message ?: "Ошибка загрузки")
            }
        }
    }
}

class PhotoDetailViewModel(private val photoId: String) : ViewModel() {
    private val repo = PhotoRepositoryImpl()
    private val getPhoto = GetPhotoByIdUseCase(repo)
    private val download = DownloadPhotoUseCase(repo)

    private val _state = MutableStateFlow<PhotoDetailUiState>(PhotoDetailUiState.Loading)
    val state: StateFlow<PhotoDetailUiState> = _state.asStateFlow()

    init { load() }

    fun load() {
        _state.value = PhotoDetailUiState.Loading
        viewModelScope.launch {
            try {
                _state.value = PhotoDetailUiState.Success(getPhoto(photoId))
            } catch (t: Throwable) {
                _state.value = PhotoDetailUiState.Error(t.message ?: "Не удалось загрузить фото")
            }
        }
    }

    // Возвращает байты — UI их запишет в выбранный SAF Uri.
    suspend fun fetchBytes(url: String): ByteArray = withContext(Dispatchers.IO) {
        download(url)
    }
}

// Фабрика для прокидывания id из NavBackStackEntry в ViewModel
fun photoDetailVmFactory(photoId: String) = viewModelFactory {
    initializer { PhotoDetailViewModel(photoId) }
}

// --------- Экраны -----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoListScreen(
    onPhotoClick: (String) -> Unit,
    vm: PhotoListViewModel = viewModel()
) {
    val state by vm.state.collectAsState()

    Scaffold(
        topBar = { TopAppBar(title = { Text("Фотокаталог") }) }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (val s = state) {
                is PhotoListUiState.Loading -> CenteredLoader()
                is PhotoListUiState.Error -> ErrorBlock(s.message) { vm.load() }
                is PhotoListUiState.Success -> PhotoGrid(s.photos, onPhotoClick)
            }
        }
    }
}

@Composable
private fun PhotoGrid(photos: List<Photo>, onClick: (String) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(photos, key = { it.id }) { photo ->
            PhotoGridItem(photo) { onClick(photo.id) }
        }
    }
}

@Composable
private fun PhotoGridItem(photo: Photo, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(4.dp)
    ) {
        AsyncImage(
            model = photo.thumbnailUrl,
            contentDescription = photo.author,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clickable(onClick = onClick)
        )
        Spacer(Modifier.height(4.dp))
        Text(photo.author, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        Text("${photo.width} × ${photo.height}", style = MaterialTheme.typography.bodySmall)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoDetailScreen(
    photoId: String,
    onBack: () -> Unit
) {
    val vm: PhotoDetailViewModel = viewModel(factory = photoDetailVmFactory(photoId))
    val state by vm.state.collectAsState()
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Детали") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Text("←") }
                }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (val s = state) {
                is PhotoDetailUiState.Loading -> CenteredLoader()
                is PhotoDetailUiState.Error -> ErrorBlock(s.message) { vm.load() }
                is PhotoDetailUiState.Success -> DetailContent(s.photo, vm, context)
            }
        }
    }
}

@Composable
private fun DetailContent(photo: Photo, vm: PhotoDetailViewModel, context: Context) {
    // SAF: пользователь сам выбирает место сохранения. Системный пикер
    // обычно по умолчанию открывается в Downloads.
    val scope = rememberCoroutineScope()
    val saver = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/jpeg")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val bytes = vm.fetchBytes(photo.downloadUrl)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                        ?: error("Не удалось открыть поток для записи")
                }
                Toast.makeText(context, "Сохранено в Downloads", Toast.LENGTH_SHORT).show()
            } catch (t: Throwable) {
                Toast.makeText(context, "Ошибка: ${t.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        AsyncImage(
            model = photo.downloadUrl,
            contentDescription = photo.author,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(photo.width.toFloat() / photo.height.toFloat())
        )
        Spacer(Modifier.height(12.dp))
        Text("Автор: ${photo.author}", style = MaterialTheme.typography.titleMedium)
        Text("Размер: ${photo.width} × ${photo.height}")
        Text("Ссылка: ${photo.url}", style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { saver.launch("picsum_${photo.id}.jpg") },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Скачать фото")
        }
    }
}

// --------- Общие маленькие компоненты -----------

@Composable
private fun CenteredLoader() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
private fun ErrorBlock(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Что-то пошло не так:", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text(message)
        Spacer(Modifier.height(16.dp))
        Button(onClick = onRetry) { Text("Повторить") }
    }
}
