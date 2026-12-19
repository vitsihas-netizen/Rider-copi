package com.example.game

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

object TrackGenerator {

  private enum class ChunkType {
    WAVES,
    SKY_GAP,
    LOOP_DE_LOOP,
    HIGH_DROP,
    CRUMBLE_BRIDGE,
    SPIKE_GAUNTLET,
    MOVING_BRIDGE,
    TWIN_BOOST,
    BIG_AIR_ARCH,
  }

  fun createEndlessWorld(seed: Long = System.nanoTime()): TrackWorld {
    val world = TrackWorld()
    val rng = Random(seed)
    addStartRunway(world)
    repeat(5) {
      appendNextEndlessChunk(world, rng)
    }
    return world
  }

  fun createLevelWorld(level: LevelDef): TrackWorld {
    val world = TrackWorld()
    val rng = Random(level.number * 7919L + 1337L)
    addStartRunway(world)

    for (i in 0 until level.lengthChunks) {
      val type = chooseLevelChunk(level, i, rng)
      buildChunk(world, type, difficulty = level.difficulty, rng = rng)
    }

    val startX = world.lastX
    val startY = world.lastY
    addSmoothDrop(world, startX, startY, width = 260f, drop = 10f, steps = 6)
    val flatStart = world.lastX
    val flatY = world.lastY
    world.segments.add(
      TrackSegment(flatStart, flatY, flatStart + 540f, flatY, isFinish = true)
    )
    addGemLine(world, flatStart + 90f, flatY - 56f, 5, spacing = 75f)
    world.finishX = flatStart + 290f
    world.lastX = flatStart + 540f
    world.lastY = flatY
    updateDeathFloor(world)
    return world
  }

  fun ensureAhead(world: TrackWorld, targetX: Float, rng: Random) {
    if (world.finishX != null) return
    while (world.lastX < targetX) {
      val difficulty = when {
        world.chunksGenerated < 3 -> 1
        world.chunksGenerated < 7 -> 2
        world.chunksGenerated < 12 -> 3
        else -> 4
      }
      val type = chooseEndlessChunk(world.chunksGenerated, difficulty, rng)
      buildChunk(world, type, difficulty, rng)
    }
    updateDeathFloor(world)
  }

  fun pruneBehind(world: TrackWorld, minX: Float) {
    if (world.segments.size > 48) {
      world.segments.removeAll { it.x2 < minX }
    }
    world.loops.removeAll { it.cx + it.radius < minX - 200f }
    world.platforms.removeAll { it.baseX + it.width + it.ampX < minX - 200f }
    world.spikes.removeAll { it.x + it.width < minX - 100f }
    world.gems.removeAll { it.x < minX - 100f || it.collected }
  }

  private fun addStartRunway(world: TrackWorld) {
    val startX = -220f
    val y0 = 260f
    world.segments.add(TrackSegment(startX, y0, 260f, y0))
    addSmoothDrop(world, 260f, y0, width = 340f, drop = 105f, steps = 10, isBoost = true)
    addFlat(world, 180f)
    // Gentle welcoming jump
    addRampUp(world, width = 220f, rise = 90f, steps = 10, isBoost = true)
    val lipX = world.lastX
    val lipY = world.lastY
    addGemArc(world, lipX + 35f, lipY - 30f, width = 210f, peak = 110f, count = 4)
    val landX = lipX + 185f
    val landY = lipY + 42f
    addLandingSlope(world, landX, landY, width = 320f, drop = 105f, steps = 10)
    addFlat(world, 160f)
    updateDeathFloor(world)
  }

