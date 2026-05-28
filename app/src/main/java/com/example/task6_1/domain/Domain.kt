package com.example.task6_1.domain

// Бизнес-сущность фотографии — без аннотаций сериализации,
// в коде используем именно её, а DTO живёт только в data-слое.
data class Photo(
    val id: String,
    val author: String,
    val width: Int,
    val height: Int,
    val url: String,
    val downloadUrl: String
) {
    // Превью генерируем через picsum по id — так быстрее грузится сетка.
    val thumbnailUrl: String get() = "https://picsum.photos/id/$id/300/300"
}

interface PhotoRepository {
    suspend fun getPhotos(page: Int = 1, limit: Int = 30): List<Photo>
    suspend fun getPhotoById(id: String): Photo
    suspend fun downloadPhotoBytes(url: String): ByteArray
}

class GetPhotosUseCase(private val repo: PhotoRepository) {
    suspend operator fun invoke(page: Int = 1): List<Photo> = repo.getPhotos(page)
}

class GetPhotoByIdUseCase(private val repo: PhotoRepository) {
    suspend operator fun invoke(id: String): Photo = repo.getPhotoById(id)
}

class DownloadPhotoUseCase(private val repo: PhotoRepository) {
    suspend operator fun invoke(url: String): ByteArray = repo.downloadPhotoBytes(url)
}
