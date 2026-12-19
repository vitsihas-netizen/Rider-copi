package com.example.game

import androidx.compose.runtime.Immutable

enum class ScreenMode {
  HOME,
  PLAYING,
  PAUSED,
  CRASHED,
  LEVEL_COMPLETE,
  GARAGE,
  LEVELS,
}

enum class BikeStyle {
  PULSE,
  VIPER,
  APEX,
  QUAD,
  DRIFT,
  VOLT,
  PHANTOM,
  CHOPPER,
  BUGGY,
  NOVA,
}

@Immutable
data class BikeSpec(
  val id: String,
  val name: String,
  val style: BikeStyle,
  val cost: Int,
  val maxSpeed: Float,       // px/s forward
  val reverseSpeed: Float,   // px/s reverse
  val acceleration: Float,   // px/s^2
  val airTorque: Float,      // rad/s^2 (calm, weighty, controllable)
  val maxSpin: Float,        // rad/s (~0.85..1.0 rev/s max)
  val wheelbase: Float,      // px
  val wheelRadius: Float,    // px
  val gripStat: Int,         // 1..5
  val speedStat: Int,        // 1..5
  val flipStat: Int,         // 1..5
  val tagline: String,
)

val BikeCatalog: List<BikeSpec> = listOf(
  BikeSpec("pulse", "NOCTURNE", BikeStyle.PULSE, 0, 820f, 340f, 780f, 18.0f, 7.6f, 52f, 14f, 3, 3, 3, "Balanced study in gold"),
  BikeSpec("viper", "OCHRE", BikeStyle.VIPER, 25, 860f, 350f, 830f, 19.2f, 8.0f, 54f, 14f, 3, 4, 4, "Light quick-turning silhouette"),
  BikeSpec("apex", "CYPRESS", BikeStyle.APEX, 50, 900f, 360f, 880f, 18.6f, 7.8f, 56f, 14f, 4, 4, 3, "Tall windswept velocity"),
  BikeSpec("quad", "TERRACOTTA", BikeStyle.QUAD, 80, 810f, 380f, 840f, 16.5f, 7.0f, 54f, 16f, 5, 3, 2, "Grounded earthen frame"),
  BikeSpec("drift", "COBALT", BikeStyle.DRIFT, 120, 920f, 360f, 860f, 17.2f, 7.3f, 58f, 13f, 5, 5, 3, "Low-slung cerulean wedge"),
  BikeSpec("volt", "MISTRAL", BikeStyle.VOLT, 160, 940f, 380f, 940f, 20.0f, 8.2f, 52f, 15f, 4, 5, 4, "Driven by Provence wind"),
  BikeSpec("phantom", "SWALLOW", BikeStyle.PHANTOM, 210, 910f, 360f, 890f, 21.6f, 8.7f, 48f, 13f, 3, 4, 5, "Graceful swift rotations"),
  BikeSpec("chopper", "ARLES", BikeStyle.CHOPPER, 275, 870f, 340f, 780f, 16.8f, 7.1f, 68f, 15f, 5, 4, 3, "Long southern boulevard"),
  BikeSpec("buggy", "AURORA", BikeStyle.BUGGY, 350, 890f, 390f, 900f, 18.8f, 7.9f, 58f, 17f, 5, 4, 4, "Poised arc suspension"),
  BikeSpec("nova", "SOLSTICE", BikeStyle.NOVA, 500, 990f, 410f, 990f, 22.0f, 8.9f, 54f, 15f, 5, 5, 5, "Gilded celestial master"),
)

fun bikeById(id: String): BikeSpec =
  BikeCatalog.firstOrNull { it.id == id } ?: BikeCatalog.first()

@Immutable
data class LevelDef(
  val number: Int,
  val title: String,
  val rewardGems: Int,
  val targetFlips: Int,
  val hasLoops: Boolean,
  val hasSpikes: Boolean,
  val hasMovingPlatforms: Boolean,
  val difficulty: Int, // 1..4
  val lengthChunks: Int,
)

val ChallengeLevels: List<LevelDef> = listOf(
  LevelDef(1, "FIRST LIGHT", 10, 1, hasLoops = false, hasSpikes = false, hasMovingPlatforms = false, difficulty = 1, lengthChunks = 4),
  LevelDef(2, "SWIRL ARC", 12, 2, hasLoops = false, hasSpikes = false, hasMovingPlatforms = false, difficulty = 1, lengthChunks = 5),
  LevelDef(3, "CELESTIAL RING", 15, 1, hasLoops = true, hasSpikes = false, hasMovingPlatforms = false, difficulty = 1, lengthChunks = 5),
  LevelDef(4, "THORN FIELD", 18, 2, hasLoops = false, hasSpikes = true, hasMovingPlatforms = false, difficulty = 2, lengthChunks = 5),
  LevelDef(5, "LANTERN BRIDGE", 20, 2, hasLoops = false, hasSpikes = false, hasMovingPlatforms = true, difficulty = 2, lengthChunks = 6),
  LevelDef(6, "TWIN HALOS", 25, 3, hasLoops = true, hasSpikes = false, hasMovingPlatforms = false, difficulty = 2, lengthChunks = 6),
  LevelDef(7, "CYPRESS RUN", 28, 3, hasLoops = true, hasSpikes = true, hasMovingPlatforms = false, difficulty = 3, lengthChunks = 6),
  LevelDef(8, "DRIFTING GOLD", 30, 3, hasLoops = false, hasSpikes = true, hasMovingPlatforms = true, difficulty = 3, lengthChunks = 6),
  LevelDef(9, "NOCTURNE DROP", 35, 4, hasLoops = true, hasSpikes = true, hasMovingPlatforms = true, difficulty = 3, lengthChunks = 7),
  LevelDef(10, "STARRY VORTEX", 40, 4, hasLoops = true, hasSpikes = true, hasMovingPlatforms = false, difficulty = 4, lengthChunks = 7),
  LevelDef(11, "MISTRAL PASS", 45, 5, hasLoops = true, hasSpikes = true, hasMovingPlatforms = true, difficulty = 4, lengthChunks = 8),
  LevelDef(12, "MAGNUM OPUS", 60, 6, hasLoops = true, hasSpikes = true, hasMovingPlatforms = true, difficulty = 4, lengthChunks = 9),
)

