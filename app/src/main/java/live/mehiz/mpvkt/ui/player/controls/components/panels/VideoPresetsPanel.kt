package live.mehiz.mpvkt.ui.player.controls.components.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import live.mehiz.mpvkt.App
import live.mehiz.mpvkt.R
import live.mehiz.mpvkt.preferences.FilterPreset
import live.mehiz.mpvkt.preferences.FilterPresets
import live.mehiz.mpvkt.preferences.preference.collectAsState
import live.mehiz.mpvkt.presentation.components.ExpandableCard
import live.mehiz.mpvkt.ui.player.VideoFilters
import live.mehiz.mpvkt.ui.player.controls.CARDS_MAX_WIDTH
import live.mehiz.mpvkt.ui.player.controls.components.panels.components.MultiCardPanel
import live.mehiz.mpvkt.ui.player.controls.panelCardsColors
import live.mehiz.mpvkt.ui.theme.spacing
import me.zhanghai.compose.preference.ProvidePreferenceLocals

/**
 * Video filter presets: the ready-made set, the user's own saved presets, and
 * the actions to apply, save and delete them.
 *
 * Reached from the "Presets" button in the player's More sheet, next to Filters.
 */
@Composable
fun VideoPresetsPanel(
  filterValue: (VideoFilters) -> Int,
  onFilterValueChange: (VideoFilters, Int) -> Unit,
  vibrance: Int,
  onVibranceChange: (Int) -> Unit,
  skin: Int,
  onSkinChange: (Int) -> Unit,
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
) {
  MultiCardPanel(
    onDismissRequest = onDismissRequest,
    titleRes = R.string.player_sheets_presets_title,
    cardCount = 1,
    modifier = modifier,
  ) { _, cardModifier ->
    PresetsCard(
      filterValue = filterValue,
      onFilterValueChange = onFilterValueChange,
      vibrance = vibrance,
      onVibranceChange = onVibranceChange,
      skin = skin,
      onSkinChange = onSkinChange,
      modifier = cardModifier,
    )
  }
}

@Composable
private fun PresetsCard(
  filterValue: (VideoFilters) -> Int,
  onFilterValueChange: (VideoFilters, Int) -> Unit,
  vibrance: Int,
  onVibranceChange: (Int) -> Unit,
  skin: Int,
  onSkinChange: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val decoderPreferences = App.graph.decoderPreferences
  val storedPresets by decoderPreferences.filterPresets.collectAsState()
  val customPresets = remember(storedPresets) { FilterPresets.parse(storedPresets) }
  var showSaveDialog by remember { mutableStateOf(false) }
  var presetToDelete by remember { mutableStateOf<FilterPreset?>(null) }

  fun apply(preset: FilterPreset) {
    VideoFilters.entries.forEach { filter ->
      onFilterValueChange(filter, preset.filterValue(filter))
    }
    onVibranceChange(preset.vibrance)
    onSkinChange(preset.skin)
  }

  ExpandableCard(
    isExpanded = true,
    onExpand = {},
    title = {
      Row(
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
      ) {
        Icon(Icons.Default.Tune, null)
        Text(stringResource(R.string.player_sheets_presets_title))
      }
    },
    colors = panelCardsColors(),
    modifier = modifier.widthIn(max = CARDS_MAX_WIDTH),
  ) {
    ProvidePreferenceLocals {
      Column {
        LazyRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          contentPadding = PaddingValues(horizontal = 2.dp),
        ) {
          items(FilterPresets.builtIn, key = { "builtin_${it.name}" }) { preset ->
            PresetChip(
              name = preset.name,
              selected = FilterPresets.matches(preset, filterValue, vibrance, skin),
              onClick = { apply(preset) },
            )
          }
          items(customPresets, key = { "custom_${it.name}" }) { preset ->
            PresetChip(
              name = preset.name,
              selected = FilterPresets.matches(preset, filterValue, vibrance, skin),
              onClick = { apply(preset) },
              onDelete = { presetToDelete = preset },
            )
          }
        }
        Spacer(Modifier.height(4.dp))
        TextButton(onClick = { showSaveDialog = true }) {
          Text(text = stringResource(id = R.string.player_sheets_presets_save))
        }
      }
    }
  }

  if (showSaveDialog) {
    var presetName by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showSaveDialog = false },
      title = { Text(stringResource(R.string.player_sheets_presets_save)) },
      text = {
        OutlinedTextField(
          value = presetName,
          onValueChange = { presetName = it.take(40) },
          singleLine = true,
          label = { Text(stringResource(R.string.player_sheets_presets_name)) },
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        TextButton(
          enabled = presetName.isNotBlank(),
          onClick = {
            val preset = FilterPresets.fromCurrent(presetName, filterValue, vibrance, skin)
            if (preset.name.isNotBlank()) {
              decoderPreferences.filterPresets.set(
                FilterPresets.serialize(FilterPresets.upsert(customPresets, preset)),
              )
            }
            showSaveDialog = false
          },
        ) {
          Text(stringResource(R.string.generic_confirm))
        }
      },
      dismissButton = {
        TextButton(onClick = { showSaveDialog = false }) {
          Text(stringResource(R.string.generic_cancel))
        }
      },
    )
  }

  presetToDelete?.let { target ->
    AlertDialog(
      onDismissRequest = { presetToDelete = null },
      title = { Text(stringResource(R.string.player_sheets_presets_delete)) },
      text = { Text(stringResource(R.string.player_sheets_presets_delete_confirm, target.name)) },
      confirmButton = {
        TextButton(
          onClick = {
            decoderPreferences.filterPresets.set(
              FilterPresets.serialize(FilterPresets.remove(customPresets, target.name)),
            )
            presetToDelete = null
          },
        ) {
          Text(stringResource(R.string.generic_ok))
        }
      },
      dismissButton = {
        TextButton(onClick = { presetToDelete = null }) {
          Text(stringResource(R.string.generic_cancel))
        }
      },
    )
  }
}

@Composable
private fun PresetChip(
  name: String,
  selected: Boolean,
  onClick: () -> Unit,
  onDelete: (() -> Unit)? = null,
) {
  val colors = panelCardsColors()
  val background = if (selected) {
    MaterialTheme.colorScheme.primary
  } else {
    colors.containerColor
  }
  val content = if (selected) {
    MaterialTheme.colorScheme.onPrimary
  } else {
    MaterialTheme.colorScheme.onSurface
  }
  Row(
    modifier = Modifier
      .clip(RoundedCornerShape(12.dp))
      .background(background)
      .clickable(onClick = onClick)
      .padding(
        start = 12.dp,
        end = if (onDelete == null) 12.dp else 6.dp,
        top = 8.dp,
        bottom = 8.dp,
      ),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Text(
      text = name,
      color = content,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
    )
    if (onDelete != null) {
      Icon(
        imageVector = Icons.Default.Close,
        contentDescription = stringResource(R.string.player_sheets_presets_delete),
        tint = content,
        modifier = Modifier
          .size(16.dp)
          .clickable(onClick = onDelete),
      )
    }
  }
}