  private fun chooseEndlessChunk(idx: Int, difficulty: Int, rng: Random): ChunkType {
    if (idx == 0) return ChunkType.WAVES
    if (idx == 1) return ChunkType.CRUMBLE_BRIDGE
    if (idx == 2) return ChunkType.LOOP_DE_LOOP
    val pool = mutableListOf(
      ChunkType.WAVES,
      ChunkType.SKY_GAP,
      ChunkType.CRUMBLE_BRIDGE,
      ChunkType.LOOP_DE_LOOP,
      ChunkType.TWIN_BOOST,
      ChunkType.HIGH_DROP,
    )
    if (difficulty >= 2) {
      pool.add(ChunkType.SPIKE_GAUNTLET)
      pool.add(ChunkType.BIG_AIR_ARCH)
      pool.add(ChunkType.CRUMBLE_BRIDGE)
    }
    if (difficulty >= 3) {
      pool.add(ChunkType.MOVING_BRIDGE)
      pool.add(ChunkType.LOOP_DE_LOOP)
      pool.add(ChunkType.SKY_GAP)
    }
    return pool[rng.nextInt(pool.size)]
  }

  private fun chooseLevelChunk(level: LevelDef, index: Int, rng: Random): ChunkType {
    val candidates = mutableListOf(
      ChunkType.WAVES,
      ChunkType.SKY_GAP,
      ChunkType.CRUMBLE_BRIDGE,
      ChunkType.TWIN_BOOST,
    )
    if (level.hasLoops) {
      if (index == 1 || index == level.lengthChunks - 2) return ChunkType.LOOP_DE_LOOP
      candidates.add(ChunkType.LOOP_DE_LOOP)
    }
    if (level.hasSpikes && index >= 1) {
      candidates.add(ChunkType.SPIKE_GAUNTLET)
      if (index == 2 && !level.hasLoops) return ChunkType.SPIKE_GAUNTLET
    }
    if (level.hasMovingPlatforms && index >= 1) {
      if (index == level.lengthChunks / 2) return ChunkType.MOVING_BRIDGE
      candidates.add(ChunkType.MOVING_BRIDGE)
    }
    if (level.difficulty >= 2) {
      candidates.add(ChunkType.HIGH_DROP)
      candidates.add(ChunkType.BIG_AIR_ARCH)
    }
    return candidates[rng.nextInt(candidates.size)]
  }

  private fun appendNextEndlessChunk(world: TrackWorld, rng: Random) {
    val type = chooseEndlessChunk(world.chunksGenerated, difficulty = 1, rng = rng)
    buildChunk(world, type, difficulty = 1, rng = rng)
  }

  private fun buildChunk(world: TrackWorld, type: ChunkType, difficulty: Int, rng: Random) {
    world.chunksGenerated++
    when (type) {
      ChunkType.WAVES -> buildWaves(world, difficulty, rng)
      ChunkType.SKY_GAP -> buildSkyGap(world, difficulty, rng)
      ChunkType.LOOP_DE_LOOP -> buildLoopDeLoop(world, difficulty, rng)
      ChunkType.HIGH_DROP -> buildHighDrop(world, difficulty)
      ChunkType.CRUMBLE_BRIDGE -> buildCrumbleBridge(world, difficulty)
      ChunkType.SPIKE_GAUNTLET -> buildSpikeGauntlet(world, difficulty, rng)
      ChunkType.MOVING_BRIDGE -> buildMovingBridge(world, difficulty, rng)
      ChunkType.TWIN_BOOST -> buildTwinBoost(world, difficulty)
      ChunkType.BIG_AIR_ARCH -> buildBigAirArch(world, difficulty)
    }
  }

  private fun buildWaves(world: TrackWorld, difficulty: Int, rng: Random) {
    val startX = world.lastX
    val startY = world.lastY
    val waveCount = 2 + rng.nextInt(2)
    val waveLen = 380f - difficulty * 16f
    val amp = 72f + difficulty * 14f
    val stepsPerWave = 14
    var px = startX
    var py = startY

    for (w in 0 until waveCount) {
      for (i in 1..stepsPerWave) {
        val t = i.toFloat() / stepsPerWave
        val nx = startX + (w + t) * waveLen
        val ny = startY - sin(t * PI.toFloat() * 2f) * amp * 0.52f
        world.segments.add(TrackSegment(px, py, nx, ny, isBoost = t in 0.25f..0.45f))
        px = nx
        py = ny
      }
      addGemArc(world, startX + w * waveLen + waveLen * 0.1f, startY - amp * 0.85f, waveLen * 0.35f, 36f, 3)
    }
    world.lastX = px
    world.lastY = py
    addFlat(world, 150f)
  }

