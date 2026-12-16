package dev.tyrknay.moss.core.data.paging

import androidx.paging.PagingSource
import androidx.paging.PagingState
import dev.tyrknay.moss.core.data.db.MossDatabase
import dev.tyrknay.moss.core.data.mapper.toEntity
import dev.tyrknay.moss.core.model.Album
import dev.tyrknay.moss.core.model.AlbumListType
import dev.tyrknay.moss.core.network.SubsonicApi

/**
 * Offset based paging over getAlbumList2. The Subsonic API has no cursor, so the
 * page key is the offset that produced the page; the next key is offset + pageSize
 * and a short page marks the end of the library.
 */
class AlbumPagingSource(
    private val api: SubsonicApi,
    private val db: MossDatabase,
    private val type: AlbumListType,
    private val pageSize: Int = 50,
) : PagingSource<Int, Album>() {

    override fun getRefreshKey(state: PagingState<Int, Album>): Int? =
        state.anchorPosition?.let { anchor ->
            val page = state.closestPageToPosition(anchor)
            page?.prevKey?.plus(pageSize) ?: page?.nextKey?.minus(pageSize)
        }

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Album> {
        val offset = params.key ?: 0
        return try {
            val albums = api.getAlbumList2(type = type, size = params.loadSize.coerceAtMost(pageSize), offset = offset)
            if (albums.isNotEmpty()) {
                db.albumDao().upsertAll(albums.map { it.toEntity() })
            }
            LoadResult.Page(
                data = albums,
                prevKey = if (offset == 0) null else (offset - pageSize).coerceAtLeast(0),
                nextKey = if (albums.size < pageSize) null else offset + albums.size,
            )
        } catch (e: Exception) {
            LoadResult.Error(e)
        }
    }
}
