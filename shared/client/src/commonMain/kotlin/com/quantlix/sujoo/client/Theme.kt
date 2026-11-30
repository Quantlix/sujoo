package com.quantlix.sujoo.client

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * "Night Glass", the values of apps/site/src/styles/tokens.css.
 * shortcut: copied by hand and set in the system UI font; generate this theme from one token source and bundle Sora and Inter.
 */
class Palette(
    val bg: Color,
    val surface: Color,
    val line: Color,
    val ink: Color,
    val ink2: Color,
    val accent: Color,
    val onAccent: Color,
    val accentInk: Color,
    val glow: Color,
    val success: Color,
    val focus: Color,
)

val Light =
    Palette(
        bg = Color(0xFFF4F6FA),
        surface = Color(0xFFFFFFFF),
        line = Color(0xFFDCE2EC),
        ink = Color(0xFF0A0F1C),
        ink2 = Color(0xFF4A5366),
        accent = Color(0xFF0A0F1C),
        onAccent = Color(0xFFF2C879),
        accentInk = Color(0xFF7D5A12),
        glow = Color(0xFFD9A441),
        success = Color(0xFF096B5A),
        focus = Color(0xFF2850C8),
    )

val Dark =
    Palette(
        bg = Color(0xFF05070D),
        surface = Color(0xFF0F1626),
        line = Color(0xFF202A40),
        ink = Color(0xFFF5F3EE),
        ink2 = Color(0xFFA9B1C3),
        accent = Color(0xFFF2C879),
        onAccent = Color(0xFF1A1204),
        accentInk = Color(0xFFF2C879),
        glow = Color(0xFFF2C879),
        success = Color(0xFF5ED6C0),
        focus = Color(0xFF8DB4FF),
    )

val LocalPalette = staticCompositionLocalOf { Light }

/** `--dur` with `--ease`: the 200 ms of a state change. */
private val StateChange = tween<Color>(200, easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f))

/** Text with tabular, lining figures, so times line up in a column. */
@Composable
fun Txt(
    text: String,
    size: TextUnit = 15.sp,
    color: Color = LocalPalette.current.ink,
    weight: FontWeight = FontWeight.Normal,
    modifier: Modifier = Modifier,
) = BasicText(text, modifier, TextStyle(color = color, fontSize = size, fontWeight = weight, fontFeatureSettings = "tnum, lnum"))

/** A pill button. Flat in every state: hover and focus change colour only, never a shadow or a glow. */
@Composable
fun Pill(
    label: String,
    primary: Boolean = false,
    /** What a screen reader says when the label alone is not enough, for example "Undo prayed for Dhuhr". */
    description: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val palette = LocalPalette.current
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val focused by interaction.collectIsFocusedAsState()
    val rest = if (primary) palette.accent else palette.ink.copy(alpha = 0.08f)
    val hover = if (primary) lerp(palette.accent, palette.onAccent, 0.14f) else palette.ink.copy(alpha = 0.12f)
    val fill by animateColorAsState(if (hovered && enabled) hover else rest, StateChange)
    Box(
        Modifier
            .height(36.dp)
            .clip(CircleShape)
            .background(if (enabled) fill else palette.ink.copy(alpha = 0.04f))
            .border(2.dp, if (focused) palette.focus else Color.Transparent, CircleShape)
            .clickable(interaction, indication = null, enabled = enabled, onClickLabel = description, role = Role.Button, onClick = onClick)
            .padding(horizontal = 17.dp),
        contentAlignment = Alignment.Center,
    ) {
        val ink = if (primary) palette.onAccent else palette.ink
        Txt(label, 14.sp, if (enabled) ink else palette.ink2, FontWeight.SemiBold)
    }
}

/** The hairline between ruled rows: surfaces are set apart by a 1px line, not a shadow. */
@Composable
fun Rule() = Box(Modifier.fillMaxWidth().height(1.dp).background(LocalPalette.current.line))
