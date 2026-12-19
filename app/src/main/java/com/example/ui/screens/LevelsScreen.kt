package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.ChallengeLevels
import com.example.game.GameHudState
import com.example.game.LevelDef
import com.example.ui.theme.LocalNeonPalette

@Composable
fun LevelsScreen(
  hud: GameHudState,
  onSelectLevel: (LevelDef) -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)
  val palette = LocalNeonPalette.current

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
        .align(Alignment.Center),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onBack,
          modifier = Modifier.testTag("levels_back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.back),
            tint = palette.accent,
          )
        }
        Text(
          text = stringResource(R.string.levels),
          style = MaterialTheme.typography.headlineMedium,
          color = palette.accent,
          modifier = Modifier.weight(1f),
        )
        Text(
          text = "${hud.completedLevels.size} / ${ChallengeLevels.size}",
          style = MaterialTheme.typography.labelLarge,
          color = palette.primary,
          modifier = Modifier.padding(end = 18.dp),
        )
      }

      LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 154.dp),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
      ) {
        items(ChallengeLevels, key = { it.number }) { level ->
          val cleared = level.number in hud.completedLevels
          LevelCard(
            level = level,
            cleared = cleared,
            onClick = { onSelectLevel(level) },
          )
        }
      }
    }
  }
}

@Composable
private fun LevelCard(
  level: LevelDef,
  cleared: Boolean,
  onClick: () -> Unit,
) {
  val palette = LocalNeonPalette.current
  val shape = RoundedCornerShape(12.dp)
  val border = if (cleared) palette.primary else palette.primary.copy(alpha = 0.28f)

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(shape)
      .background(if (cleared) palette.horizonGlow.copy(alpha = 0.42f) else palette.surfaceCard)
      .border(if (cleared) 1.3.dp else 1.dp, border, shape)
      .testTag("level_card_${level.number}")
      .clickable(onClick = onClick)
      .padding(14.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = level.number.toString().padStart(2, '0'),
        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Normal),
        color = if (cleared) palette.primary else palette.accent,
      )
      Box(
        modifier = Modifier
          .size(26.dp)
          .clip(CircleShape)
          .border(1.dp, palette.primary.copy(alpha = if (cleared) 0.85f else 0.35f), CircleShape)
          .background(if (cleared) palette.primary.copy(alpha = 0.2f) else palette.bgTop.copy(alpha = 0.3f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = if (cleared) Icons.Default.Check else Icons.Default.PlayArrow,
          contentDescription = null,
          tint = palette.primary,
          modifier = Modifier.size(14.dp),
        )
      }
    }

    Text(
      text = level.title,
      style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, letterSpacing = 1.2.sp),
      color = palette.accent,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (i in 1..4) {
          Box(
            modifier = Modifier
              .size(5.dp)
              .clip(CircleShape)
              .background(if (i <= level.difficulty) palette.hazard else palette.accent.copy(alpha = 0.16f)),
          )
        }
      }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        GemIcon(size = 11.dp, color = palette.gem)
        Text(
          text = "+${level.rewardGems}",
          style = MaterialTheme.typography.labelSmall,
          color = palette.gem,
        )
      }
    }

    Spacer(Modifier.height(1.dp))
    val tags = buildList {
      if (level.hasLoops) add("HALO")
      if (level.hasSpikes) add("THORN")
      if (level.hasMovingPlatforms) add("DRIFT")
      if (isEmpty()) add("STUDY")
    }.joinToString(" · ")
    Text(
      text = tags,
      style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 1.4.sp),
      color = palette.accent.copy(alpha = 0.56f),
      maxLines = 1,
    )
  }
}
