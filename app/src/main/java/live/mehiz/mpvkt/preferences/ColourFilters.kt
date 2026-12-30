package live.mehiz.mpvkt.preferences

/**
 * The colour path behind the Vibrance and Skin sliders.
 *
 * Both are ffmpeg filters run inside mpv's video chain rather than mpv
 * properties: `vibrance` lifts dull colours and leaves already-saturated ones
 * alone, and `selectivecolor` pulls cyan into the red and yellow ranges, which
 * is where skin lives. mpv's own saturation is applied after the chain, so
 * taking chroma out of the skin range here leaves faces relatively paler once
 * the saturation boost lands - which is the point: everything gets more vivid,
 * the faces do not.
 *
 * Only filters confirmed present in this build's libavfilter.so are used:
 * vibrance, selectivecolor.
 */
object ColourFilters {
  /** 0..100 vibrance, 0..100 skin protection. */
  fun graph(vibrance: Int, skin: Int): String {
    val parts = mutableListOf<String>()
    if (vibrance > 0) {
      parts += "vibrance=intensity=${dec(vibrance / 100f)}"
    }
    if (skin > 0) {
      // Cyan in the reds is what desaturates skin; the yellows follow a little
      // behind so the transition does not band at the edge of a face.
      val reds = dec(skin / 100f * 0.6f)
      val yellows = dec(skin / 100f * 0.35f)
      parts += "selectivecolor=reds=$reds 0 0 0:yellows=$yellows 0 0 0"
    }
    return parts.joinToString(",")
  }

  private fun dec(value: Float): String = "%.3f".format(value)
}
