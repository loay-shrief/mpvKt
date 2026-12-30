package live.mehiz.mpvkt.preferences

import org.json.JSONArray
import org.json.JSONObject

/** One track inside a playlist: the media URI plus the title to show for it. */
data class PlaylistTrack(
  val uri: String,
  val title: String,
)

/** A named list of tracks the user put together by hand. */
data class Playlist(
  val name: String,
  val tracks: List<PlaylistTrack> = emptyList(),
)

/**
 * The user's playlists.
 *
 * Stored as one JSON string in the app's preference file (see
 * [Playlists.serialize]), which means the settings export carries them along
 * with every other setting, and no database migration is involved.
 */
object Playlists {
  const val MAX_PLAYLISTS = 50
  const val MAX_TRACKS = 2000

  private fun cleanName(raw: String): String = raw.trim().take(60)

  fun parse(raw: String): List<Playlist> {
    if (raw.isBlank()) return emptyList()
    return runCatching {
      val array = JSONArray(raw)
      (0 until array.length()).mapNotNull { index ->
        val entry = array.optJSONObject(index) ?: return@mapNotNull null
        val name = cleanName(entry.optString("name"))
        if (name.isBlank()) return@mapNotNull null
        val trackArray = entry.optJSONArray("tracks") ?: JSONArray()
        val tracks = (0 until trackArray.length()).mapNotNull { trackIndex ->
          val track = trackArray.optJSONObject(trackIndex) ?: return@mapNotNull null
          val uri = track.optString("uri")
          if (uri.isBlank()) return@mapNotNull null
          PlaylistTrack(uri = uri, title = track.optString("title"))
        }
        Playlist(name = name, tracks = tracks)
      }
        .take(MAX_PLAYLISTS)
    }.getOrDefault(emptyList())
  }

  fun serialize(playlists: List<Playlist>): String {
    val array = JSONArray()
    playlists.take(MAX_PLAYLISTS).forEach { playlist ->
      val entry = JSONObject()
      entry.put("name", cleanName(playlist.name))
      val tracks = JSONArray()
      playlist.tracks.take(MAX_TRACKS).forEach { track ->
        val item = JSONObject()
        item.put("uri", track.uri)
        item.put("title", track.title)
        tracks.put(item)
      }
      entry.put("tracks", tracks)
      array.put(entry)
    }
    return array.toString()
  }

  fun find(playlists: List<Playlist>, name: String): Playlist? =
    playlists.firstOrNull { it.name.equals(name, ignoreCase = true) }

  /** Creates [name], or returns the existing playlist of that name. */
  fun create(playlists: List<Playlist>, name: String): List<Playlist> {
    val cleaned = cleanName(name)
    if (cleaned.isBlank()) return playlists
    if (find(playlists, cleaned) != null) return playlists
    return (playlists + Playlist(cleaned)).take(MAX_PLAYLISTS)
  }

  fun rename(playlists: List<Playlist>, from: String, to: String): List<Playlist> {
    val cleaned = cleanName(to)
    if (cleaned.isBlank()) return playlists
    return playlists.map { if (it.name.equals(from, ignoreCase = true)) it.copy(name = cleaned) else it }
  }

  fun remove(playlists: List<Playlist>, name: String): List<Playlist> =
    playlists.filterNot { it.name.equals(name, ignoreCase = true) }

  /** Appends [track] to [name] unless that URI is already in it. */
  fun addTrack(playlists: List<Playlist>, name: String, track: PlaylistTrack): List<Playlist> =
    playlists.map { playlist ->
      if (!playlist.name.equals(name, ignoreCase = true)) return@map playlist
      if (playlist.tracks.any { it.uri == track.uri }) return@map playlist
      playlist.copy(tracks = (playlist.tracks + track).take(MAX_TRACKS))
    }

  fun removeTrack(playlists: List<Playlist>, name: String, uri: String): List<Playlist> =
    playlists.map { playlist ->
      if (!playlist.name.equals(name, ignoreCase = true)) return@map playlist
      playlist.copy(tracks = playlist.tracks.filterNot { it.uri == uri })
    }
}
