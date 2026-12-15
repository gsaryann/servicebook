package com.servicebook.ui.care

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.servicebook.data.weather.Condition
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private const val BLIZZARD_WIND_KPH = 25.0

private fun atmosphereGradient(condition: Condition, isDay: Boolean): List<Color> = when (condition) {
    Condition.CLEAR -> if (isDay) {
        listOf(Color(0xFF1D4ED8), Color(0xFF2563EB), Color(0xFF1E3A8A))
    } else {
        listOf(Color(0xFF0B1528), Color(0xFF112240), Color(0xFF0D1B33))
    }
    Condition.CLOUDY -> if (isDay) {
        listOf(Color(0xFF274264), Color(0xFF39597D), Color(0xFF1D3350))
    } else {
        listOf(Color(0xFF101E33), Color(0xFF1B2D47), Color(0xFF0F1B2E))
    }
    Condition.FOG -> if (isDay) {
        listOf(Color(0xFF2E435A), Color(0xFF455C73), Color(0xFF24364B))
    } else {
        listOf(Color(0xFF142030), Color(0xFF233347), Color(0xFF111C2B))
    }
    Condition.RAIN -> if (isDay) {
        listOf(Color(0xFF173252), Color(0xFF1F446B), Color(0xFF122742))
    } else {
        listOf(Color(0xFF0D1C31), Color(0xFF142942), Color(0xFF0A1626))
    }
    Condition.SLEET -> if (isDay) {
        listOf(Color(0xFF1A3554), Color(0xFF274C70), Color(0xFF152B45))
    } else {
        listOf(Color(0xFF0E1D33), Color(0xFF172D47), Color(0xFF0C182A))
    }
    Condition.SNOW -> if (isDay) {
        listOf(Color(0xFF163659), Color(0xFF224E7A), Color(0xFF142D4A))
    } else {
        listOf(Color(0xFF0D1F38), Color(0xFF153052), Color(0xFF0B1A30))
    }
    Condition.STORM -> listOf(Color(0xFF0C172B), Color(0xFF182742), Color(0xFF091121))
}

@Composable
fun WeatherAtmosphereBackdrop(
    condition: Condition,
    isDay: Boolean,
    windKph: Double,
    modifier: Modifier = Modifier
) {
    val isBlizzard = condition == Condition.SNOW && windKph >= BLIZZARD_WIND_KPH
    val cycleDurationMs = when {
        condition == Condition.RAIN || condition == Condition.STORM -> 1800
        condition == Condition.SLEET -> 2600
        isBlizzard -> 2200
        condition == Condition.SNOW -> 6400
        condition == Condition.CLOUDY || condition == Condition.FOG -> 14000
        else -> 8000
    }

    val infiniteTransition = rememberInfiniteTransition(label = "weatherAtmosphere")
    val progress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = cycleDurationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "weatherProgress"
    )
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "weatherPulse"
    )

    val gradientColors = atmosphereGradient(condition, isDay)

    Box(
        modifier = modifier.background(Brush.linearGradient(colors = gradientColors))
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            when (condition) {
                Condition.CLEAR -> {
                    if (isDay) drawSun(pulse) else drawMoonAndStars(progress, pulse, gradientColors[1])
                }
                Condition.CLOUDY -> {
                    if (isDay) drawSun(pulse, alphaScale = 0.45f) else drawMoonAndStars(progress, pulse, gradientColors[1], alphaScale = 0.55f)
                    drawClouds(progress, isDay)
                }
                Condition.FOG -> drawFog(progress, pulse)
                Condition.RAIN -> {
                    drawClouds(progress, isDay, alphaScale = 0.65f)
                    drawRain(progress, windKph, heavy = false)
                }
                Condition.SLEET -> {
                    drawRain(progress, windKph, heavy = false, alphaScale = 0.7f)
                    drawSnow(progress, windKph, blizzard = false, count = 10)
                }
                Condition.SNOW -> drawSnow(progress, windKph, blizzard = isBlizzard, count = if (isBlizzard) 24 else 16)
                Condition.STORM -> {
                    drawRain(progress, windKph.coerceAtLeast(20.0), heavy = true)
                    drawLightning(progress)
                }
            }
        }
    }
}

