package live.mehiz.mpvkt.ui.player.audio

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Keeps playback on the earpiece until it is turned off.
 *
 * Android has no "play on the earpiece" switch for ordinary media playback, so
 * this puts the audio manager into communication mode and selects the earpiece
 * as the communication device. That selection is fragile: the system, a focus
 * change, or the device's own sensor handling can drop it and fall back to the
 * loudspeaker, which is what made the route flip back when the phone was moved.
 *
 * So the route is not set once. While the toggle is on this re-asserts it
 * whenever the audio device set changes, and checks it on a short cadence in
 * case something moved it without telling us. [onEarpiece] reports the route
 * that is actually in effect, so the button cannot claim the earpiece while the
 * sound comes out of the speaker.
 */
object EarpieceRouter {
  private const val CHECK_INTERVAL_MS = 1500L

  private var audioManager: AudioManager? = null
  private val handler = Handler(Looper.getMainLooper())

  private val _enabled = MutableStateFlow(false)
  val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

  private val _onEarpiece = MutableStateFlow(false)
  val onEarpiece: StateFlow<Boolean> = _onEarpiece.asStateFlow()

  private var deviceCallback: AudioDeviceCallback? = null

  private val check = object : Runnable {
    override fun run() {
      if (!_enabled.value) return
      assertRoute()
      handler.postDelayed(this, CHECK_INTERVAL_MS)
    }
  }

  fun init(context: Context) {
    if (audioManager == null) {
      audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
  }

  fun toggle(context: Context) {
    init(context)
    setEnabled(!_enabled.value)
  }

  fun setEnabled(enabled: Boolean) {
    val manager = audioManager ?: return
    if (enabled == _enabled.value) return
    _enabled.value = enabled
    handler.removeCallbacks(check)
    if (enabled) {
      registerDeviceCallback(manager)
      assertRoute()
      handler.postDelayed(check, CHECK_INTERVAL_MS)
    } else {
      unregisterDeviceCallback(manager)
      clearRoute(manager)
    }
  }

  /**
   * Re-applies the route from outside, for the moments that are known to move
   * it: an audio focus change, or the player starting a new file.
   */
  fun reassert() = assertRoute()

  /** Re-applies the earpiece route if it is still wanted but no longer in effect. */
  private fun assertRoute() {
    val manager = audioManager ?: return
    if (!_enabled.value) return
    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val earpiece = manager.availableCommunicationDevices
          .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
        if (manager.mode != AudioManager.MODE_IN_COMMUNICATION) {
          manager.mode = AudioManager.MODE_IN_COMMUNICATION
        }
        if (earpiece != null &&
          manager.communicationDevice?.type != AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
        ) {
          manager.setCommunicationDevice(earpiece)
        }
        _onEarpiece.value = earpiece != null &&
          manager.communicationDevice?.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
      } else {
        @Suppress("DEPRECATION")
        if (manager.isSpeakerphoneOn) manager.isSpeakerphoneOn = false
        @Suppress("DEPRECATION")
        _onEarpiece.value = manager.mode == AudioManager.MODE_IN_COMMUNICATION && !manager.isSpeakerphoneOn
      }
    }
  }

  private fun clearRoute(manager: AudioManager) {
    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        manager.clearCommunicationDevice()
      } else {
        @Suppress("DEPRECATION")
        manager.isSpeakerphoneOn = false
      }
      manager.mode = AudioManager.MODE_NORMAL
    }
    _onEarpiece.value = false
  }

  private fun registerDeviceCallback(manager: AudioManager) {
    if (deviceCallback != null) return
    val callback = object : AudioDeviceCallback() {
      override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) = assertRoute()
      override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) = assertRoute()
    }
    deviceCallback = callback
    runCatching { manager.registerAudioDeviceCallback(callback, handler) }
  }

  private fun unregisterDeviceCallback(manager: AudioManager) {
    val callback = deviceCallback ?: return
    deviceCallback = null
    runCatching { manager.unregisterAudioDeviceCallback(callback) }
  }
}
