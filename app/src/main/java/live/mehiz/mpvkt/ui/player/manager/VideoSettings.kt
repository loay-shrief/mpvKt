package live.mehiz.mpvkt.ui.player.manager

import `is`.xyz.mpv.MPV
import `is`.xyz.mpv.prop
import `is`.xyz.mpv.propFlow
import kotlinx.coroutines.CoroutineScope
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
  scope: CoroutineScope,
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
  val vibrance: StateFlow<Int> = decoderPreferences.vibrance.stateIn(scope)
  val skin: StateFlow<Int> = decoderPreferences.skin.stateIn(scope)
  // Audio-only files report no video format; the speed sheet keeps a separate
  // speed for those.
  val isAudio: StateFlow<Boolean> = mpv.propFlow<String>("video-format", "")
    .mapState(scope, { true }) { it.isBlank() }

  fun setDecoder(decoder: Decoder) {
    mpv.prop("hwdec", decoder.value)
  }

  fun cycleDecoder() {
    setDecoder(
      when (decoder.value) {
        Decoder.HWPlus -> Decoder.HW
        Decoder.HW -> Decoder.SW
        Decoder.SW -> Decoder.HWPlus
        Decoder.AutoCopy, Decoder.Auto -> Decoder.SW
      },
    )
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

  fun setEqualizer(gains: List<Float>) {
    decoderPreferences.equalizerGains.set(Equalizer.serialize(gains))
    mpv.prop("af", Equalizer.filterGraph(gains))
  }

  fun setVibrance(value: Int) {
    decoderPreferences.vibrance.set(value)
    applyColour()
  }

  fun setSkin(value: Int) {
    decoderPreferences.skin.set(value)
    applyColour()
  }

  /** Re-applies the colour chain from the current vibrance, skin and saturation. */
  fun applyColour() {
    applyColour(
      vibrance = decoderPreferences.vibrance.get(),
      skin = decoderPreferences.skin.get(),
      saturation = decoderPreferences.saturationFilter.get(),
    )
  }

  /**
   * Vibrance and skin protection are one lavfi chain, not properties, so they
   * are applied and replaced together.
   */
  fun applyColour(vibrance: Int, skin: Int, saturation: Int) {
    mpv.command("vf", "remove", "@colour")
    val graph = ColourFilters.graph(vibrance, skin, saturation)
    if (graph.isNotEmpty()) {
      mpv.command("vf", "add", "@colour:lavfi=[$graph]")
    }
  }

  fun setUpscale(mode: UpscaleMode) {
    decoderPreferences.upscaleMode.set(mode)
    applyUpscale(mode)
  }

  /**
   * Upscaling is applied two ways on purpose. The scaler options are mpv's own
   * and always take effect; the shader chain is set on top of them, so a mode
   * that is selected always sharpens the picture even on a renderer that
   * ignores custom shaders.
   */
  private fun applyUpscale(mode: UpscaleMode) {
    val shaders = UpscaleShaders.shaderList(mode)
    val sharp = mode != UpscaleMode.Off
    // The scaler only shows when the video is actually being scaled up, which
    // at his resolutions it often is not, so every mode also runs a sharpening
    // stage that is visible at any size. That is what makes the switch
    // demonstrably do something.
    mpv.command("vf", "remove", "@upscale")
    if (sharp) {
      val amount = if (mode == UpscaleMode.Anime4K) "1.6" else "1.0"
      mpv.command(
        "vf",
        "add",
        "@upscale:lavfi=[unsharp=luma_msize_x=5:luma_msize_y=5:luma_amount=$amount]",
      )
    }
    mpv.setOptionString("glsl-shaders", shaders)
    mpv.prop("glsl-shaders", shaders)
    mpv.setPropertyString("scale", if (sharp) "ewa_lanczossharp" else "lanczos")
    mpv.setPropertyString("scale-antiring", if (sharp) "0.8" else "0")
    mpv.setPropertyString("dscale", if (sharp) "ewa_lanczos" else "mitchell")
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