// World primitives
data class TrackSegment(
  val x1: Float,
  val y1: Float,
  val x2: Float,
  val y2: Float,
  val isBoost: Boolean = false,
  val isFinish: Boolean = false,
  val isCollapsible: Boolean = false,
  val collapseDelay: Float = 0.62f,
  val collapseTimer: Float = 0f,
  val triggered: Boolean = false,
  val fallen: Boolean = false,
  val fallOffsetY: Float = 0f,
  val fallVelocityY: Float = 0f,
  val fallTilt: Float = 0f,
  val shakeOffset: Float = 0f,
  val groupId: Int = 0,
)

data class LoopObstacle(
  val id: Int,
  val cx: Float,
  val cy: Float,
  val radius: Float,
  val entryX: Float,
  val entryY: Float,
  val completed: Boolean = false,
  val minSpeed: Float = 500f,
)

data class MovingPlatform(
  val id: Int,
  val baseX: Float,
  val baseY: Float,
  val width: Float,
  val ampX: Float,
  val ampY: Float,
  val speed: Float,
  val phase: Float,
) {
  fun currentX(time: Float): Float = baseX + kotlin.math.sin(time * speed + phase) * ampX
  fun currentY(time: Float): Float = baseY + kotlin.math.sin(time * speed + phase) * ampY
}

data class SpikeHazard(
  val x: Float,
  val y: Float,
  val width: Float = 38f,
  val height: Float = 32f,
  val angle: Float = 0f,
)

data class GemNode(
  val id: Int,
  val x: Float,
  val y: Float,
  val collected: Boolean = false,
  val value: Int = 1,
)

data class Particle(
  val x: Float,
  val y: Float,
  val vx: Float,
  val vy: Float,
  val life: Float,
  val maxLife: Float,
  val size: Float,
  val kind: ParticleKind,
  val angle: Float = 0f,
  val vAngle: Float = 0f,
)

enum class ParticleKind {
  SPARK,
  SHARD,
  RING,
  GEM_BURST,
  DUST,
}

data class FloatingCallout(
  val text: String,
  val subtext: String?,
  val x: Float,
  val y: Float,
  val life: Float,
  val maxLife: Float,
  val isPerfect: Boolean,
)

data class TrailPoint(
  val x: Float,
  val y: Float,
  val age: Float,
)

data class TrackWorld(
  val segments: MutableList<TrackSegment> = mutableListOf(),
  val loops: MutableList<LoopObstacle> = mutableListOf(),
  val platforms: MutableList<MovingPlatform> = mutableListOf(),
  val spikes: MutableList<SpikeHazard> = mutableListOf(),
  val gems: MutableList<GemNode> = mutableListOf(),
  var finishX: Float? = null,
  var lastX: Float = 0f,
  var lastY: Float = 0f,
  var nextId: Int = 1,
  var chunksGenerated: Int = 0,
  var deathY: Float = 1200f,
)

data class BikeState(
  var x: Float = 120f,
  var y: Float = 0f,
  var vx: Float = 0f,
  var vy: Float = 0f,
  var angle: Float = 0f,          // radians, 0 = right, negative = nose up (screen Y down)
  var angularVel: Float = 0f,
  var grounded: Boolean = true,
  var wheelRotation: Float = 0f,
  var compression: Float = 0f,    // spring-damper suspension compression 0..1
  var compressionVel: Float = 0f, // asymmetric spring velocity
  var landingSettleTimer: Float = 0f, // smooth rotational settle window after impact
  var airTime: Float = 0f,
  var cumulativeFlipRad: Float = 0f,
  var activeLoopId: Int? = null,
  var loopAngle: Float = 0f,
  var loopSpeed: Float = 0f,
  var lastLoopIdExited: Int = -1,
  var speedBoostTimer: Float = 0f,
  var alive: Boolean = true,
)

@Immutable
data class GameHudState(
  val screen: ScreenMode = ScreenMode.HOME,
  val score: Int = 0,
  val bestScore: Int = 0,
  val isNewBest: Boolean = false,
  val runGems: Int = 0,
  val totalGems: Int = 0,
  val runFlips: Int = 0,
  val currentCombo: Int = 0,
  val levelProgress: Float = 0f,
  val activeLevel: LevelDef? = null,
  val completedLevels: Set<Int> = emptySet(),
  val selectedBikeId: String = "pulse",
  val unlockedBikeIds: Set<String> = setOf("pulse"),
  val selectedThemeId: String = "cyan_pulse",
  val unlockedThemeIds: Set<String> = setOf("cyan_pulse"),
  val soundEnabled: Boolean = true,
  val hapticsEnabled: Boolean = true,
  val showControls: Boolean = false,
  val showSettingsDialog: Boolean = false,
  val hasEverHeld: Boolean = false,
  val levelBonusGems: Int = 0,
  val leftPressed: Boolean = false,
  val rightPressed: Boolean = false,
)
