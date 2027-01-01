package dev.cluvex.zedsecure.ui.troy

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class TroyTheme(val title: String, val accent: Color, val accentDeep: Color, val second: Color) {
    Phosphor("فسفری", Color(0xFF39FF14), Color(0xFF0B7A00), Color(0xFF1A3CFF)),
    Ocean("اقیانوس", Color(0xFF2FE6FF), Color(0xFF00688A), Color(0xFF0057FF)),
    Violet("بنفش", Color(0xFFC08CFF), Color(0xFF6527BE), Color(0xFFFF3D9A)),
    Sunset("غروب", Color(0xFFFFB03A), Color(0xFFA34B00), Color(0xFFFF2D55)),
    Graphite("گرافیت", Color(0xFFE6EAF2), Color(0xFF3D4452), Color(0xFF7D8AA8)),
}

@Immutable
data class TroyColors(
    val dark: Boolean,
    val accent: Color,
    val second: Color,
    val bg: Color,
    val text: Color,
    val dim: Color,
    val glass: Color,
    val rim: Color,
    val onAccent: Color,
    val bad: Color,
)

fun troyColors(theme: TroyTheme, dark: Boolean) = TroyColors(
    dark = dark,
    accent = if (dark) theme.accent else theme.accentDeep,
    second = theme.second,
    bg = if (dark) Color(0xFF030720) else Color(0xFFEEF2FB),
    text = if (dark) Color.White else Color(0xFF0B1030),
    dim = if (dark) Color(0x99FFFFFF) else Color(0x990B1030),
    glass = if (dark) Color(0x17FFFFFF) else Color(0x99FFFFFF),
    rim = if (dark) Color(0x66FFFFFF) else Color.White,
    onAccent = if (dark) Color(0xFF02110A) else Color.White,
    bad = Color(0xFFFF4D5E),
)

val LocalTroy = staticCompositionLocalOf { troyColors(TroyTheme.Phosphor, true) }

@Composable
fun TText(
    text: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 15.sp,
    weight: FontWeight = FontWeight.Normal,
    color: Color = LocalTroy.current.text,
    align: TextAlign = TextAlign.Start,
    lines: Int = Int.MAX_VALUE,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = TextStyle(color = color, fontSize = size, fontWeight = weight, textAlign = align),
        maxLines = lines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Frosted surface with a bright top edge, the base of every control. */
@Composable
fun Modifier.glass(radius: Dp = 22.dp, tint: Color = Color.Transparent): Modifier {
    val c = LocalTroy.current
    val shape = RoundedCornerShape(radius)
    return clip(shape)
        .background(c.glass)
        .background(tint)
        .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = if (c.dark) 0.09f else 0.35f), Color.Transparent)))
        .border(1.dp, Brush.linearGradient(listOf(c.rim, c.rim.copy(alpha = 0.06f), c.rim.copy(alpha = 0.3f))), shape)
}

@Composable
fun Modifier.springClick(enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.94f else 1f, spring(dampingRatio = 0.5f, stiffness = 500f))
    return graphicsLayer { scaleX = s; scaleY = s }.clickable(source, null, enabled = enabled, onClick = onClick)
}

@Composable
fun TroyButton(
    label: String,
    modifier: Modifier = Modifier,
    icon: TroyIcon? = null,
    primary: Boolean = false,
    onClick: () -> Unit,
) {
    val c = LocalTroy.current
    val fg = if (primary) c.onAccent else c.text
    Row(
        modifier
            .springClick(onClick = onClick)
            .then(
                if (primary) Modifier.clip(RoundedCornerShape(16.dp))
                    .background(Brush.linearGradient(listOf(c.accent, lerp(c.accent, c.second, 0.35f))))
                else Modifier.glass(16.dp),
            )
            .heightIn(min = 50.dp)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            TIcon(icon, fg, 19.dp)
            Spacer(Modifier.width(8.dp))
        }
        TText(label, size = 14.sp, weight = FontWeight.Bold, color = fg, lines = 1)
    }
}

@Composable
fun TroySwitch(title: String, subtitle: String, on: Boolean, onChange: (Boolean) -> Unit) {
    val c = LocalTroy.current
    val track by animateColorAsState(if (on) c.accent else c.dim.copy(alpha = 0.25f))
    val x by animateDpAsState(if (on) 22.dp else 2.dp, spring(dampingRatio = 0.65f))
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!on) }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            TText(title, weight = FontWeight.SemiBold)
            TText(subtitle, size = 12.sp, color = c.dim)
        }
        Spacer(Modifier.width(12.dp))
        // Absolute offset: the knob is placed from the layout start, so it mirrors correctly in RTL.
        Box(Modifier.size(50.dp, 30.dp).clip(RoundedCornerShape(15.dp)).background(track)) {
            Box(Modifier.offset(x = x, y = 2.dp).size(26.dp).clip(RoundedCornerShape(13.dp)).background(Color.White))
        }
    }
}

