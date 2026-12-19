package com.example.ui.screens

import android.graphics.Typeface
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.game.GameCanvasRenderer
import com.example.game.GameHudState
import com.example.game.GameViewModel
import com.example.game.ScreenMode
import com.example.ui.theme.LocalNeonPalette

@Composable
fun NeonGameScreen(viewModel: GameViewModel) {
  val hud by viewModel.hudState.collectAsStateWithLifecycle()
  val palette = LocalNeonPalette.current
  val context = LocalContext.current

  val displayTypeface = remember(context) {
    runCatching { ResourcesCompat.getFont(context, R.font.cormorant_garamond) }.getOrNull()
      ?: Typeface.SERIF
  }
  val renderer = remember(displayTypeface) { GameCanvasRenderer(displayTypeface) }

  LaunchedEffect(Unit) {
    var lastNanos = 0L
    while (true) {
      withFrameNanos { now ->
        if (lastNanos == 0L) lastNanos = now
        val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
        lastNanos = now
        viewModel.onFrame(dt)
      }
    }
  }

  val tick = viewModel.renderTick

  Box(modifier = Modifier.fillMaxSize()) {
    // Full-bleed live painting canvas with true multi-touch left/right split controls
    Canvas(
      modifier = Modifier
        .fillMaxSize()
        .testTag("game_canvas")
        .pointerInput(hud.screen) {
          if (hud.screen == ScreenMode.PLAYING) {
            awaitPointerEventScope {
              while (true) {
                val event = awaitPointerEvent()
                val midX = size.width * 0.5f
                var left = false
                var right = false
                for (change in event.changes) {
                  if (change.pressed) {
                    if (change.position.x < midX) left = true else right = true
                  }
                }
                viewModel.setControls(left = left, right = right)
              }
            }
          }
        },
    ) {
      if (tick >= 0L) {
        renderer.drawWorld(this, viewModel.sim, palette, tick)
      }
    }

    // Silky museum-grade AnimatedContent screen transitions
    AnimatedContent(
      targetState = hud.screen,
      transitionSpec = {
        (fadeIn(tween(260)) + scaleIn(initialScale = 0.97f, animationSpec = tween(260))) togetherWith
          fadeOut(tween(180))
      },
      label = "screen_transition",
    ) { screen ->
      when (screen) {
        ScreenMode.HOME -> HomeOverlay(
          hud = hud,
          onPlay = viewModel::startEndless,
          onLevels = viewModel::openLevels,
          onGarage = viewModel::openGarage,
          onToggleSound = viewModel::toggleSound,
          onOpenSettings = viewModel::openSettings,
        )
        ScreenMode.PLAYING -> PlayingHud(
          hud = hud,
          isAirborne = !viewModel.sim.bike.grounded && viewModel.sim.bike.airTime > 0.1f,
          onPause = viewModel::pauseGame,
        )
        ScreenMode.PAUSED -> PauseOverlay(
          hud = hud,
          onResume = viewModel::resumeGame,
          onRetry = viewModel::retryCurrent,
          onHome = viewModel::goHome,
          onToggleSound = viewModel::toggleSound,
          onOpenSettings = viewModel::openSettings,
        )
        ScreenMode.CRASHED -> ResultOverlay(
          hud = hud,
          isWin = false,
          onPrimary = viewModel::retryCurrent,
          onGarage = viewModel::openGarage,
          onHome = viewModel::goHome,
        )
        ScreenMode.LEVEL_COMPLETE -> ResultOverlay(
          hud = hud,
          isWin = true,
          onPrimary = viewModel::startNextLevel,
          onGarage = viewModel::openGarage,
          onHome = viewModel::goHome,
        )
        ScreenMode.GARAGE -> GarageScreen(
          hud = hud,
          onSelectOrUnlockBike = viewModel::selectOrUnlockBike,
          onSelectOrUnlockTheme = viewModel::selectOrUnlockTheme,
          onBack = viewModel::goHome,
        )
        ScreenMode.LEVELS -> LevelsScreen(
          hud = hud,
          onSelectLevel = viewModel::startLevel,
          onBack = viewModel::goHome,
        )
      }
    }

    // Minimalist Gallery Settings sheet
    AnimatedVisibility(
      visible = hud.showSettingsDialog,
      enter = fadeIn(tween(200)),
      exit = fadeOut(tween(160)),
    ) {
      SettingsDialog(
        hud = hud,
        onToggleShowControls = viewModel::toggleShowControls,
        onToggleSound = viewModel::toggleSound,
        onToggleHaptics = viewModel::toggleHaptics,
        onClose = viewModel::closeSettings,
      )
    }
  }
}

