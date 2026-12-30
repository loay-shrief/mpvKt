package live.mehiz.mpvkt.ui.player.controls

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import live.mehiz.mpvkt.ui.player.controls.components.ControlsButton

/**
 * Sends playback to the earpiece and back.
 *
 * Android has no "play on the earpiece" switch for ordinary media playback, so
 * this puts the audio manager into communication mode and selects the earpiece
 * as the communication device (or, before Android 12, turns the speakerphone
 * off). Tapping again clears that and returns to the normal output.
 */
@Composable
fun EarpieceButton(modifier: Modifier = Modifier) {
  val context = LocalContext.current
  val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
  var onEarpiece by remember { mutableStateOf(false) }

  DisposableEffect(Unit) {
    onDispose {
      if (onEarpiece) routeToSpeaker(audioManager)
    }
  }

  ControlsButton(
    icon = Icons.Default.Hearing,
    onClick = {
      onEarpiece = !onEarpiece
      if (onEarpiece) routeToEarpiece(audioManager) else routeToSpeaker(audioManager)
    },
    modifier = modifier,
  )
}

private fun routeToEarpiece(audioManager: AudioManager) {
  runCatching {
    audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      audioManager.availableCommunicationDevices
        .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
        ?.let { audioManager.setCommunicationDevice(it) }
    } else {
      @Suppress("DEPRECATION")
      audioManager.isSpeakerphoneOn = false
    }
  }
}

private fun routeToSpeaker(audioManager: AudioManager) {
  runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      audioManager.clearCommunicationDevice()
    } else {
      @Suppress("DEPRECATION")
      audioManager.isSpeakerphoneOn = false
    }
    audioManager.mode = AudioManager.MODE_NORMAL
  }
}
