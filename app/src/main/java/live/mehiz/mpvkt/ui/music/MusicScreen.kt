package live.mehiz.mpvkt.ui.music

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import kotlinx.serialization.Serializable
import live.mehiz.mpvkt.App
import live.mehiz.mpvkt.R
import live.mehiz.mpvkt.data.AudioFolder
import live.mehiz.mpvkt.data.AudioLibrary
import live.mehiz.mpvkt.data.AudioTrack
import live.mehiz.mpvkt.preferences.Playlist
import live.mehiz.mpvkt.preferences.PlaylistTrack
import live.mehiz.mpvkt.preferences.Playlists
import live.mehiz.mpvkt.preferences.preference.collectAsState
import live.mehiz.mpvkt.presentation.Screen
import live.mehiz.mpvkt.ui.home.HomeScreen
import live.mehiz.mpvkt.ui.player.MediaPlaybackService
import live.mehiz.mpvkt.ui.player.PlayerActivity
import live.mehiz.mpvkt.ui.utils.LocalBackStack

/**
 * Local music: the device's tracks browsed by folder, plus the user's own
 * playlists.
 *
 * The library comes from MediaStore (see [AudioLibrary]); a track is played
 * through the same player activity as any other file, so playback keeps
 * running in the background exactly like a video does. Playlists are stored by
 * [Playlists] in a single preference, so the settings export carries them.
 */
@Serializable
object MusicScreen : Screen {
  @OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
  @Composable
  override fun Content() {
    val context = LocalContext.current
    val backstack = LocalBackStack.current
    val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      Manifest.permission.READ_MEDIA_AUDIO
    } else {
      Manifest.permission.READ_EXTERNAL_STORAGE
    }
    var hasPermission by remember {
      mutableStateOf(
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED,
      )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
      ActivityResultContracts.RequestPermission(),
    ) { granted -> hasPermission = granted }

    val decoderPreferences = App.graph.decoderPreferences
    val storedPlaylists by decoderPreferences.musicPlaylists.collectAsState()
    val playlists = remember(storedPlaylists) { Playlists.parse(storedPlaylists) }

    // The playback service is what actually plays audio now, with no surface
    // and no video activity, so the music screen binds to it and drives it.
    var service by remember { mutableStateOf<MediaPlaybackService?>(null) }
    var showNowPlaying by remember { mutableStateOf(false) }
    var playingTracks by remember { mutableStateOf<List<AudioTrack>>(emptyList()) }

    DisposableEffect(Unit) {
      val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
          service = (binder as? MediaPlaybackService.MediaPlaybackBinder)?.service
        }

