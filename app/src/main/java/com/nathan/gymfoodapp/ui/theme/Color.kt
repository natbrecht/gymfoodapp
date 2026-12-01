package com.nathan.gymfoodapp.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// =============================================================================
// OBSIDIAN & RAW 24K GOLD — Deep Jet Obsidian Glass & Pure Athletic Gold
// =============================================================================

// Deep Jet Obsidian Surface Ramp (crisp pure obsidian, zero brown/beige cast)
val ObsidianVoid = Color(0xFF07080A)          // Deepest obsidian canvas background
val ObsidianBase = Color(0xFF0C0E12)          // Recessed tracks & input wells
val ObsidianSurface = Color(0xFF111318)       // Primary elevated obsidian slab
val ObsidianSurfaceHigh = Color(0xFF171A21)   // Interactive / highlighted slab
val ObsidianSurfacePressed = Color(0xFF1F242E)// Tactile pressed surface
val ObsidianGlass = Color(0xF20C0E12)         // Floating dock & smoked glass overlays
val ObsidianHairline = Color(0xFF232732)      // Crisp obsidian mineral edge
val ObsidianHairlineSoft = Color(0xFF181B23)  // Internal card dividers

// Pure Raw 24K Gold Metallic Ramp (high-chroma true gold — zero peach/skin-tone cast)
val ChampagneHighlight = Color(0xFFFFE66D)    // Luminous 24K specular glint
val GoldLuminous = Color(0xFFFFC72C)          // Primary signature athletic gold
val GoldSatin = Color(0xFFFFB800)             // Pure saturated molten 24K gold
val GoldBurnished = Color(0xFFD49700)         // Deep rich burnished amber-gold
val GoldUmber = Color(0xFF4A3600)             // Deep dark-gold shadow edge
val GoldAura = Color(0xFF1C1800)              // Pure gold-infused obsidian container
val GoldAuraBright = Color(0xFF2B2300)        // Active pill / selected gold well

// Ink / Typography Hierarchy (Crisp White & True Gold)
val InkPrimary = Color(0xFFF3F4F6)            // Primary crisp white ink
val InkSecondary = Color(0xFF9CA3AF)          // Clean slate secondary copy
val InkMuted = Color(0xFF6B7280)              // Muted metadata
val InkGold = Color(0xFFFFD54F)               // High-contrast true gold ink
val InkOnGold = Color(0xFF0A0A0A)             // Pure obsidian ink atop solid gold CTAs

// Harmonized Semantic Status Tones
val StatusEmerald = Color(0xFF10B981)
val StatusEmeraldBg = Color(0xFF09241B)
val StatusCrimson = Color(0xFFEF4444)
val StatusCrimsonBg = Color(0xFF2B1012)
val StatusAmber = Color(0xFFFFB800)
val StatusAmberBg = Color(0xFF241B00)
val StatusStoneBg = Color(0xFF1A1E26)
val StatusStoneBorder = Color(0xFF383E4C)

// =============================================================================
// Signature Sculpted Material Brushes
// =============================================================================

/** Solid molten 24K gold fill for primary CTAs & active indicators. */
val GoldMetallicFillBrush = Brush.linearGradient(
    colors = listOf(
        Color(0xFFFFEE80),
        GoldLuminous,
        Color(0xFFE09900)
    ),
    start = Offset(0f, 0f),
    end = Offset(600f, 220f)
)

/** Top-lit diagonal 24K gold rim for featured / selected obsidian slabs. */
val GoldChampagneRimBrush = Brush.linearGradient(
    colors = listOf(
        ChampagneHighlight,
        GoldSatin.copy(alpha = 0.72f),
        GoldBurnished.copy(alpha = 0.48f),
        InkGold.copy(alpha = 0.85f)
    )
)

/** Subtle precision-milled top bevel for standard obsidian slabs. */
val ObsidianBevelRimBrush = Brush.verticalGradient(
    colors = listOf(
        ChampagneHighlight.copy(alpha = 0.14f),
        ObsidianHairline.copy(alpha = 0.88f),
        ObsidianHairlineSoft.copy(alpha = 0.55f)
    )
)

/** Sleek obsidian glass vertical sheen for standard card surfaces. */
val ObsidianSlabSurfaceBrush = Brush.verticalGradient(
    colors = listOf(
        Color(0xFF15181F),
        Color(0xFF0E1015)
    )
)

/** Gold-lit obsidian gradient for hero & active cards. */
val ObsidianHeroSurfaceBrush = Brush.linearGradient(
    colors = listOf(
        Color(0xFF1C1909),
        Color(0xFF111318),
        Color(0xFF0C0E12)
    )
)

/** Progress bar molten 24K gold sweep. */
val GoldProgressBrush = Brush.horizontalGradient(
    colors = listOf(
        GoldBurnished,
        GoldSatin,
        GoldLuminous,
        ChampagneHighlight
    )
)

// =============================================================================
// Backwards-Compatible Token Aliases
// =============================================================================
val DarkBackground = ObsidianVoid
val DarkSurface = ObsidianBase
val DarkSurfaceElevated = ObsidianSurfaceHigh
val DarkButtonBackground = ObsidianSurface
val DarkCardBorder = ObsidianHairline

val GoldGradientStart = ChampagneHighlight
val GoldGradientMid = GoldSatin
val GoldGradientEnd = GoldBurnished

val GoldBorderBrush = GoldChampagneRimBrush
val GoldSubtleBorderBrush = ObsidianBevelRimBrush
val GoldActiveBrush = GoldMetallicFillBrush

val YellowPrimary = GoldLuminous
val YellowVariant = GoldSatin
val YellowContainer = GoldAura
val YellowOnContainer = ChampagneHighlight

val TextPrimary = InkPrimary
val TextSecondary = InkSecondary
val TextTertiary = InkMuted
val TextGold = InkGold
val TextOnYellow = InkOnGold

val AccentGreen = StatusEmerald
val AccentRed = StatusCrimson

val StatusGrayBg = StatusStoneBg
val StatusGrayBorder = StatusStoneBorder
