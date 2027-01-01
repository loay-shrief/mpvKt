package live.mehiz.mpvkt.ui.player.controls.components.panels

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import live.mehiz.mpvkt.App
import live.mehiz.mpvkt.R
import live.mehiz.mpvkt.preferences.Equalizer
import live.mehiz.mpvkt.preferences.preference.collectAsState
import live.mehiz.mpvkt.presentation.components.ExpandableCard
import live.mehiz.mpvkt.ui.player.controls.CARDS_MAX_WIDTH
import live.mehiz.mpvkt.ui.player.controls.components.panels.components.MultiCardPanel
import live.mehiz.mpvkt.ui.player.controls.panelCardsColors
import live.mehiz.mpvkt.ui.theme.spacing
import me.zhanghai.compose.preference.ProvidePreferenceLocals
import me.zhanghai.compose.preference.SwitchPreference
import kotlin.math.roundToInt

/**
 * The equalizer: ten band sliders and the ready-made shapes.
 *
 * Reached from the "Equalizer" button in the player's More sheet. The gains are
 * applied to mpv as a lavfi equalizer chain, so they work for video and music
 * alike.
 */
@Composable
fun EqualizerPanel(
  onGainsChange: (List<Float>) -> Unit,
  onEnabledChange: (Boolean) -> Unit,
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val decoderPreferences = App.graph.decoderPreferences
  val enabled by decoderPreferences.equalizerEnabled.collectAsState()
  val storedGains by decoderPreferences.equalizerGains.collectAsState()
  val gains = remember(storedGains) { Equalizer.parse(storedGains) }

  MultiCardPanel(
    onDismissRequest = onDismissRequest,
    titleRes = R.string.player_sheets_equalizer_title,
    cardCount = 1,
    modifier = modifier,
  ) { _, cardModifier ->
    ExpandableCard(
      isExpanded = true,
      onExpand = {},
      title = { Text(stringResource(R.string.player_sheets_equalizer_title)) },
      colors = panelCardsColors(),
      modifier = cardModifier.widthIn(max = CARDS_MAX_WIDTH),
    ) {
      ProvidePreferenceLocals {
        // The equalizer is off until we know why attaching it crashed the
        // player. The switch is here so it can be turned on deliberately, and
        // the More sheet shows whether the chain actually attached.
        SwitchPreference(
          value = enabled,
          onValueChange = onEnabledChange,
          title = { Text("Enable equalizer") },
          summary = { Text("Off by default: applying it has crashed the player twice.") },
        )
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        ) {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall)) {
            items(Equalizer.presets.keys.toList()) { name ->
              val values = Equalizer.presets.getValue(name)
              FilterChip(
                selected = gains == values,
                onClick = { onGainsChange(values) },
                label = { Text(name) },
              )
            }
          }
          Equalizer.frequencies.forEachIndexed { index, frequency ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = bandLabel(frequency),
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.End,
                modifier = Modifier.width(44.dp),
              )
              Slider(
                value = gains.getOrElse(index) { 0f },
                onValueChange = { value ->
                  val updated = gains.toMutableList()
                  updated[index] = value
                  onGainsChange(updated)
                },
                valueRange = Equalizer.MIN_GAIN..Equalizer.MAX_GAIN,
                modifier = Modifier
                  .weight(1f)
                  .padding(horizontal = MaterialTheme.spacing.smaller),
              )
              Text(
                text = "${gains.getOrElse(index) { 0f }.roundToInt()} dB",
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.End,
                modifier = Modifier.width(48.dp),
              )
            }
          }
          Text(
            text = stringResource(R.string.player_sheets_equalizer_summary),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(vertical = MaterialTheme.spacing.smaller),
          )
        }
      }
    }
  }
}

private fun bandLabel(frequency: Int): String =
  if (frequency >= 1000) "${frequency / 1000}k" else frequency.toString()
