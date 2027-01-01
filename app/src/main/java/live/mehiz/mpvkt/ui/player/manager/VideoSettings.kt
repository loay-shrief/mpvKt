package live.mehiz.mpvkt.ui.player.manager

import `is`.xyz.mpv.MPV
import `is`.xyz.mpv.prop
import `is`.xyz.mpv.propFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.StateFlow
import live.mehiz.mpvkt.data.UpscaleShaders
import live.mehiz.mpvkt.preferences.ColourFilters
import live.mehiz.mpvkt.preferences.Equalizer
import live.mehiz.mpvkt.preferences.AdvancedPreferences
import live.mehiz.mpvkt.preferences.DecoderPreferences
import live.mehiz.mpvkt.preferences.PlayerPreferences
import live.mehiz.mpvkt.preferences.preference.deleteAndGet
import live.mehiz.mpvkt.ui.player.DebandSettings
import live.mehiz.mpvkt.ui.player.Debanding
import live.mehiz.mpvkt.ui.player.Decoder
import live.mehiz.mpvkt.ui.player.VideoAspect
import live.mehiz.mpvkt.ui.player.UpscaleMode
import live.mehiz.mpvkt.ui.player.VideoFilters
import live.mehiz.mpvkt.ui.player.mapState

class VideoSettings(
  private val mpv: MPV,
  private val decoderPreferences: DecoderPreferences,
  private val advancedPreferences: AdvancedPreferences,
  private val playerPreferences: PlayerPreferences,
  private val scope: CoroutineScope,
) {
  val decoder: StateFlow<Decoder> = mpv.propFlow<String>("hwdec-current")
    .mapState(scope, { Decoder.Auto }, Decoder::getDecoderFromValue)
  val isGpuNext: StateFlow<Boolean> = mpv.propFlow<String>("vo").mapState(scope, { false }) { it == "gpu-next" }
  val debanding: StateFlow<Debanding> = decoderPreferences.debanding.stateIn(scope)
  val debandSettings: Map<DebandSettings, StateFlow<Int>> =
    DebandSettings.entries.associateWith { mpv.propFlow(it.mpvProperty, 0) }
  val filters: Map<VideoFilters, StateFlow<Int>> = VideoFilters.entries.associateWith {
    mpv.propFlow(
      it.mpvProperty,
      0,
    )
  }
  val statisticsPage: StateFlow<Int> = advancedPreferences.enabledStatisticsPage.stateIn(scope)
  val aspect: StateFlow<VideoAspect> = playerPreferences.videoAspect.stateIn(scope)
  val upscale: StateFlow<UpscaleMode> = decoderPreferences.upscaleMode.stateIn(scope)
  val sharpenHeavy: StateFlow<Boolean> = decoderPreferences.sharpenHeavy.stateIn(scope)
  val equalizerEnabled: StateFlow<Boolean> = decoderPreferences.equalizerEnabled.stateIn(scope)
  // Read back what mpv actually has attached, not what we asked for.
  val audioFilterChain: StateFlow<String> = mpv.propFlow("af", "")
  val vibrance: StateFlow<Int> = decoderPreferences.vibrance.stateIn(scope)
  val skin: StateFlow<Int> = decoderPreferences.skin.stateIn(scope)
  // Audio-only files report no video format; the speed sheet keeps a separate
  // speed for those.
  val isAudio: StateFlow<Boolean> = mpv.propFlow<String>("video-format", "")
    .mapState(scope, { true }) { it.isBlank() }

  fun setDecoder(decoder: Decoder) {
    mpv.prop("hwdec", decoder.value)
  }

  /** The decoder a tap on the decoder button would switch to. */
  fun nextDecoder(): Decoder = when (decoder.value) {
    Decoder.HWPlus -> Decoder.HW
    Decoder.HW -> Decoder.SW
    Decoder.SW -> Decoder.HWPlus
    Decoder.AutoCopy, Decoder.Auto -> Decoder.SW
  }

  fun cycleDecoder() {
    setDecoder(nextDecoder())
  }

  fun setDebanding(debanding: Debanding) {
    decoderPreferences.debanding.set(debanding)
    // only one may be on
    mpv.prop("deband", if (debanding == Debanding.GPU) "yes" else "no")
    if (debanding == Debanding.CPU) {
      mpv.command("vf", "add", "@deband:gradfun=radius=12")
    } else {
      mpv.command("vf", "remove", "@deband")
    }
  }

  fun resetDebanding() {
    mpv.prop("deband", "no")
    mpv.command("vf", "remove", "@deband")
    DebandSettings.entries.forEach { mpv.prop(it.mpvProperty, it.preference(decoderPreferences).deleteAndGet()) }
  }

  fun setDebandSetting(setting: DebandSettings, value: Int) {
    setting.preference(decoderPreferences).set(value)
    mpv.prop(setting.mpvProperty, value)
  }

  /**
   * Saves the gains and puts the chain on the audio track.
   *
   * The value is always saved, and the filter is only written once the file
   * reports an audio format - writing it earlier, into an audio chain that does
   * not exist yet, is what crashed the player. When the track is not up yet the
   * write is held and retried a moment later, so a slider moved during the
   * first second of a video still lands instead of being thrown away.
   */
  fun setEqualizer(gains: List<Float>) {
    decoderPreferences.equalizerGains.set(Equalizer.serialize(gains))
    // Stored only. The chain is not written while the equalizer is switched
    // off, and it is off until we can name why writing it crashes the player.
    if (!decoderPreferences.equalizerEnabled.get()) return
    writeEqualizer(gains, attempt = 0)
  }

  fun setEqualizerEnabled(enabled: Boolean) {
    decoderPreferences.equalizerEnabled.set(enabled)
    if (enabled) {
      writeEqualizer(Equalizer.parse(decoderPreferences.equalizerGains.get()), 0)
    } else {
      runCatching { mpv.prop("af", "") }
    }
  }

  private fun writeEqualizer(gains: List<Float>, attempt: Int) {
    if (mpv.getPropertyString("audio-format").isNullOrBlank()) {
      if (attempt < 12) {
        scope.launch {
          delay(250)
          writeEqualizer(gains, attempt + 1)
        }
      }
      return
    }
    runCatching { mpv.prop("af", Equalizer.filterGraph(gains)) }
  }

  fun setVibrance(value: Int) {
    decoderPreferences.vibrance.set(value)
    applyColour()
  }

  fun setSkin(value: Int) {
    decoderPreferences.skin.set(value)
    applyColour()
  }

  /** Re-applies the one video chain from the current vibrance, skin, saturation and upscale mode. */
  fun applyColour() {
    applyColour(
      vibrance = decoderPreferences.vibrance.get(),
      skin = decoderPreferences.skin.get(),
      saturation = decoderPreferences.saturationFilter.get(),
    )
  }

  /**
   * Upscaling is a real shader chain, and mpv only runs one on the GL renderer:
   * vo=gpu with the Android context. gpu-next is a different renderer and
   * ignores glsl-shaders, which is why the first attempt showed nothing on a
   * phone with gpu-next switched on.
   */
  fun applyUpscale(mode: UpscaleMode, sharpen: Boolean = decoderPreferences.sharpenHeavy.get()) = runCatching {
    val shaders = UpscaleShaders.shaderList(mode, sharpen)
    if (shaders.isEmpty()) {
      mpv.setOptionString("glsl-shaders", "")
      mpv.setOptionString("glsl-shader-opts", "")
      mpv.prop("glsl-shaders", "")
      return@runCatching
    }
    // Heavy sharpening alone still has to switch the renderer on, or the shader
    // is never run: the same silent nothing we already had once with FSR.
    mpv.setOptionString("glsl-shader-opts", UpscaleShaders.shaderOpts(sharpen, mode))
    mpv.setOptionString("glsl-shaders", shaders)
    mpv.setOptionString("vo", "gpu")
    mpv.setOptionString("gpu-context", "android")
    // No ewa_lanczossharp here. EASU does the upscaling inside the shader, so
    // the extra scaler only added a second expensive pass over every frame on
    // top of the one that was already running.
    // Re-setting vo is what makes the renderer rebuild with the chain loaded;
    // the property set is what a file that is already playing picks up.
    mpv.setPropertyString("vo", "gpu")
    mpv.prop("glsl-shaders", shaders)
  }

  /**
   * One lavfi chain holds vibrance and the skin correction, applied and
   * replaced together. It carries no sharpening any more: that cost a CPU pass
   * over every frame and FSR sharpens in its own shader.
   */
  fun applyColour(vibrance: Int, skin: Int, saturation: Int) {
    // A file with no video track rejects video filters; never let that escape.
    runCatching {
      mpv.command("vf", "remove", "@colour")
      val graph = ColourFilters.graph(vibrance, skin, saturation)
      if (graph.isNotEmpty()) {
        mpv.command("vf", "add", "@colour:lavfi=[$graph]")
      }
    }
  }

  fun setSharpenHeavy(enabled: Boolean) {
    decoderPreferences.sharpenHeavy.set(enabled)
    applyUpscale(decoderPreferences.upscaleMode.get(), enabled)
  }

  fun setUpscale(mode: UpscaleMode) {
    decoderPreferences.upscaleMode.set(mode)
    applyUpscale(mode)
    applyColour()
    applyUpscale(mode)
  }

  fun setFilter(filter: VideoFilters, value: Int) {
    filter.preference(decoderPreferences).set(value)
    mpv.prop(filter.mpvProperty, value)
    // The skin protection is calibrated against the saturation value, so the
    // colour chain follows it.
    if (filter == VideoFilters.SATURATION) applyColour()
  }

  fun resetFilters() {
    VideoFilters.entries.forEach { mpv.prop(it.mpvProperty, it.preference(decoderPreferences).deleteAndGet()) }
  }

  fun setStatisticsPage(page: Int) {
    if ((page == 0) xor (statisticsPage.value == 0)) mpv.command("script-binding", "stats/display-stats-toggle")
    if (page != 0) mpv.command("script-binding", "stats/display-page-$page")
    advancedPreferences.enabledStatisticsPage.set(page)
  }

  fun setAspect(aspect: VideoAspect, displayRatio: Double) {
    val (ratio, pan) = when (aspect) {
      VideoAspect.Crop -> -1.0 to 1.0
      VideoAspect.Fit -> -1.0 to 0.0
      VideoAspect.Stretch -> displayRatio to 0.0
    }
    mpv.prop("panscan", pan)
    mpv.prop("video-aspect-override", ratio)
    playerPreferences.videoAspect.set(aspect)
  }
}
