package com.example.ui.theme

import androidx.compose.ui.graphics.Color

data class NeonThemePalette(
  val id: String,
  val name: String,
  val subtitle: String,
  val primary: Color,       // Main painted track edge & active accent (e.g. Crescent Gold)
  val primaryGlow: Color,   // Impasto swirl stroke under-layer (e.g. Cerulean / Ochre)
  val secondary: Color,     // Complementary accent (e.g. Warm Alabaster / Almond Pink)
  val accent: Color,        // Crisp light ink / typography / core stroke
  val hazard: Color,        // Terracotta / Vermilion danger thorns
  val gem: Color,           // Luminous golden star collectibles
  val bgTop: Color,         // Deep canvas top tone
  val bgBottom: Color,      // Deep canvas horizon tone
  val horizonGlow: Color,   // Soft painted halo wash
  val trackFill: Color,     // Architectural earth / cypress silhouette slab
  val surfaceCard: Color,   // Translucent museum-matte card fill
  val swirlA: Color,        // Sky swirl stroke 1
  val swirlB: Color,        // Sky swirl stroke 2
  val silhouette: Color,    // Distant cypress & rolling hills
  val cost: Int = 0,
)

val NeonThemes: List<NeonThemePalette> = listOf(
  NeonThemePalette(
    id = "cyan_pulse",
    name = "STARRY NIGHT",
    subtitle = "Saint-Rémy, 1889",
    primary = Color(0xFFF2C94C),       // Crescent Glow Gold
    primaryGlow = Color(0xFF4B79B8),   // Cerulean Swirl
    secondary = Color(0xFFE8B33A),     // Chrome Yellow Ochre
    accent = Color(0xFFFBF5E6),        // Warm Alabaster
    hazard = Color(0xFFC84B31),        // Terracotta Vermilion
    gem = Color(0xFFF7DC6F),           // Radiant Star Gold
    bgTop = Color(0xFF09172E),         // Prussian Depth
    bgBottom = Color(0xFF1B3B6F),      // Midnight Cobalt
    horizonGlow = Color(0xFF2B5491),   // Painted Cobalt Wash
    trackFill = Color(0xFF0E1D33),     // Cypress Shadow Slab
    surfaceCard = Color(0xD80D1C36),   // Gallery Indigo Matte
    swirlA = Color(0xFF4B79B8),        // Cerulean Brushstroke
    swirlB = Color(0xFF7FA3D1),        // Soft Sky Mist
    silhouette = Color(0xFF081120),    // Deep Cypress Dark
    cost = 0,
  ),
  NeonThemePalette(
    id = "solar_flare",
    name = "SUNFLOWERS",
    subtitle = "Arles, 1888",
    primary = Color(0xFFF2EB80),       // Chrome Sunflower Yellow
    primaryGlow = Color(0xFFBF9821),   // Golden Ochre
    secondary = Color(0xFF74A629),     // Olive Stem Green
    accent = Color(0xFFFFF8DF),        // Warm Cream
    hazard = Color(0xFFA63A1C),        // Deep Burnt Sienna
    gem = Color(0xFFFFE566),           // Sunlit Petal
    bgTop = Color(0xFF241710),         // Deep Umber Gallery
    bgBottom = Color(0xFF47301C),      // Warm Ochre Shadow
    horizonGlow = Color(0xFF6B4922),   // Golden Canvas Wash
    trackFill = Color(0xFF2A1A11),     // Dark Earth Base
    surfaceCard = Color(0xDC2A1B12),   // Matte Umber Card
    swirlA = Color(0xFFBF9821),        // Ochre Brushstroke
    swirlB = Color(0xFFE0C85E),        // Soft Petal Mist
    silhouette = Color(0xFF1A100A),    // Deep Earth Silhouette
    cost = 40,
  ),
  NeonThemePalette(
    id = "laser_rose",
    name = "CAFÉ TERRACE",
    subtitle = "Arles, 1888",
    primary = Color(0xFFF2C84B),       // Gaslight Yellow
    primaryGlow = Color(0xFFD99036),   // Warm Ochre Orange
    secondary = Color(0xFFBF6734),     // Terracotta Rust
    accent = Color(0xFFFFF3DC),        // Linen Glow
    hazard = Color(0xFFD94A38),        // Crimson Brick
    gem = Color(0xFFFFE066),           // Lantern Gold
    bgTop = Color(0xFF0E1D3B),         // Deep Indigo Night
    bgBottom = Color(0xFF22427A),      // Night Terrace Blue
    horizonGlow = Color(0xFF4A3B32),   // Warm Gaslight Horizon
    trackFill = Color(0xFF182640),     // Slate Blue Cobble
    surfaceCard = Color(0xDC16233D),   // Indigo Matte Card
    swirlA = Color(0xFF3F6CA6),        // Muted Slate Blue
    swirlB = Color(0xFFD99036),        // Warm Lantern Wash
    silhouette = Color(0xFF0A1428),    // Deep Street Shadow
    cost = 60,
  ),
  NeonThemePalette(
    id = "volt_acid",
    name = "ALMOND BLOSSOM",
    subtitle = "Saint-Rémy, 1890",
    primary = Color(0xFFF3D6D9),       // Almond Pastel Pink
    primaryGlow = Color(0xFF7CA7B3),   // Soft Turquoise
    secondary = Color(0xFFACC595),     // Sprout Green
    accent = Color(0xFFFAF6F0),        // Blossom White
    hazard = Color(0xFFA64B3C),        // Terracotta Branch
    gem = Color(0xFFF8E6B0),           // Warm Dew Gold
    bgTop = Color(0xFF1D333B),         // Deep Turquoise Dusk
    bgBottom = Color(0xFF3E616B),      // Sea Turquoise
    horizonGlow = Color(0xFF5D8791),   // Misty Celadon
    trackFill = Color(0xFF2B221E),     // Branch Umber Slab
    surfaceCard = Color(0xDC223840),   // Matte Celadon Card
    swirlA = Color(0xFF8CB6BF),        // Pale Sky Swirl
    swirlB = Color(0xFFF3D6D9),        // Blossom Breeze
    silhouette = Color(0xFF18262B),    // Deep Branch Shadow
    cost = 80,
  ),
  NeonThemePalette(
    id = "gold_apex",
    name = "WHEATFIELD",
    subtitle = "Auvers, 1890",
    primary = Color(0xFFDFC056),       // Sunlit Straw
    primaryGlow = Color(0xFFD2AE0A),   // Golden Wheat Yellow
    secondary = Color(0xFF9E4F13),     // Earth Path Brown
    accent = Color(0xFFFDF8E8),        // Sunlit Ivory
    hazard = Color(0xFFC2462D),        // Vermilion Clay
    gem = Color(0xFFF9E57B),           // Bright Grain Gold
    bgTop = Color(0xFF072B4D),         // Midnight Threat
    bgBottom = Color(0xFF0C528E),      // Stormy Cobalt Sky
    horizonGlow = Color(0xFF2B5B78),   // Storm Horizon
    trackFill = Color(0xFF302210),     // Dark Soil Slab
    surfaceCard = Color(0xDC0D2842),   // Cobalt Matte Card
    swirlA = Color(0xFF2E79B5),        // Wind Cobalt Stroke
    swirlB = Color(0xFF6AA0C7),        // Cloud Mist
    silhouette = Color(0xFF05182B),    // Crow Shadow
    cost = 100,
  ),
  NeonThemePalette(
    id = "violet_void",
    name = "IRISES",
    subtitle = "Saint-Rémy, 1889",
    primary = Color(0xFFC5C9F7),       // Pale Periwinkle
    primaryGlow = Color(0xFF6E77C4),   // Iris Violet
    secondary = Color(0xFFE0A838),     // Marigold Ochre
    accent = Color(0xFFF6F5FB),        // Alabaster Petal
    hazard = Color(0xFFC7534E),        // Poppy Red
    gem = Color(0xFFF0C75E),           // Golden Pollen
    bgTop = Color(0xFF14192E),         // Evening Slate
    bgBottom = Color(0xFF273154),      // Deep Iris Indigo
    horizonGlow = Color(0xFF3C4672),   // Violet Wash
    trackFill = Color(0xFF1B2B23),     // Sage Earth Slab
    surfaceCard = Color(0xDC1B223B),   // Matte Iris Card
    swirlA = Color(0xFF6E77C4),        // Iris Brushstroke
    swirlB = Color(0xFF7CA082),        // Sage Leaf Stroke
    silhouette = Color(0xFF0E1322),    // Deep Garden Shadow
    cost = 140,
  ),
)

fun neonThemeById(id: String): NeonThemePalette =
  NeonThemes.firstOrNull { it.id == id } ?: NeonThemes.first()
