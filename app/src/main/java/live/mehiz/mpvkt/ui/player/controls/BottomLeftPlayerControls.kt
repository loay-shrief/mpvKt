package live.mehiz.mpvkt.ui.player.controls

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.vivvvek.seeker.Segment
import live.mehiz.mpvkt.R
import live.mehiz.mpvkt.ui.player.Sheets
import live.mehiz.mpvkt.ui.player.controls.components.ControlsButton
import live.mehiz.mpvkt.ui.player.controls.components.CurrentChapter

@Composable
fun BottomLeftPlayerControls(
  playbackSpeed: Float,
  currentChapter: Segment?,
  showChapterIndicator: Boolean,
  onLockControls: () -> Unit,
  onCycleRotation: () -> Unit,
  onPlaybackSpeedChange: (Float) -> Unit,
  onOpenSheet: (Sheets) -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    ControlsButton(
      Icons.Default.LockOpen,
      onClick = onLockControls,
    )
    ControlsButton(
      icon = Icons.Default.ScreenRotation,
      onClick = onCycleRotation,
    )
    // A tap steps the speed by 0.25 and a long press opens the picker. The
    // label is held locally and seeded from the player, so the chip moves the
    // moment it is tapped instead of waiting on the player's speed property.
    var localSpeed by remember(playbackSpeed) { mutableFloatStateOf(playbackSpeed) }
    ControlsButton(
      text = stringResource(R.string.player_speed, localSpeed),
      onClick = {
        val next = if (localSpeed >= 2f) 0.25f else localSpeed + 0.25f
        localSpeed = next
        onPlaybackSpeedChange(next)
      },
      onLongClick = { onOpenSheet(Sheets.PlaybackSpeed) },
    )
    AnimatedVisibility(
      showChapterIndicator && currentChapter != null,
      enter = fadeIn(),
      exit = fadeOut(),
    ) {
      CurrentChapter(
        chapter = currentChapter ?: return@AnimatedVisibility,
        onClick = { onOpenSheet(Sheets.Chapters) },
      )
    }
  }
}