  /** Signature highlighted crumbling impasto bridge planks that shake and fall if you linger! */
  private fun buildCrumbleBridge(world: TrackWorld, difficulty: Int) {
    addFlat(world, 140f, isBoost = true)
    val startX = world.lastX
    val y = world.lastY
    val plankCount = 4 + (difficulty / 2)
    val plankWidth = 108f
    val plankGap = 10f
    val delay = (0.72f - (difficulty - 1) * 0.08f).coerceAtLeast(0.45f)

    var px = startX
    for (i in 0 until plankCount) {
      val groupId = world.nextId++
      world.segments.add(
        TrackSegment(
          x1 = px,
          y1 = y,
          x2 = px + plankWidth,
          y2 = y,
          isCollapsible = true,
          collapseDelay = delay,
          groupId = groupId,
        )
      )
      if (i % 2 == 0) {
        world.gems.add(GemNode(id = world.nextId++, x = px + plankWidth * 0.5f, y = y - 54f))
      }
      px += plankWidth + plankGap
    }
    world.lastX = px
    world.lastY = y
    // Solid wide safe catch platform right after the crumbling bridge
    addFlat(world, 220f, isBoost = true)
  }

  private fun buildSkyGap(world: TrackWorld, difficulty: Int, rng: Random) {
    addSmoothDrop(world, world.lastX, world.lastY, width = 260f, drop = 75f, steps = 8, isBoost = true)
    addFlat(world, 90f)
    addRampUp(world, width = 250f, rise = 120f + difficulty * 10f, steps = 11, isBoost = true)

    val lipX = world.lastX
    val lipY = world.lastY
    val gapWidth = 225f + difficulty * 30f + rng.nextFloat() * 45f
    addGemArc(world, lipX + 25f, lipY - 36f, gapWidth + 40f, peak = 150f, count = 5)

    val landX = lipX + gapWidth
    val landY = lipY + 42f
    addLandingSlope(world, landX, landY, width = 360f, drop = 115f, steps = 10)
    addFlat(world, 170f)
  }

  private fun buildLoopDeLoop(world: TrackWorld, difficulty: Int, rng: Random) {
    addSmoothDrop(world, world.lastX, world.lastY, width = 310f, drop = 115f, steps = 9, isBoost = true)
    addFlat(world, 240f, isBoost = true)

    val radius = 155f + (difficulty.coerceAtMost(3) - 1) * 18f + rng.nextInt(2) * 10f
    val entryX = world.lastX
    val entryY = world.lastY
    val cx = entryX
    val cy = entryY - radius

    world.loops.add(
      LoopObstacle(
        id = world.nextId++,
        cx = cx,
        cy = cy,
        radius = radius,
        entryX = entryX,
        entryY = entryY,
        minSpeed = 460f,
      )
    )

    val gemCount = 7
    for (i in 0 until gemCount) {
      val a = (PI * 0.5) - (i + 1) * (PI * 1.75 / (gemCount + 1))
      val gr = radius - 34f
      world.gems.add(
        GemNode(
          id = world.nextId++,
          x = cx + cos(a).toFloat() * gr,
          y = cy + sin(a).toFloat() * gr,
        )
      )
    }

    addFlat(world, 270f, isBoost = true)
    addRampUp(world, width = 180f, rise = 68f, steps = 8)
    val lipX = world.lastX
    val lipY = world.lastY
    addGemArc(world, lipX + 20f, lipY - 30f, 165f, 92f, 3)
    addLandingSlope(world, lipX + 145f, lipY + 40f, 270f, 95f, 8)
    addFlat(world, 150f)
  }

