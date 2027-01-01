package live.mehiz.mpvkt.ui.player.controls.components.panels

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import live.mehiz.mpvkt.R
import live.mehiz.mpvkt.presentation.components.ExpandableCard
import live.mehiz.mpvkt.ui.player.UpscaleMode
import live.mehiz.mpvkt.ui.player.controls.CARDS_MAX_WIDTH
import live.mehiz.mpvkt.ui.player.controls.components.panels.components.MultiCardPanel
import live.mehiz.mpvkt.ui.player.controls.panelCardsColors
import live.mehiz.mpvkt.ui.theme.spacing
import me.zhanghai.compose.preference.ProvidePreferenceLocals
import me.zhanghai.compose.preference.SwitchPreference

/**
 * The upscale row: off, or one of the shader sets bundled in the APK.
 *
 * Reached from the "Upscale" button in the player's More sheet, next to Filters
 * and Presets.
 */
@Composable
fun UpscalePanel(
  mode: UpscaleMode,
  onModeChange: (UpscaleMode) -> Unit,
  sharpenHeavy: Boolean,
  onSharpenHeavyChange: (Boolean) -> Unit,
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
) {
  MultiCardPanel(
    onDismissRequest = onDismissRequest,
    titleRes = R.string.player_sheets_upscale_title,
    cardCount = 1,
    modifier = modifier,
  ) { _, cardModifier ->
    ExpandableCard(
      isExpanded = true,
      onExpand = {},
      title = { Text(stringResource(R.string.player_sheets_upscale_title)) },
      colors = panelCardsColors(),
      modifier = cardModifier.widthIn(max = CARDS_MAX_WIDTH),
    ) {
      ProvidePreferenceLocals {
        Column {
          Text(
            text = stringResource(R.string.player_sheets_upscale_summary),
            style = MaterialTheme.typography.bodyMedium,
          )
          // Its own switch, independent of the mode above, so it can be turned
          // on with any preset or with none. It runs inside the bundled FSR
          // shader (RCAS at its sharpest), so it costs a GPU pass and no CPU
          // work, and it switches the GL renderer on by itself when the
          // upscaler is off.
          SwitchPreference(
            value = sharpenHeavy,
            onValueChange = onSharpenHeavyChange,
            title = { Text(stringResource(R.string.player_sheets_sharpen_title)) },
            summary = { Text(stringResource(R.string.player_sheets_sharpen_summary)) },
          )
          LazyRow(
            modifier = Modifier
              .fillMaxWidth()
              .height(56.dp),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
            contentPadding = PaddingValues(vertical = 8.dp),
          ) {
            items(UpscaleMode.entries) { entry ->
              FilterChip(
                selected = mode == entry,
                onClick = { onModeChange(entry) },
                label = { Text(stringResource(entry.titleRes)) },
              )
            }
          }
        }
      }
    }
  }
}
