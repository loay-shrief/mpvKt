package live.mehiz.mpvkt.data

import android.content.Context
import live.mehiz.mpvkt.ui.player.UpscaleMode
import java.io.File

/**
 * The upscaling shaders that ship inside the APK.
 *
 * There is no internet permission, so the shaders cannot be downloaded: they
 * live in assets/upscalers and are copied to app storage once, then handed to
 * mpv through its glsl-shaders option. Order matters for Anime4K, so each mode
 * is a fixed list.
 */
object UpscaleShaders {
  private const val ASSET_DIR = "upscalers"

  private val sets: Map<UpscaleMode, List<String>> = mapOf(
    UpscaleMode.Off to emptyList(),
    UpscaleMode.Fsr to listOf(
      "FSR.glsl",
    ),
    UpscaleMode.Anime4K to listOf(
      "Anime4K_Clamp_Highlights.glsl",
      "Anime4K_Restore_CNN_M.glsl",
      "Anime4K_Upscale_CNN_x2_M.glsl",
      "Anime4K_AutoDownscalePre_x2.glsl",
    ),
  )

  private var installedDir: File? = null
  private var appContext: Context? = null

  /** Copies the bundled shaders out of assets once; safe to call repeatedly. */
  fun init(context: Context) {
    appContext = context.applicationContext
    installedDir = install(context.applicationContext)
  }

  private fun install(context: Context): File? {
    val dir = File(context.filesDir, ASSET_DIR)
    if (!dir.exists() && !dir.mkdirs()) return null
    sets.values.flatten().distinct().forEach { name ->
      val target = File(dir, name)
      if (target.exists() && target.length() > 0L) return@forEach
      runCatching {
        context.assets.open("$ASSET_DIR/$name").use { input ->
          target.outputStream().use { output -> input.copyTo(output) }
        }
      }
    }
    return dir
  }

  /**
   * The glsl-shaders value for [mode]; empty when upscaling is off.
   *
   * If a file is missing at this point - a failed copy at startup, say - it is
   * copied again here rather than handing mpv an empty or partial list.
   */
  fun shaderList(mode: UpscaleMode, sharpen: Boolean = false): String {
    // Sharpening rides on the same bundled FSR shader: RCAS is the sharpening
    // stage of FSR, and its strength is a parameter, so heavy sharpening costs
    // one GPU pass and no CPU work. With Anime4K the FSR shader is not added on
    // top, because two upscalers would fight each other.
    val effectiveMode = if (sharpen && mode == UpscaleMode.Off) UpscaleMode.Fsr else mode
    return listFor(effectiveMode)
  }

  /** The glsl-shader-opts that turn RCAS into heavy sharpening, or "" for none. */
  fun shaderOpts(sharpen: Boolean, mode: UpscaleMode): String =
    if (sharpen && mode != UpscaleMode.Anime4K) {
      // Sharpness 0.0 is RCAS at its sharpest (2.0 is the softest). LUMA mode
      // is the fast path for video and keeps the cost down on a phone.
      "Sharpness=0.0,rcasEnable=1,UpscaleMode=1"
    } else {
      ""
    }

  private fun listFor(mode: UpscaleMode): String {
    val names = sets[mode].orEmpty()
    if (names.isEmpty()) return ""
    var dir = installedDir
    if (dir == null || names.any { !File(dir, it).exists() }) {
      dir = appContext?.let { install(it) } ?: dir
      if (dir != null) installedDir = dir
    }
    val resolvedDir = dir ?: return ""
    val paths = names.map { File(resolvedDir, it) }.filter { it.exists() }.map { it.absolutePath }
    return if (paths.size == names.size) paths.joinToString(",") else ""
  }

  /** True when every shader of [mode] is on disk. */
  fun isInstalled(mode: UpscaleMode): Boolean {
    val names = sets[mode].orEmpty()
    val dir = installedDir ?: return names.isEmpty()
    return names.all { File(dir, it).exists() }
  }
}
