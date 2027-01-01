package live.mehiz.mpvkt.ui.player.controls

import android.annotation.SuppressLint
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import live.mehiz.mpvkt.R
import live.mehiz.mpvkt.database.entities.CustomButtonEntity
import live.mehiz.mpvkt.ui.player.controls.components.ControlsButton
import live.mehiz.mpvkt.ui.theme.spacing

@OptIn(ExperimentalFoundationApi::class)
@SuppressLint("NewApi")
@Composable
fun BottomRightPlayerControls(
  customButton: CustomButtonEntity?,
  customButtonTitle: String,
  isPipAvailable: Boolean,
  onCustomButtonClick: () -> Unit,
  onCustomButtonLongClick: () -> Unit,
  onAspectClick: () -> Unit,
  onPipClick: () -> Unit,
  playbackSpeed: Float,
  onSpeedStep: (Float) -> Unit,
  onOpenSpeedSheet: () -> Unit,
  onCycleRotation: () -> Unit,
  isStretched: Boolean,
  onStretchToggle: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier,
    horizontalAlignment = Alignment.End,
  ) {
    // Speed, rotation and stretch, on a line of their own above the
    // picture-in-picture button. A tap on the speed chip steps it by 0.25x and
    // a long press opens the picker; the chip shows the speed that is set. The
    // stretch button toggles fill and fit and stays lit while it is filling.
    Row(verticalAlignment = Alignment.CenterVertically) {
      var speedChip by remember(playbackSpeed) { mutableStateOf(playbackSpeed) }
      Box {
        TextButton(onClick = {}) {
          Text(
            text = stringResource(R.string.player_speed, speedChip),
            style = MaterialTheme.typography.labelLarge,
          )
        }
        Box(
          modifier = Modifier
            .matchParentSize()
            .combinedClickable(
              onClick = {
                val next = if (speedChip >= 2f) 0.25f else speedChip + 0.25f
                speedChip = next
                onSpeedStep(next)
              },
              onLongClick = onOpenSpeedSheet,
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
            ),
        )
      }
      ControlsButton(
        Icons.Default.ScreenRotation,
        onClick = onCycleRotation,
      )
      ControlsButton(
        Icons.Default.FitScreen,
        onClick = onStretchToggle,
        color = if (isStretched) MaterialTheme.colorScheme.primary else Color.White,
      )
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
      if (customButton != null) {
        Box(modifier = Modifier.padding(end = MaterialTheme.spacing.smaller)) {
          Button(onClick = {}) {
            Text(text = customButtonTitle)
          }
          Box(
            modifier = Modifier
              .matchParentSize()
              .combinedClickable(
                onClick = onCustomButtonClick,
                onLongClick = onCustomButtonLongClick,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
              ),
          )
        }
      }

      if (isPipAvailable) {
        ControlsButton(
          Icons.Default.PictureInPictureAlt,
          onClick = onPipClick,
        )
      }

      ControlsButton(
        Icons.Default.AspectRatio,
        onClick = onAspectClick,
      )
    }
  }
}
