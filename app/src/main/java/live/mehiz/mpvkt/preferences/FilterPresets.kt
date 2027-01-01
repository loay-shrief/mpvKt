package live.mehiz.mpvkt.preferences

import live.mehiz.mpvkt.ui.player.VideoFilters

/**
 * A named snapshot of the video filters.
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
  val vibrance: Int = 0,
  val skin: Int = 0,
) {
  fun filterValue(filter: VideoFilters): Int = when (filter) {
    VideoFilters.BRIGHTNESS -> brightness
    VideoFilters.SATURATION -> saturation
    VideoFilters.CONTRAST -> contrast
    VideoFilters.GAMMA -> gamma
    VideoFilters.HUE -> hue
  }
}

object FilterPresets {
  const val MAX_PRESETS = 24

  private const val RECORD_SEPARATOR = "\n"
  private const val FIELD_SEPARATOR = "|"
  private const val FIELD_COUNT = 6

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
    // Vivid and Bright room in one tap: the brightness lift of Bright room with
    // the contrast and saturation of Vivid. The values are merged, not stacked,
    // and it stays on mpv's own GPU-side properties so it costs nothing per
    // frame.
    FilterPreset(
      name = "Vivid Bright Room",
      brightness = 22,
      contrast = 18,
      saturation = 30,
    ),
    FilterPreset(
      name = "Night",
      brightness = -18,
      contrast = 10,
      saturation = -14,
      gamma = 12,
    ),
    // His own base numbers with the saturation moved in three steps.
    //
    // These three used to carry the vibrance and skin filters, which are lavfi
    // filters and therefore run on the CPU for every frame - the one thing in
    // this app that could stutter a mid-range phone. The other presets only
    // touch mpv's own brightness/contrast/saturation/gamma, which the renderer
    // does on the GPU for free. These three now work the same way: the colour
    // lift comes from mpv's saturation, and the vibrance filter is left off.
    FilterPreset(
      name = "Vibrance 1",
      brightness = -6,
      contrast = 17,
      gamma = 10,
      saturation = 40,
    ),
    FilterPreset(
      name = "Vibrance 2",
      brightness = -6,
      contrast = 17,
      gamma = 10,
      saturation = 60,
    ),
    FilterPreset(
      name = "Vibrance 3",
      brightness = -6,
      contrast = 17,
      gamma = 10,
      saturation = 80,
    ),
    FilterPreset(
      name = "Soft",
      brightness = 8,
      contrast = -12,
      saturation = -6,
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
          vibrance = parts.getOrNull(6)?.toIntOrNull() ?: 0,
          skin = parts.getOrNull(7)?.toIntOrNull() ?: 0,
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
        preset.vibrance.toString(),
        preset.skin.toString(),
      ).joinToString(FIELD_SEPARATOR)
    }
    .filter { it.isNotBlank() }
    .take(MAX_PRESETS)
    .joinToString(RECORD_SEPARATOR)

  /** Captures the live filter values under [name]. */
  fun fromCurrent(
    name: String,
    filterValue: (VideoFilters) -> Int,
    vibrance: Int,
    skin: Int,
  ): FilterPreset = FilterPreset(
    name = cleanName(name),
    brightness = filterValue(VideoFilters.BRIGHTNESS),
    saturation = filterValue(VideoFilters.SATURATION),
    contrast = filterValue(VideoFilters.CONTRAST),
    gamma = filterValue(VideoFilters.GAMMA),
    hue = filterValue(VideoFilters.HUE),
    vibrance = vibrance,
    skin = skin,
  )

  /** True when the live filter values are exactly [preset]'s. */
  fun matches(
    preset: FilterPreset,
    filterValue: (VideoFilters) -> Int,
    vibrance: Int,
    skin: Int,
  ): Boolean =
    VideoFilters.entries.all { preset.filterValue(it) == filterValue(it) } &&
      preset.vibrance == vibrance &&
      preset.skin == skin

  /** Adds [preset], replacing a saved preset with the same name (that is "edit"). */
  fun upsert(existing: List<FilterPreset>, preset: FilterPreset): List<FilterPreset> {
    if (preset.name.isBlank()) return existing
    val others = existing.filterNot { it.name.equals(preset.name, ignoreCase = true) }
    return (others + preset).take(MAX_PRESETS)
  }

  fun remove(existing: List<FilterPreset>, name: String): List<FilterPreset> =
    existing.filterNot { it.name.equals(name, ignoreCase = true) }
}
