package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Core Obsidian & Gold Terminal Palette
val BgObsidian = Color(0xFF07090C)
val BgCarbon = Color(0xFF0B0E13)
val SurfPanel = Color(0xFF10151C)
val SurfCard = Color(0xFF141B24)
val SurfOverlay = Color(0xFF1A222D)
val LineHairline = Color(0xFF232D3A)
val LineStrong = Color(0xFF2E3A4A)

val GoldPrimary = Color(0xFFF5B52E)
val GoldBright = Color(0xFFFFD60A)
val GoldDark = Color(0xFFC98D12)
val GoldOn = Color(0xFF1A1209)

val BullEmerald = Color(0xFF00E676)
val BullEmeraldDim = Color(0xFF16C784)
val BullBg = Color(0x2900E676)

val BearCrimson = Color(0xFFFF1744)
val BearSoft = Color(0xFFFF3B5C)
val BearDark = Color(0xFFA80F2C)
val BearBg = Color(0x29FF1744)

val InfoCyan = Color(0xFF22D3EE)
val InfoMagenta = Color(0xFFFF00FF)
val RoyalBlue = Color(0xFF4169E1)
val RoyalBlueDark = Color(0xFF2B3F9E)

val WarnAmber = Color(0xFFFFB020)
val WarnBg = Color(0x29FFB020)

val PaperText = Color(0xFFE8EDF2)
val MutedText = Color(0xFF8B98A9)
val SubtleText = Color(0xFF5D6A7C)
val NeutralBg = Color(0x1F8B98A9)

@Immutable
data class CockpitColors(
    val bg: Color = BgObsidian,
    val bg2: Color = BgCarbon,
    val surf: Color = SurfPanel,
    val surf2: Color = SurfCard,
    val over: Color = SurfOverlay,
    val line: Color = LineHairline,
    val line2: Color = LineStrong,
    val gold: Color = GoldPrimary,
    val gold2: Color = GoldBright,
    val goldDark: Color = GoldDark,
    val onGold: Color = GoldOn,
    val bull: Color = BullEmerald,
    val bullBg: Color = BullBg,
    val bear: Color = BearCrimson,
    val bearSoft: Color = BearSoft,
    val bearBg: Color = BearBg,
    val info: Color = InfoCyan,
    val magenta: Color = InfoMagenta,
    val royal: Color = RoyalBlue,
    val royalDark: Color = RoyalBlueDark,
    val warn: Color = WarnAmber,
    val warnBg: Color = WarnBg,
    val paper: Color = PaperText,
    val muted: Color = MutedText,
    val subtle: Color = SubtleText,
    val neutralBg: Color = NeutralBg
)

val LocalCockpitColors = staticCompositionLocalOf { CockpitColors() }
