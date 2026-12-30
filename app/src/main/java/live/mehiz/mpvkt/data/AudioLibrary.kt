package live.mehiz.mpvkt.data

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A track read from the device's MediaStore. Local only: no network, no
 * artwork download, everything comes from the file the system already indexed.
 */
data class AudioTrack(
  val id: Long,
  val uri: String,
  val title: String,
  val artist: String?,
  val album: String?,
  val albumId: Long,
  val durationMs: Long,
)

/** A folder of audio files, as MediaStore reports it. */
data class AudioFolder(
  val path: String,
  val name: String,
  val tracks: List<AudioTrack>,
)

/**
 * Reads the device's audio library from MediaStore and groups it by folder.
 *
 * MediaStore is the only source: the app never scans directories itself, so a
 * track shows up here exactly when Android has indexed it.
 */
object AudioLibrary {
  suspend fun loadFolders(context: Context): List<AudioFolder> = withContext(Dispatchers.IO) {
    val tracks = mutableListOf<Pair<String, AudioTrack>>()
    val projection = arrayOf(
      MediaStore.Audio.Media._ID,
      MediaStore.Audio.Media.TITLE,
      MediaStore.Audio.Media.ARTIST,
      MediaStore.Audio.Media.ALBUM,
      MediaStore.Audio.Media.DURATION,
      MediaStore.Audio.Media.DATA,
      MediaStore.Audio.Media.ALBUM_ID,
    )
    val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
    val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
    runCatching {
      context.contentResolver.query(
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
        projection,
        selection,
        null,
        sortOrder,
      )?.use { cursor ->
        val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
        val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
        val artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
        val albumColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
        val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
        val dataColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
        val albumIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
        while (cursor.moveToNext()) {
          val id = cursor.getLong(idColumn)
          val data = cursor.getString(dataColumn) ?: continue
          val folderPath = data.substringBeforeLast('/', missingDelimiterValue = "")
          if (folderPath.isEmpty()) continue
          val uri = ContentUris.withAppendedId(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            id,
          ).toString()
          val title = cursor.getString(titleColumn)?.takeIf { it.isNotBlank() }
            ?: data.substringAfterLast('/')
          tracks += folderPath to AudioTrack(
            id = id,
            uri = uri,
            title = title,
            artist = cursor.getString(artistColumn),
            album = cursor.getString(albumColumn),
            albumId = cursor.getLong(albumIdColumn),
            durationMs = cursor.getLong(durationColumn),
          )
        }
      }
    }
    tracks
      .groupBy { it.first }
      .map { (path, entries) ->
        AudioFolder(
          path = path,
          name = path.substringAfterLast('/').ifBlank { path },
          tracks = entries.map { it.second }.sortedBy { it.title.lowercase() },
        )
      }
      .sortedBy { it.name.lowercase() }
  }
}
