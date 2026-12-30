package live.mehiz.mpvkt.preferences

import live.mehiz.mpvkt.ui.player.DebandSettings
import live.mehiz.mpvkt.ui.player.Debanding
import live.mehiz.mpvkt.ui.player.VideoFilters

/**
 * A named snapshot of the video filters and the deband settings.
 *
 * Presets are plain local values: the whole list is stored as one string in the
 * app's preference file (see [FilterPresets.serialize]), which means the
 * settings export carries them along with every other setting.
 */
data class FilterPreset(
  val name: String,
  val brightness: Int = 0,
  val saturation: Int = 0,
  val contrast: Int = 0,
  val gamma: Int = 0,
  val hue: Int = 0,
  val debanding: String = Debanding.None.name,
  val debandIterations: Int = 1,
  val debandThreshold: Int = 48,
  val debandRange: Int = 16,
  val debandGrain: Int = 32,
) {
  fun filterValue(filter: VideoFilters): Int = when (filter) {
    VideoFilters.BRIGHTNESS -> brightness
    VideoFilters.SATURATION -> saturation
    VideoFilters.CONTRAST -> contrast
    VideoFilters.GAMMA -> gamma
    VideoFilters.HUE -> hue
  }

  fun debandingMode(): Debanding =
    Debanding.entries.firstOrNull { it.name == debanding } ?: Debanding.None

  fun debandSettingValue(setting: DebandSettings): Int = when (setting) {
    DebandSettings.Iterations -> debandIterations
    DebandSettings.Threshold -> debandThreshold
    DebandSettings.Range -> debandRange
    DebandSettings.Grain -> debandGrain
  }
}

object FilterPresets {
  const val MAX_PRESETS = 24

  private const val RECORD_SEPARATOR = "\n"
  private const val FIELD_SEPARATOR = "|"
  private const val FIELD_COUNT = 11

  /** Ready-made presets. Not stored: they always exist and cannot be deleted. */
  val builtIn: List<FilterPreset> = listOf(
    FilterPreset(name = "Default"),
    FilterPreset(
      name = "Vivid",
      brightness = 5,
      contrast = 18,
      saturation = 30,
    ),
    FilterPreset(
      name = "Cinema",
      brightness = -4,
      contrast = 12,
      saturation = -8,
    ),
    FilterPreset(
      name = "Bright room",
      brightness = 22,
      contrast = 6,
      saturation = 4,
    ),
    FilterPreset(
      name = "Night",
      brightness = -18,
      contrast = 10,
      saturation = -14,
      gamma = 12,
    ),
    FilterPreset(
      name = "Soft",
      brightness = 8,
      contrast = -12,
      saturation = -6,
      debanding = Debanding.CPU.name,
    ),
  )

  private fun cleanName(raw: String): String =
    raw.replace(FIELD_SEPARATOR, " ")
      .replace(RECORD_SEPARATOR, " ")
      .trim()
      .take(40)

  fun parse(raw: String): List<FilterPreset> {
    if (raw.isBlank()) return emptyList()
    return raw.lineSequence()
      .filter { it.isNotBlank() }
      .mapNotNull { line ->
        val parts = line.split(FIELD_SEPARATOR)
        if (parts.size < FIELD_COUNT) return@mapNotNull null
        val name = cleanName(parts[0])
        if (name.isBlank()) return@mapNotNull null
        FilterPreset(
          name = name,
          brightness = parts[1].toIntOrNull() ?: 0,
          saturation = parts[2].toIntOrNull() ?: 0,
          contrast = parts[3].toIntOrNull() ?: 0,
          gamma = parts[4].toIntOrNull() ?: 0,
          hue = parts[5].toIntOrNull() ?: 0,
          debanding = parts[6].ifBlank { Debanding.None.name },
          debandIterations = parts[7].toIntOrNull() ?: 1,
          debandThreshold = parts[8].toIntOrNull() ?: 48,
          debandRange = parts[9].toIntOrNull() ?: 16,
          debandGrain = parts[10].toIntOrNull() ?: 32,
        )
      }
      .take(MAX_PRESETS)
      .toList()
  }

  fun serialize(presets: List<FilterPreset>): String = presets
    .asSequence()
    .map { preset ->
      listOf(
        cleanName(preset.name),
        preset.brightness.toString(),
        preset.saturation.toString(),
        preset.contrast.toString(),
        preset.gamma.toString(),
        preset.hue.toString(),
        preset.debanding,
        preset.debandIterations.toString(),
        preset.debandThreshold.toString(),
        preset.debandRange.toString(),
        preset.debandGrain.toString(),
      ).joinToString(FIELD_SEPARATOR)
    }
    .filter { it.isNotBlank() }
    .take(MAX_PRESETS)
    .joinToString(RECORD_SEPARATOR)

  /** Captures the live values under [name]. */
  fun fromCurrent(
    name: String,
    filterValue: (VideoFilters) -> Int,
    debanding: Debanding,
    debandValue: (DebandSettings) -> Int,
  ): FilterPreset = FilterPreset(
    name = cleanName(name),
    brightness = filterValue(VideoFilters.BRIGHTNESS),
    saturation = filterValue(VideoFilters.SATURATION),
    contrast = filterValue(VideoFilters.CONTRAST),
    gamma = filterValue(VideoFilters.GAMMA),
    hue = filterValue(VideoFilters.HUE),
    debanding = debanding.name,
    debandIterations = debandValue(DebandSettings.Iterations),
    debandThreshold = debandValue(DebandSettings.Threshold),
    debandRange = debandValue(DebandSettings.Range),
    debandGrain = debandValue(DebandSettings.Grain),
  )

  /** True when the live values are exactly [preset]'s. */
  fun matches(
    preset: FilterPreset,
    filterValue: (VideoFilters) -> Int,
    debanding: Debanding,
    debandValue: (DebandSettings) -> Int,
  ): Boolean =
    VideoFilters.entries.all { preset.filterValue(it) == filterValue(it) } &&
      DebandSettings.entries.all { preset.debandSettingValue(it) == debandValue(it) } &&
      preset.debandingMode() == debanding

  /** Adds [preset], replacing a saved preset with the same name (that is "edit"). */
  fun upsert(existing: List<FilterPreset>, preset: FilterPreset): List<FilterPreset> {
    if (preset.name.isBlank()) return existing
    val others = existing.filterNot { it.name.equals(preset.name, ignoreCase = true) }
    return (others + preset).take(MAX_PRESETS)
  }

  fun remove(existing: List<FilterPreset>, name: String): List<FilterPreset> =
    existing.filterNot { it.name.equals(name, ignoreCase = true) }
}
