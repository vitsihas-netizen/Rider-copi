package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.BikeCatalog
import com.example.game.BikeSpec
import com.example.game.GameHudState
import com.example.game.bikeById
import com.example.game.drawNeonBike
import com.example.ui.theme.LocalNeonPalette
import com.example.ui.theme.NeonThemePalette
import com.example.ui.theme.NeonThemes
import kotlin.math.sin

@Composable
fun GarageScreen(
  hud: GameHudState,
  onSelectOrUnlockBike: (BikeSpec) -> Unit,
  onSelectOrUnlockTheme: (String) -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)
  val palette = LocalNeonPalette.current
  var previewBikeId by remember(hud.selectedBikeId) { mutableStateOf(hud.selectedBikeId) }
  val previewBike = bikeById(previewBikeId)
  val isPreviewUnlocked = previewBike.id in hud.unlockedBikeIds
  val isPreviewEquipped = previewBike.id == hud.selectedBikeId
  val canAffordBike = hud.totalGems >= previewBike.cost

  val infinite = rememberInfiniteTransition(label = "atelier_preview")
  val spinPhase by infinite.animateFloat(
    initialValue = 0f,
    targetValue = (2 * Math.PI).toFloat(),
    animationSpec = infiniteRepeatable(tween(3000, easing = LinearEasing)),
    label = "wheel_spin",
  )
  val bobPhase by infinite.animateFloat(
    initialValue = 0f,
    targetValue = (2 * Math.PI).toFloat(),
    animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart),
    label = "bike_bob",
  )

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(palette.bgTop.copy(alpha = 0.90f)),
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .widthIn(max = 680.dp)
        .align(Alignment.Center)
        .verticalScroll(rememberScrollState())
        .padding(bottom = 24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onBack,
          modifier = Modifier.testTag("garage_back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.back),
            tint = palette.accent,
          )
        }
        Text(
          text = stringResource(R.string.garage),
          style = MaterialTheme.typography.headlineMedium,
          color = palette.accent,
          modifier = Modifier.weight(1f),
        )
        GemCounterChip(
          gems = hud.totalGems,
          modifier = Modifier.padding(end = 12.dp),
        )
      }

      // Framed museum-canvas pedestal showcase
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp)
          .height(216.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(
            Brush.verticalGradient(listOf(palette.horizonGlow.copy(alpha = 0.45f), palette.bgBottom.copy(alpha = 0.92f)))
          )
          .border(1.dp, palette.primary.copy(alpha = 0.48f), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val cx = size.width * 0.5f
          val cy = size.height * 0.60f
          val floorY = cy + 38f
          drawLine(
            color = palette.primaryGlow.copy(alpha = 0.32f),
            start = Offset(cx - 170f, floorY),
            end = Offset(cx + 170f, floorY),
            strokeWidth = 10f,
            cap = StrokeCap.Round,
          )
          drawLine(
            color = palette.primary,
            start = Offset(cx - 150f, floorY),
            end = Offset(cx + 150f, floorY),
            strokeWidth = 2.8f,
            cap = StrokeCap.Round,
          )

          val bob = sin(bobPhase) * 3.8f
          val scale = (size.width / 260f).coerceIn(1.5f, 2.25f)
          withTransform({
            translate(left = cx, top = cy + bob)
            scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
          }) {
            drawNeonBike(
              spec = previewBike,
              palette = palette,
              wheelRotation = spinPhase,
              compression = ((sin(bobPhase) + 1f) * 0.1f),
              boostActive = isPreviewEquipped,
              time = bobPhase,
            )
          }
        }

        Column(
          modifier = Modifier
            .align(Alignment.TopStart)
            .padding(18.dp),
        ) {
          Text(
            text = previewBike.name,
            style = MaterialTheme.typography.headlineMedium,
            color = palette.accent,
          )
          Text(
            text = previewBike.tagline,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.accent.copy(alpha = 0.66f),
          )
        }
      }

      Spacer(Modifier.height(16.dp))

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
          NeonStatBar("PACE", previewBike.speedStat, color = palette.primary)
          NeonStatBar("TURN", previewBike.flipStat, color = palette.swirlB)
          NeonStatBar("POISE", previewBike.gripStat, color = palette.secondary)
        }

        when {
          isPreviewEquipped -> {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = palette.primary.copy(alpha = 0.12f),
              border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.65f)),
              modifier = Modifier.height(48.dp),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(Icons.Default.Check, contentDescription = null, tint = palette.primary, modifier = Modifier.size(16.dp))
                Text(stringResource(R.string.equipped), style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp), color = palette.primary)
              }
            }
          }
          isPreviewUnlocked -> {
            NeonPrimaryButton(
              text = stringResource(R.string.equip),
              onClick = { onSelectOrUnlockBike(previewBike) },
              height = 48.dp,
              testTag = "equip_bike_button",
            )
          }
          else -> {
            val shape = RoundedCornerShape(10.dp)
            Row(
              modifier = Modifier
                .height(48.dp)
                .clip(shape)
                .background(if (canAffordBike) palette.primary else palette.surfaceCard)
                .border(1.dp, if (canAffordBike) palette.primary else palette.accent.copy(alpha = 0.25f), shape)
                .testTag("unlock_bike_button")
                .clickable(enabled = canAffordBike) { onSelectOrUnlockBike(previewBike) }
                .padding(horizontal = 18.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              GemIcon(size = 15.dp, color = if (canAffordBike) Color(0xFF0A1629) else palette.gem)
              Text(
                text = previewBike.cost.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = if (canAffordBike) Color(0xFF0A1629) else palette.accent.copy(alpha = 0.55f),
              )
            }
          }
        }
      }

      Spacer(Modifier.height(24.dp))

      Text(
        text = stringResource(R.string.bikes),
        style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp, letterSpacing = 2.8.sp),
        color = palette.primary.copy(alpha = 0.85f),
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 24.dp, vertical = 8.dp),
      )

      LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        items(BikeCatalog, key = { it.id }) { bike ->
          val unlocked = bike.id in hud.unlockedBikeIds
          val active = bike.id == hud.selectedBikeId
          val focused = bike.id == previewBikeId
          BikeCard(
            bike = bike,
            palette = palette,
            unlocked = unlocked,
            active = active,
            focused = focused,
            onClick = {
              previewBikeId = bike.id
              if (unlocked) onSelectOrUnlockBike(bike)
            },
          )
        }
      }

      Spacer(Modifier.height(24.dp))

      Text(
        text = stringResource(R.string.themes),
        style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp, letterSpacing = 2.8.sp),
        color = palette.primary.copy(alpha = 0.85f),
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 24.dp, vertical = 8.dp),
      )

      LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        items(NeonThemes, key = { it.id }) { theme ->
          ThemeSwatchCard(
            theme = theme,
            unlocked = theme.id in hud.unlockedThemeIds,
            active = theme.id == hud.selectedThemeId,
            canAfford = hud.totalGems >= theme.cost,
            onClick = { onSelectOrUnlockTheme(theme.id) },
          )
        }
      }
    }
  }
}

