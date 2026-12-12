package com.chillyboard.app.ui

import android.view.KeyEvent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

enum class ButtonKind { Primary, Soft, Danger }
enum class GlyphKind { Play, Stop, Plus }

@Composable
fun ChillyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.Soft,
    enabled: Boolean = true,
    glyph: GlyphKind? = null,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val hovered by source.collectIsHoveredAsState()
    val base = when (kind) {
        ButtonKind.Primary -> Chilly.Blue
        ButtonKind.Soft -> Chilly.Frost
        ButtonKind.Danger -> Chilly.Alert
    }
    val fg = if (kind == ButtonKind.Soft) Chilly.DeepBlue else Color.White
    val target = when {
        !enabled -> base.copy(alpha = 0.45f)
        pressed -> lerp(base, Chilly.Ink, 0.22f)
        hovered -> if (kind == ButtonKind.Soft) lerp(base, Chilly.Sky, 0.55f) else lerp(base, Color.White, 0.18f)
        else -> base
    }
    val bg by animateColorAsState(target, tween(120), label = "buttonColor")
    val scale by animateFloatAsState(
        if (pressed) 0.95f else if (hovered) 1.03f else 1f, tween(120), label = "buttonScale"
    )
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                if (kind != ButtonKind.Soft && enabled) 4.dp else 0.dp, shape,
                ambientColor = base, spotColor = base,
            )
            .clip(shape)
            .background(bg)
            .hoverable(source, enabled)
            .clickable(
                interactionSource = source, indication = null, enabled = enabled,
                role = Role.Button, onClick = onClick,
            )
            .heightIn(min = 54.dp)
            .padding(horizontal = 22.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (glyph != null) {
            Glyph(glyph, if (enabled) fg else fg.copy(alpha = 0.7f))
            Spacer(Modifier.width(10.dp))
        }
        Text(text, color = fg, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@Composable
fun Glyph(kind: GlyphKind, color: Color, glyphSize: Dp = 16.dp) {
    Canvas(Modifier.size(glyphSize)) {
        val w = this.size.width
        val h = this.size.height
        when (kind) {
            GlyphKind.Play -> drawPath(
                Path().apply {
                    moveTo(w * 0.18f, 0f)
                    lineTo(w, h / 2f)
                    lineTo(w * 0.18f, h)
                    close()
                },
                color,
            )
            GlyphKind.Stop -> drawRoundRect(
                color, Offset(w * 0.12f, h * 0.12f), Size(w * 0.76f, h * 0.76f), CornerRadius(w * 0.12f)
            )
            GlyphKind.Plus -> {
                val t = w * 0.2f
                drawRoundRect(color, Offset(0f, h / 2f - t / 2f), Size(w, t), CornerRadius(t / 2f))
                drawRoundRect(color, Offset(w / 2f - t / 2f, 0f), Size(t, h), CornerRadius(t / 2f))
            }
        }
    }
}

@Composable
fun VolumeSlider(
    label: String,
    value: Float,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onFinished: () -> Unit = {},
) {
    Column(modifier) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = Chilly.Muted)
            Text("${(value * 100).roundToInt()}%", style = MaterialTheme.typography.bodyMedium, color = Chilly.DeepBlue)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            onValueChangeFinished = onFinished,
            colors = SliderDefaults.colors(
                thumbColor = Chilly.Blue,
                activeTrackColor = Chilly.Blue,
                inactiveTrackColor = Chilly.Line,
            ),
        )
    }
}

@Composable
fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(14.dp))
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = Chilly.Ink)
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedTrackColor = Chilly.Blue,
                checkedThumbColor = Color.White,
                uncheckedTrackColor = Chilly.Frost,
                uncheckedThumbColor = Chilly.Sky,
                uncheckedBorderColor = Chilly.Line,
            ),
        )
    }
}

fun formatDuration(ms: Long): String {
    val s = (ms + 500) / 1000
    return "%d:%02d".format(s / 60, s % 60)
}

fun keyLabel(code: Int): String =
    KeyEvent.keyCodeToString(code).removePrefix("KEYCODE_").replace('_', ' ')
