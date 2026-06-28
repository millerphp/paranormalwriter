package com.paranormalwriter.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Suite corner-radius tokens. Named so screens never inline a magic dp
 * (CLAUDE.md: no magic numbers). Values mirror the reference app:
 * section cards 24dp, tiles 22dp, banner 16dp, icon-squares 18dp, pills 999.
 */
object SuiteRadii {
    val Section = 24.dp
    val Tile = 22.dp
    val Banner = 16.dp
    val IconSquare = 18.dp
    val Pill = 999.dp
}

val SuiteShapes = Shapes(
    extraSmall = RoundedCornerShape(SuiteRadii.IconSquare),
    small = RoundedCornerShape(SuiteRadii.Banner),
    medium = RoundedCornerShape(SuiteRadii.Tile),
    large = RoundedCornerShape(SuiteRadii.Section),
    extraLarge = RoundedCornerShape(SuiteRadii.Section),
)
