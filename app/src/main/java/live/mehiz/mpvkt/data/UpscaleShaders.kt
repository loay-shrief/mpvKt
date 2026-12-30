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

  /** Copies the bundled shaders out of assets once; safe to call repeatedly. */
  fun init(context: Context) {
    val dir = File(context.filesDir, ASSET_DIR)
    if (!dir.exists() && !dir.mkdirs()) return
    sets.values.flatten().distinct().forEach { name ->
      val target = File(dir, name)
      if (target.exists() && target.length() > 0L) return@forEach
      runCatching {
        context.assets.open("$ASSET_DIR/$name").use { input ->
          target.outputStream().use { output -> input.copyTo(output) }
        }
      }
    }
    installedDir = dir
  }

  /** The glsl-shaders value for [mode]; empty when upscaling is off. */
  fun shaderList(mode: UpscaleMode): String {
    val dir = installedDir ?: return ""
    return sets[mode].orEmpty()
      .map { File(dir, it).absolutePath }
      .filter { File(it).exists() }
      .joinToString(",")
  }
}
