package com.example

import com.example.game.BikeCatalog
import com.example.game.ChallengeLevels
import com.example.game.GameSimulation
import com.example.game.TrackGenerator
import com.example.game.TrackSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

class GamePhysicsTest {

  @Test
  fun endlessTrackGeneratesLoopsAndCollapsibleBridges() {
    val world = TrackGenerator.createEndlessWorld(seed = 42L)
    assertTrue("Track should have segments", world.segments.size > 30)
    assertTrue("Track should have collectible stars", world.gems.isNotEmpty())
    assertTrue("Track should include collapsible highlighted planks", world.segments.any { it.isCollapsible })
    assertTrue("Endless track should extend forward", world.lastX > 3000f)
  }

  @Test
  fun levelWorldCreatesFinishGate() {
    val level = ChallengeLevels.first { it.number == 3 }
    val world = TrackGenerator.createLevelWorld(level)
    assertNotNull("Challenge level must define a finishX gate", world.finishX)
    assertTrue("Level 3 should contain a loop obstacle", world.loops.isNotEmpty())
  }

  @Test
  fun holdingRightAcceleratesAndHoldingLeftReverses() {
    val sim = GameSimulation(bikeSpec = BikeCatalog.first())
    sim.resetEndless(demo = false)
    val startX = sim.bike.x
    repeat(40) { sim.stepFrame(1f / 60f, leftHeld = false, rightHeld = true) }
    val forwardX = sim.bike.x
    assertTrue("Bike should accelerate forward on right hold", forwardX > startX + 120f)

    repeat(100) { sim.stepFrame(1f / 60f, leftHeld = true, rightHeld = false) }
    assertTrue("Bike should decelerate and reverse when holding left", sim.bike.vx < 0f)
  }

  @Test
  fun rightFlipsBackAndLeftCounterRotatesForward() {
    val sim = GameSimulation(bikeSpec = BikeCatalog.first())
    sim.resetEndless(demo = false)
    sim.world.segments.clear()
    sim.bike.grounded = false
    sim.bike.y = -1200f
    sim.bike.vy = 0f

    // RIGHT triggers crisp Rider-style backflip (CCW = negative angularVel)
    repeat(20) { sim.stepFrame(1f / 60f, leftHeld = false, rightHeld = true) }
    assertTrue("Right hold executes backflip CCW", sim.bike.angularVel < -3.0f)
    assertTrue("Spin speed stays capped", abs(sim.bike.angularVel) <= sim.bikeSpec.maxSpin + 0.01f)

    // LEFT smoothly rotates back clockwise!
    val before = sim.bike.angularVel
    repeat(25) { sim.stepFrame(1f / 60f, leftHeld = true, rightHeld = false) }
    assertTrue("Left hold rotates back clockwise", sim.bike.angularVel > before + 4.0f)

    // Releasing damps rotation smoothly
    val preRelease = abs(sim.bike.angularVel)
    repeat(20) { sim.stepFrame(1f / 60f, leftHeld = false, rightHeld = false) }
    assertTrue("Releasing damps spin cleanly", abs(sim.bike.angularVel) < preRelease * 0.45f)
  }

  @Test
  fun angledLandingAt84DegreesSettlesSmoothlyWithoutSnapping() {
    val sim = GameSimulation(bikeSpec = BikeCatalog.first())
    sim.resetEndless(demo = false)
    sim.world.segments.clear()
    sim.world.segments.add(TrackSegment(x1 = -200f, y1 = 260f, x2 = 800f, y2 = 260f))
    // Drop slightly tilted at ~84 degrees onto flat ground
    val startAngle = 1.46f
    sim.bike.x = 120f
    sim.bike.y = 260f - sim.bikeSpec.wheelRadius - 6f
    sim.bike.vy = 220f
    sim.bike.vx = 250f
    sim.bike.angle = startAngle
    sim.bike.grounded = false
    sim.bike.airTime = 0.5f

    // Step 1 frame -> touchdown occurs; MUST NOT snap straight to 0!
    sim.stepFrame(1f / 60f, leftHeld = false, rightHeld = false)
    assertTrue("Bike should survive 84-degree landing", sim.bike.alive)
    assertTrue("Angle must NOT hard-snap on touchdown (was ${sim.bike.angle})", sim.bike.angle > 0.9f)

    // Step ~30 frames -> critically damped spring smoothly settles bike flat!
    repeat(30) { sim.stepFrame(1f / 60f, leftHeld = false, rightHeld = false) }
    assertTrue("Critically damped spring settles bike near flat (was ${sim.bike.angle})", abs(sim.bike.angle) < 0.25f)
  }

  @Test
  fun highlightedCollapsibleBridgeFallsWhenLingering() {
    val sim = GameSimulation(bikeSpec = BikeCatalog.first())
    sim.resetEndless(demo = false)
    sim.world.segments.clear()
    sim.world.segments.add(
      TrackSegment(x1 = -100f, y1 = 260f, x2 = 400f, y2 = 260f, isCollapsible = true, collapseDelay = 0.4f, groupId = 7)
    )
    sim.bike.x = 60f
    sim.bike.y = 260f - sim.bikeSpec.wheelRadius
    sim.bike.grounded = true

    repeat(50) { sim.stepFrame(1f / 60f, leftHeld = false, rightHeld = false) }
    val plank = sim.world.segments.first()
    assertTrue("Plank should trigger upon contact", plank.triggered)
    assertTrue("Plank should fall after delay", plank.fallen)
    assertTrue("Plank should descend downward", plank.fallOffsetY > 50f)
  }

