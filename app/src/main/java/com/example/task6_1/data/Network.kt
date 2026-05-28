package com.example.task6_1.data

import com.example.task6_1.domain.Photo
import com.example.task6_1.domain.PhotoRepository
import com.google.gson.annotations.SerializedName
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

// DTO ровно как отдаёт picsum.photos/v2/list
data class PhotoDto(
    @SerializedName("id") val id: String,
    @SerializedName("author") val author: String,
    @SerializedName("width") val width: Int,
    @SerializedName("height") val height: Int,
    @SerializedName("url") val url: String,
    @SerializedName("download_url") val downloadUrl: String
)

fun PhotoDto.toDomain() = Photo(
    id = id,
    author = author,
    width = width,
    height = height,
    url = url,
    downloadUrl = downloadUrl
)

interface PicsumApi {
    @GET("v2/list")
    suspend fun getPhotos(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 30
    ): List<PhotoDto>

    // У picsum нет /id/{id}, но есть /id/{id}/info — отдаёт ту же структуру
    @GET("id/{id}/info")
    suspend fun getPhotoById(@Path("id") id: String): PhotoDto
}

object RetrofitProvider {
    private const val BASE_URL = "https://picsum.photos/"

    private val logging = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BASIC
    }

    val okHttp: OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(logging)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    val api: PicsumApi = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(okHttp)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(PicsumApi::class.java)
}

class PhotoRepositoryImpl(
    private val api: PicsumApi = RetrofitProvider.api,
    private val httpClient: OkHttpClient = RetrofitProvider.okHttp
) : PhotoRepository {

    override suspend fun getPhotos(page: Int, limit: Int): List<Photo> =
        api.getPhotos(page, limit).map { it.toDomain() }

    override suspend fun getPhotoById(id: String): Photo =
        api.getPhotoById(id).toDomain()

    // Скачиваем сырые байты через OkHttp — Retrofit здесь не нужен,
    // а сам OkHttp у нас уже сконфигурен с таймаутами и логом.
    override suspend fun downloadPhotoBytes(url: String): ByteArray {
        val request = okhttp3.Request.Builder().url(url).build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
            return response.body?.bytes() ?: error("Пустое тело ответа")
        }
    }
}