private fun DrawScope.drawSun(pulse: Float, alphaScale: Float = 1f) {
    // Positioned in the lower-right open area so it never sits behind the top-right chip/button
    val center = Offset(size.width * 0.86f, size.height * 0.58f)
    val glowRadius = size.width * (0.28f + pulse * 0.03f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFDE68A).copy(alpha = 0.36f * alphaScale),
                Color(0xFFFBBF24).copy(alpha = 0.14f * alphaScale),
                Color.Transparent
            ),
            center = center,
            radius = glowRadius
        ),
        radius = glowRadius,
        center = center
    )
    drawCircle(
        color = Color(0xFFFEF08A).copy(alpha = 0.72f * alphaScale),
        radius = 16f + pulse * 1.5f,
        center = center
    )
}

private fun DrawScope.drawMoonAndStars(
    progress: Float,
    pulse: Float,
    cutoutColor: Color,
    alphaScale: Float = 1f
) {
    val moonCenter = Offset(size.width * 0.86f, size.height * 0.58f)
    val glowRadius = size.width * 0.24f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFBAE6FD).copy(alpha = 0.22f * alphaScale),
                Color.Transparent
            ),
            center = moonCenter,
            radius = glowRadius
        ),
        radius = glowRadius,
        center = moonCenter
    )
    drawCircle(
        color = Color(0xFFE0F2FE).copy(alpha = 0.90f * alphaScale),
        radius = 15f,
        center = moonCenter
    )
    drawCircle(
        color = cutoutColor,
        radius = 13.5f,
        center = Offset(moonCenter.x + 6.5f, moonCenter.y - 3.5f)
    )

    val stars = listOf(
        Triple(0.14f, 0.22f, 0.0f),
        Triple(0.28f, 0.14f, 0.25f),
        Triple(0.45f, 0.26f, 0.55f),
        Triple(0.60f, 0.16f, 0.80f),
        Triple(0.71f, 0.34f, 0.40f),
        Triple(0.20f, 0.46f, 0.65f),
        Triple(0.54f, 0.48f, 0.15f),
        Triple(0.92f, 0.48f, 0.90f),
        Triple(0.36f, 0.38f, 0.35f),
        Triple(0.78f, 0.58f, 0.70f)
    )
    stars.forEach { (xf, yf, phase) ->
        val twinkle = (0.35f + 0.65f * abs(sin(((progress + phase) * 2.0 * PI).toFloat()))) * alphaScale
        drawCircle(
            color = Color(0xFFE2E8F0).copy(alpha = twinkle * 0.78f),
            radius = if (phase > 0.5f) 2.2f else 1.5f,
            center = Offset(size.width * xf, size.height * yf)
        )
    }
}

private fun DrawScope.drawClouds(progress: Float, isDay: Boolean, alphaScale: Float = 1f) {
    val baseColor = if (isDay) Color(0xFFE2E8F0) else Color(0xFF94A3B8)
    val puffs = listOf(
        Triple(0.18f, 0.26f, 34f),
        Triple(0.26f, 0.22f, 42f),
        Triple(0.35f, 0.27f, 30f),
        Triple(0.68f, 0.36f, 36f),
        Triple(0.77f, 0.31f, 46f),
        Triple(0.87f, 0.36f, 32f)
    )
    val drift = sin(progress * 2f * PI.toFloat()) * size.width * 0.05f
    puffs.forEachIndexed { idx, (xf, yf, r) ->
        val dir = if (idx < 3) 1f else -1f
        drawCircle(
            color = baseColor.copy(alpha = (if (isDay) 0.16f else 0.11f) * alphaScale),
            radius = r,
            center = Offset(size.width * xf + drift * dir, size.height * yf)
        )
    }
}

