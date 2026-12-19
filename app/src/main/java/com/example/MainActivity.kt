package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.GameViewModel
import com.example.ui.screens.NeonGameScreen
import com.example.ui.theme.NeonRiderTheme
import com.example.ui.theme.neonThemeById

class MainActivity : ComponentActivity() {
  private val viewModel: GameViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
    )
    setContent {
      val hud by viewModel.hudState.collectAsStateWithLifecycle()
      val palette = neonThemeById(hud.selectedThemeId)
      NeonRiderTheme(palette = palette) {
        NeonGameScreen(viewModel = viewModel)
      }
    }
  }
}
