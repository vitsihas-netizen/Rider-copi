package com.example.game

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.example.ui.theme.NeonThemePalette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class GameCanvasRenderer(private val displayTypeface: Typeface?) {

  private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    typeface = displayTypeface ?: Typeface.SERIF
  }

  private val subTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    typeface = displayTypeface ?: Typeface.SERIF
  }

  private val haloStars = listOf(
    Triple(0.14f, 0.16f, 26f),
    Triple(0.36f, 0.11f, 18f),
    Triple(0.56f, 0.22f, 22f),
    Triple(0.72f, 0.14f, 16f),
    Triple(0.24f, 0.30f, 15f),
    Triple(0.47f, 0.34f, 13f),
    Triple(0.88f, 0.31f, 17f),
    Triple(0.08f, 0.36f, 14f),
  )

  private val motes = List(22) { idx ->
    Triple(
      ((idx * 173 + 29) % 1000) / 1000f,
      ((idx * 293 + 61) % 1000) / 1000f,
      1.6f + (idx % 3) * 0.9f,
    )
  }

  private val brushDash = PathEffect.dashPathEffect(floatArrayOf(34f, 14f, 18f, 16f), phase = 0f)
  private val swirlDash = PathEffect.dashPathEffect(floatArrayOf(46f, 18f, 22f, 18f), phase = 0f)
  private val plankDash = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), phase = 0f)

  fun drawWorld(
    scope: DrawScope,
    sim: GameSimulation,
    palette: NeonThemePalette,
    renderTick: Long,
  ) = with(scope) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return@with

    // 1. Rich painterly atmospheric sky
    drawRect(
      brush = Brush.verticalGradient(listOf(palette.bgTop, palette.bgBottom)),
      size = size,
    )
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(palette.horizonGlow.copy(alpha = 0.55f), Color.Transparent),
        center = Offset(w * 0.65f, h * 0.24f),
        radius = maxOf(w, h) * 0.68f,
      ),
      center = Offset(w * 0.65f, h * 0.24f),
      radius = maxOf(w, h) * 0.68f,
    )

    // 2. Subtle woven linen texture
    drawLinenGrain(palette)

    // 3. Swirling sky currents, halo stars, crescent moon, drifting golden motes
    drawSkySwirls(sim.cameraX, sim.time, palette)
    drawHaloStars(sim.cameraX, sim.time, palette)
    drawCrescentMoon(sim.time, palette)
    drawAmbientMotes(sim.cameraX, sim.time, palette)

    // 4. Gently swaying cypress trees & Saint-Rémy hills
    drawLandscapeSilhouettes(sim.cameraX, sim.time, palette)

    // 5. Dynamic velocity-aware world zoom
    val baseZoom = (minOf(w, h) / 620f).coerceIn(0.68f, 1.38f)
    val zoom = baseZoom * sim.cameraZoom
    val shakeX = if (sim.shakeIntensity > 0.1f) sin(renderTick * 1.9f) * sim.shakeIntensity else 0f
    val shakeY = if (sim.shakeIntensity > 0.1f) cos(renderTick * 2.3f) * sim.shakeIntensity else 0f

    withTransform({
      translate(left = w * 0.34f + shakeX, top = h * 0.56f + shakeY)
      scale(scaleX = zoom, scaleY = zoom, pivot = Offset.Zero)
      translate(left = -sim.cameraX, top = -sim.cameraY)
    }) {
      drawTrackSegments(sim, palette, w / zoom)
      drawLoops(sim, palette)
      drawMovingPlatforms(sim, palette)
      drawSpikes(sim, palette)

      sim.world.finishX?.let { fx ->
        val fy = sim.world.segments.lastOrNull()?.y2 ?: sim.bike.y
        drawFinishGate(fx, fy, sim.time, palette)
      }

      drawStarCollectibles(sim, palette)
      drawBrushTrail(sim, palette)

      // Poised airtime horizon tilt arc (only visible when soaring!)
      if (sim.bike.alive && !sim.bike.grounded && sim.bike.airTime > 0.14f && !sim.isDemoMode) {
        drawAirPoiseArc(sim, palette)
      }

      if (sim.bike.alive) {
        withTransform({
          translate(left = sim.bike.x, top = sim.bike.y)
          rotate(degrees = Math.toDegrees(sim.bike.angle.toDouble()).toFloat(), pivot = Offset.Zero)
        }) {
          val lean = (sim.bike.angularVel / 6.5f).coerceIn(-1f, 1f)
          drawNeonBike(
            spec = sim.bikeSpec,
            palette = palette,
            wheelRotation = sim.bike.wheelRotation,
            compression = sim.bike.compression,
            boostActive = sim.bike.speedBoostTimer > 0f,
            riderLean = lean,
            time = sim.time,
          )
        }
      }

      drawParticles(sim, palette)
      drawCallouts(sim, palette)
    }

    if (sim.flashAlpha > 0.01f) {
      val flashColor = if (sim.bike.alive) palette.primary else palette.hazard
      drawRect(color = flashColor.copy(alpha = sim.flashAlpha * 0.28f), size = size)
    }
  }

  private fun DrawScope.drawLinenGrain(palette: NeonThemePalette) {
    val w = size.width
    val h = size.height
    val step = 18f
    val lineColor = palette.accent.copy(alpha = 0.022f)
    var x = 0f
    while (x < w) {
      drawLine(lineColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
      x += step
    }
    var y = 0f
    while (y < h) {
      drawLine(lineColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
      y += step
    }
  }

  private fun DrawScope.drawSkySwirls(camX: Float, time: Float, palette: NeonThemePalette) {
    val w = size.width
    val h = size.height
    val drift = camX * 0.055f + time * 14f

    for (band in 0..1) {
      val baseY = h * (if (band == 0) 0.27f else 0.42f)
      val amp = if (band == 0) 42f else 28f
      val color = if (band == 0) palette.swirlA else palette.swirlB
      for (layer in 0..2) {
        val offsetY = (layer - 1) * 14f
        val alpha = if (layer == 1) 0.24f else 0.13f
        val path = Path()
        val steps = 36
        for (i in 0..steps) {
          val t = i.toFloat() / steps
          val px = t * (w + 140f) - 70f
          val phase = t * PI.toFloat() * 3.1f + drift * 0.0045f + band * 1.4f + layer * 0.16f
          val py = baseY + offsetY + sin(phase) * amp
          if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        drawPath(
          path = path,
          color = color.copy(alpha = alpha),
          style = Stroke(width = if (layer == 1) 7f else 4f, cap = StrokeCap.Round, pathEffect = swirlDash),
        )
      }
    }
  }

  private fun DrawScope.drawHaloStars(camX: Float, time: Float, palette: NeonThemePalette) {
    val w = size.width
    val h = size.height
    for ((idx, star) in haloStars.withIndex()) {
      val (sx, sy, haloR) = star
      val x = ((sx * w - camX * 0.04f) % w + w) % w
      val y = sy * h
      val pulse = 1f + sin(time * 1.8f + idx * 1.3f) * 0.07f
      val r = haloR * pulse

      drawCircle(
        color = palette.swirlB.copy(alpha = 0.16f),
        radius = r * 1.35f,
        center = Offset(x, y),
        style = Stroke(width = 3.2f, pathEffect = brushDash),
      )
      drawCircle(
        color = palette.primary.copy(alpha = 0.24f),
        radius = r * 0.78f,
        center = Offset(x, y),
        style = Stroke(width = 2.6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 9f))),
      )
      drawCircle(color = palette.gem.copy(alpha = 0.85f), radius = r * 0.22f, center = Offset(x, y))
      drawCircle(color = palette.accent, radius = r * 0.10f, center = Offset(x, y))
    }
  }

  private fun DrawScope.drawAmbientMotes(camX: Float, time: Float, palette: NeonThemePalette) {
    val w = size.width
    val h = size.height
    for ((idx, mote) in motes.withIndex()) {
      val (mx, my, r) = mote
      val x = ((mx * w - camX * 0.11f + sin(time * 0.7f + idx) * 22f) % w + w) % w
      val y = ((my * h + cos(time * 0.55f + idx * 1.7f) * 18f) % h + h) % h
      val alpha = 0.10f + 0.14f * ((sin(time * 1.9f + idx * 2.1f) + 1f) * 0.5f)
      drawCircle(color = palette.gem.copy(alpha = alpha), radius = r, center = Offset(x, y))
    }
  }

  private fun DrawScope.drawCrescentMoon(time: Float, palette: NeonThemePalette) {
    val w = size.width
    val h = size.height
    val cx = w * 0.83f
    val cy = h * 0.18f
    val baseR = minOf(w, h) * 0.056f
    val pulse = 1f + sin(time * 1.1f) * 0.04f

    drawCircle(
      color = palette.swirlA.copy(alpha = 0.22f),
      radius = baseR * 2.5f * pulse,
      center = Offset(cx, cy),
      style = Stroke(width = 6f, pathEffect = swirlDash),
    )
    drawCircle(
      color = palette.primary.copy(alpha = 0.28f),
      radius = baseR * 1.8f * pulse,
      center = Offset(cx, cy),
      style = Stroke(width = 4.5f, pathEffect = brushDash),
    )
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(palette.primary.copy(alpha = 0.32f), Color.Transparent),
        center = Offset(cx, cy),
        radius = baseR * 2.2f,
      ),
      radius = baseR * 2.2f,
      center = Offset(cx, cy),
    )
    drawCircle(color = palette.primary, radius = baseR, center = Offset(cx, cy))
    drawCircle(color = palette.bgTop.copy(alpha = 0.94f), radius = baseR * 0.80f, center = Offset(cx - baseR * 0.34f, cy - baseR * 0.22f))
    drawCircle(color = palette.accent.copy(alpha = 0.55f), radius = baseR, center = Offset(cx, cy), style = Stroke(width = 1.6f))
  }

  private fun DrawScope.drawLandscapeSilhouettes(camX: Float, time: Float, palette: NeonThemePalette) {
    val w = size.width
    val h = size.height

    val hills = Path().apply {
      moveTo(0f, h)
      val steps = 28
      for (i in 0..steps) {
        val t = i.toFloat() / steps
        val x = t * w
        val wave = sin(t * PI.toFloat() * 2.6f + camX * 0.00055f) * 34f +
          sin(t * PI.toFloat() * 5.2f + camX * 0.0009f) * 14f
        lineTo(x, h * 0.78f + wave)
      }
      lineTo(w, h)
      close()
    }
    drawPath(hills, color = palette.silhouette.copy(alpha = 0.42f))

    val spacing = 420f
    val shift = ((camX * 0.09f) % spacing + spacing) % spacing
    var cx = -shift + 120f
    while (cx < w + 120f) {
      val treeH = 115f + (sin(cx * 0.03f) * 18f)
      val baseY = h * 0.82f
      val sway = sin(time * 1.15f + cx * 0.01f) * 9f
      val cypress = Path().apply {
        moveTo(cx + sway, baseY - treeH)
        cubicTo(cx + 22f + sway * 0.4f, baseY - treeH * 0.62f, cx + 26f, baseY - treeH * 0.25f, cx + 12f, baseY + 80f)
        lineTo(cx - 12f, baseY + 80f)
        cubicTo(cx - 26f, baseY - treeH * 0.25f, cx - 22f + sway * 0.4f, baseY - treeH * 0.62f, cx + sway, baseY - treeH)
        close()
      }
      drawPath(cypress, color = palette.silhouette.copy(alpha = 0.62f))
      cx += spacing
    }
  }

  private fun DrawScope.drawTrackSegments(sim: GameSimulation, palette: NeonThemePalette, visibleW: Float) {
    val minX = sim.cameraX - visibleW * 0.9f
    val maxX = sim.cameraX + visibleW * 1.5f
    val fillBrush = Brush.verticalGradient(
      colors = listOf(palette.trackFill.copy(alpha = 0.92f), Color.Transparent),
      startY = sim.cameraY - 220f,
      endY = sim.cameraY + 620f,
    )

    for (seg in sim.world.segments) {
      if (seg.x2 < minX || seg.x1 > maxX) continue

      if (seg.isCollapsible) {
        if (seg.fallOffsetY > 820f) continue
        val progress = if (seg.triggered) (seg.collapseTimer / seg.collapseDelay).coerceIn(0f, 1f) else 0f
        val fadeAlpha = (1f - (seg.fallOffsetY / 720f)).coerceIn(0f, 1f)
        val plankColor = lerp(palette.secondary, palette.hazard, progress)
        val cx = (seg.x1 + seg.x2) * 0.5f + seg.shakeOffset
        val cy = (seg.y1 + seg.y2) * 0.5f + seg.fallOffsetY
        val halfW = (seg.x2 - seg.x1) * 0.5f

        withTransform({
          translate(cx, cy)
          rotate(degrees = Math.toDegrees(seg.fallTilt.toDouble()).toFloat(), pivot = Offset.Zero)
        }) {
          // Painted falling wooden/ochre plank slab
          drawRoundRect(
            color = palette.trackFill.copy(alpha = 0.92f * fadeAlpha),
            topLeft = Offset(-halfW, 0f),
            size = Size(halfW * 2f, 18f),
          )
          // Dashed amber warning undertone
          drawLine(
            color = plankColor.copy(alpha = 0.35f * fadeAlpha),
            start = Offset(-halfW + 4f, 10f),
            end = Offset(halfW - 4f, 10f),
            strokeWidth = 6f,
            cap = StrokeCap.Round,
            pathEffect = plankDash,
          )
          // Top riding highlight brushstroke
          drawLine(
            color = plankColor.copy(alpha = 0.95f * fadeAlpha),
            start = Offset(-halfW, 0f),
            end = Offset(halfW, 0f),
            strokeWidth = 6.2f,
            cap = StrokeCap.Round,
          )
          drawLine(
            color = palette.accent.copy(alpha = 0.85f * fadeAlpha),
            start = Offset(-halfW + 4f, -1f),
            end = Offset(halfW - 4f, -1f),
            strokeWidth = 1.6f,
            cap = StrokeCap.Round,
          )
          // Small corner rivets indicating breakable bridge plank
          drawCircle(color = palette.accent.copy(alpha = 0.7f * fadeAlpha), radius = 2.5f, center = Offset(-halfW + 10f, 9f))
          drawCircle(color = palette.accent.copy(alpha = 0.7f * fadeAlpha), radius = 2.5f, center = Offset(halfW - 10f, 9f))
        }
        continue
      }

      val slab = Path().apply {
        moveTo(seg.x1, seg.y1)
        lineTo(seg.x2, seg.y2)
        lineTo(seg.x2, seg.y2 + 240f)
        lineTo(seg.x1, seg.y1 + 240f)
        close()
      }
      drawPath(slab, brush = fillBrush)

      val edgeColor = when {
        seg.isFinish -> palette.accent
        seg.isBoost -> palette.primary
        else -> palette.primary
      }
      val underBrush = if (seg.isBoost) palette.swirlB else palette.primaryGlow

      drawLine(
        color = underBrush.copy(alpha = if (seg.isBoost) 0.50f else 0.40f),
        start = Offset(seg.x1, seg.y1 + 3f),
        end = Offset(seg.x2, seg.y2 + 3f),
        strokeWidth = if (seg.isBoost) 16f else 13f,
        cap = StrokeCap.Round,
      )
      drawLine(
        color = edgeColor,
        start = Offset(seg.x1, seg.y1),
        end = Offset(seg.x2, seg.y2),
        strokeWidth = 5.4f,
        cap = StrokeCap.Round,
      )
      drawLine(
        color = palette.accent.copy(alpha = 0.9f),
        start = Offset(seg.x1, seg.y1 - 1f),
        end = Offset(seg.x2, seg.y2 - 1f),
        strokeWidth = 1.7f,
        cap = StrokeCap.Round,
      )
    }
  }

  private fun DrawScope.drawAirPoiseArc(sim: GameSimulation, palette: NeonThemePalette) {
    val normAngle = ((sim.bike.angle + PI.toFloat()) % (2f * PI.toFloat())) - PI.toFloat()
    val poised = abs(normAngle) < 0.36f
    val arcColor = if (poised) palette.primary else palette.accent.copy(alpha = 0.35f)
    val r = 56f
    drawArc(
      color = arcColor.copy(alpha = if (poised) 0.55f else 0.24f),
      startAngle = -150f,
      sweepAngle = 120f,
      useCenter = false,
      topLeft = Offset(sim.bike.x - r, sim.bike.y - r),
      size = Size(r * 2f, r * 2f),
      style = Stroke(width = if (poised) 2.5f else 1.4f, cap = StrokeCap.Round),
    )
    // Delicate balance needle dot showing current tilt!
    val markerAngle = -PI.toFloat() * 0.5f + normAngle.coerceIn(-1.05f, 1.05f)
    drawCircle(
      color = if (poised) palette.primary else palette.accent.copy(alpha = 0.72f),
      radius = if (poised) 4.2f else 3f,
      center = Offset(sim.bike.x + cos(markerAngle) * r, sim.bike.y + sin(markerAngle) * r),
    )
  }

  private fun DrawScope.drawLoops(sim: GameSimulation, palette: NeonThemePalette) {
    val dash = PathEffect.dashPathEffect(floatArrayOf(28f, 16f), phase = -sim.time * 75f)
    for (loop in sim.world.loops) {
      val color = if (loop.completed) palette.accent else palette.primary
      val c = Offset(loop.cx, loop.cy)

      drawCircle(
        color = palette.primaryGlow.copy(alpha = 0.30f),
        radius = loop.radius + 7f,
        center = c,
        style = Stroke(width = 16f, pathEffect = swirlDash),
      )
      drawCircle(color = color.copy(alpha = 0.92f), radius = loop.radius, center = c, style = Stroke(6.5f))
      drawCircle(color = palette.accent, radius = loop.radius, center = c, style = Stroke(2.0f))
      drawCircle(
        color = color.copy(alpha = 0.42f),
        radius = loop.radius - 16f,
        center = c,
        style = Stroke(width = 2.4f, pathEffect = dash),
      )

      for (i in 0..2) {
        val ax = loop.entryX - 95f + i * 26f
        val ay = loop.entryY - 22f
        val pulse = 0.3f + 0.55f * ((sin(sim.time * 5.2f - i * 1.1f) + 1f) * 0.5f)
        val arrow = Path().apply {
          moveTo(ax - 7f, ay - 9f)
          lineTo(ax + 5f, ay)
          lineTo(ax - 7f, ay + 9f)
        }
        drawPath(arrow, color = palette.primary.copy(alpha = pulse), style = Stroke(2.8f, cap = StrokeCap.Round))
      }
    }
  }

  private fun DrawScope.drawMovingPlatforms(sim: GameSimulation, palette: NeonThemePalette) {
    for (plat in sim.world.platforms) {
      val px = plat.currentX(sim.time)
      val py = plat.currentY(sim.time)

      drawLine(
        color = palette.primary.copy(alpha = 0.22f),
        start = Offset(plat.baseX - plat.ampX + plat.width * 0.5f, plat.baseY - plat.ampY),
        end = Offset(plat.baseX + plat.ampX + plat.width * 0.5f, plat.baseY + plat.ampY),
        strokeWidth = 1.6f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)),
      )

      drawLine(
        color = palette.primaryGlow.copy(alpha = 0.42f),
        start = Offset(px, py + 3f),
        end = Offset(px + plat.width, py + 3f),
        strokeWidth = 15f,
        cap = StrokeCap.Round,
      )
      drawLine(
        color = palette.secondary,
        start = Offset(px, py),
        end = Offset(px + plat.width, py),
        strokeWidth = 5.6f,
        cap = StrokeCap.Round,
      )
      drawLine(
        color = palette.accent,
        start = Offset(px + 6f, py - 1f),
        end = Offset(px + plat.width - 6f, py - 1f),
        strokeWidth = 1.9f,
        cap = StrokeCap.Round,
      )
    }
  }

  private fun DrawScope.drawSpikes(sim: GameSimulation, palette: NeonThemePalette) {
    for (s in sim.world.spikes) {
      val p = Path().apply {
        moveTo(s.x - s.width * 0.5f, s.y)
        lineTo(s.x, s.y - s.height)
        lineTo(s.x + s.width * 0.5f, s.y)
        close()
      }
      drawPath(p, color = palette.silhouette.copy(alpha = 0.85f))
      drawPath(p, color = palette.hazard.copy(alpha = 0.40f), style = Stroke(width = 7f, join = StrokeJoin.Round))
      drawPath(p, color = palette.hazard, style = Stroke(width = 2.6f, join = StrokeJoin.Round))
      drawPath(p, color = palette.accent.copy(alpha = 0.65f), style = Stroke(width = 1.0f, join = StrokeJoin.Round))
    }
  }

  private fun DrawScope.drawStarCollectibles(sim: GameSimulation, palette: NeonThemePalette) {
    for (g in sim.world.gems) {
      if (g.collected) continue
      val hoverY = g.y + sin(sim.time * 3.4f + g.id) * 4.5f
      val pulse = 1f + sin(sim.time * 4.2f + g.id) * 0.1f
      val r = 13f * pulse

      drawCircle(
        color = palette.gem.copy(alpha = 0.25f),
        radius = r * 1.45f,
        center = Offset(g.x, hoverY),
        style = Stroke(width = 2.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))),
      )
      val star = Path().apply {
        moveTo(g.x, hoverY - r)
        quadraticTo(g.x + r * 0.2f, hoverY - r * 0.2f, g.x + r, hoverY)
        quadraticTo(g.x + r * 0.2f, hoverY + r * 0.2f, g.x, hoverY + r)
        quadraticTo(g.x - r * 0.2f, hoverY + r * 0.2f, g.x - r, hoverY)
        quadraticTo(g.x - r * 0.2f, hoverY - r * 0.2f, g.x, hoverY - r)
        close()
      }
      drawPath(star, color = palette.gem.copy(alpha = 0.92f))
      drawPath(star, color = palette.accent, style = Stroke(width = 1.2f))
    }
  }

  private fun DrawScope.drawFinishGate(x: Float, y: Float, time: Float, palette: NeonThemePalette) {
    val gateH = 195f
    drawLine(palette.primaryGlow.copy(alpha = 0.36f), Offset(x, y), Offset(x, y - gateH), strokeWidth = 18f)
    drawLine(palette.primary, Offset(x, y), Offset(x, y - gateH), strokeWidth = 4.5f)
    drawLine(palette.accent, Offset(x, y), Offset(x, y - gateH), strokeWidth = 1.6f)

    val cy = y - gateH - 26f + sin(time * 3f) * 5f
    drawCircle(color = palette.primary.copy(alpha = 0.28f), radius = 26f, center = Offset(x, cy), style = Stroke(width = 3f, pathEffect = brushDash))
    val diamond = Path().apply {
      moveTo(x, cy - 18f)
      lineTo(x + 18f, cy)
      lineTo(x, cy + 18f)
      lineTo(x - 18f, cy)
      close()
    }
    drawPath(diamond, color = palette.primary)
    drawPath(diamond, color = palette.accent, style = Stroke(width = 1.6f))
  }

  private fun DrawScope.drawBrushTrail(sim: GameSimulation, palette: NeonThemePalette) {
    if (sim.trail.size < 2) return
    val trailColor = if (sim.bike.speedBoostTimer > 0f) palette.primary else palette.swirlB
    for (i in 1 until sim.trail.size) {
      val a = sim.trail[i - 1]
      val b = sim.trail[i]
      val alpha = (1f - b.age / 0.42f).coerceIn(0f, 1f)
      drawLine(
        color = trailColor.copy(alpha = alpha * 0.52f),
        start = Offset(a.x, a.y),
        end = Offset(b.x, b.y),
        strokeWidth = 2f + alpha * 5.8f,
        cap = StrokeCap.Round,
      )
    }
  }

  private fun DrawScope.drawParticles(sim: GameSimulation, palette: NeonThemePalette) {
    for (p in sim.particles) {
      val t = (p.life / p.maxLife).coerceIn(0f, 1f)
      when (p.kind) {
        ParticleKind.SPARK -> {
          drawCircle(
            color = palette.primary.copy(alpha = t),
            radius = p.size * (0.4f + t * 0.6f),
            center = Offset(p.x, p.y),
          )
        }
        ParticleKind.DUST -> {
          drawCircle(
            color = palette.secondary.copy(alpha = t * 0.72f),
            radius = p.size * (0.6f + (1f - t) * 0.6f),
            center = Offset(p.x, p.y),
          )
        }
        ParticleKind.GEM_BURST -> {
          drawCircle(
            color = palette.gem.copy(alpha = t),
            radius = p.size * (0.5f + t * 0.5f),
            center = Offset(p.x, p.y),
          )
        }
        ParticleKind.RING -> {
          val radius = p.size * (1f - t * 0.72f)
          drawCircle(
            color = palette.primary.copy(alpha = t * 0.72f),
            radius = radius,
            center = Offset(p.x, p.y),
            style = Stroke(width = 3.8f * t, pathEffect = brushDash),
          )
        }
        ParticleKind.SHARD -> {
          withTransform({
            translate(p.x, p.y)
            rotate(degrees = Math.toDegrees(p.angle.toDouble()).toFloat(), pivot = Offset.Zero)
          }) {
            val s = p.size
            drawRoundRect(
              color = (if (p.angle.toInt() % 2 == 0) palette.primary else palette.swirlA).copy(alpha = t * 0.85f),
              topLeft = Offset(-s, -s * 0.35f),
              size = Size(s * 2f, s * 0.7f),
            )
          }
        }
      }
    }
  }

  private fun DrawScope.drawCallouts(sim: GameSimulation, palette: NeonThemePalette) {
    for (c in sim.callouts) {
      val t = (c.life / c.maxLife).coerceIn(0f, 1f)
      val alpha = (t * 255).toInt().coerceIn(0, 255)
      textPaint.textSize = if (c.isPerfect) 42f else 34f
      textPaint.color = (if (c.isPerfect) palette.primary else palette.accent).toArgb()
      textPaint.alpha = alpha
      drawContext.canvas.nativeCanvas.drawText(c.text, c.x, c.y, textPaint)

      c.subtext?.let { sub ->
        subTextPaint.textSize = 24f
        subTextPaint.color = palette.accent.toArgb()
        subTextPaint.alpha = (alpha * 0.85f).toInt()
        drawContext.canvas.nativeCanvas.drawText(sub, c.x, c.y + 30f, subTextPaint)
      }
    }
  }
}