@Composable
fun TroyField(value: String, hint: String, onChange: (String) -> Unit) {
    val c = LocalTroy.current
    Box(Modifier.fillMaxWidth().glass(14.dp).padding(14.dp)) {
        if (value.isEmpty()) TText(hint, size = 13.sp, color = c.dim)
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(color = c.text, fontSize = 13.sp),
            cursorBrush = SolidColor(c.accent),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Soft moving colour fields behind the glass. */
@Composable
fun TroyBackground(animate: Boolean) {
    val c = LocalTroy.current
    val t = if (animate) {
        val v by rememberInfiniteTransition().animateFloat(
            0f, 1f, infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Reverse),
        )
        v
    } else 0.5f
    Canvas(Modifier.fillMaxSize().background(c.bg)) {
        fun glow(x: Float, y: Float, r: Float, color: Color) {
            val center = Offset(size.width * x, size.height * y)
            drawCircle(Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), center, size.width * r), size.width * r, center)
        }
        val a = if (c.dark) 0.55f else 0.28f
        glow(0.9f - t * 0.25f, 0.08f + t * 0.06f, 0.95f, c.second.copy(alpha = a))
        glow(0.05f + t * 0.3f, 0.55f - t * 0.08f, 0.75f, c.accent.copy(alpha = a * 0.45f))
        glow(0.7f, 1.0f - t * 0.1f, 0.8f, c.second.copy(alpha = a * 0.7f))
    }
}

enum class TroyIcon { Home, Servers, Settings, Plus, Bolt, Refresh, Crown, Chat, Trash, Clipboard, Qr, File, Link }

@Composable
fun TIcon(icon: TroyIcon, color: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        scale(this.size.width / 24f, pivot = Offset.Zero) { drawIcon(icon, color) }
    }
}

private fun DrawScope.drawIcon(icon: TroyIcon, color: Color) {
    val s = Stroke(1.9f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun path(block: Path.() -> Unit) = drawPath(Path().apply(block), color, style = s)
    fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(color, Offset(x1, y1), Offset(x2, y2), 1.9f, StrokeCap.Round)
    fun ring(x: Float, y: Float, r: Float) = drawCircle(color, r, Offset(x, y), style = s)
    fun box(x: Float, y: Float, w: Float, h: Float) =
        drawRoundRect(color, Offset(x, y), Size(w, h), androidx.compose.ui.geometry.CornerRadius(2f), style = s)
    when (icon) {
        TroyIcon.Home -> path { moveTo(3f, 11f); lineTo(12f, 3.5f); lineTo(21f, 11f); moveTo(5.5f, 10f); lineTo(5.5f, 20f); lineTo(18.5f, 20f); lineTo(18.5f, 10f) }
        TroyIcon.Servers -> { box(3f, 4f, 18f, 6.5f); box(3f, 13.5f, 18f, 6.5f); line(7f, 7.2f, 7.1f, 7.2f); line(7f, 16.7f, 7.1f, 16.7f) }
        TroyIcon.Settings -> { line(4f, 7f, 20f, 7f); line(4f, 17f, 20f, 17f); drawCircle(color, 3f, Offset(9f, 7f)); drawCircle(color, 3f, Offset(15f, 17f)) }
        TroyIcon.Plus -> { line(12f, 5f, 12f, 19f); line(5f, 12f, 19f, 12f) }
        TroyIcon.Bolt -> path { moveTo(13.5f, 2.5f); lineTo(5f, 13.5f); lineTo(11f, 13.5f); lineTo(10f, 21.5f); lineTo(19f, 10f); lineTo(13f, 10f); close() }
        TroyIcon.Refresh -> {
            drawArc(color, 30f, 300f, false, Offset(4f, 4f), Size(16f, 16f), style = s)
            path { moveTo(20f, 7f); lineTo(19.5f, 11.5f); lineTo(15.5f, 10f) }
        }
        TroyIcon.Crown -> path { moveTo(3f, 8f); lineTo(7.5f, 12f); lineTo(12f, 5f); lineTo(16.5f, 12f); lineTo(21f, 8f); lineTo(19f, 19f); lineTo(5f, 19f); close() }
        TroyIcon.Chat -> path { moveTo(21f, 4f); lineTo(3f, 11f); lineTo(9f, 13.5f); lineTo(11f, 20f); lineTo(14.5f, 15.5f); lineTo(19f, 19f); close(); moveTo(9f, 13.5f); lineTo(21f, 4f) }
        TroyIcon.Trash -> { line(4f, 7f, 20f, 7f); line(9f, 4f, 15f, 4f); path { moveTo(6.5f, 7f); lineTo(7.5f, 20f); lineTo(16.5f, 20f); lineTo(17.5f, 7f) } }
        TroyIcon.Clipboard -> { box(5f, 5f, 14f, 16f); box(9f, 3f, 6f, 4f); line(8.5f, 12f, 15.5f, 12f); line(8.5f, 16f, 13f, 16f) }
        TroyIcon.Qr -> { box(3.5f, 3.5f, 6f, 6f); box(14.5f, 3.5f, 6f, 6f); box(3.5f, 14.5f, 6f, 6f); line(14.5f, 14.5f, 15f, 15f); line(20f, 14.5f, 20f, 17f); line(17f, 20f, 20f, 20f) }
        TroyIcon.File -> { path { moveTo(6f, 3f); lineTo(14f, 3f); lineTo(19f, 8f); lineTo(19f, 21f); lineTo(6f, 21f); close(); moveTo(14f, 3f); lineTo(14f, 8f); lineTo(19f, 8f) } }
        TroyIcon.Link -> { ring(8f, 16f, 4f); ring(16f, 8f, 4f); line(10.5f, 13.5f, 13.5f, 10.5f) }
    }
}
