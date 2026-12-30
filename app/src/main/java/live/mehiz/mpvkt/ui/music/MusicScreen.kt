package live.mehiz.mpvkt.ui.music

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import kotlinx.serialization.Serializable
import live.mehiz.mpvkt.R
import live.mehiz.mpvkt.data.AudioFolder
import live.mehiz.mpvkt.data.AudioLibrary
import live.mehiz.mpvkt.data.AudioTrack
import live.mehiz.mpvkt.ui.player.MediaPlaybackService
import live.mehiz.mpvkt.presentation.Screen
import live.mehiz.mpvkt.ui.player.PlayerActivity
import live.mehiz.mpvkt.ui.utils.LocalBackStack

/**
 * Local music, browsed by folder.
 *
 * The library comes from MediaStore (see [AudioLibrary]); a track is played
 * through the same player activity as any other file, so playback keeps
 * running in the background exactly like a video does.
 */
@Serializable
object MusicScreen : Screen {
  @OptIn(ExperimentalMaterial3Api::class)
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

    var folders by remember { mutableStateOf<List<AudioFolder>?>(null) }
    var openedFolder by remember { mutableStateOf<AudioFolder?>(null) }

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
              text = openedFolder?.name ?: stringResource(R.string.music_title),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          navigationIcon = {
            IconButton(
              onClick = {
                if (openedFolder != null) openedFolder = null else backstack.removeLastOrNull()
              },
            ) {
              Icon(Icons.AutoMirrored.Default.ArrowBack, null)
            }
          },
        )
      },
    ) { padding ->
      when {
        !hasPermission -> Column(
          Modifier
            .fillMaxSize()
            .padding(padding)
            .padding(16.dp),
        ) {
          Text(text = stringResource(R.string.music_permission_explained))
          androidx.compose.material3.TextButton(
            onClick = { permissionLauncher.launch(permission) },
          ) {
            Text(text = stringResource(R.string.music_grant_permission))
          }
        }

        else -> {
          val folder = openedFolder
          if (folder == null) {
            val list = folders
            if (list == null) {
              // Still reading the library.
            } else if (list.isEmpty()) {
              Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
                Text(text = stringResource(R.string.music_empty))
              }
            } else {
              LazyColumn(Modifier.fillMaxSize().padding(padding)) {
                items(list, key = { it.path }) { item ->
                  ListItem(
                    headlineContent = { Text(item.name) },
                    supportingContent = {
                      Text(
                        text = stringResource(R.string.music_track_count, item.tracks.size),
                      )
                    },
                    modifier = Modifier
                      .fillMaxWidth()
                      .clickable { openedFolder = item },
                  )
                }
              }
            }
          } else {
            LazyColumn(Modifier.fillMaxSize().padding(padding)) {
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
                    .clickable { playFromFolder(context, folder, folder.tracks.indexOf(track)) },
                )
              }
            }
          }
        }
      }
    }
  }

  /** Plays the whole folder from [index], so the notification can skip tracks. */
  private fun playFromFolder(context: Context, folder: AudioFolder, index: Int) {
    val intent = Intent(Intent.ACTION_VIEW, folder.tracks[index].uri.toUri())
    intent.setClass(context, PlayerActivity::class.java)
    intent.putStringArrayListExtra(
      MediaPlaybackService.EXTRA_QUEUE,
      ArrayList(folder.tracks.map { it.uri }),
    )
    intent.putExtra(MediaPlaybackService.EXTRA_QUEUE_INDEX, index)
    context.startActivity(intent)
  }
}
