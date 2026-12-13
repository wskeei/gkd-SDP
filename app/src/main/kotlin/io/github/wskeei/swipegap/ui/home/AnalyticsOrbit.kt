package io.github.wskeei.swipegap.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy.Range
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * A decorative torus knot, not a gauge. Project the 3D curve and cache its lit strips at
 * layout size. Only the composited layer turns, briefly, on entry and period changes.
 * Compose's duration scale also gives a static end frame with system animations disabled.
 */
@Composable
internal fun AnalyticsOrbit(range: Range, modifier: Modifier = Modifier) {
    val rotation = remember { Animatable(-32f) }
    LaunchedEffect(range) {
        val target = when (range) {
            Range.Today -> -6f
            Range.SevenDays -> 14f
            Range.ThirtyDays -> 36f
        }
        rotation.animateTo(target, tween(durationMillis = 520))
    }
    Spacer(
        modifier = modifier
            .graphicsLayer {
                rotationZ = rotation.value
                rotationY = rotation.value * 0.4f
            }
            .drawWithCache {
                val radius = size.minDimension / 2f
                val center = Offset(size.width / 2, size.height / 2)
                val strips = orbitStrips(center, radius)
                val glow = Brush.radialGradient(
                    listOf(Color(0x5541EECB), Color(0x0041EECB)), center, radius,
                )
                val orbit = Stroke(width = radius * 0.006f)
                onDrawBehind {
                    drawCircle(glow, radius, center)
                    drawCircle(Color(0x403FF4D8), radius * 0.944f, center, style = orbit)
                    for (i in 0 until 48) {
                        val angle = (i * PI / 24).toFloat()
                        val direction = Offset(cos(angle), sin(angle)) * radius
                        val major = i % 4 == 0
                        drawLine(
                            color = if (major) Color(0xA0C9FFF2) else Color(0x6057BAAD),
                            start = center + direction * if (major) 0.88f else 0.92f,
                            end = center + direction * 0.944f,
                            strokeWidth = radius * 0.01f,
                        )
                    }
                    strips.forEach { drawPath(it.path, it.paint) }
                    drawCircle(Color(0xFFFDD391), radius * 0.037f, center + Offset(0.76f, -0.56f) * radius)
                }
            },
    )
}

private data class OrbitPoint(val xy: Offset, val depth: Float)
private data class OrbitStrip(val path: Path, val paint: Brush, val depth: Float)

private fun orbitStrips(center: Offset, radius: Float): List<OrbitStrip> {
    val count = 144
    val points = List(count) { i ->
        val t = (2 * PI * i / count).toFloat()
        val ring = 1.86f + cos(3 * t)
        val x = ring * cos(2 * t - 0.6f)
        val y = ring * sin(2 * t - 0.6f)
        val z = sin(3 * t)
        // Tilt 21° around X; positive depth faces the viewer.
        val depth = y * 0.36f + z * 0.933f
        val scale = radius * 0.265f / (1f - depth * 0.07f)
        OrbitPoint(center + Offset(x, y * 0.933f - z * 0.36f) * scale, depth)
    }
    val edges = List(count) { i ->
        val direction = points[(i + 1) % count].xy - points[(i + count - 1) % count].xy
        val width = radius * (0.118f + 0.018f * points[i].depth)
        Offset(-direction.y, direction.x) * (width / direction.getDistance().coerceAtLeast(0.001f))
    }
    return List(count) { i ->
        val j = (i + 1) % count
        val a = points[i]
        val b = points[j]
        val depth = (a.depth + b.depth) * 0.5f
        val edge = edges[i]
        val light = (0.52f + depth * 0.25f - edge.y / radius * 1.2f).coerceIn(0f, 1f)
        val rim = lerp(Color(0xFF247573), Color(0xFFE7FFF8), light)
        val body = lerp(Color(0xFF084041), Color(0xFF43F1C9), light)
        val shadow = lerp(Color(0xFF051C32), Color(0xFF098588), light)
        val paint = Brush.linearGradient(
            0f to rim, 0.12f to body, 0.31f to rim, 0.37f to body,
            0.79f to shadow, 0.92f to body, 1f to rim,
            start = a.xy - edge,
            end = a.xy + edge,
        )
        // A small tangential overlap prevents hairlines along antialiased strip edges.
        val overlap = (b.xy - a.xy) * 0.18f
        val path = Path().apply {
            val start = a.xy - overlap
            val end = b.xy + overlap
            moveTo(start.x - edge.x, start.y - edge.y)
            lineTo(start.x + edge.x, start.y + edge.y)
            lineTo(end.x + edges[j].x, end.y + edges[j].y)
            lineTo(end.x - edges[j].x, end.y - edges[j].y)
            close()
        }
        OrbitStrip(path, paint, depth)
    }.sortedBy { it.depth }
}