@Composable
private fun HomeOverlay(
  hud: GameHudState,
  onPlay: () -> Unit,
  onLevels: () -> Unit,
  onGarage: () -> Unit,
  onToggleSound: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  val palette = LocalNeonPalette.current

  Column(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .navigationBarsPadding()
      .padding(horizontal = 24.dp, vertical = 12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
          onClick = onToggleSound,
          modifier = Modifier.testTag("sound_toggle_button"),
        ) {
          Icon(
            imageVector = if (hud.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
            contentDescription = stringResource(if (hud.soundEnabled) R.string.sound_on else R.string.sound_off),
            tint = palette.accent.copy(alpha = 0.8f),
          )
        }
        IconButton(
          onClick = onOpenSettings,
          modifier = Modifier.testTag("settings_button"),
        ) {
          Icon(
            imageVector = Icons.Default.Settings,
            contentDescription = stringResource(R.string.settings),
            tint = palette.accent.copy(alpha = 0.8f),
          )
        }
      }
      GemCounterChip(gems = hud.totalGems)
    }

    Spacer(Modifier.height(22.dp))

    Text(
      text = palette.subtitle.uppercase(),
      style = MaterialTheme.typography.labelSmall.copy(
        fontSize = 10.sp,
        letterSpacing = 3.6.sp,
      ),
      color = palette.primary.copy(alpha = 0.85f),
    )
    Spacer(Modifier.height(8.dp))
    Text(
      text = "STARRY",
      style = MaterialTheme.typography.displayLarge.copy(
        fontSize = 54.sp,
        letterSpacing = 12.sp,
        fontWeight = FontWeight.Normal,
      ),
      color = palette.accent,
      textAlign = TextAlign.Center,
    )
    Text(
      text = "RIDER",
      style = MaterialTheme.typography.displayLarge.copy(
        fontSize = 54.sp,
        letterSpacing = 14.sp,
        fontWeight = FontWeight.Bold,
      ),
      color = palette.primary,
      textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(10.dp))
    Box(
      modifier = Modifier
        .width(56.dp)
        .height(1.dp)
        .background(palette.primary.copy(alpha = 0.55f)),
    )

    if (hud.bestScore > 0) {
      Spacer(Modifier.height(12.dp))
      Text(
        text = "${stringResource(R.string.best)}  ${hud.bestScore}",
        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 2.6.sp),
        color = palette.accent.copy(alpha = 0.78f),
      )
    }

    Spacer(Modifier.weight(1f))

    Column(
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 360.dp)
        .padding(bottom = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      NeonPrimaryButton(
        text = stringResource(R.string.play),
        onClick = onPlay,
        testTag = "play_button",
        modifier = Modifier.fillMaxWidth(),
        height = 54.dp,
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        NeonOutlineButton(
          text = stringResource(R.string.levels),
          onClick = onLevels,
          testTag = "levels_button",
          modifier = Modifier.weight(1f),
          leadingIcon = {
            Icon(Icons.Default.Collections, contentDescription = null, tint = palette.primary, modifier = Modifier.size(16.dp))
          },
        )
        NeonOutlineButton(
          text = stringResource(R.string.garage),
          onClick = onGarage,
          testTag = "garage_button",
          modifier = Modifier.weight(1f),
          borderColor = palette.accent.copy(alpha = 0.35f),
          leadingIcon = {
            Icon(Icons.Default.Palette, contentDescription = null, tint = palette.accent.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
          },
        )
      }
    }
  }
}

