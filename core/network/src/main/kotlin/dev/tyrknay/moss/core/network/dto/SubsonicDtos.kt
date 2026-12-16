package dev.tyrknay.moss.core.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class SubsonicEnvelope(
    @SerialName("subsonic-response") val response: SubsonicResponseDto,
)

@Serializable
data class SubsonicResponseDto(
    val status: String = "ok",
    val version: String = "1.16.1",
    val type: String? = null,
    val serverVersion: String? = null,
    val openSubsonic: Boolean = false,
    val error: SubsonicErrorDto? = null,
    val artists: ArtistsDto? = null,
    val artist: ArtistWithAlbumsDto? = null,
    val album: AlbumWithSongsDto? = null,
    val albumList2: AlbumListDto? = null,
    val song: SongDto? = null,
    val randomSongs: SongsDto? = null,
    val starred2: StarredDto? = null,
    val searchResult3: SearchResultDto? = null,
    val playlists: PlaylistsDto? = null,
    val playlist: PlaylistWithSongsDto? = null,
    val lyrics: LyricsDto? = null,
    val lyricsList: LyricsListDto? = null,
    val playQueue: PlayQueueDto? = null,
    val musicFolders: MusicFoldersDto? = null,
    val genres: GenresDto? = null,
    val scanStatus: ScanStatusDto? = null,
    val openSubsonicExtensions: List<OpenSubsonicExtensionDto>? = null,
    val user: UserDto? = null,
    val license: LicenseDto? = null,
)

@Serializable
data class SubsonicErrorDto(
    val code: Int = 0,
    val message: String? = null,
    val helpUrl: String? = null,
)

@Serializable
data class OpenSubsonicExtensionDto(
    val name: String,
    val versions: List<Int> = emptyList(),
)

@Serializable
data class LicenseDto(
    val valid: Boolean = true,
    val email: String? = null,
    val licenseExpires: String? = null,
)

@Serializable
data class UserDto(
    val username: String? = null,
    val email: String? = null,
    val scrobblingEnabled: Boolean = true,
    val adminRole: Boolean = false,
    val settingsRole: Boolean = false,
    val playlistsRole: Boolean = false,
)

@Serializable
data class MusicFoldersDto(val musicFolder: List<MusicFolderDto> = emptyList())

@Serializable
data class MusicFolderDto(
    // Subsonic servers send either a number or a string here.
    val id: JsonElement? = null,
    val name: String? = null,
)

@Serializable
data class GenresDto(val genre: List<GenreDto> = emptyList())

@Serializable
data class GenreDto(
    val value: String = "",
    val songCount: Int = 0,
    val albumCount: Int = 0,
)

@Serializable
data class ScanStatusDto(
    val scanning: Boolean = false,
    val count: Long = 0,
)

@Serializable
data class AlbumListDto(val album: List<AlbumDto> = emptyList())

@Serializable
data class SongsDto(val song: List<SongDto> = emptyList())

@Serializable
data class SearchResultDto(
    val artist: List<ArtistDto> = emptyList(),
    val album: List<AlbumDto> = emptyList(),
    val song: List<SongDto> = emptyList(),
)

@Serializable
data class StarredDto(
    val artist: List<ArtistDto> = emptyList(),
    val album: List<AlbumDto> = emptyList(),
    val song: List<SongDto> = emptyList(),
)

@Serializable
data class ArtistsDto(
    val ignoredArticles: String? = null,
    val index: List<IndexDto> = emptyList(),
)

@Serializable
data class IndexDto(
    val name: String = "",
    val artist: List<ArtistDto> = emptyList(),
)

@Serializable
data class ArtistDto(
    val id: String = "",
    val name: String = "",
    val coverArt: String? = null,
    val albumCount: Int = 0,
    @Serializable(with = StarredAsBooleanSerializer::class) val starred: Boolean = false,
)

@Serializable
data class ArtistWithAlbumsDto(
    val id: String = "",
    val name: String = "",
    val coverArt: String? = null,
    val albumCount: Int = 0,
    @Serializable(with = StarredAsBooleanSerializer::class) val starred: Boolean = false,
    val album: List<AlbumDto> = emptyList(),
)

@Serializable
data class AlbumDto(
    val id: String = "",
    val name: String = "",
    val artist: String? = null,
    val artistId: String? = null,
    val coverArt: String? = null,
    val songCount: Int = 0,
    val duration: Long = 0,
    val playCount: Long? = null,
    val created: String? = null,
    val year: Int? = null,
    val genre: String? = null,
    @Serializable(with = StarredAsBooleanSerializer::class) val starred: Boolean = false,
)

