package live.mehiz.mpvkt.preferences

/**
 * The colour path behind the Vibrance and Skin sliders.
 *
 * Vibrance and selectivecolor are ffmpeg filters run inside mpv's video chain;
 * mpv's own saturation is applied after the chain. That order is what makes the
 * skin protection possible: taking red out of the skin range here happens
 * before the saturation boost lands, so the boost lifts everything else while
 * the face comes back to where it started.
 *
 * The amounts are measured, not guessed: on a skin patch (RGB 224,172,140)
 * with the boost applied, `reds` cyan of 0.95 x (saturation/100) and
 * colorbalance highlights-blue of 0.33 x (saturation/100) put the face back on
 * its original chroma (target U,V 106,153; measured 105,158 at saturation 60),
 * while a red and a green patch both gained chroma. The Skin slider scales that
 * correction from none at 0 to the full measured amount at 100.
 *
 * Only filters confirmed present in this build's libavfilter.so are used:
 * vibrance, selectivecolor, colorbalance.
 */
object ColourFilters {
  fun graph(vibrance: Int, skin: Int, saturation: Int): String {
    val parts = mutableListOf<String>()
    if (vibrance > 0) {
      parts += "vibrance=intensity=${dec(vibrance / 100f)}"
    }
    if (skin > 0) {
      val strength = skin / 100f
      if (saturation > 0) {
        // Undo the face's share of the saturation boost, on the same scale the
        // measurement used.
        val boost = saturation / 100f
        parts += "selectivecolor=reds=${dec(0.95f * boost * strength)} 0 0 0"
        parts += "colorbalance=bh=${dec(0.33f * boost * strength)}"
      } else {
        // No saturation boost to undo: just take a little red out of the skin.
        parts += "selectivecolor=reds=${dec(0.35f * strength)} 0 0 0"
      }
    }
    // No sharpening stage lives here any more. It used to ride in this chain
    // whenever Upscale was on, which put a 5x5 luma unsharp on the CPU for
    // every frame of every video - the one thing in this build that could
    // stutter a mid-range phone on its own. Real FSR sharpens in its own
    // shader, and nothing else needs a CPU pass here.
    return parts.joinToString(",")
  }

  private fun dec(value: Float): String = "%.3f".format(value)
}
