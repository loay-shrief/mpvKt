package live.mehiz.mpvkt.preferences

/**
 * The audio equalizer: ten bands, each a gain in dB, and a few ready-made
 * shapes.
 *
 * The gains are stored as one comma-separated string in the app's preference
 * file, so the settings export carries them. They are applied to mpv as a
 * lavfi graph of ffmpeg `equalizer` filters, which this build's libavfilter
 * has (checked in the shipped libavfilter.so).
 */
object Equalizer {
  val frequencies: List<Int> = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)

  const val MIN_GAIN = -12f
  const val MAX_GAIN = 12f

  private val flat = List(frequencies.size) { 0f }

  val presets: Map<String, List<Float>> = linkedMapOf(
    "Flat" to flat,
    "Bass" to listOf(6f, 5f, 4f, 2f, 0f, 0f, 0f, 0f, 0f, 0f),
    "Treble" to listOf(0f, 0f, 0f, 0f, 0f, 0f, 2f, 4f, 5f, 6f),
    "Vocal" to listOf(-2f, -1f, 0f, 2f, 4f, 4f, 2f, 0f, -1f, -2f),
    "Rock" to listOf(4f, 3f, 1f, -1f, -2f, -1f, 1f, 3f, 4f, 4f),
    "Podcast" to listOf(-4f, -3f, -1f, 2f, 4f, 4f, 3f, 1f, 0f, -1f),
  )

  fun parse(raw: String): List<Float> {
    if (raw.isBlank()) return flat
    val values = raw.split(",").mapNotNull { it.trim().toFloatOrNull() }
    if (values.size != frequencies.size) return flat
    return values.map { it.coerceIn(MIN_GAIN, MAX_GAIN) }
  }

  fun serialize(gains: List<Float>): String =
    gains.take(frequencies.size).joinToString(",") { it.toFixed() }

  /** True when every band is at 0 dB, in which case no filter is applied. */
  fun isFlat(gains: List<Float>): Boolean = gains.all { it == 0f }

  /** The mpv `af` value for [gains]; empty when flat. */
  fun filterGraph(gains: List<Float>): String {
    if (isFlat(gains)) return ""
    val bands = frequencies.zip(gains).joinToString(",") { (frequency, gain) ->
      "equalizer=f=$frequency:width_type=o:width=1:g=${gain.toFixed()}"
    }
    return "lavfi=[$bands]"
  }

  private fun Float.toFixed(): String = ((this * 10).toInt() / 10f).toString()
}