@Composable
private fun PlayingHud(
  hud: GameHudState,
  isAirborne: Boolean,
  onPause: () -> Unit,
) {
  BackHandler(onBack = onPause)
  val palette = LocalNeonPalette.current

  Box(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .navigationBarsPadding(),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 10.dp, vertical = 8.dp),
      verticalAlignment = Alignment.Top,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      IconButton(
        onClick = onPause,
        modifier = Modifier.testTag("pause_button"),
      ) {
        Icon(
          imageVector = Icons.Default.Pause,
          contentDescription = stringResource(R.string.pause_game),
          tint = palette.accent.copy(alpha = 0.82f),
        )
      }

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.weight(1f),
      ) {
        Text(
          text = hud.score.toString(),
          style = MaterialTheme.typography.displayMedium.copy(
            fontSize = 48.sp,
            fontWeight = FontWeight.Normal,
          ),
          color = palette.accent,
        )
        if (hud.activeLevel != null) {
          Spacer(Modifier.height(4.dp))
          LinearProgressIndicator(
            progress = { hud.levelProgress },
            modifier = Modifier
              .width(148.dp)
              .height(3.dp)
              .clip(RoundedCornerShape(2.dp)),
            color = palette.primary,
            trackColor = palette.accent.copy(alpha = 0.16f),
          )
        } else if (hud.bestScore > 0) {
          Text(
            text = "${stringResource(R.string.best)}  ${hud.bestScore}",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.2.sp),
            color = palette.primary.copy(alpha = 0.78f),
          )
        }
      }

      GemCounterChip(
        gems = hud.totalGems,
        modifier = Modifier.padding(top = 6.dp, end = 6.dp),
      )
    }

    // Touch control glyphs are hidden by default for pure gallery beauty; toggleable in Settings!
    if (hud.showControls) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .align(Alignment.BottomCenter)
          .padding(horizontal = 24.dp, vertical = 22.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        ControlMedallion(
          pressed = hud.leftPressed,
          icon = if (isAirborne) Icons.AutoMirrored.Filled.RotateRight else Icons.Default.ChevronLeft,
          label = if (isAirborne) "TILT" else "REV",
        )
        ControlMedallion(
          pressed = hud.rightPressed,
          icon = if (isAirborne) Icons.AutoMirrored.Filled.RotateLeft else Icons.Default.ChevronRight,
          label = if (isAirborne) "FLIP" else "RIDE",
        )
      }
    }

    AnimatedVisibility(
      visible = !hud.hasEverHeld,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .padding(bottom = if (hud.showControls) 96.dp else 34.dp),
    ) {
      Text(
        text = stringResource(R.string.control_hint),
        style = MaterialTheme.typography.labelSmall.copy(
          fontSize = 10.sp,
          letterSpacing = 1.8.sp,
        ),
        color = palette.accent.copy(alpha = 0.78f),
        modifier = Modifier
          .clip(RoundedCornerShape(50))
          .background(palette.surfaceCard)
          .border(1.dp, palette.primary.copy(alpha = 0.35f), RoundedCornerShape(50))
          .padding(horizontal = 18.dp, vertical = 9.dp),
      )
    }
  }
}