  private fun buildHighDrop(world: TrackWorld, difficulty: Int) {
    addRampUp(world, width = 200f, rise = 95f, steps = 8, isBoost = true)
    addFlat(world, 120f)
    // Highlighted crumbling ledge at top of drop 1!
    val cGroup = world.nextId++
    world.segments.add(
      TrackSegment(world.lastX, world.lastY, world.lastX + 130f, world.lastY, isCollapsible = true, collapseDelay = 0.65f, groupId = cGroup)
    )
    world.lastX += 130f
    val d1x = world.lastX + 150f
    val d1y = world.lastY + 130f + difficulty * 12f
    addGemArc(world, world.lastX + 20f, world.lastY - 25f, 130f, 65f, 3)
    addLandingSlope(world, d1x, d1y, width = 260f, drop = 70f, steps = 7)
    addFlat(world, 130f)
    val d2x = world.lastX + 175f
    val d2y = world.lastY + 140f + difficulty * 14f
    addGemArc(world, world.lastX + 20f, world.lastY - 25f, 155f, 75f, 4)
    addLandingSlope(world, d2x, d2y, width = 320f, drop = 90f, steps = 8, isBoost = true)
    addFlat(world, 170f)
  }

  private fun buildSpikeGauntlet(world: TrackWorld, difficulty: Int, rng: Random) {
    addFlat(world, 150f, isBoost = true)
    val clusterCount = if (difficulty >= 3) 2 else 1
    for (c in 0 until clusterCount) {
      addRampUp(world, width = 120f, rise = 46f, steps = 6, isBoost = true)
      val flatX = world.lastX
      val flatY = world.lastY
      val span = 300f + difficulty * 25f
      world.segments.add(TrackSegment(flatX, flatY + 42f, flatX + span, flatY + 42f))
      val spikeCount = 2 + (if (difficulty >= 3 && rng.nextBoolean()) 1 else 0)
      for (i in 0 until spikeCount) {
        val sx = flatX + 75f + i * 44f
        world.spikes.add(SpikeHazard(x = sx, y = flatY + 42f, width = 32f, height = 26f))
      }
      addGemArc(world, flatX + 10f, flatY - 40f, 190f, 82f, 4)
      world.lastX = flatX + span
      world.lastY = flatY + 42f
      addFlat(world, 150f)
    }
  }

  private fun buildMovingBridge(world: TrackWorld, difficulty: Int, rng: Random) {
    addFlat(world, 180f, isBoost = true)
    val gapStartX = world.lastX
    val gapY = world.lastY
    val platWidth = 185f - difficulty * 8f
    val horizontalMode = rng.nextBoolean()

    world.platforms.add(
      MovingPlatform(
        id = world.nextId++,
        baseX = gapStartX + 145f,
        baseY = gapY - if (horizontalMode) 0f else 18f,
        width = platWidth,
        ampX = if (horizontalMode) 45f else 0f,
        ampY = if (horizontalMode) 0f else 54f,
        speed = 1.9f + difficulty * 0.22f,
        phase = rng.nextFloat() * PI.toFloat() * 2f,
      )
    )
    addGemLine(world, gapStartX + 115f, gapY - 62f, 4, spacing = 64f)

    val landX = gapStartX + 145f + platWidth + 140f
    addLandingSlope(world, landX, gapY + 12f, width = 270f, drop = 80f, steps = 8)
    addFlat(world, 180f)
  }

  private fun buildTwinBoost(world: TrackWorld, difficulty: Int) {
    addSmoothDrop(world, world.lastX, world.lastY, width = 260f, drop = 95f, steps = 8, isBoost = true)
    addRampUp(world, width = 200f, rise = 95f, steps = 9, isBoost = true)
    val lip1X = world.lastX
    val lip1Y = world.lastY
    addGemArc(world, lip1X + 20f, lip1Y - 30f, 190f, 120f, 4)
    val land1X = lip1X + 165f
    addLandingSlope(world, land1X, lip1Y + 40f, width = 260f, drop = 90f, steps = 8, isBoost = true)
    addRampUp(world, width = 250f, rise = 135f + difficulty * 10f, steps = 11, isBoost = true)
    val lip2X = world.lastX
    val lip2Y = world.lastY
    addGemArc(world, lip2X + 35f, lip2Y - 40f, 280f, 185f, 6)
    val land2X = lip2X + 250f + difficulty * 22f
    addLandingSlope(world, land2X, lip2Y + 75f, width = 390f, drop = 140f, steps = 12)
    addFlat(world, 180f)
  }

