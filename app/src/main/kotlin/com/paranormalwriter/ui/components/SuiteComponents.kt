package com.paranormalwriter.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.paranormalwriter.ui.theme.SuiteColors
import com.paranormalwriter.ui.theme.SuiteRadii

/**
 * Reusable building blocks for the Paranormal investigation suite look (ParaKit).
 * These are deliberately small and idiomatic — screens compose them rather than
 * re-deriving gradients, borders and glows (CLAUDE.md: single responsibility,
 * no inline magic colors). Ported from the sibling Voice app and adapted to the
 * Writer (the active-banner glyph is a pen nib — this is the writing app).
 */

/** Vertical navy gradient with a radial mint glow fading from the top-center. */
@Composable
fun SuiteBackground(
    modifier: Modifier = Modifier,
    detail: Boolean = false,
    content: @Composable () -> Unit,
) {
    val top = if (detail) SuiteColors.DetailBgTop else SuiteColors.BgTop
    val mid = if (detail) SuiteColors.DetailBgMid else SuiteColors.BgMid
    val bottom = if (detail) SuiteColors.DetailBgBottom else SuiteColors.BgBottom
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(top, mid, bottom)))
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(SuiteColors.MintGlow, Color.Transparent),
                        center = Offset(size.width / 2f, 0f),
                        radius = size.height * 0.45f,
                    ),
                    blendMode = androidx.compose.ui.graphics.BlendMode.Plus,
                )
            },
        content = { content() },
    )
}

/**
 * Translucent "glass" section card: white-5% fill, mint border, rounded, with a
 * subtle radial mint highlight at the top. Groups related content.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    radius: androidx.compose.ui.unit.Dp = SuiteRadii.Section,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(SuiteColors.Surface)
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x297CF7C7), Color.Transparent),
                        center = Offset(size.width / 2f, 0f),
                        radius = size.height * 0.9f,
                    ),
                )
            }
            .border(BorderStroke(1.dp, SuiteColors.CardBorder), shape)
            .padding(18.dp),
        content = { content() },
    )
}

/** Convenience: a [GlassCard] containing a [SectionLabel] above its content. */
@Composable
fun SectionCard(
    label: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    GlassCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionLabel(label)
            content()
        }
    }
}

/** UPPERCASE, wide-tracked, muted eyebrow label above a screen title. */
@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelLarge,
        color = SuiteColors.TextFaint,
        modifier = modifier,
    )
}

/** Big screen title. */
@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.displaySmall,
        color = SuiteColors.Text,
        modifier = modifier,
    )
}

/** UPPERCASE section label with a small mint leading dot. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(SuiteColors.Mint),
        )
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = SuiteColors.TextMuted,
        )
    }
}

/**
 * The signature ~180dp circular Start/Stop control. Idle = mint border + mint
 * inner glow; [running] = red border + red glow that pulses (scale + glow).
 */
@Composable
fun PrimaryOrbButton(
    label: String,
    running: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val transition = rememberInfiniteTransition(label = "orb")
    val pulse by transition.animateFloat(
        initialValue = 1f,
        targetValue = if (running) 1.04f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "orbPulse",
    )
    val accent = if (running) SuiteColors.Danger else SuiteColors.Mint
    val glow = if (running) Color(0x40FF6E6E) else SuiteColors.MintGlow

    Box(
        modifier = modifier
            .size(180.dp)
            .scale(if (running) pulse else 1f)
            .clip(CircleShape)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glow, Color.Transparent),
                        center = center,
                        radius = size.minDimension * 0.6f,
                    ),
                    style = Fill,
                )
            }
            .background(SuiteColors.SurfaceFaint, CircleShape)
            .border(BorderStroke(2.dp, accent.copy(alpha = if (running) 0.6f else 0.45f)), CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = if (running) SuiteColors.Danger else SuiteColors.Mint,
        )
    }
}

/**
 * Active session banner: a rounded pill with a pulsing mint dot, a [title], an
 * UPPERCASE "ACTIVE · {meta}" line and a trailing pen-nib glyph (this is the
 * writing app). Mirrors the reference `.active-banner`.
 */
@Composable
fun ActiveBanner(
    title: String,
    meta: String,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "banner")
    val dotAlpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "bannerDot",
    )
    val shape = RoundedCornerShape(SuiteRadii.Banner)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0x2E7CF7C7), Color(0x0F7CF7C7)),
                ),
            )
            .border(BorderStroke(1.dp, SuiteColors.Mint.copy(alpha = 0.32f)), shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(SuiteColors.Mint.copy(alpha = dotAlpha)),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = SuiteColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "ACTIVE · ${meta.uppercase()}",
                style = MaterialTheme.typography.labelMedium,
                color = SuiteColors.TextMuted,
            )
        }
        PenNibGlyph(tint = SuiteColors.Mint.copy(alpha = 0.9f))
    }
}

/**
 * A small pen-nib glyph (a triangular nib with a slit) drawn directly so the
 * banner needs no extended-icons dependency — the writing-app analog of the
 * Voice app's broadcast glyph.
 */
@Composable
private fun PenNibGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val stroke = size.minDimension * 0.09f
        // Nib outline: a downward-pointing triangle.
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.5f, h * 0.92f)
            lineTo(w * 0.18f, h * 0.18f)
            lineTo(w * 0.82f, h * 0.18f)
            close()
        }
        drawPath(path, color = tint, style = Stroke(width = stroke))
        // Center slit.
        drawLine(
            color = tint,
            start = Offset(w * 0.5f, h * 0.30f),
            end = Offset(w * 0.5f, h * 0.70f),
            strokeWidth = stroke,
        )
        // Ink tip.
        drawCircle(color = tint, radius = size.minDimension * 0.06f, center = Offset(w * 0.5f, h * 0.86f))
    }
}

/** Pill back-button for sub-screens: rounded-full, mint-20% border, translucent. */
@Composable
fun PillBackButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(SuiteRadii.Pill)
    Row(
        modifier = modifier
            .clip(shape)
            .background(SuiteColors.Surface)
            .border(BorderStroke(1.dp, SuiteColors.Mint.copy(alpha = 0.2f)), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = null,
            tint = SuiteColors.Text,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(text = label, style = MaterialTheme.typography.titleMedium, color = SuiteColors.Text)
    }
}
