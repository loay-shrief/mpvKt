package live.mehiz.mpvkt.ui.player.controls

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import live.mehiz.mpvkt.ui.player.audio.EarpieceRouter
import live.mehiz.mpvkt.ui.player.controls.components.ControlsButton

/**
 * Sends playback to the earpiece and back.
 *
 * The route itself is owned by [EarpieceRouter], not by this button: the
 * controls leave composition every time they auto-hide, and a route that lived
 * here was dropped with them. The icon is tinted only while the earpiece route
 * is actually in effect, so it cannot claim the earpiece while the sound comes
 * out of the speaker.
 */
@Composable
fun EarpieceButton(modifier: Modifier = Modifier) {
  val context = LocalContext.current
  val enabled by EarpieceRouter.enabled.collectAsState()
  val onEarpiece by EarpieceRouter.onEarpiece.collectAsState()

  ControlsButton(
    icon = Icons.Default.Hearing,
    onClick = { EarpieceRouter.toggle(context) },
    modifier = modifier,
    color = if (enabled && onEarpiece) MaterialTheme.colorScheme.primary else Color.White,
  )
}