        override fun onServiceDisconnected(name: ComponentName?) {
          service = null
        }
      }
      val intent = Intent(context, MediaPlaybackService::class.java)
      context.startService(intent)
      runCatching { context.bindService(intent, connection, Context.BIND_AUTO_CREATE) }
      onDispose {
        runCatching { context.unbindService(connection) }
        service = null
      }
    }

    fun startPlayback(tracks: List<AudioTrack>, index: Int) {
      val player = service ?: return
      playingTracks = tracks
      player.playQueueNow(tracks.map { it.uri }, index)
      showNowPlaying = true
    }

    var folders by remember { mutableStateOf<List<AudioFolder>?>(null) }
    var openedFolder by remember { mutableStateOf<AudioFolder?>(null) }
    var openedPlaylistName by remember { mutableStateOf<String?>(null) }
    var tab by remember { mutableIntStateOf(0) }

    var showNewPlaylistDialog by remember { mutableStateOf(false) }
    var playlistToDelete by remember { mutableStateOf<Playlist?>(null) }
    var trackToAdd by remember { mutableStateOf<AudioTrack?>(null) }
    var trackToRemove by remember { mutableStateOf<Pair<Playlist, PlaylistTrack>?>(null) }

    val openedPlaylist = openedPlaylistName?.let { Playlists.find(playlists, it) }

    fun save(list: List<Playlist>) {
      decoderPreferences.musicPlaylists.set(Playlists.serialize(list))
    }

    LaunchedEffect(hasPermission) {
      if (hasPermission) {
        folders = AudioLibrary.loadFolders(context)
      }
    }

    Scaffold(
      topBar = {
        TopAppBar(
          title = {
            Text(
              text = openedFolder?.name ?: openedPlaylist?.name ?: stringResource(R.string.music_title),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          navigationIcon = {
            IconButton(
              onClick = {
                when {
                  showNowPlaying -> showNowPlaying = false
                  openedFolder != null -> openedFolder = null
                  openedPlaylistName != null -> openedPlaylistName = null
                  // At the music root the arrow goes back to the video side
                  // rather than closing the app, since music is a tab now.
                  else -> {
                    backstack.removeLastOrNull()
                    if (backstack.isEmpty()) backstack.add(HomeScreen)
                  }
                }
              },
            ) {
              Icon(Icons.AutoMirrored.Default.ArrowBack, null)
            }
          },
        )
      },
    ) { padding ->
      // The player slides up over the list instead of replacing it between
      // frames, and the list leaves composition once the player is fully in
      // front, so only one screen is laid out at rest.
      val reveal by animateFloatAsState(
        targetValue = if (showNowPlaying && service != null) 1f else 0f,
        animationSpec = tween(260, easing = FastOutSlowInEasing),
        label = "nowPlaying",
      )
      val keepList by remember { derivedStateOf { reveal < 1f } }
      val keepPlayer by remember { derivedStateOf { reveal > 0f } }
      Box(
        Modifier
          .fillMaxSize()
          .padding(padding),
      ) {
        if (keepList) {
          Column(
            Modifier
              .fillMaxSize()
              .graphicsLayer {
                alpha = 1f - 0.9f * reveal
                translationY = -20.dp.toPx() * reveal
              },
          ) {
        when {
          !hasPermission -> {
            Column(Modifier.padding(16.dp)) {
              Text(text = stringResource(R.string.music_permission_explained))
              TextButton(onClick = { permissionLauncher.launch(permission) }) {
                Text(text = stringResource(R.string.music_grant_permission))
              }
            }
          }

          openedFolder != null -> {
            val folder = openedFolder!!
            LazyColumn(Modifier.fillMaxSize()) {
              items(folder.tracks, key = { it.id }) { track ->
                ListItem(
                  headlineContent = { Text(track.title) },
                  supportingContent = {
                    Text(
                      text = listOfNotNull(
                        track.artist?.takeIf { it.isNotBlank() },
                        track.album?.takeIf { it.isNotBlank() },
                      ).joinToString(" • "),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  },
                  modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                      onClick = { startPlayback(folder.tracks, folder.tracks.indexOf(track)) },
                      onLongClick = { trackToAdd = track },
                    ),
                )
              }
            }
          }

          openedPlaylist != null -> {
            val playlist = openedPlaylist
            if (playlist.tracks.isEmpty()) {
              Column(Modifier.padding(16.dp)) {
                Text(text = stringResource(R.string.music_playlist_empty))
              }
            } else {
              LazyColumn(Modifier.fillMaxSize()) {
                items(playlist.tracks, key = { it.uri }) { track ->
                  ListItem(
                    headlineContent = { Text(track.title) },
                    modifier = Modifier
                      .fillMaxWidth()
                      .combinedClickable(
                        onClick = {
                          val player = service
                          if (player != null) {
                            val uris = playlist.tracks.map { it.uri }
                            playingTracks = emptyList()
                            player.playQueueNow(uris, playlist.tracks.indexOf(track))
                            showNowPlaying = true
                          }
                        },
                        onLongClick = { trackToRemove = playlist to track },
                      ),
                  )
                }
              }
            }
          }

          else -> {
            TabRow(selectedTabIndex = tab) {
              Tab(
                selected = tab == 0,
                onClick = { tab = 0 },
                text = { Text(stringResource(R.string.music_tab_folders)) },
              )
              Tab(
                selected = tab == 1,
                onClick = { tab = 1 },
                text = { Text(stringResource(R.string.music_tab_playlists)) },
              )
            }
            if (tab == 0) {
              val list = folders
              if (list == null) {
                // Still reading the library.
              } else if (list.isEmpty()) {
                Column(Modifier.padding(16.dp)) {
                  Text(text = stringResource(R.string.music_empty))
                }
              } else {
                LazyColumn(Modifier.fillMaxSize()) {
                  items(list, key = { it.path }) { item ->
                    ListItem(
                      headlineContent = { Text(item.name) },
                      supportingContent = {
                        Text(text = stringResource(R.string.music_track_count, item.tracks.size))
                      },
                      modifier = Modifier
                        .fillMaxWidth()
                        .clickable { openedFolder = item },
                    )
                  }
                }
              }
            } else {
              LazyColumn(Modifier.fillMaxSize()) {
                item(key = "new_playlist") {
                  ListItem(
                    headlineContent = { Text(stringResource(R.string.music_playlist_new)) },
                    modifier = Modifier
                      .fillMaxWidth()
                      .clickable { showNewPlaylistDialog = true },
                  )
                }
                if (playlists.isEmpty()) {
                  item(key = "no_playlists") {
                    Column(Modifier.padding(16.dp)) {
                      Text(text = stringResource(R.string.music_playlists_empty))
                    }
                  }
                }
                items(playlists, key = { it.name }) { playlist ->
                  ListItem(
                    headlineContent = { Text(playlist.name) },
                    supportingContent = {
                      Text(
                        text = stringResource(R.string.music_track_count, playlist.tracks.size),
                      )
                    },
                    modifier = Modifier
                      .fillMaxWidth()
                      .combinedClickable(
                        onClick = { openedPlaylistName = playlist.name },
                        onLongClick = { playlistToDelete = playlist },
                      ),
                  )
                }
              }
            }
          }
        }
          }
        }
        if (keepPlayer) {
          val player = service
          if (player != null) {
            Box(
              Modifier
                .fillMaxSize()
                .graphicsLayer {
                  alpha = reveal
                  translationY = (1f - reveal) * 40.dp.toPx()
                },
            ) {
              NowPlaying(
                service = player,
                tracks = playingTracks,
                modifier = Modifier.fillMaxSize(),
              )
            }
          }
        }
      }
    }

    if (showNewPlaylistDialog) {
      var name by remember { mutableStateOf("") }
      AlertDialog(
        onDismissRequest = { showNewPlaylistDialog = false },
        title = { Text(stringResource(R.string.music_playlist_new)) },
        text = {
          OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(60) },
            singleLine = true,
            label = { Text(stringResource(R.string.music_playlist_name)) },
            modifier = Modifier.fillMaxWidth(),
          )
        },
        confirmButton = {
          TextButton(
            enabled = name.isNotBlank(),
            onClick = {
              save(Playlists.create(playlists, name))
              showNewPlaylistDialog = false
            },
          ) {
            Text(stringResource(R.string.generic_confirm))
          }
        },
        dismissButton = {
          TextButton(onClick = { showNewPlaylistDialog = false }) {
            Text(stringResource(R.string.generic_cancel))
          }
        },
      )
    }

    trackToAdd?.let { track ->
      AlertDialog(
        onDismissRequest = { trackToAdd = null },
        title = { Text(stringResource(R.string.music_playlist_add_to)) },
        text = {
          Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = track.title,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            playlists.forEach { playlist ->
              TextButton(
                onClick = {
                  save(Playlists.addTrack(playlists, playlist.name, track.toPlaylistTrack()))
                  trackToAdd = null
                },
              ) {
                Text(playlist.name)
              }
            }
            TextButton(
              onClick = {
                val name = track.title.take(60)
                val created = Playlists.create(playlists, name)
                save(Playlists.addTrack(created, name, track.toPlaylistTrack()))
                trackToAdd = null
              },
            ) {
              Text(stringResource(R.string.music_playlist_new_named, track.title.take(40)))
            }
          }
        },
        confirmButton = {},
        dismissButton = {
          TextButton(onClick = { trackToAdd = null }) {
            Text(stringResource(R.string.generic_cancel))
          }
        },
      )
    }

    trackToRemove?.let { (playlist, track) ->
      AlertDialog(
        onDismissRequest = { trackToRemove = null },
        title = { Text(stringResource(R.string.music_playlist_remove_track)) },
        text = { Text(track.title) },
        confirmButton = {
          TextButton(
            onClick = {
              save(Playlists.removeTrack(playlists, playlist.name, track.uri))
              trackToRemove = null
            },
          ) {
            Text(stringResource(R.string.generic_ok))
          }
        },
        dismissButton = {
          TextButton(onClick = { trackToRemove = null }) {
            Text(stringResource(R.string.generic_cancel))
          }
        },
      )
    }

    playlistToDelete?.let { playlist ->
      AlertDialog(
        onDismissRequest = { playlistToDelete = null },
        title = { Text(stringResource(R.string.music_playlist_delete)) },
        text = { Text(stringResource(R.string.music_playlist_delete_confirm, playlist.name)) },
        confirmButton = {
          TextButton(
            onClick = {
              save(Playlists.remove(playlists, playlist.name))
              if (openedPlaylistName == playlist.name) openedPlaylistName = null
              playlistToDelete = null
            },
          ) {
            Text(stringResource(R.string.generic_ok))
          }
        },
        dismissButton = {
          TextButton(onClick = { playlistToDelete = null }) {
            Text(stringResource(R.string.generic_cancel))
          }
        },
      )
    }
  }

  private fun AudioTrack.toPlaylistTrack(): PlaylistTrack =
    PlaylistTrack(uri = uri, title = title)

  /** Plays [queue] from [index], so the notification can skip tracks. */
  private fun playQueue(context: Context, queue: List<String>, index: Int) {
    if (queue.isEmpty()) return
    val safeIndex = index.coerceIn(0, queue.lastIndex)
    val intent = Intent(Intent.ACTION_VIEW, queue[safeIndex].toUri())
    intent.setClass(context, PlayerActivity::class.java)
    intent.putStringArrayListExtra(MediaPlaybackService.EXTRA_QUEUE, ArrayList(queue))
    intent.putExtra(MediaPlaybackService.EXTRA_QUEUE_INDEX, safeIndex)
    context.startActivity(intent)
  }
}
