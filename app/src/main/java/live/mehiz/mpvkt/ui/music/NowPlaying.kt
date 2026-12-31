package live.mehiz.mpvkt.ui.music

import android.content.ContentUris
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import live.mehiz.mpvkt.data.AudioTrack
import live.mehiz.mpvkt.ui.player.MediaPlaybackService

/**
 * The now-playing screen for music.
 *
 * Audio plays in the playback service with no surface at all, so this screen is
 * the only thing in front of it: artwork, the track, a seek bar and the
 * transport, with the queue underneath. Everything it shows comes from the
 * service, which is also what the notification follows.
 */
@Composable
fun NowPlaying(
  service: MediaPlaybackService,
  tracks: List<AudioTrack>,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var paused by remember { mutableStateOf(service.pausedNow) }
  var position by remember { mutableLongStateOf(service.positionNowMs) }
  var duration by remember { mutableLongStateOf(service.durationNowMs) }
  var queueIndex by remember { mutableIntStateOf(service.queueIndexNow) }
  var title by remember { mutableStateOf(service.titleNow) }
  var artist by remember { mutableStateOf(service.artistNow) }
  var queue by remember { mutableStateOf(service.queueUris) }
  var shuffleOn by remember { mutableStateOf(service.shuffleNow) }
  var repeatMode by remember { mutableIntStateOf(service.repeatNow) }

  LaunchedEffect(service) {
    while (true) {
      paused = service.pausedNow
      position = service.positionNowMs
      duration = service.durationNowMs
      queueIndex = service.queueIndexNow
      title = service.titleNow
      artist = service.artistNow
      queue = service.queueUris
      shuffleOn = service.shuffleNow
      repeatMode = service.repeatNow
      delay(500)
    }
  }

  val currentUri = queue.getOrNull(queueIndex)
  val currentTrack = tracks.firstOrNull { it.uri == currentUri }

  // Motion here is deliberately small and one-shot, except the artwork, which
  // breathes only while a track is playing and comes to rest the moment it is
  // paused, so nothing keeps redrawing behind a stopped player.
  val breathing = remember { Animatable(1f) }
  LaunchedEffect(paused) {
    if (paused) {
      breathing.animateTo(1f, tween(400, easing = FastOutSlowInEasing))
    } else {
      while (true) {
        breathing.animateTo(1.035f, tween(6000, easing = FastOutSlowInEasing))
        breathing.animateTo(1f, tween(6000, easing = FastOutSlowInEasing))
      }
    }
  }

  // A new track fades its artwork in and settles from slightly small, which
  // reads as the record changing without moving anything else on the screen.
  val artworkEnter = remember { Animatable(1f) }
  LaunchedEffect(currentTrack?.albumId) {
    artworkEnter.snapTo(0f)
    artworkEnter.animateTo(1f, tween(300, easing = FastOutSlowInEasing))
  }

  // The playhead glides between polls instead of stepping every half second.
  // Dragging the bar takes over the value and seeks once, on release.
  var scrub by remember { mutableStateOf<Float?>(null) }
  val playhead = remember { Animatable(0f) }
  LaunchedEffect(queueIndex) { playhead.snapTo(position.toFloat()) }
  LaunchedEffect(position, duration, scrub) {
    if (scrub == null && duration > 0) {
      playhead.animateTo(
        targetValue = position.coerceIn(0, duration).toFloat(),
        animationSpec = tween(520, easing = LinearEasing),
      )
    }
  }

  // The queue slides up once when the screen opens, a few rows at a time, so
  // the list arrives rather than appearing.
  var queueIn by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) { queueIn = true }

  var artwork by remember(currentTrack?.albumId) { mutableStateOf<ImageBitmap?>(null) }
  LaunchedEffect(currentTrack?.albumId) {
    artwork = loadArtwork(context, currentTrack?.albumId)
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(
      modifier = Modifier
        .size(220.dp)
        .graphicsLayer {
          val enter = artworkEnter.value
          val scale = (0.94f + 0.06f * enter) * breathing.value
          scaleX = scale
          scaleY = scale
          alpha = 0.3f + 0.7f * enter
        }
        .clip(RoundedCornerShape(16.dp))
        .background(MaterialTheme.colorScheme.surfaceVariant),
      contentAlignment = Alignment.Center,
    ) {
      val image = artwork
      if (image != null) {
        Image(
          bitmap = image,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      } else {
        Icon(
          Icons.Default.MusicNote,
          contentDescription = null,
          modifier = Modifier.size(72.dp),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    Text(
      text = title ?: currentTrack?.title ?: "",
      style = MaterialTheme.typography.titleLarge,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.Center,
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = 16.dp),
    )
    Text(
      text = listOfNotNull(
        artist?.takeIf { it.isNotBlank() && it != "<unknown>" },
        currentTrack?.album?.takeIf { it.isNotBlank() },
      ).joinToString(" • "),
      style = MaterialTheme.typography.bodyMedium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.Center,
      modifier = Modifier.fillMaxWidth(),
    )

    val span = if (duration > 0) duration.toFloat() else 1f
    Slider(
      value = (scrub ?: playhead.value).coerceIn(0f, span),
      onValueChange = { scrub = it },
      onValueChangeFinished = {
        scrub?.let { service.seekToNow(it.toLong()) }
        scrub = null
      },
      valueRange = 0f..span,
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = 8.dp),
    )
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(formatTime(position), style = MaterialTheme.typography.bodySmall)
      Text(formatTime(duration), style = MaterialTheme.typography.bodySmall)
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = { service.toggleShuffleNow() }) {
        Icon(
          Icons.Default.Shuffle,
          contentDescription = "Shuffle",
          tint = if (shuffleOn) {
            MaterialTheme.colorScheme.primary
          } else {
            MaterialTheme.colorScheme.onSurfaceVariant
          },
        )
      }
      IconButton(onClick = { service.previousNow() }) {
        Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", modifier = Modifier.size(40.dp))
      }
      IconButton(
        onClick = { service.togglePauseNow() },
        modifier = Modifier.padding(horizontal = 16.dp),
      ) {
        Icon(
          if (paused) Icons.Default.PlayArrow else Icons.Default.Pause,
          contentDescription = if (paused) "Play" else "Pause",
          modifier = Modifier.size(56.dp),
        )
      }
      IconButton(onClick = { service.nextNow() }) {
        Icon(Icons.Default.SkipNext, contentDescription = "Next", modifier = Modifier.size(40.dp))
      }
      IconButton(onClick = { service.cycleRepeatNow() }) {
        Icon(
          if (repeatMode == 2) Icons.Default.RepeatOne else Icons.Default.Repeat,
          contentDescription = "Repeat",
          tint = if (repeatMode == 0) {
            MaterialTheme.colorScheme.onSurfaceVariant
          } else {
            MaterialTheme.colorScheme.primary
          },
        )
      }
    }

    LazyColumn(modifier = Modifier.fillMaxWidth()) {
      items(queue.size) { index ->
        val uri = queue[index]
        val track = tracks.firstOrNull { it.uri == uri }
        val appear by animateFloatAsState(
          targetValue = if (queueIn) 1f else 0f,
          animationSpec = tween(
            durationMillis = 220,
            delayMillis = index.coerceAtMost(8) * 30,
            easing = FastOutSlowInEasing,
          ),
          label = "queueItem",
        )
        val currentFactor by animateFloatAsState(
          targetValue = if (index == queueIndex) 1f else 0f,
          animationSpec = tween(250, easing = FastOutSlowInEasing),
          label = "queueTint",
        )
        ListItem(
          headlineContent = {
            Text(
              text = track?.title ?: uri.substringAfterLast('/'),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              color = lerp(
                MaterialTheme.colorScheme.onSurface,
                MaterialTheme.colorScheme.primary,
                currentFactor,
              ),
            )
          },
          modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
              alpha = appear
              translationY = (1f - appear) * 18.dp.toPx()
            }
            .clickable { service.playQueueNow(queue, index) },
        )
      }
    }
  }
}

private suspend fun loadArtwork(context: Context, albumId: Long?): ImageBitmap? =
  withContext(Dispatchers.IO) {
    if (albumId == null || albumId <= 0L) return@withContext null
    runCatching {
      val uri: Uri = ContentUris.withAppendedId(
        Uri.parse("content://media/external/audio/albumart"),
        albumId,
      )
      context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream)?.asImageBitmap()
      }
    }.getOrNull()
  }

private fun formatTime(millis: Long): String {
  val totalSeconds = (millis / 1000).coerceAtLeast(0)
  val minutes = totalSeconds / 60
  val seconds = totalSeconds % 60
  return "%d:%02d".format(minutes, seconds)
}
