package com.paranormalwriter.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Paranormal investigation suite color tokens, shared verbatim with the reference
 * app's palette so every suite app (ParaKit identity) looks like one family.
 * These are the single source of truth — composables must reference these names,
 * never inline hex literals (CLAUDE.md: no magic strings).
 */
object SuiteColors {
    // Primary "mint" accent and its on-color / shade / tint.
    val Mint = Color(0xFF7CF7C7)
    val MintShade = Color(0xFF6DDAB0)
    val MintTint = Color(0xFF8AF8CD)
    val OnMint = Color(0xFF052016)

    // Secondary "soft blue" accent and its on-color.
    val SoftBlue = Color(0xFF8EB8FF)
    val OnSoftBlue = Color(0xFF06111F)

    // Foreground text.
    val Text = Color(0xFFE5EEF8)
    val TextMuted = Color(0xB3E5EEF8) // ~70% alpha
    val TextFaint = Color(0x99E5EEF8) // ~60% alpha

    // Active / record / danger accent.
    val Danger = Color(0xFFFF6E6E)

    // Background gradient stops (home / session surfaces).
    val BgTop = Color(0xFF06111F)
    val BgMid = Color(0xFF081525)
    val BgBottom = Color(0xFF050B13)

    // Background gradient stops (detail surfaces — slightly bluer).
    val DetailBgTop = Color(0xFF051019)
    val DetailBgMid = Color(0xFF071523)
    val DetailBgBottom = Color(0xFF04090F)

    // Radial mint glow that fades from the top-center.
    val MintGlow = Color(0x2E7CF7C7) // rgba(124,247,199,0.18)

    // Glass surfaces and borders.
    val Surface = Color(0x0DFFFFFF) // white @ 5%
    val SurfaceFaint = Color(0x09FFFFFF) // white @ ~3.5%
    val CardBorder = Color(0x2E7CF7C7) // mint @ ~18%
    val Divider = Color(0x1A7CF7C7) // mint @ ~10%
}
