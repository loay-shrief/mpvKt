package live.mehiz.mpvkt

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideIn
import androidx.compose.animation.slideOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import dev.zacsweers.metrox.viewmodel.LocalMetroViewModelFactory
import live.mehiz.mpvkt.App
import live.mehiz.mpvkt.preferences.preference.collectAsState
import live.mehiz.mpvkt.R
import live.mehiz.mpvkt.presentation.Screen
import live.mehiz.mpvkt.ui.home.HomeScreen
import live.mehiz.mpvkt.ui.music.MusicScreen
import live.mehiz.mpvkt.ui.theme.DarkMode
import live.mehiz.mpvkt.ui.theme.MpvKtTheme
import live.mehiz.mpvkt.ui.utils.LocalBackStack

class MainActivity : ComponentActivity() {
  private val appearancePreferences = App.graph.appearancePreferences

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    setContent {
      val dark by appearancePreferences.darkMode.collectAsState()
      val isSystemInDarkTheme = isSystemInDarkTheme()
      enableEdgeToEdge(
        SystemBarStyle.auto(
          lightScrim = Color.White.toArgb(),
          darkScrim = Color.White.toArgb(),
        ) { true },
      )
      MpvKtTheme { Surface { Navigator() } }
    }
  }

  @Composable
  fun Navigator() {
    val backstack = rememberNavBackStack(HomeScreen)
    val current = backstack.lastOrNull()
    // The bar belongs to the two root screens only; anything pushed on top of
    // them (settings, the file picker) takes the whole screen, and the player is
    // a separate activity so it never shows it.
    val showBottomBar = current == HomeScreen || current == MusicScreen

    fun switchTo(target: Screen) {
      if (backstack.lastOrNull() == target) return
      while (backstack.size > 1) backstack.removeLastOrNull()
      if (backstack.lastOrNull() != target) backstack.add(target)
    }

    CompositionLocalProvider(
      LocalBackStack provides backstack,
      LocalMetroViewModelFactory provides App.graph.metroViewModelFactory,
    ) {
      Scaffold(
        bottomBar = {
          if (showBottomBar) {
            NavigationBar {
              NavigationBarItem(
                selected = current == HomeScreen,
                onClick = { switchTo(HomeScreen) },
                icon = { Icon(Icons.Default.Movie, contentDescription = null) },
                label = { Text(stringResource(R.string.nav_video)) },
              )
              NavigationBarItem(
                selected = current == MusicScreen,
                onClick = { switchTo(MusicScreen) },
                icon = { Icon(Icons.Default.LibraryMusic, contentDescription = null) },
                label = { Text(stringResource(R.string.nav_music)) },
              )
            }
          }
        },
      ) { innerPadding ->
      NavDisplay(
        modifier = Modifier.padding(innerPadding),
        backStack = backstack,
        onBack = { backstack.removeLastOrNull() },
        entryProvider = { route -> NavEntry(route) { (it as Screen).Content() } },
        popTransitionSpec = {
          fadeIn(animationSpec = tween(220)) +
            slideIn(animationSpec = tween(220)) { IntOffset(-it.width / 2, 0) } togetherWith
            fadeOut(animationSpec = tween(220)) +
            slideOut(animationSpec = tween(220)) { IntOffset(it.width / 2, 0) }
        },
        transitionSpec = {
          fadeIn(animationSpec = tween(220)) +
            slideIn(animationSpec = tween(220)) { IntOffset(it.width / 2, 0) } togetherWith
            fadeOut(animationSpec = tween(220)) +
            slideOut(animationSpec = tween(220)) { IntOffset(-it.width / 2, 0) }
        },
        predictivePopTransitionSpec = {
          (
            fadeIn(animationSpec = tween(220)) +
              scaleIn(
                animationSpec = tween(220, delayMillis = 30),
                initialScale = .9f,
                TransformOrigin(-1f, .5f),
              )
            ).togetherWith(
            fadeOut(animationSpec = tween(220)) +
              scaleOut(animationSpec = tween(220, delayMillis = 30), targetScale = .9f, TransformOrigin(-1f, .5f)),
          )
        },
      )
      }
    }
  }
}
