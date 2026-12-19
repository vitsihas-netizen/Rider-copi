package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalNeonPalette

@Composable
fun GemIcon(
  modifier: Modifier = Modifier,
  size: Dp = 18.dp,
  color: Color = LocalNeonPalette.current.gem,
) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val cx = w * 0.5f
    val cy = h * 0.5f
    val r = w * 0.42f
    drawCircle(color = color.copy(alpha = 0.24f), radius = w * 0.46f, center = Offset(cx, cy))
    val star = Path().apply {
      moveTo(cx, cy - r)
      quadraticTo(cx + r * 0.2f, cy - r * 0.2f, cx + r, cy)
      quadraticTo(cx + r * 0.2f, cy + r * 0.2f, cx, cy + r)
      quadraticTo(cx - r * 0.2f, cy + r * 0.2f, cx - r, cy)
      quadraticTo(cx - r * 0.2f, cy - r * 0.2f, cx, cy - r)
      close()
    }
    drawPath(star, color)
    drawPath(star, Color.White.copy(alpha = 0.72f), style = Stroke(width = w * 0.04f))
  }
}

@Composable
fun GemCounterChip(
  gems: Int,
  modifier: Modifier = Modifier,
) {
  val palette = LocalNeonPalette.current
  Surface(
    modifier = modifier.heightIn(min = 38.dp),
    shape = RoundedCornerShape(50),
    color = palette.surfaceCard,
    border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.42f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
      GemIcon(size = 16.dp, color = palette.gem)
      Text(
        text = gems.toString(),
        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, letterSpacing = 1.sp),
        color = palette.accent,
      )
    }
  }
}

@Composable
fun NeonPrimaryButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  testTag: String? = null,
  accentColor: Color = LocalNeonPalette.current.primary,
  height: Dp = 54.dp,
) {
  val palette = LocalNeonPalette.current
  val interaction = remember { MutableInteractionSource() }
  val pressed by interaction.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (pressed) 0.96f else 1f,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
    label = "btn_scale",
  )
  val shape = RoundedCornerShape(10.dp)
  Box(
    modifier = modifier
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
      }
      .height(height)
      .clip(shape)
      .background(if (pressed) accentColor.copy(alpha = 0.88f) else accentColor)
      .border(1.dp, palette.accent.copy(alpha = 0.35f), shape)
      .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
      .clickable(interactionSource = interaction, indication = null, onClick = onClick)
      .padding(horizontal = 28.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelLarge.copy(
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 3.2.sp,
      ),
      color = Color(0xFF0A1629),
      maxLines = 1,
    )
  }
}

@Composable
fun NeonOutlineButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  testTag: String? = null,
  borderColor: Color = LocalNeonPalette.current.primary.copy(alpha = 0.45f),
  leadingIcon: (@Composable () -> Unit)? = null,
) {
  val palette = LocalNeonPalette.current
  val interaction = remember { MutableInteractionSource() }
  val pressed by interaction.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (pressed) 0.96f else 1f,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
    label = "outline_btn_scale",
  )
  val shape = RoundedCornerShape(10.dp)
  Row(
    modifier = modifier
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
      }
      .height(48.dp)
      .clip(shape)
      .background(if (pressed) palette.horizonGlow.copy(alpha = 0.55f) else palette.surfaceCard)
      .border(1.dp, borderColor, shape)
      .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
      .clickable(interactionSource = interaction, indication = null, onClick = onClick)
      .padding(horizontal = 16.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center,
  ) {
    if (leadingIcon != null) {
      leadingIcon()
      Spacer(Modifier.width(8.dp))
    }
    Text(
      text = text,
      style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp, letterSpacing = 2.2.sp),
      color = palette.accent,
      maxLines = 1,
    )
  }
}

@Composable
fun NeonStatBar(
  label: String,
  value: Int,
  maxValue: Int = 5,
  color: Color = LocalNeonPalette.current.primary,
) {
  val palette = LocalNeonPalette.current
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp),
      color = palette.accent.copy(alpha = 0.65f),
      modifier = Modifier.width(56.dp),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
      for (i in 1..maxValue) {
        val filled = i <= value
        Box(
          modifier = Modifier
            .width(19.dp)
            .height(3.5.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(if (filled) color else palette.accent.copy(alpha = 0.16f)),
        )
      }
    }
  }
}
