package dev.tyrknay.moss.core.data.paging

import androidx.paging.PagingSource
import androidx.paging.PagingState
import dev.tyrknay.moss.core.data.db.MossDatabase
import dev.tyrknay.moss.core.data.mapper.toEntity
import dev.tyrknay.moss.core.model.Song
import dev.tyrknay.moss.core.network.SubsonicApi

/**
 * Songs are not exposed by a dedicated Subsonic endpoint, so the library uses
 * search3 with the query the user asked for (an empty query means "everything"
 * on servers that support it). Offsets are the page key.
 */
class SongsPagingSource(
    private val api: SubsonicApi,
    private val db: MossDatabase,
    private val query: String = "",
    private val pageSize: Int = 100,
) : PagingSource<Int, Song>() {

    override fun getRefreshKey(state: PagingState<Int, Song>): Int? =
        state.anchorPosition?.let { anchor ->
            val page = state.closestPageToPosition(anchor)
            page?.prevKey?.plus(pageSize) ?: page?.nextKey?.minus(pageSize)
        }

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Song> {
        val offset = params.key ?: 0
        return try {
            val result = api.search3(
                query = query,
                artistCount = 0,
                albumCount = 0,
                songCount = pageSize,
                songOffset = offset,
            )
            val songs = result.songs
            if (songs.isNotEmpty()) db.songDao().upsertAll(songs.map { it.toEntity() })
            LoadResult.Page(
                data = songs,
                prevKey = if (offset == 0) null else (offset - pageSize).coerceAtLeast(0),
                nextKey = if (songs.size < pageSize) null else offset + songs.size,
            )
        } catch (e: Exception) {
            LoadResult.Error(e)
        }
    }
}