@Composable
private fun BikeCard(
  bike: BikeSpec,
  palette: NeonThemePalette,
  unlocked: Boolean,
  active: Boolean,
  focused: Boolean,
  onClick: () -> Unit,
) {
  val border = when {
    active -> palette.primary
    focused -> palette.accent.copy(alpha = 0.65f)
    else -> palette.accent.copy(alpha = 0.16f)
  }
  val shape = RoundedCornerShape(12.dp)
  Column(
    modifier = Modifier
      .width(120.dp)
      .clip(shape)
      .background(if (focused) palette.horizonGlow.copy(alpha = 0.45f) else palette.surfaceCard)
      .border(if (active || focused) 1.4.dp else 1.dp, border, shape)
      .clickable(onClick = onClick)
      .padding(10.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(54.dp),
      contentAlignment = Alignment.Center,
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        withTransform({
          translate(size.width * 0.5f, size.height * 0.72f)
          scale(0.95f, 0.95f, pivot = Offset.Zero)
        }) {
          drawNeonBike(
            spec = bike,
            palette = if (unlocked) palette else palette.copy(primary = palette.primary.copy(alpha = 0.36f)),
            wheelRotation = 0f,
            boostActive = active,
          )
        }
      }
      if (!unlocked) {
        Icon(
          imageVector = Icons.Default.Lock,
          contentDescription = null,
          tint = palette.accent.copy(alpha = 0.65f),
          modifier = Modifier
            .align(Alignment.TopEnd)
            .size(13.dp),
        )
      }
    }
    Text(
      text = bike.name,
      style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp, letterSpacing = 1.2.sp),
      color = palette.accent,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Spacer(Modifier.height(3.dp))
    if (unlocked) {
      Text(
        text = if (active) "SELECTED" else "OWNED",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 1.2.sp),
        color = if (active) palette.primary else palette.accent.copy(alpha = 0.48f),
      )
    } else {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        GemIcon(size = 11.dp, color = palette.gem)
        Text(
          text = bike.cost.toString(),
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
          color = palette.gem,
        )
      }
    }
  }
}

@Composable
private fun ThemeSwatchCard(
  theme: NeonThemePalette,
  unlocked: Boolean,
  active: Boolean,
  canAfford: Boolean,
  onClick: () -> Unit,
) {
  val shape = RoundedCornerShape(12.dp)
  val border = if (active) theme.primary else theme.accent.copy(alpha = 0.22f)
  Column(
    modifier = Modifier
      .width(134.dp)
      .clip(shape)
      .background(Brush.verticalGradient(listOf(theme.bgTop, theme.bgBottom)))
      .border(if (active) 1.6.dp else 1.dp, border, shape)
      .clickable(enabled = unlocked || canAfford, onClick = onClick)
      .padding(12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      Box(Modifier.size(16.dp).clip(CircleShape).background(theme.primary))
      Box(Modifier.size(16.dp).clip(CircleShape).background(theme.swirlA))
      Box(Modifier.size(16.dp).clip(CircleShape).background(theme.secondary))
    }
    Text(
      text = theme.name,
      style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp, letterSpacing = 1.2.sp),
      color = theme.accent,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text = theme.subtitle,
      style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
      color = theme.accent.copy(alpha = 0.56f),
      maxLines = 1,
    )
    if (unlocked) {
      Text(
        text = if (active) "ON VIEW" else "APPLY",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 1.4.sp),
        color = if (active) theme.primary else theme.accent.copy(alpha = 0.65f),
      )
    } else {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        GemIcon(size = 10.dp, color = theme.gem)
        Text(
          text = theme.cost.toString(),
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
          color = if (canAfford) theme.gem else theme.accent.copy(alpha = 0.45f),
        )
      }
    }
  }
}