private fun DrawScope.drawFog(progress: Float, pulse: Float) {
    val drift = sin(progress * 2f * PI.toFloat()) * size.width * 0.08f
    val bands = listOf(0.28f to 1f, 0.54f to -1f, 0.78f to 0.7f)
    bands.forEach { (yf, dir) ->
        val y = size.height * yf
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color(0xFFCBD5E1).copy(alpha = 0.16f + pulse * 0.05f),
                    Color(0xFFE2E8F0).copy(alpha = 0.20f),
                    Color.Transparent
                )
            ),
            start = Offset(-size.width * 0.1f + drift * dir, y),
            end = Offset(size.width * 1.1f + drift * dir, y),
            strokeWidth = 26f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawRain(
    progress: Float,
    windKph: Double,
    heavy: Boolean,
    alphaScale: Float = 1f
) {
    val slant = (5f + (windKph.toFloat() * 0.35f)).coerceIn(5f, 20f)
    val length = if (heavy) 22f else 17f
    val count = if (heavy) 16 else 11
    for (i in 0 until count) {
        val xFrac = ((i * 0.17f + 0.06f) % 0.96f)
        val phase = (i * 0.29f) % 1f
        val yFrac = (progress + phase) % 1f
        val alpha = (1f - abs(yFrac - 0.5f) * 1.7f).coerceIn(0f, 0.58f) * alphaScale
        val start = Offset(size.width * xFrac, size.height * yFrac)
        val end = Offset(start.x - slant, start.y + length)
        drawLine(
            color = Color(0xFFBAE6FD).copy(alpha = alpha),
            start = start,
            end = end,
            strokeWidth = if (heavy) 2.2f else 1.8f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawSnow(
    progress: Float,
    windKph: Double,
    blizzard: Boolean,
    count: Int
) {
    val windShift = if (blizzard) size.width * 0.42f else (windKph.toFloat() * 1.2f).coerceIn(0f, 28f)
    for (i in 0 until count) {
        val xSeed = ((i * 0.19f + 0.05f) % 1.0f)
        val phase = (i * 0.31f) % 1.0f
        val radius = 2.0f + (i % 3) * 1.1f
        val yFrac = (progress + phase) % 1.0f
        val xPos = if (blizzard) {
            ((size.width * xSeed - yFrac * windShift) % size.width + size.width) % size.width
        } else {
            val sway = sin((yFrac * 2f * PI.toFloat()) + i) * 10f
            ((size.width * xSeed + sway - yFrac * windShift) % size.width + size.width) % size.width
        }
        val alpha = when {
            yFrac < 0.15f -> yFrac / 0.15f
            yFrac > 0.85f -> (1f - yFrac) / 0.15f
            else -> 1f
        } * (if (blizzard) 0.78f else 0.68f)
        drawCircle(
            color = Color(0xFFE0F2FE).copy(alpha = alpha),
            radius = radius,
            center = Offset(xPos, size.height * yFrac)
        )
    }

    if (blizzard) {
        for (i in 0 until 4) {
            val y = size.height * (0.24f + i * 0.20f)
            val xShift = ((1f - ((progress + i * 0.25f) % 1f)) * size.width * 1.2f) - size.width * 0.1f
            drawLine(
                color = Color(0xFFE0F2FE).copy(alpha = 0.18f),
                start = Offset(xShift, y),
                end = Offset(xShift - 54f, y + 12f),
                strokeWidth = 2f,
                cap = StrokeCap.Round
            )
        }
    }
}

private fun DrawScope.drawLightning(progress: Float) {
    // Brief double flash near progress ~0.78..0.86
    val flashAlpha = when {
        progress in 0.78f..0.81f -> 0.24f
        progress in 0.83f..0.86f -> 0.14f
        else -> 0f
    }
    if (flashAlpha <= 0f) return

    drawRect(color = Color(0xFFE0F2FE).copy(alpha = flashAlpha * 0.55f))

    val bx = size.width * 0.80f
    val path = Path().apply {
        moveTo(bx, size.height * 0.08f)
        lineTo(bx - 14f, size.height * 0.34f)
        lineTo(bx - 2f, size.height * 0.34f)
        lineTo(bx - 18f, size.height * 0.64f)
    }
    drawPath(
        path = path,
        color = Color(0xFFFEF08A).copy(alpha = (flashAlpha * 3.5f).coerceAtMost(0.9f)),
        style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}
