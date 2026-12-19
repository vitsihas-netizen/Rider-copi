package com.example.game

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

interface PhysicsEvents {
  fun onGem(totalInRun: Int, value: Int)
  fun onFlip(flips: Int, perfect: Boolean, bonusPoints: Int)
  fun onPerfectLanding(bonusPoints: Int)
  fun onLoopComplete(bonusPoints: Int)
  fun onSegmentCollapse()
  fun onCrash()
  fun onLevelComplete()
}

class GameSimulation(
  var bikeSpec: BikeSpec = BikeCatalog.first(),
  var events: PhysicsEvents? = null,
) {
  companion object {
    const val GRAVITY = 1480f
    const val FIXED_DT = 1f / 120f
    private const val MAX_ANGLE_DIFF_SAFE = 1.52f     // ~87 deg — settles smoothly via spring instead of snapping!
    private const val MAX_ANGLE_DIFF_PERFECT = 0.36f  // ~20.6 deg poised landing
    private const val FLIP_RAD_THRESHOLD = 4.75f      // generous crisp flip detection
    private const val FULL_TURN = (2.0 * PI).toFloat()
    const val TRACK_HALF_STROKE = 3.1f                // clears track (5.4), platform (5.6), and plank (6.2) top edges
    const val LOOP_HALF_STROKE = 3.25f                // clears loop inner stroke (6.5) edge
  }

  private fun contactRadius(): Float = bikeSpec.wheelRadius + TRACK_HALF_STROKE

  var world: TrackWorld = TrackGenerator.createEndlessWorld()
  val bike = BikeState()
  val particles = mutableListOf<Particle>()
  val callouts = mutableListOf<FloatingCallout>()
  val trail = mutableListOf<TrailPoint>()

  var time: Float = 0f
  var score: Int = 0
  var distanceScoreBase: Float = 0f
  var runGems: Int = 0
  var runFlips: Int = 0
  var comboCount: Int = 0
  var cameraX: Float = 0f
  var cameraY: Float = 0f
  var cameraZoom: Float = 1f
  var shakeIntensity: Float = 0f
  var flashAlpha: Float = 0f
  var hitstopTimer: Float = 0f
  var slowMoFactor: Float = 1f
  var crashedTimer: Float = 0f
  var isDemoMode: Boolean = false
  var isLevelComplete: Boolean = false

  private var accumulator = 0f
  private var rng = Random(System.nanoTime())
  private var midAirSpinsAnnounced = 0
  private var trailEmitTimer = 0f

  fun resetEndless(demo: Boolean = false) {
    isDemoMode = demo
    isLevelComplete = false
    rng = Random(System.nanoTime())
    world = TrackGenerator.createEndlessWorld(rng.nextLong())
    resetCommon()
  }

  fun resetLevel(level: LevelDef) {
    isDemoMode = false
    isLevelComplete = false
    rng = Random(level.number * 9973L)
    world = TrackGenerator.createLevelWorld(level)
    resetCommon()
  }

  private fun resetCommon() {
    bike.x = 60f
    bike.y = 260f - contactRadius()
    bike.vx = if (isDemoMode) 420f else 0f
    bike.vy = 0f
    bike.angle = 0f
    bike.angularVel = 0f
    bike.grounded = true
    bike.wheelRotation = 0f
    bike.compression = 0f
    bike.compressionVel = 0f
    bike.landingSettleTimer = 0f
    bike.airTime = 0f
    bike.cumulativeFlipRad = 0f
    bike.activeLoopId = null
    bike.loopAngle = 0f
    bike.loopSpeed = 0f
    bike.lastLoopIdExited = -1
    bike.speedBoostTimer = 0f
    bike.alive = true

    particles.clear()
    callouts.clear()
    trail.clear()
    time = 0f
    score = 0
    distanceScoreBase = 0f
    runGems = 0
    runFlips = 0
    comboCount = 0
    hitstopTimer = 0f
    slowMoFactor = 1f
    crashedTimer = 0f
    shakeIntensity = 0f
    flashAlpha = 0f
    accumulator = 0f
    midAirSpinsAnnounced = 0
    trailEmitTimer = 0f

    cameraX = bike.x + 220f
    cameraY = bike.y - 60f
    cameraZoom = 1f
  }

  /** Legacy single-bool convenience overload used by tests */
  fun stepFrame(frameDt: Float, holdingInput: Boolean) {
    stepFrame(frameDt, leftHeld = false, rightHeld = holdingInput)
  }

  fun stepFrame(frameDt: Float, leftHeld: Boolean, rightHeld: Boolean) {
    val clampedDt = frameDt.coerceIn(0f, 0.05f)

    shakeIntensity = (shakeIntensity - clampedDt * 28f).coerceAtLeast(0f)
    flashAlpha = (flashAlpha - clampedDt * 3.4f).coerceAtLeast(0f)

    if (!bike.alive) {
      crashedTimer += clampedDt
      slowMoFactor = 0.42f
      updateCollapsibleSegments(clampedDt * 0.5f)
      updateParticles(clampedDt * 0.65f)
      updateCallouts(clampedDt)
      if (isDemoMode && crashedTimer > 0.6f) {
        resetEndless(demo = true)
      }
      return
    }

    if (hitstopTimer > 0f) {
      hitstopTimer = (hitstopTimer - clampedDt).coerceAtLeast(0f)
      updateParticles(clampedDt * 0.4f)
      updateCallouts(clampedDt)
      return
    }

    val effectiveDt = clampedDt * slowMoFactor
    accumulator += effectiveDt
    val (effLeft, effRight) = if (isDemoMode) computeDemoInput() else (leftHeld to rightHeld)

    var subSteps = 0
    while (accumulator >= FIXED_DT && subSteps < 10) {
      fixedStep(FIXED_DT, effLeft, effRight)
      accumulator -= FIXED_DT
      subSteps++
    }

    TrackGenerator.ensureAhead(world, bike.x + 2400f, rng)
    TrackGenerator.pruneBehind(world, bike.x - 1400f)

    // Smooth predictive camera framing + dynamic zoom on speed & big air
    val speedFactor = (abs(bike.vx) / 920f).coerceIn(0f, 1f)
    val airFactor = if (bike.grounded) 0f else (bike.airTime * 0.65f).coerceIn(0f, 1f)
    val lookAheadX = (if (bike.vx >= -40f) 175f else -60f) + speedFactor * 145f
    val lookAheadY = -58f + (bike.vy * 0.075f).coerceIn(-68f, 76f)
    val targetCamX = bike.x + lookAheadX
    val targetCamY = bike.y + lookAheadY
    val targetZoom = (1.03f - speedFactor * 0.13f - airFactor * 0.08f).coerceIn(0.82f, 1.05f)

    val followX = 1f - exp(-clampedDt * 7.8f)
    val followY = 1f - exp(-clampedDt * 5.0f)
    val followZ = 1f - exp(-clampedDt * 2.8f)
    cameraX += (targetCamX - cameraX) * followX
    cameraY += (targetCamY - cameraY) * followY
    cameraZoom += (targetZoom - cameraZoom) * followZ

    updateParticles(clampedDt)
    updateCallouts(clampedDt)
    updateTrail(clampedDt)
  }

  private fun computeDemoInput(): Pair<Boolean, Boolean> {
    if (bike.activeLoopId != null) return false to true
    if (bike.grounded) return false to true
    val normAngle = normalizeAngle(bike.angle)
    val predictedDrop = findGroundBelow(bike.x + bike.vx * 0.18f, bike.y)?.y ?: (bike.y + 400f)
    val height = predictedDrop - bike.y
    if (height > 145f && bike.vy < 180f) return false to true // effortless backflip on Right!
    // Level out using Left or Right smoothly
    return when {
      normAngle > 0.2f -> false to true
      normAngle < -0.2f -> true to false
      else -> false to false
    }
  }

  private fun fixedStep(dt: Float, leftHeld: Boolean, rightHeld: Boolean) {
    time += dt

    // Critically damped asymmetric suspension spring (soft compress, firm rebound)
    val k = 195f
    val c = if (bike.compressionVel > 0f) 18f else 28f
    val springAccel = -k * bike.compression - c * bike.compressionVel
    bike.compressionVel += springAccel * dt
    bike.compression = (bike.compression + bike.compressionVel * dt).coerceIn(-0.08f, 1.0f)

    if (bike.landingSettleTimer > 0f) {
      bike.landingSettleTimer = (bike.landingSettleTimer - dt).coerceAtLeast(0f)
    }
    if (bike.speedBoostTimer > 0f) {
      bike.speedBoostTimer = (bike.speedBoostTimer - dt).coerceAtLeast(0f)
    }

    updateCollapsibleSegments(dt)

    if (bike.activeLoopId != null) {
      stepInLoop(dt, leftHeld, rightHeld)
    } else {
      stepNormal(dt, leftHeld, rightHeld)
    }

    if (!bike.alive) return

    val speed = hypot(bike.vx, bike.vy)
    val dir = if (bike.vx >= -5f) 1f else -1f
    bike.wheelRotation += dir * (speed / bikeSpec.wheelRadius) * dt

    if (!isDemoMode && !isLevelComplete && bike.x > distanceScoreBase) {
      val deltaPts = ((bike.x - distanceScoreBase) / 140f).toInt()
      if (deltaPts > 0) {
        score += deltaPts
        distanceScoreBase += deltaPts * 140f
      }
    }

    checkGems()
    if (!isDemoMode) {
      checkSpikes()
    }

    val finishX = world.finishX
    if (finishX != null && !isLevelComplete && bike.x >= finishX) {
      isLevelComplete = true
      slowMoFactor = 0.35f
      spawnBurst(bike.x, bike.y - 20f, 36, ParticleKind.GEM_BURST, 460f)
      addCallout("COMPLETE", null, bike.x, bike.y - 78f, true)
      events?.onLevelComplete()
    }

    if (bike.y > world.deathY) {
      if (isDemoMode) {
        resetEndless(demo = true)
      } else {
        triggerCrash()
      }
    }

    trailEmitTimer += dt
    if (trailEmitTimer >= 0.014f && speed > 130f) {
      trailEmitTimer = 0f
      val rearX = bike.x - cos(bike.angle) * (bikeSpec.wheelbase * 0.48f)
      val rearY = bike.y - sin(bike.angle) * (bikeSpec.wheelbase * 0.48f)
      trail.add(TrailPoint(rearX, rearY, 0f))
      if (trail.size > 46) trail.removeAt(0)
    }
  }

  private fun updateCollapsibleSegments(dt: Float) {
    for (i in world.segments.indices) {
      val seg = world.segments[i]
      if (!seg.isCollapsible || !seg.triggered) continue

      if (!seg.fallen) {
        val nextTimer = seg.collapseTimer + dt
        val progress = (nextTimer / seg.collapseDelay).coerceIn(0f, 1f)
        val shake = sin(nextTimer * 56f) * (1.5f + progress * 4.2f)

        // Shed subtle golden impasto dust flecks while trembling!
        if (rng.nextFloat() < 0.25f + progress * 0.35f) {
          val rx = seg.x1 + rng.nextFloat() * (seg.x2 - seg.x1)
          particles.add(
            Particle(
              x = rx,
              y = seg.y1 + 4f,
              vx = (rng.nextFloat() - 0.5f) * 45f,
              vy = 40f + rng.nextFloat() * 80f,
              life = 0.45f,
              maxLife = 0.45f,
              size = 2.6f + rng.nextFloat() * 2.2f,
              kind = ParticleKind.DUST,
            )
          )
        }

        if (nextTimer >= seg.collapseDelay) {
          world.segments[i] = seg.copy(
            collapseTimer = nextTimer,
            fallen = true,
            fallVelocityY = 95f,
            shakeOffset = 0f,
          )
          if (!isDemoMode) {
            events?.onSegmentCollapse()
            shakeIntensity = maxOf(shakeIntensity, 4.5f)
          }
          // Crumble dust burst along underside of plank
          spawnBurst((seg.x1 + seg.x2) * 0.5f, seg.y1 + 6f, 10, ParticleKind.DUST, 170f)
        } else {
          world.segments[i] = seg.copy(
            collapseTimer = nextTimer,
            shakeOffset = shake,
          )
        }
      } else {
        // Already detached — plunge dramatically under gravity with gentle tilt!
        if (seg.fallOffsetY < 900f) {
          val newVy = seg.fallVelocityY + GRAVITY * 0.88f * dt
          val tiltDir = if (seg.groupId % 2 == 0) 1f else -1f
          world.segments[i] = seg.copy(
            fallOffsetY = seg.fallOffsetY + newVy * dt,
            fallVelocityY = newVy,
            fallTilt = seg.fallTilt + tiltDir * dt * 1.15f,
          )
        }
      }
    }
  }

  private fun stepInLoop(dt: Float, leftHeld: Boolean, rightHeld: Boolean) {
    val loopIdx = world.loops.indexOfFirst { it.id == bike.activeLoopId }
    if (loopIdx == -1) {
      bike.activeLoopId = null
      return
    }
    val loop = world.loops[loopIdx]

    val sinA = sin(bike.loopAngle)
    val cosA = cos(bike.loopAngle)
    val gravityTangential = -GRAVITY * cosA * 0.48f
    val boostMult = if (bike.speedBoostTimer > 0f) 1.24f else 1.0f
    val engineAccel = when {
      rightHeld && !leftHeld -> bikeSpec.acceleration * 1.48f * boostMult
      leftHeld && !rightHeld -> -bikeSpec.acceleration * 1.25f
      else -> -210f
    }
    val maxLoopSpeed = bikeSpec.maxSpeed * 1.26f

    bike.loopSpeed = (bike.loopSpeed + (engineAccel + gravityTangential) * dt)
      .coerceIn(-220f, maxLoopSpeed)

    // Back out gently if player holds reverse near entry
    if (bike.loopAngle > (PI * 0.5).toFloat() && bike.loopSpeed < 0f) {
      bike.activeLoopId = null
      bike.x = loop.entryX - 24f
      bike.y = loop.entryY - contactRadius()
      bike.vx = bike.loopSpeed
      bike.vy = 0f
      bike.angle = 0f
      return
    }

    val nearTop = bike.loopAngle < -0.35f && bike.loopAngle > -2.75f
    if (nearTop && abs(bike.loopSpeed) < 200f && !rightHeld) {
      bike.activeLoopId = null
      bike.grounded = false
      bike.lastLoopIdExited = loop.id
      bike.vx = sinA * bike.loopSpeed
      bike.vy = -cosA * bike.loopSpeed + 40f
      return
    }
    if (rightHeld && bike.loopSpeed in 0f..540f) {
      bike.loopSpeed = (bike.loopSpeed + 680f * dt).coerceAtMost(maxLoopSpeed)
    }

    val rideR = (loop.radius - bikeSpec.wheelRadius - LOOP_HALF_STROKE).coerceAtLeast(16f)
    val dTheta = (bike.loopSpeed / rideR) * dt
    bike.loopAngle -= dTheta

    bike.x = loop.cx + cos(bike.loopAngle) * rideR
    bike.y = loop.cy + sin(bike.loopAngle) * rideR
    bike.angle = bike.loopAngle - (PI * 0.5).toFloat()
    bike.vx = sin(bike.loopAngle) * bike.loopSpeed
    bike.vy = -cos(bike.loopAngle) * bike.loopSpeed
    bike.grounded = true
    bike.angularVel = 0f

    if (rng.nextFloat() < 0.35f) {
      particles.add(
        Particle(
          x = loop.cx + cos(bike.loopAngle) * loop.radius,
          y = loop.cy + sin(bike.loopAngle) * loop.radius,
          vx = -bike.vx * 0.14f + (rng.nextFloat() - 0.5f) * 75f,
          vy = -bike.vy * 0.14f + (rng.nextFloat() - 0.5f) * 75f,
          life = 0.25f,
          maxLife = 0.25f,
          size = 3f,
          kind = ParticleKind.SPARK,
        )
      )
    }

    if (bike.loopAngle <= -(1.5 * PI).toFloat()) {
      bike.activeLoopId = null
      bike.lastLoopIdExited = loop.id
      bike.x = loop.entryX + 16f
      bike.y = loop.entryY - contactRadius()
      bike.vx = maxOf(bike.loopSpeed * 1.06f, 640f)
      bike.vy = 0f
      bike.angle = 0f
      bike.speedBoostTimer = 0.9f
      bike.compression = 0.45f
      if (!loop.completed) {
        world.loops[loopIdx] = loop.copy(completed = true)
        if (!isDemoMode) {
          score += 2
          spawnRing(bike.x, bike.y, 120f)
          spawnBurst(bike.x, bike.y, 16, ParticleKind.SPARK, 340f)
          addCallout("ORBIT", "+2", bike.x, bike.y - 72f, true)
          events?.onLoopComplete(2)
        }
      }
    }
  }

  private fun stepNormal(dt: Float, leftHeld: Boolean, rightHeld: Boolean) {
    // Check loop entry when moving forward briskly
    if (bike.grounded && bike.vx > 220f && !leftHeld) {
      for (loop in world.loops) {
        if (!loop.completed &&
          loop.id != bike.lastLoopIdExited &&
          abs(bike.x - loop.entryX) < 38f &&
          abs((bike.y + bikeSpec.wheelRadius) - loop.entryY) < 42f
        ) {
          bike.activeLoopId = loop.id
          bike.loopAngle = (PI * 0.5).toFloat()
          bike.loopSpeed = maxOf(hypot(bike.vx, bike.vy), 560f)
          return
        }
      }
    }

    val boostMult = if (bike.speedBoostTimer > 0f) 1.24f else 1.0f
    val maxV = bikeSpec.maxSpeed * boostMult

    if (bike.grounded) {
      val support = computeBikeSupport(bike.x, bike.y, bike.angle, prevBikeY = bike.y)
      if (support != null && (support.maxBikeY - bike.y) in -42f..32f) {
        // Trigger collapsible highlighted plank immediately upon contact of either wheel!
        for (segIdx in support.touchedSegments) {
          if (segIdx >= 0) {
            val seg = world.segments[segIdx]
            if (seg.isCollapsible && !seg.triggered && !isDemoMode) {
              world.segments[segIdx] = seg.copy(triggered = true)
            }
          }
        }

        val slopeAngle = support.hit.angle
        val cosS = cos(slopeAngle)
        val sinS = sin(slopeAngle)
        var tangentSpeed = bike.vx * cosS + bike.vy * sinS
        val gravityAlong = GRAVITY * sinS * 0.72f
        val boostPad = if (support.hit.isBoost && rightHeld) 390f else 0f

        val driveAccel = when {
          rightHeld && leftHeld -> -tangentSpeed * 6.5f // balanced dual-press brake
          rightHeld -> bikeSpec.acceleration * boostMult + boostPad
          leftHeld -> {
            if (tangentSpeed > 30f) -bikeSpec.acceleration * 1.45f // crisp brake
            else -bikeSpec.acceleration * 0.92f // smooth reverse!
          }
          else -> {
            if (abs(tangentSpeed) > 12f) -kotlin.math.sign(tangentSpeed) * 240f
            else -tangentSpeed * 8f
          }
        }

        tangentSpeed = (tangentSpeed + (driveAccel + gravityAlong) * dt)
          .coerceIn(-bikeSpec.reverseSpeed, maxV)

        // Allow reversing smoothly backwards down track (guard behind start)
        if (bike.x < -170f && tangentSpeed < 0f) tangentSpeed = 0f

        val lookDir = if (tangentSpeed >= 0f) 26f else -26f
        val nextAhead = findWheelSupport(bike.x + cosS * lookDir, support.hit.y - contactRadius() + sinS * lookDir, support.hit.y - contactRadius())
        val crestDrop = tangentSpeed > 320f && (nextAhead == null || nextAhead.angle - slopeAngle > 0.28f)

        bike.x += cosS * tangentSpeed * dt
        bike.vx = cosS * tangentSpeed
        bike.vy = sinS * tangentSpeed

        // Critically damped rotational spring: smoothly rocks bike flat onto slope (zero teleport snap!)
        val diff = normalizeAngle(slopeAngle - bike.angle)
        val omega = if (bike.landingSettleTimer > 0f) 15.5f else 21.0f
        val rotAccel = (omega * omega) * diff - (2f * omega) * bike.angularVel
        bike.angularVel = (bike.angularVel + rotAccel * dt).coerceIn(-12f, 12f)
        bike.angle += bike.angularVel * dt

        // Re-solve exact two-wheel clearance after moving & rotating so NO tire EVER dips underground
        val postSupport = computeBikeSupport(bike.x, bike.y, bike.angle, prevBikeY = support.maxBikeY)
        bike.y = postSupport?.maxBikeY ?: support.maxBikeY

        if (support.hit.isBoost && rightHeld && rng.nextFloat() < 0.28f) {
          particles.add(
            Particle(
              x = bike.x - cosS * 20f,
              y = support.hit.y - 3f,
              vx = -cosS * 170f + (rng.nextFloat() - 0.5f) * 60f,
              vy = -55f - rng.nextFloat() * 70f,
              life = 0.22f,
              maxLife = 0.22f,
              size = 2.8f,
              kind = ParticleKind.SPARK,
            )
          )
        }

        if (crestDrop) {
          bike.grounded = false
          bike.airTime = 0f
          bike.cumulativeFlipRad = 0f
          bike.landingSettleTimer = 0f
          midAirSpinsAnnounced = 0
          // Smooth launch kick on upward ramps so flips soar beautifully
          if (slopeAngle < -0.14f && tangentSpeed > 280f) {
            bike.vy -= 68f
          }
        }
      } else {
        bike.grounded = false
        bike.airTime = 0f
        bike.cumulativeFlipRad = 0f
        bike.landingSettleTimer = 0f
        midAirSpinsAnnounced = 0
      }
    } else {
      // Airborne ballistic + responsive Rider-style flips!
      // RIGHT = BACKFLIP (CCW, nose pulls up — seamless when holding gas off a ramp!)
      // LEFT  = ROTATE FORWARD / RECOVER (CW, nose tips down to correct an over-rotation!)
      bike.airTime += dt
      bike.vy += GRAVITY * dt
      bike.vx *= (1f - dt * 0.05f)

      when {
        leftHeld && rightHeld -> {
          // Both held: rapid poise stabilizer brake!
          bike.angularVel *= exp(-dt * 14f)
        }
        rightHeld -> {
          bike.angularVel -= bikeSpec.airTorque * dt
        }
        leftHeld -> {
          bike.angularVel += bikeSpec.airTorque * dt
        }
        else -> {
          // Released: silky exponential damping slows spin cleanly
          bike.angularVel *= exp(-dt * 6.5f)
        }
      }
      bike.angularVel = bike.angularVel.coerceIn(-bikeSpec.maxSpin, bikeSpec.maxSpin)

      val dAngle = bike.angularVel * dt
      bike.angle += dAngle
      bike.cumulativeFlipRad += dAngle

      val completedSpinsNow = (abs(bike.cumulativeFlipRad) / FULL_TURN).toInt()
      if (completedSpinsNow > midAirSpinsAnnounced && !isDemoMode) {
        midAirSpinsAnnounced = completedSpinsNow
        spawnRing(bike.x, bike.y, 76f)
        spawnBurst(bike.x, bike.y, 10, ParticleKind.SPARK, 250f)
      }

      val prevBikeY = bike.y
      bike.x += bike.vx * dt
      bike.y += bike.vy * dt

      // Check both wheels & center with true surface-normal velocity so tires NEVER slice into uphill ramps
      val landingSupport = computeBikeSupport(bike.x, bike.y, bike.angle, prevBikeY = prevBikeY)
      if (landingSupport != null) {
        val hitAngle = landingSupport.hit.angle
        val vNormal = cos(hitAngle) * bike.vy - sin(hitAngle) * bike.vx // > 0 means approaching surface
        val crossedFromAbove = prevBikeY <= landingSupport.maxBikeY + 26f && bike.y >= landingSupport.maxBikeY - 1.5f
        if (vNormal >= -25f && crossedFromAbove) {
          handleLanding(landingSupport)
        } else if (bike.y > landingSupport.maxBikeY) {
          // Hard zero-penetration clamp even if rotating near ground while launching upward
          bike.y = landingSupport.maxBikeY
          if (vNormal > 0f) {
            val cosS = cos(hitAngle)
            val sinS = sin(hitAngle)
            val tangentSpeed = bike.vx * cosS + bike.vy * sinS
            bike.vx = cosS * tangentSpeed
            bike.vy = sinS * tangentSpeed
          }
        }
      }
    }
  }

  private fun handleLanding(support: BikeSupport) {
    val hit = support.hit
    // Trigger collapsible plank on landing of either wheel!
    for (segIdx in support.touchedSegments) {
      if (segIdx >= 0) {
        val seg = world.segments[segIdx]
        if (seg.isCollapsible && !seg.triggered && !isDemoMode) {
          world.segments[segIdx] = seg.copy(triggered = true)
        }
      }
    }

    val angleDiff = abs(normalizeAngle(bike.angle - hit.angle))

    if (!isDemoMode && angleDiff > MAX_ANGLE_DIFF_SAFE) {
      bike.y = support.maxBikeY
      triggerCrash()
      return
    }

    bike.grounded = true
    bike.y = support.maxBikeY
    val speed = hypot(bike.vx, bike.vy)
    val cosS = cos(hit.angle)
    val sinS = sin(hit.angle)
    val tangentSpeed = (bike.vx * cosS + bike.vy * sinS).coerceIn(-bikeSpec.reverseSpeed, bikeSpec.maxSpeed * 1.24f)

    val totalFlip = abs(bike.cumulativeFlipRad)
    val flips = ((totalFlip + (FULL_TURN - FLIP_RAD_THRESHOLD)) / FULL_TURN).toInt()
    val isPerfect = bike.airTime > 0.34f && angleDiff <= MAX_ANGLE_DIFF_PERFECT

    // Drive asymmetric spring compression on touchdown instead of instant pop
    val impactVel = (bike.vy / 850f).coerceIn(0.15f, 1.0f)
    bike.compressionVel = (bike.compressionVel + impactVel * 9.5f).coerceAtMost(11f)
    bike.landingSettleTimer = 0.28f

    if (!isDemoMode) {
      if (flips > 0) {
        comboCount += flips
        runFlips += flips
        val flipPoints = when (flips) {
          1 -> if (isPerfect) 3 else 2
          2 -> if (isPerfect) 6 else 4
          else -> flips * (if (isPerfect) 4 else 3)
        }
        score += flipPoints
        val label = when (flips) {
          1 -> "GRACE"
          2 -> "DOUBLE"
          3 -> "TRIPLE"
          else -> "${flips}× TURN"
        }
        val sub = if (isPerfect) "SUBLIME +$flipPoints" else "+$flipPoints"
        addCallout(label, sub, bike.x, bike.y - 78f, isPerfect)
        spawnRing(bike.x, hit.y, if (isPerfect) 135f else 95f)
        spawnBurst(bike.x, hit.y, if (isPerfect) 24 else 14, ParticleKind.SPARK, 350f)
        bike.speedBoostTimer = if (isPerfect) 1.0f else 0.52f
        if (isPerfect) {
          hitstopTimer = 0.032f
          flashAlpha = 0.20f
          shakeIntensity = 6.0f
        }
        events?.onFlip(flips, isPerfect, flipPoints)
      } else if (isPerfect) {
        score += 1
        comboCount = 0
        addCallout("POISED", "+1", bike.x, bike.y - 68f, true)
        spawnRing(bike.x, hit.y, 92f)
        spawnBurst(bike.x, hit.y, 14, ParticleKind.SPARK, 290f)
        bike.speedBoostTimer = 0.72f
        flashAlpha = 0.14f
        events?.onPerfectLanding(1)
      } else {
        comboCount = 0
        if (bike.airTime > 0.28f) {
          spawnBurst(bike.x, hit.y, 6, ParticleKind.DUST, 175f)
        }
      }
    }

    val boostKick = if (isPerfect) 1.12f else 1.0f
    val outSpeed = if (tangentSpeed >= 0f) {
      (maxOf(tangentSpeed, speed * 0.55f) * boostKick).coerceAtMost(bikeSpec.maxSpeed * 1.26f)
    } else {
      tangentSpeed
    }
    bike.vx = cosS * outSpeed
    bike.vy = sinS * outSpeed
    // DO NOT snap bike.angle = hit.angle! Absorb inertia smoothly and let spring settle it!
    bike.angularVel *= 0.22f
    bike.airTime = 0f
    bike.cumulativeFlipRad = 0f
    midAirSpinsAnnounced = 0
  }

  private fun triggerCrash() {
    if (!bike.alive) return
    bike.alive = false
    crashedTimer = 0f
    shakeIntensity = 18f
    flashAlpha = 0.42f
    comboCount = 0
    spawnBurst(bike.x, bike.y - 8f, 34, ParticleKind.SHARD, 500f)
    spawnBurst(bike.x, bike.y - 8f, 22, ParticleKind.SPARK, 560f)
    spawnRing(bike.x, bike.y, 160f)
    events?.onCrash()
  }

  private fun checkGems() {
    for (i in world.gems.indices) {
      val g = world.gems[i]
      if (g.collected) continue
      val dist = hypot(g.x - bike.x, g.y - (bike.y - 12f))
      if (dist <= 48f) {
        world.gems[i] = g.copy(collected = true)
        spawnBurst(g.x, g.y, 8, ParticleKind.GEM_BURST, 230f)
        if (!isDemoMode) {
          runGems += g.value
          events?.onGem(runGems, g.value)
        }
      }
    }
  }

  private fun checkSpikes() {
    val bikeBottom = bike.y + bikeSpec.wheelRadius
    for (s in world.spikes) {
      val dx = abs(bike.x - s.x)
      if (dx < s.width * 0.40f + 8f) {
        val spikeTop = s.y - s.height * 0.76f
        if (bikeBottom > spikeTop && bike.y - 18f < s.y) {
          triggerCrash()
          return
        }
      }
    }
  }

  private data class SurfaceHit(
    val y: Float,
    val maxCenterY: Float,
    val angle: Float,
    val isBoost: Boolean,
    val segIndex: Int,
  )

  private data class BikeSupport(
    val maxBikeY: Float,
    val hit: SurfaceHit,
    val touchedSegments: IntArray,
  )

  /**
   * Computes exact highest supporting floor across rear wheel, front wheel, and chassis midpoint.
   * Guarantees neither tire ever penetrates slopes, ramp valleys, corners, planks, or platforms.
   */
  private fun computeBikeSupport(cx: Float, cy: Float, angle: Float, prevBikeY: Float): BikeSupport? {
    val halfW = bikeSpec.wheelbase * 0.5f
    val cosA = cos(angle)
    val sinA = sin(angle)
    val dyOffset = sinA * halfW

    val rearHit = findWheelSupport(cx - cosA * halfW, cy - dyOffset, prevBikeY - dyOffset)
    val frontHit = findWheelSupport(cx + cosA * halfW, cy + dyOffset, prevBikeY + dyOffset)
    val midHit = findWheelSupport(cx, cy, prevBikeY)

    var bestMaxBikeY = Float.POSITIVE_INFINITY
    var bestHit: SurfaceHit? = null

    if (rearHit != null) {
      val bound = rearHit.maxCenterY + dyOffset
      if (bound < bestMaxBikeY) {
        bestMaxBikeY = bound
        bestHit = rearHit
      }
    }
    if (frontHit != null) {
      val bound = frontHit.maxCenterY - dyOffset
      if (bound < bestMaxBikeY) {
        bestMaxBikeY = bound
        bestHit = frontHit
      }
    }
    if (midHit != null) {
      val bound = midHit.maxCenterY
      if (bound < bestMaxBikeY) {
        bestMaxBikeY = bound
        bestHit = midHit
      }
    }

    val chosen = bestHit ?: return null
    val touched = intArrayOf(
      rearHit?.segIndex ?: -1,
      frontHit?.segIndex ?: -1,
      midHit?.segIndex ?: -1,
    )
    return BikeSupport(bestMaxBikeY, chosen, touched)
  }

  /**
   * Finds the highest supporting surface for a single wheel of radius [contactRadius] at (wx, wy).
   * Uses perpendicular slope-normal offset (R / cos(slope)) on segment interiors and circular caps on endpoints.
   */
  private fun findWheelSupport(wx: Float, wy: Float, prevWheelY: Float): SurfaceHit? {
    val r = contactRadius()
    var best: SurfaceHit? = null

    for (i in world.segments.indices) {
      val seg = world.segments[i]
      // Once a highlighted collapsible plank has fallen away noticeably, bike drops through!
      if (seg.fallen && seg.fallOffsetY > 22f) continue
      if (wx < seg.x1 - r || wx > seg.x2 + r) continue

      val sy: Float
      val maxCenterY: Float
      val segAngle = atan2(seg.y2 - seg.y1, seg.x2 - seg.x1)
      if (wx >= seg.x1 && wx <= seg.x2) {
        val span = (seg.x2 - seg.x1).coerceAtLeast(0.001f)
        val t = ((wx - seg.x1) / span).coerceIn(0f, 1f)
        sy = seg.y1 + (seg.y2 - seg.y1) * t + seg.fallOffsetY
        val cosS = cos(segAngle).coerceAtLeast(0.45f)
        maxCenterY = sy - (r / cosS)
      } else {
        // Rounded endpoint cap prevents corner clipping at ramp crests/edges
        val ex = if (wx < seg.x1) seg.x1 else seg.x2
        val ey = (if (wx < seg.x1) seg.y1 else seg.y2) + seg.fallOffsetY
        val dx = wx - ex
        val remSq = r * r - dx * dx
        if (remSq <= 0f) continue
        sy = ey
        maxCenterY = ey - sqrt(remSq)
      }

      // Guard against snapping upward onto an overhead surface far above the wheel
      if (maxCenterY < prevWheelY - 46f) continue
      if (best == null || maxCenterY < best.maxCenterY) {
        best = SurfaceHit(sy, maxCenterY, segAngle, seg.isBoost, i)
      }
    }

    for (plat in world.platforms) {
      val px = plat.currentX(time)
      val py = plat.currentY(time)
      if (wx < px - r || wx > px + plat.width + r) continue

      val maxCenterY: Float = if (wx >= px && wx <= px + plat.width) {
        py - r
      } else {
        val ex = if (wx < px) px else px + plat.width
        val dx = wx - ex
        val remSq = r * r - dx * dx
        if (remSq <= 0f) continue
        py - sqrt(remSq)
      }

      if (maxCenterY < prevWheelY - 46f) continue
      if (best == null || maxCenterY < best.maxCenterY) {
        best = SurfaceHit(py, maxCenterY, 0f, isBoost = false, segIndex = -1)
      }
    }

    return best
  }

  private fun findGroundBelow(x: Float, y: Float): SurfaceHit? {
    var best: SurfaceHit? = null
    for (i in world.segments.indices) {
      val seg = world.segments[i]
      if (seg.fallen && seg.fallOffsetY > 22f) continue
      if (x < seg.x1 || x > seg.x2) continue
      val t = ((x - seg.x1) / (seg.x2 - seg.x1).coerceAtLeast(0.001f)).coerceIn(0f, 1f)
      val sy = seg.y1 + (seg.y2 - seg.y1) * t
      if (sy >= y && (best == null || sy < best.y)) {
        val segAngle = atan2(seg.y2 - seg.y1, seg.x2 - seg.x1)
        best = SurfaceHit(sy, sy - contactRadius() / cos(segAngle).coerceAtLeast(0.45f), segAngle, seg.isBoost, i)
      }
    }
    return best
  }

  private fun spawnBurst(x: Float, y: Float, count: Int, kind: ParticleKind, maxSpeed: Float) {
    repeat(count) {
      val a = rng.nextFloat() * FULL_TURN
      val spd = (0.25f + rng.nextFloat() * 0.75f) * maxSpeed
      val life = when (kind) {
        ParticleKind.SHARD -> 0.9f + rng.nextFloat() * 0.65f
        ParticleKind.GEM_BURST -> 0.35f + rng.nextFloat() * 0.25f
        ParticleKind.DUST -> 0.42f + rng.nextFloat() * 0.35f
        else -> 0.28f + rng.nextFloat() * 0.32f
      }
      particles.add(
        Particle(
          x = x,
          y = y,
          vx = cos(a) * spd,
          vy = sin(a) * spd - if (kind == ParticleKind.SHARD) 150f else 40f,
          life = life,
          maxLife = life,
          size = when (kind) {
            ParticleKind.SHARD -> 8f + rng.nextFloat() * 14f
            ParticleKind.GEM_BURST -> 4f + rng.nextFloat() * 4f
            ParticleKind.DUST -> 2.8f + rng.nextFloat() * 3.0f
            else -> 2.5f + rng.nextFloat() * 3.5f
          },
          kind = kind,
          angle = rng.nextFloat() * FULL_TURN,
          vAngle = (rng.nextFloat() - 0.5f) * 12f,
        )
      )
    }
  }

  private fun spawnRing(x: Float, y: Float, size: Float) {
    particles.add(
      Particle(
        x = x,
        y = y,
        vx = 0f,
        vy = 0f,
        life = 0.44f,
        maxLife = 0.44f,
        size = size,
        kind = ParticleKind.RING,
      )
    )
  }

  private fun addCallout(text: String, subtext: String?, x: Float, y: Float, isPerfect: Boolean) {
    callouts.add(
      FloatingCallout(
        text = text,
        subtext = subtext,
        x = x,
        y = y,
        life = 1.05f,
        maxLife = 1.05f,
        isPerfect = isPerfect,
      )
    )
  }

  private fun updateParticles(dt: Float) {
    var i = particles.lastIndex
    while (i >= 0) {
      val p = particles[i]
      val newLife = p.life - dt
      if (newLife <= 0f) {
        particles.removeAt(i)
      } else {
        val g = when (p.kind) {
          ParticleKind.SHARD -> GRAVITY * 0.72f
          ParticleKind.DUST -> GRAVITY * 0.25f
          ParticleKind.SPARK -> GRAVITY * 0.35f
          else -> 0f
        }
        particles[i] = p.copy(
          x = p.x + p.vx * dt,
          y = p.y + p.vy * dt,
          vy = p.vy + g * dt,
          life = newLife,
          angle = p.angle + p.vAngle * dt,
        )
      }
      i--
    }
  }

  private fun updateCallouts(dt: Float) {
    var i = callouts.lastIndex
    while (i >= 0) {
      val c = callouts[i]
      val nl = c.life - dt
      if (nl <= 0f) {
        callouts.removeAt(i)
      } else {
        callouts[i] = c.copy(y = c.y - dt * 52f, life = nl)
      }
      i--
    }
  }

  private fun updateTrail(dt: Float) {
    var i = trail.lastIndex
    while (i >= 0) {
      val t = trail[i]
      val na = t.age + dt
      if (na >= 0.42f) {
        trail.removeAt(i)
      } else {
        trail[i] = t.copy(age = na)
      }
      i--
    }
  }

  private fun normalizeAngle(a: Float): Float {
    var r = a % FULL_TURN
    if (r > PI) r -= FULL_TURN
    if (r < -PI) r += FULL_TURN
    return r
  }

  fun levelProgress(): Float {
    val finishX = world.finishX ?: return 0f
    return ((bike.x - 60f) / (finishX - 60f)).coerceIn(0f, 1f)
  }

  fun checkSafeAngle(diffRad: Float): Boolean = abs(normalizeAngle(diffRad)) <= MAX_ANGLE_DIFF_SAFE
}
