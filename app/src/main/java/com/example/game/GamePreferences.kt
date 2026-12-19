package com.example.game

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.gameDataStore: DataStore<Preferences> by preferencesDataStore(name = "neon_rider_prefs")

data class PersistedGameData(
  val bestScore: Int = 0,
  val totalGems: Int = 20,
  val selectedBikeId: String = "pulse",
  val unlockedBikeIds: Set<String> = setOf("pulse"),
  val selectedThemeId: String = "cyan_pulse",
  val unlockedThemeIds: Set<String> = setOf("cyan_pulse"),
  val completedLevels: Set<Int> = emptySet(),
  val soundEnabled: Boolean = true,
  val hapticsEnabled: Boolean = true,
  val showControls: Boolean = false,
)

class GamePreferences(private val context: Context) {

  private object Keys {
    val BEST_SCORE = intPreferencesKey("best_score")
    val TOTAL_GEMS = intPreferencesKey("total_gems")
    val SELECTED_BIKE = stringPreferencesKey("selected_bike")
    val UNLOCKED_BIKES = stringSetPreferencesKey("unlocked_bikes")
    val SELECTED_THEME = stringPreferencesKey("selected_theme")
    val UNLOCKED_THEMES = stringSetPreferencesKey("unlocked_themes")
    val COMPLETED_LEVELS = stringSetPreferencesKey("completed_levels")
    val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
    val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
    val SHOW_CONTROLS = booleanPreferencesKey("show_controls")
  }

  val data: Flow<PersistedGameData> = context.gameDataStore.data.map { p ->
    PersistedGameData(
      bestScore = p[Keys.BEST_SCORE] ?: 0,
      totalGems = p[Keys.TOTAL_GEMS] ?: 20,
      selectedBikeId = p[Keys.SELECTED_BIKE] ?: "pulse",
      unlockedBikeIds = (p[Keys.UNLOCKED_BIKES] ?: emptySet()) + "pulse",
      selectedThemeId = p[Keys.SELECTED_THEME] ?: "cyan_pulse",
      unlockedThemeIds = (p[Keys.UNLOCKED_THEMES] ?: emptySet()) + "cyan_pulse",
      completedLevels = (p[Keys.COMPLETED_LEVELS] ?: emptySet()).mapNotNull { it.toIntOrNull() }.toSet(),
      soundEnabled = p[Keys.SOUND_ENABLED] ?: true,
      hapticsEnabled = p[Keys.HAPTICS_ENABLED] ?: true,
      showControls = p[Keys.SHOW_CONTROLS] ?: false,
    )
  }

  suspend fun saveBestScore(score: Int) {
    context.gameDataStore.edit { p ->
      val current = p[Keys.BEST_SCORE] ?: 0
      if (score > current) p[Keys.BEST_SCORE] = score
    }
  }

  suspend fun addGems(amount: Int) {
    if (amount <= 0) return
    context.gameDataStore.edit { p ->
      p[Keys.TOTAL_GEMS] = (p[Keys.TOTAL_GEMS] ?: 20) + amount
    }
  }

  suspend fun spendGemsAndUnlockBike(bikeId: String, cost: Int): Boolean {
    var success = false
    context.gameDataStore.edit { p ->
      val current = p[Keys.TOTAL_GEMS] ?: 20
      val unlocked = (p[Keys.UNLOCKED_BIKES] ?: emptySet()) + "pulse"
      if (bikeId in unlocked) {
        p[Keys.SELECTED_BIKE] = bikeId
        success = true
      } else if (current >= cost) {
        p[Keys.TOTAL_GEMS] = current - cost
        p[Keys.UNLOCKED_BIKES] = unlocked + bikeId
        p[Keys.SELECTED_BIKE] = bikeId
        success = true
      }
    }
    return success
  }

  suspend fun selectBike(bikeId: String) {
    context.gameDataStore.edit { p -> p[Keys.SELECTED_BIKE] = bikeId }
  }

  suspend fun spendGemsAndUnlockTheme(themeId: String, cost: Int): Boolean {
    var success = false
    context.gameDataStore.edit { p ->
      val current = p[Keys.TOTAL_GEMS] ?: 20
      val unlocked = (p[Keys.UNLOCKED_THEMES] ?: emptySet()) + "cyan_pulse"
      if (themeId in unlocked) {
        p[Keys.SELECTED_THEME] = themeId
        success = true
      } else if (current >= cost) {
        p[Keys.TOTAL_GEMS] = current - cost
        p[Keys.UNLOCKED_THEMES] = unlocked + themeId
        p[Keys.SELECTED_THEME] = themeId
        success = true
      }
    }
    return success
  }

  suspend fun selectTheme(themeId: String) {
    context.gameDataStore.edit { p -> p[Keys.SELECTED_THEME] = themeId }
  }

  suspend fun markLevelCompleted(levelNumber: Int) {
    context.gameDataStore.edit { p ->
      val set = p[Keys.COMPLETED_LEVELS] ?: emptySet()
      p[Keys.COMPLETED_LEVELS] = set + levelNumber.toString()
    }
  }

  suspend fun setSoundEnabled(enabled: Boolean) {
    context.gameDataStore.edit { p -> p[Keys.SOUND_ENABLED] = enabled }
  }

  suspend fun setHapticsEnabled(enabled: Boolean) {
    context.gameDataStore.edit { p -> p[Keys.HAPTICS_ENABLED] = enabled }
  }

  suspend fun setShowControls(show: Boolean) {
    context.gameDataStore.edit { p -> p[Keys.SHOW_CONTROLS] = show }
  }
}
