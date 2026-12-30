package live.mehiz.mpvkt.ui.player.controls.components.panels

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import live.mehiz.mpvkt.R
import live.mehiz.mpvkt.ui.player.VideoFilters
import live.mehiz.mpvkt.ui.player.controls.components.panels.components.MultiCardPanel

@Composable
fun VideoSettingsPanel(
  onDismissRequest: () -> Unit,
  onVideoFilterChange: (VideoFilters, Int) -> Unit,
  // Filter settings
  isGpuNextEnabled: Boolean,
  filterValue: (VideoFilters) -> Int,
  vibrance: Int,
  onVibranceChange: (Int) -> Unit,
  skin: Int,
  onSkinChange: (Int) -> Unit,
  onFilterReset: () -> Unit,
  modifier: Modifier = Modifier,
) {
  MultiCardPanel(
    onDismissRequest = onDismissRequest,
    titleRes = R.string.player_sheets_video_settings_title,
    cardCount = 1,
    modifier = modifier,
  ) { index, cardModifier ->
    when (index) {
      0 -> VideoSettingsFiltersCard(
        isGpuNextEnabled = isGpuNextEnabled,
        filterValue = filterValue,
        onFilterValueChange = onVideoFilterChange,
        vibrance = vibrance,
        onVibranceChange = onVibranceChange,
        skin = skin,
        onSkinChange = onSkinChange,
        onReset = onFilterReset,
        modifier = cardModifier,
      )

      else -> {}
    }
  }
}
