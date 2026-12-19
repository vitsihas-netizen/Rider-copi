package com.example.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.example.ui.theme.NeonThemePalette
import kotlin.math.cos
import kotlin.math.sin

/**
 * Draws any of the 10 gilded minimalist Van Gogh stunt machines with layered
 * oil-stroke highlights, concentric painted rims, and a fluttering rider scarf.
 */
fun DrawScope.drawNeonBike(
  spec: BikeSpec,
  palette: NeonThemePalette,
  wheelRotation: Float,
  compression: Float = 0f,
  boostActive: Boolean = false,
  riderLean: Float = 0f,
  time: Float = 0f,
) {
  val halfW = spec.wheelbase * 0.5f
  val r = spec.wheelRadius
  val dropY = compression * 4.2f
  val frameColor = if (boostActive) palette.accent else palette.primary
  val underStroke = if (boostActive) palette.primary else palette.primaryGlow
  val coreColor = palette.accent

  // Painterly golden breeze tail when surging off a clean landing
  if (boostActive) {
    val tail = Path().apply {
      moveTo(-halfW - 6f, -12f + dropY)
      quadraticTo(-halfW - 28f, -16f + dropY + sin(time * 18f) * 3f, -halfW - 44f, -8f + dropY)
    }
    drawPath(
      path = tail,
      color = palette.primary.copy(alpha = 0.55f),
      style = Stroke(width = 5f, cap = StrokeCap.Round),
    )
    drawPath(
      path = tail,
      color = palette.accent.copy(alpha = 0.85f),
      style = Stroke(width = 1.8f, cap = StrokeCap.Round),
    )
  }

  // Painted wheels (rear & front)
  drawPaintedWheel(Offset(-halfW, 0f), r, wheelRotation, frameColor, underStroke, coreColor, spec.style)
  drawPaintedWheel(Offset(halfW, 0f), r, wheelRotation, frameColor, underStroke, coreColor, spec.style)

  // Minimalist wrought-gold chassis geometry per BikeStyle
  val chassis = Path().apply {
    when (spec.style) {
      BikeStyle.PULSE -> {
        moveTo(-halfW, 0f)
        lineTo(-10f, -17f + dropY)
        lineTo(14f, -18f + dropY)
        lineTo(halfW, 0f)
        moveTo(-16f, -17f + dropY)
        lineTo(10f, -24f + dropY)
        lineTo(22f, -20f + dropY)
      }
      BikeStyle.VIPER -> {
        moveTo(-halfW, 0f)
        lineTo(-22f, -19f + dropY)
        lineTo(6f, -20f + dropY)
        lineTo(halfW, 0f)
        moveTo(-6f, -20f + dropY)
        lineTo(16f, -26f + dropY)
        lineTo(26f, -18f + dropY)
      }
      BikeStyle.APEX -> {
        moveTo(-halfW, 0f)
        lineTo(-20f, -20f + dropY)
        lineTo(-4f, -26f + dropY)
        lineTo(20f, -22f + dropY)
        lineTo(halfW, 0f)
        moveTo(-10f, -14f + dropY)
        lineTo(18f, -14f + dropY)
      }
      BikeStyle.QUAD -> {
        moveTo(-halfW, 0f)
        lineTo(-halfW + 4f, -22f + dropY)
        lineTo(halfW - 4f, -22f + dropY)
        lineTo(halfW, 0f)
        moveTo(-halfW - 4f, -20f + dropY)
        lineTo(halfW + 6f, -20f + dropY)
        moveTo(-12f, -22f + dropY)
        lineTo(-8f, -31f + dropY)
        lineTo(14f, -31f + dropY)
      }
      BikeStyle.DRIFT -> {
        moveTo(-halfW - 8f, -8f + dropY)
        lineTo(-halfW - 2f, -22f + dropY)
        lineTo(4f, -25f + dropY)
        lineTo(halfW + 10f, -10f + dropY)
        lineTo(halfW + 6f, -2f + dropY)
        lineTo(-halfW - 6f, -2f + dropY)
        close()
      }
      BikeStyle.VOLT -> {
        moveTo(-halfW, 0f)
        lineTo(-14f, -20f + dropY)
        lineTo(12f, -23f + dropY)
        lineTo(halfW, 0f)
        moveTo(-4f, -10f + dropY)
        lineTo(6f, -18f + dropY)
        lineTo(0f, -18f + dropY)
        lineTo(10f, -28f + dropY)
      }
      BikeStyle.PHANTOM -> {
        moveTo(-halfW - 4f, -4f + dropY)
        lineTo(-14f, -26f + dropY)
        lineTo(20f, -20f + dropY)
        lineTo(halfW, 0f)
        moveTo(-halfW - 4f, -4f + dropY)
        lineTo(10f, -14f + dropY)
      }
      BikeStyle.CHOPPER -> {
        moveTo(-halfW, 0f)
        lineTo(-18f, -14f + dropY)
        lineTo(-4f, -21f + dropY)
        lineTo(14f, -32f + dropY)
        lineTo(halfW, 0f)
        moveTo(-26f, -14f + dropY)
        lineTo(-12f, -14f + dropY)
      }
      BikeStyle.BUGGY -> {
        moveTo(-halfW - 4f, -6f + dropY)
        lineTo(-halfW + 4f, -24f + dropY)
        lineTo(-4f, -34f + dropY)
        lineTo(14f, -32f + dropY)
        lineTo(halfW + 4f, -12f + dropY)
        lineTo(halfW - 2f, -4f + dropY)
        lineTo(-halfW - 4f, -6f + dropY)
      }
      BikeStyle.NOVA -> {
        moveTo(-halfW - 8f, -10f + dropY)
        lineTo(-12f, -26f + dropY)
        lineTo(16f, -24f + dropY)
        lineTo(halfW + 8f, -8f + dropY)
        lineTo(12f, -14f + dropY)
        lineTo(-10f, -14f + dropY)
        close()
      }
    }
  }

  drawPathGlow(chassis, frameColor, underStroke, coreColor, width = 3.0f)

  // Poetic minimalist rider silhouette with fluttering painted scarf
  if (spec.style != BikeStyle.DRIFT && spec.style != BikeStyle.BUGGY) {
    withTransform({
      rotate(degrees = riderLean * 12f, pivot = Offset(-4f, -20f + dropY))
    }) {
      // Fluttering scarf ribbon in secondary/terracotta gold accent
      val flutter = sin(time * 9f) * 4f
      val scarf = Path().apply {
        moveTo(-3f, -36f + dropY)
        quadraticTo(-18f, -40f + dropY + flutter, -34f, -33f + dropY - flutter * 0.6f)
      }
      drawPath(
        path = scarf,
        color = palette.hazard.copy(alpha = 0.85f),
        style = Stroke(width = 3.2f, cap = StrokeCap.Round),
      )

      val rider = Path().apply {
        moveTo(-10f, -21f + dropY)
        lineTo(-2f, -37f + dropY)
        lineTo(13f, -26f + dropY)
        moveTo(-10f, -21f + dropY)
        lineTo(-1f, -12f + dropY)
        lineTo(-8f, -4f + dropY)
      }
      drawPathGlow(rider, frameColor, underStroke, coreColor, width = 2.4f)

      // Painterly head halo + fine-line helmet
      val headCenter = Offset(2f, -44f + dropY)
      drawCircle(color = palette.primary.copy(alpha = 0.16f), radius = 12f, center = headCenter)
      drawCircle(color = frameColor, radius = 6.2f, center = headCenter, style = Stroke(width = 2.8f))
      drawCircle(color = coreColor, radius = 6.2f, center = headCenter, style = Stroke(width = 1.1f))
    }
  }
}