  private fun buildBigAirArch(world: TrackWorld, difficulty: Int) {
    addSmoothDrop(world, world.lastX, world.lastY, width = 320f, drop = 120f, steps = 10, isBoost = true)
    addFlat(world, 110f, isBoost = true)
    addRampUp(world, width = 290f, rise = 155f + difficulty * 10f, steps = 13, isBoost = true)
    val lipX = world.lastX
    val lipY = world.lastY
    val gap = 295f + difficulty * 28f
    addGemArc(world, lipX + 30f, lipY - 42f, gap, peak = 200f, count = 6)
    addLandingSlope(world, lipX + gap, lipY + 78f, width = 420f, drop = 145f, steps = 12)
    addFlat(world, 180f)
  }

  private fun addFlat(world: TrackWorld, width: Float, isBoost: Boolean = false) {
    val sx = world.lastX
    val sy = world.lastY
    world.segments.add(TrackSegment(sx, sy, sx + width, sy, isBoost = isBoost))
    world.lastX = sx + width
  }

  private fun addSmoothDrop(
    world: TrackWorld,
    startX: Float,
    startY: Float,
    width: Float,
    drop: Float,
    steps: Int,
    isBoost: Boolean = false,
  ) {
    var px = startX
    var py = startY
    for (i in 1..steps) {
      val t = i.toFloat() / steps
      val smooth = 0.5f - 0.5f * cos(t * PI.toFloat())
      val nx = startX + width * t
      val ny = startY + drop * smooth
      world.segments.add(TrackSegment(px, py, nx, ny, isBoost = isBoost && t > 0.35f))
      px = nx
      py = ny
    }
    world.lastX = px
    world.lastY = py
  }

  private fun addRampUp(
    world: TrackWorld,
    width: Float,
    rise: Float,
    steps: Int,
    isBoost: Boolean = false,
  ) {
    val startX = world.lastX
    val startY = world.lastY
    var px = startX
    var py = startY
    for (i in 1..steps) {
      val t = i.toFloat() / steps
      val curve = t * t * (1.6f - 0.6f * t)
      val nx = startX + width * t
      val ny = startY - rise * curve
      world.segments.add(TrackSegment(px, py, nx, ny, isBoost = isBoost && t > 0.4f))
      px = nx
      py = ny
    }
    world.lastX = px
    world.lastY = py
  }

  private fun addLandingSlope(
    world: TrackWorld,
    startX: Float,
    startY: Float,
    width: Float,
    drop: Float,
    steps: Int,
    isBoost: Boolean = false,
  ) {
    var px = startX
    var py = startY
    for (i in 1..steps) {
      val t = i.toFloat() / steps
      val curve = sin(t * PI.toFloat() * 0.5f)
      val nx = startX + width * t
      val ny = startY + drop * curve
      world.segments.add(TrackSegment(px, py, nx, ny, isBoost = isBoost && t > 0.4f))
      px = nx
      py = ny
    }
    world.lastX = px
    world.lastY = py
  }

  private fun addGemArc(world: TrackWorld, startX: Float, baseY: Float, width: Float, peak: Float, count: Int) {
    for (i in 0 until count) {
      val t = if (count == 1) 0.5f else i.toFloat() / (count - 1)
      val gx = startX + width * t
      val gy = baseY - sin(t * PI.toFloat()) * peak
      world.gems.add(GemNode(id = world.nextId++, x = gx, y = gy))
    }
  }

  private fun addGemLine(world: TrackWorld, startX: Float, y: Float, count: Int, spacing: Float) {
    for (i in 0 until count) {
      world.gems.add(GemNode(id = world.nextId++, x = startX + i * spacing, y = y))
    }
  }

  private fun updateDeathFloor(world: TrackWorld) {
    val maxY = max(world.segments.maxOfOrNull { max(it.y1, it.y2) } ?: 600f, world.lastY)
    world.deathY = maxY + 480f
  }
}
