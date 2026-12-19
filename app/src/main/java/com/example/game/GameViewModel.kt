package com.example.game

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ui.theme.neonThemeById
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class GameViewModel(application: Application) : AndroidViewModel(application), PhysicsEvents {

  private val prefs = GamePreferences(application)
  val sound = SoundEngine()

  private val vibrator: Vibrator? = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val mgr = application.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
      mgr?.defaultVibrator
    } else {
      @Suppress("DEPRECATION")
      application.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
  }.getOrNull()

  val sim = GameSimulation(events = this)

  private val _hudState = MutableStateFlow(GameHudState())
  val hudState: StateFlow<GameHudState> = _hudState.asStateFlow()

  var renderTick by mutableLongStateOf(0L)
    private set

  @Volatile var leftHeld: Boolean = false
  @Volatile var rightHeld: Boolean = false
  private var lastHudSyncMs = 0L

  init {
    sim.resetEndless(demo = true)
    viewModelScope.launch {
      prefs.data.collect { saved ->
        sound.enabled = saved.soundEnabled
        val spec = bikeById(saved.selectedBikeId)
        sim.bikeSpec = spec
        _hudState.update {
          it.copy(
            bestScore = saved.bestScore,
            totalGems = saved.totalGems,
            selectedBikeId = saved.selectedBikeId,
            unlockedBikeIds = saved.unlockedBikeIds,
            selectedThemeId = saved.selectedThemeId,
            unlockedThemeIds = saved.unlockedThemeIds,
            completedLevels = saved.completedLevels,
            soundEnabled = saved.soundEnabled,
            hapticsEnabled = saved.hapticsEnabled,
            showControls = saved.showControls,
          )
        }
      }
    }
  }

  fun openSettings() {
    sound.playClick()
    _hudState.update { it.copy(showSettingsDialog = true) }
  }

  fun closeSettings() {
    sound.playClick()
    _hudState.update { it.copy(showSettingsDialog = false) }
  }

  fun toggleShowControls() {
    val next = !_hudState.value.showControls
    sound.playClick()
    viewModelScope.launch { prefs.setShowControls(next) }
  }

  fun toggleHaptics() {
    val next = !_hudState.value.hapticsEnabled
    sound.playClick()
    viewModelScope.launch { prefs.setHapticsEnabled(next) }
  }

  fun onFrame(dt: Float) {
    val state = _hudState.value
    when (state.screen) {
      ScreenMode.HOME, ScreenMode.GARAGE, ScreenMode.LEVELS -> {
        sim.stepFrame(dt, leftHeld = false, rightHeld = false)
        renderTick++
      }
      ScreenMode.PLAYING -> {
        sim.stepFrame(dt, leftHeld = leftHeld, rightHeld = rightHeld)
        renderTick++
        val now = System.currentTimeMillis()
        if (now - lastHudSyncMs > 45L) {
          lastHudSyncMs = now
          _hudState.update {
            it.copy(
              score = sim.score,
              runGems = sim.runGems,
              runFlips = sim.runFlips,
              currentCombo = sim.comboCount,
              levelProgress = sim.levelProgress(),
              hasEverHeld = it.hasEverHeld || leftHeld || rightHeld,
            )
          }
        }
      }
      ScreenMode.CRASHED, ScreenMode.LEVEL_COMPLETE -> {
        sim.stepFrame(dt, leftHeld = false, rightHeld = false)
        renderTick++
      }
      ScreenMode.PAUSED -> Unit
    }
  }

  fun setControls(left: Boolean, right: Boolean) {
    if (left != leftHeld || right != rightHeld) {
      leftHeld = left
      rightHeld = right
      _hudState.update {
        it.copy(
          leftPressed = left,
          rightPressed = right,
          hasEverHeld = it.hasEverHeld || left || right,
        )
      }
    }
  }

  fun clearControls() {
    setControls(left = false, right = false)
  }

  fun startEndless() {
    sound.playClick()
    clearControls()
    sim.bikeSpec = bikeById(_hudState.value.selectedBikeId)
    sim.resetEndless(demo = false)
    _hudState.update {
      it.copy(
        screen = ScreenMode.PLAYING,
        score = 0,
        runGems = 0,
        runFlips = 0,
        currentCombo = 0,
        isNewBest = false,
        activeLevel = null,
        levelProgress = 0f,
        levelBonusGems = 0,
      )
    }
  }

  fun startLevel(level: LevelDef) {
    sound.playClick()
    clearControls()
    sim.bikeSpec = bikeById(_hudState.value.selectedBikeId)
    sim.resetLevel(level)
    _hudState.update {
      it.copy(
        screen = ScreenMode.PLAYING,
        score = 0,
        runGems = 0,
        runFlips = 0,
        currentCombo = 0,
        isNewBest = false,
        activeLevel = level,
        levelProgress = 0f,
        levelBonusGems = 0,
      )
    }
  }

  fun retryCurrent() {
    val active = _hudState.value.activeLevel
    if (active != null) startLevel(active) else startEndless()
  }

  fun startNextLevel() {
    val currentNum = _hudState.value.activeLevel?.number ?: 0
    val next = ChallengeLevels.firstOrNull { it.number == currentNum + 1 }
    if (next != null) startLevel(next) else openLevels()
  }

  fun pauseGame() {
    if (_hudState.value.screen == ScreenMode.PLAYING) {
      sound.playClick()
      clearControls()
      _hudState.update { it.copy(screen = ScreenMode.PAUSED) }
    }
  }

  fun resumeGame() {
    if (_hudState.value.screen == ScreenMode.PAUSED) {
      sound.playClick()
      _hudState.update { it.copy(screen = ScreenMode.PLAYING) }
    }
  }

  fun goHome() {
    sound.playClick()
    clearControls()
    sim.resetEndless(demo = true)
    _hudState.update {
      it.copy(screen = ScreenMode.HOME, activeLevel = null, currentCombo = 0)
    }
  }

  fun openGarage() {
    sound.playClick()
    clearControls()
    _hudState.update { it.copy(screen = ScreenMode.GARAGE) }
  }

  fun openLevels() {
    sound.playClick()
    clearControls()
    _hudState.update { it.copy(screen = ScreenMode.LEVELS) }
  }

  fun toggleSound() {
    val next = !_hudState.value.soundEnabled
    sound.enabled = next
    if (next) sound.playClick()
    viewModelScope.launch { prefs.setSoundEnabled(next) }
  }

  fun selectOrUnlockBike(bike: BikeSpec) {
    viewModelScope.launch {
      val state = _hudState.value
      if (bike.id in state.unlockedBikeIds) {
        sound.playClick()
        prefs.selectBike(bike.id)
        sim.bikeSpec = bike
      } else if (state.totalGems >= bike.cost) {
        val ok = prefs.spendGemsAndUnlockBike(bike.id, bike.cost)
        if (ok) {
          sound.playUnlock()
          haptic(35L)
          sim.bikeSpec = bike
        }
      }
    }
  }

  fun selectOrUnlockTheme(themeId: String) {
    val theme = neonThemeById(themeId)
    viewModelScope.launch {
      val state = _hudState.value
      if (theme.id in state.unlockedThemeIds) {
        sound.playClick()
        prefs.selectTheme(theme.id)
      } else if (state.totalGems >= theme.cost) {
        val ok = prefs.spendGemsAndUnlockTheme(theme.id, theme.cost)
        if (ok) {
          sound.playUnlock()
          haptic(30L)
        }
      }
    }
  }

  override fun onGem(totalInRun: Int, value: Int) {
    sound.playGem()
    haptic(10L)
    viewModelScope.launch { prefs.addGems(value) }
    _hudState.update { it.copy(runGems = totalInRun) }
  }

  override fun onFlip(flips: Int, perfect: Boolean, bonusPoints: Int) {
    sound.playFlip(flips, perfect)
    haptic(if (perfect) 34L else 20L)
    _hudState.update { it.copy(score = sim.score, runFlips = sim.runFlips, currentCombo = sim.comboCount) }
  }

  override fun onPerfectLanding(bonusPoints: Int) {
    sound.playPerfect()
    haptic(24L)
    _hudState.update { it.copy(score = sim.score) }
  }

  override fun onLoopComplete(bonusPoints: Int) {
    sound.playLoopComplete()
    haptic(32L)
    _hudState.update { it.copy(score = sim.score) }
  }

  override fun onSegmentCollapse() {
    sound.playCrumble()
    haptic(18L)
  }

  override fun onCrash() {
    sound.playCrash()
    haptic(90L)
    clearControls()
    val finalScore = sim.score
    val isNew = finalScore > _hudState.value.bestScore && _hudState.value.activeLevel == null
    if (isNew) {
      viewModelScope.launch { prefs.saveBestScore(finalScore) }
    }
    _hudState.update {
      it.copy(
        screen = ScreenMode.CRASHED,
        score = finalScore,
        isNewBest = isNew,
        runFlips = sim.runFlips,
        runGems = sim.runGems,
        currentCombo = 0,
      )
    }
  }

  override fun onLevelComplete() {
    sound.playLevelComplete()
    haptic(75L)
    clearControls()
    val level = _hudState.value.activeLevel ?: return
    val alreadyCleared = level.number in _hudState.value.completedLevels
    val bonus = if (alreadyCleared) (level.rewardGems / 3).coerceAtLeast(3) else level.rewardGems
    viewModelScope.launch {
      prefs.markLevelCompleted(level.number)
      prefs.addGems(bonus)
      if (sim.score > _hudState.value.bestScore) {
        prefs.saveBestScore(sim.score)
      }
    }
    _hudState.update {
      it.copy(
        screen = ScreenMode.LEVEL_COMPLETE,
        score = sim.score,
        runFlips = sim.runFlips,
        runGems = sim.runGems,
        levelProgress = 1f,
        levelBonusGems = bonus,
      )
    }
  }

  private fun haptic(ms: Long) {
    if (!_hudState.value.hapticsEnabled) return
    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        vibrator?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
      } else {
        @Suppress("DEPRECATION")
        vibrator?.vibrate(ms)
      }
    }
  }

  override fun onCleared() {
    super.onCleared()
    sound.release()
  }
}
