package io.github.mananmodi1487.lumora.ui.theme

import androidx.compose.ui.graphics.Color

// Lumora Neutral Optical Palette
val ObsidianBlack = Color(0xFF050506)   // Deep black background
val CharcoalBase = Color(0xFF090A0C)    // Midnight panel base
val CharcoalSurface = Color(0xFF17191D) // Graphite card surface
val CharcoalElevated = Color(0xFF22252B)// Elevated graphite control

// Translucent Neutral Glass (white 8–12%) & Subtle Edge Highlights (white 20–26%)
val GlassSurface = Color(0x1AFFFFFF)        // ~10% white translucent glass
val GlassSurfaceStrong = Color(0xE0111215)  // High-contrast backing for sheets/readability
val GlassSurfaceSubtle = Color(0x14FFFFFF)  // ~8% white subtle fill
val GlassSurfaceActive = Color(0x1FFFFFFF)  // ~12% white active glass
val GlassBorder = Color(0x33FFFFFF)         // ~20% white subtle edge highlight
val GlassBorderHighlight = Color(0x42FFFFFF)// ~26% white focused edge highlight

// Pearl White & Titanium Grey Foreground Hierarchy
val PearlWhite = Color(0xFFF8F8FA)
val TitaniumGrey = Color(0xFFA5A8AE)
val TitaniumDim = Color(0xFF6E727A)

// Legacy aliases mapped strictly to the new neutral system (no amber/gold or cyan dominance)
val LumoraAmber = PearlWhite
val LumoraAmberBright = PearlWhite
val LumoraAmberDim = Color(0x26FFFFFF)
val OpticalCyan = PearlWhite
val OpticalSilver = PearlWhite
val OpticalMuted = TitaniumGrey
val OpticalSubtle = TitaniumDim

// Semantic Status Colors (sparingly used)
val RecordCrimson = Color(0xFFFF453A)
val FocusGreen = Color(0xFF32D74B)
val ExposureWarning = Color(0xFFFFD60A)