@Composable
private fun ControlMedallion(
  pressed: Boolean,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
) {
  val palette = LocalNeonPalette.current
  val scale by animateFloatAsState(
    targetValue = if (pressed) 0.90f else 1f,
    animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = Spring.DampingRatioMediumBouncy),
    label = "medallion_scale",
  )
  val borderAlpha = if (pressed) 0.92f else 0.34f
  val fillAlpha = if (pressed) 0.28f else 0.42f

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(4.dp),
    modifier = Modifier.graphicsLayer {
      scaleX = scale
      scaleY = scale
    },
  ) {
    Box(
      modifier = Modifier
        .size(56.dp)
        .clip(CircleShape)
        .background(if (pressed) palette.primary.copy(alpha = fillAlpha) else palette.surfaceCard.copy(alpha = 0.58f))
        .border(if (pressed) 1.6.dp else 1.dp, palette.primary.copy(alpha = borderAlpha), CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = if (pressed) palette.accent else palette.primary.copy(alpha = 0.85f),
        modifier = Modifier.size(26.dp),
      )
    }
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 1.6.sp),
      color = palette.accent.copy(alpha = if (pressed) 0.95f else 0.48f),
    )
  }
}

@Composable
private fun PauseOverlay(
  hud: GameHudState,
  onResume: () -> Unit,
  onRetry: () -> Unit,
  onHome: () -> Unit,
  onToggleSound: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  BackHandler(onBack = onResume)
  val palette = LocalNeonPalette.current

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(palette.bgTop.copy(alpha = 0.72f)),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 28.dp)
        .widthIn(max = 360.dp)
        .clip(RoundedCornerShape(14.dp))
        .background(palette.surfaceCard)
        .border(1.dp, palette.primary.copy(alpha = 0.48f), RoundedCornerShape(14.dp))
        .padding(26.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = stringResource(R.string.paused),
          style = MaterialTheme.typography.headlineMedium,
          color = palette.accent,
        )
        Row {
          IconButton(onClick = onToggleSound) {
            Icon(
              imageVector = if (hud.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
              contentDescription = stringResource(if (hud.soundEnabled) R.string.sound_on else R.string.sound_off),
              tint = palette.primary,
            )
          }
          IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("pause_settings_button")) {
            Icon(
              imageVector = Icons.Default.Settings,
              contentDescription = stringResource(R.string.settings),
              tint = palette.primary,
            )
          }
        }
      }
      NeonPrimaryButton(
        text = stringResource(R.string.resume),
        onClick = onResume,
        testTag = "resume_button",
        modifier = Modifier.fillMaxWidth(),
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        NeonOutlineButton(
          text = stringResource(R.string.retry),
          onClick = onRetry,
          testTag = "pause_retry_button",
          modifier = Modifier.weight(1f),
        )
        NeonOutlineButton(
          text = stringResource(R.string.home),
          onClick = onHome,
          testTag = "pause_home_button",
          modifier = Modifier.weight(1f),
          borderColor = palette.accent.copy(alpha = 0.3f),
        )
      }
    }
  }
}

@Composable
private fun ResultOverlay(
  hud: GameHudState,
  isWin: Boolean,
  onPrimary: () -> Unit,
  onGarage: () -> Unit,
  onHome: () -> Unit,
) {
  BackHandler(onBack = onHome)
  val palette = LocalNeonPalette.current
  val accent = if (isWin) palette.primary else palette.secondary

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(palette.bgTop.copy(alpha = 0.48f)),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 24.dp)
        .widthIn(max = 380.dp)
        .clip(RoundedCornerShape(14.dp))
        .background(palette.surfaceCard)
        .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
        .padding(26.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text(
        text = stringResource(if (isWin) R.string.level_complete else R.string.crashed),
        style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 4.sp),
        color = if (isWin) palette.primary else palette.hazard,
      )

      if (hud.isNewBest && !isWin) {
        Text(
          text = stringResource(R.string.new_best),
          style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.6.sp),
          color = palette.primary,
        )
      }

      Text(
        text = hud.score.toString(),
        style = MaterialTheme.typography.displayLarge.copy(
          fontSize = 62.sp,
          fontWeight = FontWeight.Normal,
        ),
        color = palette.accent,
      )

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(1.dp)
          .background(palette.primary.copy(alpha = 0.25f)),
      )

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
      ) {
        StatPill(stringResource(R.string.best), hud.bestScore.toString(), palette.accent)
        StatPill(stringResource(R.string.flips), hud.runFlips.toString(), palette.primary)
        val totalRunGems = hud.runGems + hud.levelBonusGems
        StatPill(stringResource(R.string.gems), "+$totalRunGems", palette.gem)
      }

      Spacer(Modifier.height(2.dp))

      NeonPrimaryButton(
        text = stringResource(if (isWin) R.string.next_level else R.string.retry),
        onClick = onPrimary,
        accentColor = accent,
        testTag = if (isWin) "next_level_button" else "retry_button",
        modifier = Modifier.fillMaxWidth(),
        height = 52.dp,
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        NeonOutlineButton(
          text = stringResource(R.string.garage),
          onClick = onGarage,
          testTag = "result_garage_button",
          modifier = Modifier.weight(1f),
          borderColor = palette.primary.copy(alpha = 0.4f),
        )
        NeonOutlineButton(
          text = stringResource(R.string.home),
          onClick = onHome,
          testTag = "result_home_button",
          modifier = Modifier.weight(1f),
          borderColor = palette.accent.copy(alpha = 0.28f),
        )
      }
    }
  }
}