private fun DrawScope.drawPaintedWheel(
  center: Offset,
  radius: Float,
  rotation: Float,
  frameColor: Color,
  underStroke: Color,
  coreColor: Color,
  style: BikeStyle,
) {
  // Subtle oil halo
  drawCircle(color = underStroke.copy(alpha = 0.20f), radius = radius + 5f, center = center)
  // Painted tire ring (outer edge strictly equals physics wheelRadius)
  val tireStroke = 4.2f
  val tireR = (radius - tireStroke * 0.5f).coerceAtLeast(2f)
  drawCircle(color = frameColor, radius = tireR, center = center, style = Stroke(width = tireStroke))
  // Sunlit highlight rim kept strictly inside the outer tire edge
  drawCircle(color = coreColor.copy(alpha = 0.92f), radius = tireR + 0.4f, center = center, style = Stroke(width = 1.3f))

  val innerR = if (style == BikeStyle.VOLT || style == BikeStyle.NOVA) tireR * 0.58f else tireR * 0.38f
  drawCircle(color = frameColor.copy(alpha = 0.65f), radius = innerR, center = center, style = Stroke(width = 1.5f))

  val spokes = if (style == BikeStyle.QUAD || style == BikeStyle.BUGGY) 4 else 3
  for (i in 0 until spokes) {
    val a = rotation + i * (2f * Math.PI.toFloat() / spokes)
    drawLine(
      color = coreColor.copy(alpha = 0.7f),
      start = Offset(center.x + cos(a) * (innerR * 0.35f), center.y + sin(a) * (innerR * 0.35f)),
      end = Offset(center.x + cos(a) * (tireR - 1.2f), center.y + sin(a) * (tireR - 1.2f)),
      strokeWidth = 1.3f,
      cap = StrokeCap.Round,
    )
  }
}

fun DrawScope.drawPathGlow(
  path: Path,
  color: Color,
  glowColor: Color,
  coreColor: Color,
  width: Float,
) {
  drawPath(
    path = path,
    color = glowColor.copy(alpha = 0.28f),
    style = Stroke(width = width * 2.9f, cap = StrokeCap.Round, join = StrokeJoin.Round),
  )
  drawPath(
    path = path,
    color = color.copy(alpha = 0.95f),
    style = Stroke(width = width * 1.25f, cap = StrokeCap.Round, join = StrokeJoin.Round),
  )
  drawPath(
    path = path,
    color = coreColor.copy(alpha = 0.92f),
    style = Stroke(width = width * 0.45f, cap = StrokeCap.Round, join = StrokeJoin.Round),
  )
}
