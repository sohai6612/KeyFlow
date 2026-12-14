package com.example.data.remote

import com.example.data.model.OnlineSongCandidate
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class ItunesSearchResponse(
    val resultCount: Int = 0,
    val results: List<ItunesTrackDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ItunesTrackDto(
    val trackId: Long? = null,
    val trackName: String? = null,
    val artistName: String? = null,
    val collectionName: String? = null,
    val primaryGenreName: String? = null,
    val artworkUrl100: String? = null
)

interface ItunesSearchService {
    @GET("search")
    suspend fun searchSongs(
        @Query("term") term: String,
        @Query("entity") entity: String = "song",
        @Query("limit") limit: Int = 12
    ): ItunesSearchResponse
}

class MusicCatalogRepository {
    private val service: ItunesSearchService by lazy {
        val client = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()

        val moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()

        Retrofit.Builder()
            .baseUrl("https://itunes.apple.com/")
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(ItunesSearchService::class.java)
    }

    suspend fun searchOnlineSongs(query: String): Result<List<OnlineSongCandidate>> {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return Result.success(emptyList())
        return try {
            val response = service.searchSongs(term = cleanQuery)
            val candidates = response.results.mapNotNull { dto ->
                val title = dto.trackName?.trim().orEmpty()
                val artist = dto.artistName?.trim().orEmpty()
                if (title.isBlank() || artist.isBlank()) return@mapNotNull null
                val art = dto.artworkUrl100
                    ?.replace("100x100bb", "300x300bb")
                    .orEmpty()
                OnlineSongCandidate(
                    trackId = (dto.trackId ?: title.hashCode().toLong()).toString(),
                    title = title,
                    artist = artist,
                    album = dto.collectionName?.trim().orEmpty(),
                    genre = dto.primaryGenreName?.trim().orEmpty().ifBlank { "Popular" },
                    artworkUrl = art
                )
            }.distinctBy { "${it.title.lowercase()}|${it.artist.lowercase()}" }
            Result.success(candidates)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