@Composable
private fun SettingsDialog(
  hud: GameHudState,
  onToggleShowControls: () -> Unit,
  onToggleSound: () -> Unit,
  onToggleHaptics: () -> Unit,
  onClose: () -> Unit,
) {
  BackHandler(onBack = onClose)
  val palette = LocalNeonPalette.current

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(palette.bgTop.copy(alpha = 0.76f)),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 24.dp)
        .widthIn(max = 380.dp)
        .clip(RoundedCornerShape(14.dp))
        .background(palette.surfaceCard)
        .border(1.dp, palette.primary.copy(alpha = 0.52f), RoundedCornerShape(14.dp))
        .padding(24.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Text(
        text = stringResource(R.string.settings),
        style = MaterialTheme.typography.headlineMedium,
        color = palette.accent,
      )

      SettingsToggleRow(
        title = stringResource(R.string.show_controls),
        subtitle = stringResource(R.string.show_controls_desc),
        checked = hud.showControls,
        onToggle = onToggleShowControls,
        testTag = "toggle_show_controls",
      )
      SettingsToggleRow(
        title = stringResource(R.string.sound_effects),
        subtitle = null,
        checked = hud.soundEnabled,
        onToggle = onToggleSound,
        testTag = "toggle_sound",
      )
      SettingsToggleRow(
        title = stringResource(R.string.haptics),
        subtitle = null,
        checked = hud.hapticsEnabled,
        onToggle = onToggleHaptics,
        testTag = "toggle_haptics",
      )

      Spacer(Modifier.height(2.dp))
      NeonPrimaryButton(
        text = stringResource(R.string.done),
        onClick = onClose,
        testTag = "settings_done_button",
        modifier = Modifier.fillMaxWidth(),
        height = 48.dp,
      )
    }
  }
}

@Composable
private fun SettingsToggleRow(
  title: String,
  subtitle: String?,
  checked: Boolean,
  onToggle: () -> Unit,
  testTag: String,
) {
  val palette = LocalNeonPalette.current
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = palette.accent,
      )
      if (subtitle != null) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = palette.accent.copy(alpha = 0.62f),
        )
      }
    }
    Switch(
      checked = checked,
      onCheckedChange = { onToggle() },
      modifier = Modifier.testTag(testTag),
      colors = SwitchDefaults.colors(
        checkedThumbColor = palette.bgTop,
        checkedTrackColor = palette.primary,
        uncheckedThumbColor = palette.accent.copy(alpha = 0.7f),
        uncheckedTrackColor = palette.bgBottom,
      ),
    )
  }
}

@Composable
private fun StatPill(label: String, value: String, color: Color) {
  val palette = LocalNeonPalette.current
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(
      text = value,
      style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Normal),
      color = color,
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 2.sp),
      color = palette.accent.copy(alpha = 0.58f),
    )
  }
}
