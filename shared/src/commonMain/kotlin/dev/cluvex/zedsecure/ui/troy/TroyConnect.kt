package dev.cluvex.zedsecure.ui.troy

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.cluvex.zedsecure.domain.model.ConnectionState

/** The connect button: crossed sword and shield that light up with a colour ring. */
@Composable
fun ConnectEmblem(state: ConnectionState, onClick: () -> Unit) {
    val c = LocalTroy.current
    val on = state == ConnectionState.Connected
    val busy = state.isTransitioning
    val lit by animateFloatAsState(if (on) 1f else 0f, tween(700, easing = FastOutSlowInEasing))
    val metal by animateColorAsState(if (on) c.accent else c.dim, tween(600))
    val spin = if (on || busy) {
        val v by rememberInfiniteTransition().animateFloat(
            0f, 360f, infiniteRepeatable(tween(if (busy) 1100 else 4200, easing = LinearEasing)),
        )
        v
    } else 0f
    Box(Modifier.size(250.dp).springClick(onClick = onClick), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            if (lit > 0f) {
                drawCircle(
                    Brush.radialGradient(listOf(c.accent.copy(alpha = 0.45f * lit), Color.Transparent), center, r),
                    r,
                )
            }
            drawCircle(c.glass, r * 0.80f)
            drawCircle(c.rim.copy(alpha = 0.35f), r * 0.80f, style = Stroke(1.5.dp.toPx()))
            val ring = r * 0.9f
            if (on || busy) {
                rotate(spin) {
                    drawArc(
                        Brush.sweepGradient(listOf(c.accent, c.second, Color(0xFFFF3DD0), c.accent), center),
                        0f, if (busy) 110f else 360f, false,
                        Offset(center.x - ring, center.y - ring), Size(ring * 2, ring * 2),
                        style = Stroke(6.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            } else {
                drawCircle(c.dim.copy(alpha = 0.2f), ring, style = Stroke(3.dp.toPx()))
            }
            val unit = size.minDimension * 0.54f / 100f
            scale(unit, pivot = Offset.Zero) {
                val dx = (size.width / unit - 100f) / 2f
                val dy = (size.height / unit - 100f) / 2f - 9f
                drawContext.transform.translate(dx, dy)
                drawEmblem(metal, if (on) c.second else c.glass, c.bg)
                drawContext.transform.translate(-dx, -dy)
            }
        }
        AnimatedContent(
            targetState = when {
                on -> "متصل"
                state == ConnectionState.Disconnecting -> "در حال قطع"
                busy -> "در حال اتصال"
                else -> "اتصال"
            },
            transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(200)) },
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 44.dp),
        ) { label ->
            TText(label, size = 17.sp, weight = FontWeight.Black, color = if (on) c.accent else c.text)
        }
    }
}

/** Drawn in a 100x100 box. */
fun DrawScope.drawEmblem(metal: Color, face: Color, edge: Color) {
    val shield = Path().apply {
        moveTo(50f, 8f); lineTo(84f, 20f)
        cubicTo(84f, 52f, 72f, 76f, 50f, 90f)
        cubicTo(28f, 76f, 16f, 52f, 16f, 20f)
        close()
    }
    drawPath(shield, face)
    drawPath(shield, metal, style = Stroke(5f, join = StrokeJoin.Round))
    rotate(45f, Offset(50f, 48f)) {
        val sword = Path().apply {
            moveTo(50f, -6f); lineTo(55.5f, 6f); lineTo(55.5f, 66f)
            lineTo(70f, 66f); lineTo(70f, 74f); lineTo(53.5f, 74f)
            lineTo(53.5f, 90f); lineTo(56f, 96f); lineTo(50f, 101f); lineTo(44f, 96f); lineTo(46.5f, 90f)
            lineTo(46.5f, 74f); lineTo(30f, 74f); lineTo(30f, 66f); lineTo(44.5f, 66f)
            lineTo(44.5f, 6f); close()
        }
        drawPath(sword, edge, style = Stroke(5f, join = StrokeJoin.Round))
        drawPath(sword, metal)
    }
}