@Serializable
data class AlbumWithSongsDto(
    val id: String = "",
    val name: String = "",
    val artist: String? = null,
    val artistId: String? = null,
    val coverArt: String? = null,
    val songCount: Int = 0,
    val duration: Long = 0,
    val playCount: Long? = null,
    val created: String? = null,
    val year: Int? = null,
    val genre: String? = null,
    @Serializable(with = StarredAsBooleanSerializer::class) val starred: Boolean = false,
    val song: List<SongDto> = emptyList(),
)

@Serializable
data class SongDto(
    val id: String = "",
    val parent: String? = null,
    val isDir: Boolean = false,
    val title: String = "",
    val album: String? = null,
    val artist: String? = null,
    val track: Int? = null,
    val year: Int? = null,
    val genre: String? = null,
    val coverArt: String? = null,
    val size: Long? = null,
    val contentType: String? = null,
    val suffix: String? = null,
    val duration: Long? = null,
    val bitRate: Int? = null,
    val path: String? = null,
    val discNumber: Int? = null,
    val albumId: String? = null,
    val artistId: String? = null,
    val type: String? = null,
    @Serializable(with = StarredAsBooleanSerializer::class) val starred: Boolean = false,
    val userRating: Int? = null,
    val averageRating: Float? = null,
    val playCount: Long? = null,
    val created: String? = null,
    val replayGain: ReplayGainDto? = null,
)

@Serializable
data class ReplayGainDto(
    val trackGain: Float? = null,
    val albumGain: Float? = null,
    val trackPeak: Float? = null,
    val albumPeak: Float? = null,
    val baseGain: Float? = null,
)

@Serializable
data class PlaylistsDto(val playlist: List<PlaylistDto> = emptyList())

@Serializable
data class PlaylistDto(
    val id: String = "",
    val name: String = "",
    val comment: String? = null,
    val owner: String? = null,
    @SerialName("public") val isPublic: Boolean = false,
    val songCount: Int = 0,
    val duration: Long = 0,
    val created: String? = null,
    val changed: String? = null,
    val coverArt: String? = null,
)

@Serializable
data class PlaylistWithSongsDto(
    val id: String = "",
    val name: String = "",
    val comment: String? = null,
    val owner: String? = null,
    @SerialName("public") val isPublic: Boolean = false,
    val songCount: Int = 0,
    val duration: Long = 0,
    val created: String? = null,
    val changed: String? = null,
    val coverArt: String? = null,
    val entry: List<SongDto> = emptyList(),
)

@Serializable
data class LyricsDto(
    val artist: String? = null,
    val title: String? = null,
    val value: String? = null,
)

@Serializable
data class LyricsListDto(val structuredLyrics: List<StructuredLyricsDto> = emptyList())

@Serializable
data class StructuredLyricsDto(
    val displayArtist: String? = null,
    val displayTitle: String? = null,
    val lang: String? = null,
    val offset: Long = 0,
    val synced: Boolean = false,
    val kind: String? = null,
    val line: List<LyricLineDto> = emptyList(),
)

@Serializable
data class LyricLineDto(
    val start: Long? = null,
    val value: String = "",
    val end: Long? = null,
)

@Serializable
data class PlayQueueDto(
    val entry: List<SongDto> = emptyList(),
    val current: String? = null,
    val position: Long = 0,
    val username: String? = null,
    val changed: String? = null,
    val changedBy: String? = null,
)

/** Navidrome may serialize `starred` as a date string, `true` or omit it. */
internal object StarredAsBooleanSerializer : kotlinx.serialization.KSerializer<Boolean> {
    private val elementSerializer = JsonElement.serializer()

    override val descriptor: kotlinx.serialization.descriptors.SerialDescriptor =
        kotlinx.serialization.descriptors.PrimitiveSerialDescriptor(
            "StarredAsBoolean",
            kotlinx.serialization.descriptors.PrimitiveKind.BOOLEAN,
        )

    override fun serialize(encoder: kotlinx.serialization.encoding.Encoder, value: Boolean) {
        encoder.encodeBoolean(value)
    }

    override fun deserialize(decoder: kotlinx.serialization.encoding.Decoder): Boolean {
        return when (val element = decoder.decodeSerializableValue(elementSerializer)) {
            is kotlinx.serialization.json.JsonPrimitive ->
                element.isString || element.content != "false" && element.content != "null"
            else -> false
        }
    }
}
