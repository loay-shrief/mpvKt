package live.mehiz.mpvkt.preferences

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import live.mehiz.mpvkt.preferences.preference.PreferenceStore
import live.mehiz.mpvkt.preferences.preference.getEnum
import live.mehiz.mpvkt.ui.player.Debanding
import live.mehiz.mpvkt.ui.player.UpscaleMode

@Inject
@SingleIn(AppScope::class)
class DecoderPreferences(preferenceStore: PreferenceStore) {
  val tryHWDecoding = preferenceStore.getBoolean("try_hw_dec", true)
  val gpuNext = preferenceStore.getBoolean("gpu_next")
  // Off by default. A format filter in the video chain means every decoded
  // frame has to come out of the hardware decoder into system memory and be
  // converted on the CPU before it is drawn, which costs frames on a mid-range
  // phone for a conversion most files do not need. It stays available for the
  // hardware that does need it.
  val useYUV420P = preferenceStore.getBoolean("use_yuv420p", false)

  val debanding = preferenceStore.getEnum("debanding", Debanding.None)
  val debandIterations = preferenceStore.getInt("deband_iterations", 1)
  val debandThreshold = preferenceStore.getInt("deband_threshold", 48)
  val debandRange = preferenceStore.getInt("deband_range", 16)
  val debandGrain = preferenceStore.getInt("deband_grain", 32)

  val brightnessFilter = preferenceStore.getInt("filter_brightness")
  val saturationFilter = preferenceStore.getInt("filter_saturation")
  val gammaFilter = preferenceStore.getInt("filter_gamma")
  val contrastFilter = preferenceStore.getInt("filter_contrast")
  val hueFilter = preferenceStore.getInt("filter_hue")

  // Video filter presets, serialized by FilterPresets. Lives here so the
  // settings export carries them with the rest of the video settings.
  val filterPresets = preferenceStore.getString("filter_presets", "")

  // The user's playlists, serialized by Playlists. Same reason: the settings
  // export carries them with the rest of the app's settings.
  val musicPlaylists = preferenceStore.getString("music_playlists", "")

  // Vibrance 0..100, applied as a lavfi vibrance video filter. Unlike the
  // saturation property it protects skin tones.
  val vibrance = preferenceStore.getInt("vibrance", 0)

  // Skin protection 0..100: pulls cyan into the red and yellow ranges so faces
  // stay pale while the rest of the picture gains colour.
  val skin = preferenceStore.getInt("skin", 0)

  // Ten equalizer gains in dB, serialized by Equalizer.
  val equalizerGains = preferenceStore.getString("equalizer_gains", "")

  // Off by default, and off in this build no matter what: applying the chain
  // has crashed the player twice, so it stays behind this switch until the
  // cause is named.
  val equalizerEnabled = preferenceStore.getBoolean("equalizer_enabled", false)

  // Off, FSR or Anime4K: which bundled upscaling shaders the player applies.
  val upscaleMode = preferenceStore.getEnum("upscale_mode", UpscaleMode.Off)

  // Heavy sharpening on its own switch, so it can be combined with any preset
  // or with no preset at all. Runs on the GPU inside the bundled FSR shader
  // (RCAS at its sharpest), never as a CPU filter.
  val sharpenHeavy = preferenceStore.getBoolean("sharpen_heavy", false)
}