  @Test
  fun landingAngleToleranceMatchesPoisedFeel() {
    val sim = GameSimulation()
    assertTrue("Flat landing is safe", sim.checkSafeAngle(0f))
    assertTrue("84-degree tilt settles smoothly", sim.checkSafeAngle(1.46f))
    assertFalse("Upside-down landing crashes", sim.checkSafeAngle(PI.toFloat()))
    assertFalse("Over-steep nose-dive crashes", sim.checkSafeAngle(1.9f))
  }

  @Test
  fun bikeCatalogHasTenUniqueBikesAndTwelveLevels() {
    assertEquals(10, BikeCatalog.size)
    assertEquals(10, BikeCatalog.map { it.id }.toSet().size)
    assertEquals(12, ChallengeLevels.size)
  }

  @Test
  fun neitherTireEntersGroundDuring84DegreeLandingSettle() {
    val sim = GameSimulation(bikeSpec = BikeCatalog.first())
    sim.resetEndless(demo = false)
    sim.world.segments.clear()
    val groundY = 260f
    sim.world.segments.add(TrackSegment(x1 = -200f, y1 = groundY, x2 = 1200f, y2 = groundY))
    val trackTopY = groundY - GameSimulation.TRACK_HALF_STROKE
    val halfW = sim.bikeSpec.wheelbase * 0.5f
    val r = sim.bikeSpec.wheelRadius

    sim.bike.x = 120f
    sim.bike.y = groundY - r - 28f
    sim.bike.vy = 260f
    sim.bike.vx = 200f
    sim.bike.angle = 1.46f
    sim.bike.grounded = false
    sim.bike.airTime = 0.5f

    repeat(60) { frame ->
      sim.stepFrame(1f / 60f, leftHeld = false, rightHeld = false)
      val rearBottom = (sim.bike.y - sin(sim.bike.angle) * halfW) + r
      val frontBottom = (sim.bike.y + sin(sim.bike.angle) * halfW) + r
      assertTrue(
        "Frame $frame: rear tire penetrated ground (bottom=$rearBottom > top=$trackTopY)",
        rearBottom <= trackTopY + 0.05f,
      )
      assertTrue(
        "Frame $frame: front tire penetrated ground (bottom=$frontBottom > top=$trackTopY)",
        frontBottom <= trackTopY + 0.05f,
      )
    }
  }

  @Test
  fun neitherTireEntersSteepRampValleyOrLoop() {
    val sim = GameSimulation(bikeSpec = BikeCatalog.first())
    sim.resetEndless(demo = false)
    sim.world.segments.clear()
    // Flat runway into steep 35-degree uphill ramp
    val rampStartX = 200f
    val rampEndX = 600f
    val rampEndY = 260f - 280f
    sim.world.segments.add(TrackSegment(x1 = -200f, y1 = 260f, x2 = rampStartX, y2 = 260f))
    sim.world.segments.add(TrackSegment(x1 = rampStartX, y1 = 260f, x2 = rampEndX, y2 = rampEndY))

    val halfW = sim.bikeSpec.wheelbase * 0.5f
    val r = sim.bikeSpec.wheelRadius
    val slopeAngle = kotlin.math.atan2(rampEndY - 260f, rampEndX - rampStartX)
    val cosS = cos(slopeAngle)

    sim.bike.x = 60f
    sim.bike.y = 260f - r - GameSimulation.TRACK_HALF_STROKE
    sim.bike.vx = 360f
    sim.bike.grounded = true

    repeat(55) { frame ->
      sim.stepFrame(1f / 60f, leftHeld = false, rightHeld = true)
      val wheels = listOf(
        (sim.bike.x - cos(sim.bike.angle) * halfW) to (sim.bike.y - sin(sim.bike.angle) * halfW),
        (sim.bike.x + cos(sim.bike.angle) * halfW) to (sim.bike.y + sin(sim.bike.angle) * halfW),
      )
      for ((wx, wy) in wheels) {
        if (wx in rampStartX..rampEndX) {
          val t = (wx - rampStartX) / (rampEndX - rampStartX)
          val segY = 260f + (rampEndY - 260f) * t
          val normalDist = (segY - wy) * cosS
          val minAllowed = r + GameSimulation.TRACK_HALF_STROKE - 0.1f
          assertTrue(
            "Frame $frame: wheel at ($wx,$wy) dipped into ramp (normalDist=$normalDist < $minAllowed; bike=(${sim.bike.x},${sim.bike.y}) angle=${sim.bike.angle} grounded=${sim.bike.grounded} vx=${sim.bike.vx} vy=${sim.bike.vy})",
            normalDist >= minAllowed,
          )
        }
      }
    }

    // Also verify loop inner edge clearance
    val levelWithLoop = ChallengeLevels.first { it.number == 3 }
    sim.resetLevel(levelWithLoop)
    val loop = sim.world.loops.first()
    sim.bike.activeLoopId = loop.id
    sim.bike.loopAngle = (PI * 0.5).toFloat()
    sim.bike.loopSpeed = 720f
    repeat(30) {
      sim.stepFrame(1f / 60f, leftHeld = false, rightHeld = true)
      if (sim.bike.activeLoopId == loop.id) {
        val distFromCenter = hypot(sim.bike.x - loop.cx, sim.bike.y - loop.cy)
        val innerWall = loop.radius - GameSimulation.LOOP_HALF_STROKE
        assertTrue(
          "Tire outer edge ($distFromCenter + $r) must stay inside loop wall ($innerWall)",
          distFromCenter + r <= innerWall + 0.05f,
        )
      }
    }
  }
}
