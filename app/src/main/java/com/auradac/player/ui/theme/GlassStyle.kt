package com.auradac.player.ui.theme

import android.graphics.BitmapFactory
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Palette extracted from album artwork to drive the Sapphire / Liquid Glass ambient backdrop.
 */
data class ArtworkPalette(
    val primary: Color = Color(0xFF1F3266),
    val secondary: Color = Color(0xFF321E63),
    val accent: Color = AuraColors.Gold
)

private val paletteCache = ConcurrentHashMap<String, ArtworkPalette>()

private fun defaultPaletteForSeed(seed: String): ArtworkPalette {
    return when (abs(seed.hashCode()) % 5) {
        0 -> ArtworkPalette(Color(0xFF1E3572), Color(0xFF3B206D), AuraColors.Gold)
        1 -> ArtworkPalette(Color(0xFF17456E), Color(0xFF2F1F6B), AuraColors.Cyan)
        2 -> ArtworkPalette(Color(0xFF0E4B49), Color(0xFF1A2F63), AuraColors.Emerald)
        3 -> ArtworkPalette(Color(0xFF4D1F58), Color(0xFF1C2D66), AuraColors.Rose)
        else -> ArtworkPalette(Color(0xFF292266), Color(0xFF143C6E), AuraColors.Gold)
    }
}

@Composable
fun rememberArtworkPalette(artworkPath: String?, seedTitle: String?): ArtworkPalette {
    val key = "${artworkPath.orEmpty()}|${seedTitle.orEmpty()}"
    val fallback = if (seedTitle.isNullOrBlank()) {
        ArtworkPalette(Color(0xFF182A5C), Color(0xFF2B1A56), AuraColors.Gold)
    } else {
        defaultPaletteForSeed(seedTitle)
    }
    val extracted by produceState(initialValue = paletteCache[key] ?: fallback, key) {
        val cached = paletteCache[key]
        if (cached != null) {
            value = cached
            return@produceState
        }
        if (artworkPath.isNullOrBlank()) {
            value = fallback
            return@produceState
        }
        val computed = withContext(Dispatchers.IO) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inSampleSize = 8 }
                val bmp = BitmapFactory.decodeFile(artworkPath, opts) ?: return@runCatching fallback
                try {
                    val w = bmp.width.coerceAtLeast(1)
                    val h = bmp.height.coerceAtLeast(1)
                    var rSum = 0L; var gSum = 0L; var bSum = 0L; var count = 0L
                    var bestSat = -1f
                    var accentColor = fallback.accent
                    val stepX = (w / 10).coerceAtLeast(1)
                    val stepY = (h / 10).coerceAtLeast(1)
                    val hsv = FloatArray(3)
                    for (y in 0 until h step stepY) {
                        for (x in 0 until w step stepX) {
                            val px = bmp.getPixel(x, y)
                            val r = (px ushr 16) and 0xFF
                            val g = (px ushr 8) and 0xFF
                            val b = px and 0xFF
                            rSum += r; gSum += g; bSum += b; count++
                            android.graphics.Color.RGBToHSV(r, g, b, hsv)
                            val score = hsv[1] * (0.4f + hsv[2] * 0.6f)
                            if (hsv[2] > 0.25f && hsv[2] < 0.96f && score > bestSat) {
                                bestSat = score
                                hsv[2] = hsv[2].coerceIn(0.70f, 0.98f)
                                hsv[1] = hsv[1].coerceIn(0.45f, 0.90f)
                                accentColor = Color(android.graphics.Color.HSVToColor(hsv))
                            }
                        }
                    }
                    if (count == 0L) return@runCatching fallback
                    val avgR = (rSum / count).toInt()
                    val avgG = (gSum / count).toInt()
                    val avgB = (bSum / count).toInt()
                    val primaryHsv = FloatArray(3)
                    android.graphics.Color.colorToHSV(android.graphics.Color.rgb(avgR, avgG, avgB), primaryHsv)
                    primaryHsv[1] = (primaryHsv[1] * 1.25f).coerceIn(0.32f, 0.84f)
                    primaryHsv[2] = primaryHsv[2].coerceIn(0.26f, 0.48f)
                    val primary = Color(android.graphics.Color.HSVToColor(primaryHsv))

                    val secondaryHsv = floatArrayOf(
                        (primaryHsv[0] + 48f) % 360f,
                        (primaryHsv[1] * 0.95f).coerceIn(0.28f, 0.78f),
                        (primaryHsv[2] * 0.88f).coerceIn(0.22f, 0.42f)
                    )
                    val secondary = Color(android.graphics.Color.HSVToColor(secondaryHsv))
                    ArtworkPalette(primary, secondary, accentColor)
                } finally {
                    bmp.recycle()
                }
            }.getOrDefault(fallback)
        }
        if (paletteCache.size > 48) paletteCache.clear()
        paletteCache[key] = computed
        value = computed
    }
    return extracted
}

/**
 * 120 Hz zero-jank Liquid Glass ambient aurora backdrop.
 * - Static RenderEffect blur ONLY on the cached album-art wallpaper (cached in GPU texture once per track)
 * - Pure GPU-cheap soft radial gradient orbs on Canvas (zero per-frame blur stalls -> locked 120 fps!)
 */
@Composable
fun AmbientGlassBackdrop(
    palette: ArtworkPalette,
    isPlaying: Boolean,
    artworkPath: String? = null,
    intense: Boolean = false,
    modifier: Modifier = Modifier
) {
    val c1 by animateColorAsState(palette.primary, tween(750), label = "ambPrimary")
    val c2 by animateColorAsState(palette.secondary, tween(750), label = "ambSecondary")
    val c3 by animateColorAsState(palette.accent, tween(750), label = "ambAccent")

    val bgArtwork by produceState<ImageBitmap?>(initialValue = null, artworkPath) {
        value = if (artworkPath.isNullOrBlank()) null else withContext(Dispatchers.IO) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                val raw = BitmapFactory.decodeFile(artworkPath, opts) ?: return@runCatching null
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    raw.asImageBitmap()
                } else {
                    val blurred = fastBlurFallback(raw, radius = 10)
                    if (blurred !== raw) raw.recycle()
                    blurred.asImageBitmap()
                }
            }.getOrNull()
        }
    }

    val inf = rememberInfiniteTransition(label = "ambDrift")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isPlaying) 16000 else 30000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ambPhase"
    )

    val hasPoster = bgArtwork != null
    val strength = when {
        hasPoster && intense -> 0.28f
        hasPoster -> 0.22f
        intense -> 0.62f
        else -> 0.40f
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AuraColors.Obsidian)
    ) {
        // Clearly visible blurred song poster wallpaper with smooth crossfade on track change
        androidx.compose.animation.Crossfade(
            targetState = bgArtwork,
            animationSpec = tween(550),
            label = "posterBackdropCrossfade"
        ) { art ->
            if (art != null) {
                Image(
                    bitmap = art,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = if (intense) 0.68f else 0.38f
                            scaleX = 1.18f
                            scaleY = 1.18f
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                compositingStrategy = CompositingStrategy.Offscreen
                                renderEffect = RenderEffect
                                    .createBlurEffect(42f, 42f, Shader.TileMode.MIRROR)
                                    .asComposeRenderEffect()
                            }
                        }
                )
            }
        }

        // Ultra-fluid 120 Hz natively-soft radial gradient orbs (NO per-frame RenderEffect stall!)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            val x1 = w * (0.20f + 0.15f * cos(phase))
            val y1 = h * (0.14f + 0.08f * sin(phase))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(c1.copy(alpha = strength), c1.copy(alpha = strength * 0.28f), Color.Transparent),
                    center = Offset(x1, y1),
                    radius = w * 0.96f
                ),
                radius = w * 0.96f,
                center = Offset(x1, y1)
            )

            val x2 = w * (0.84f + 0.14f * sin(phase * 0.85f))
            val y2 = h * (0.44f + 0.11f * cos(phase * 0.72f))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(c2.copy(alpha = strength * 0.92f), c2.copy(alpha = strength * 0.24f), Color.Transparent),
                    center = Offset(x2, y2),
                    radius = w * 0.92f
                ),
                radius = w * 0.92f,
                center = Offset(x2, y2)
            )

            val x3 = w * (0.50f + 0.16f * sin(phase * 1.15f + 1.3f))
            val y3 = h * (0.86f + 0.05f * cos(phase * 0.92f))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(c3.copy(alpha = strength * 0.34f), Color.Transparent),
                    center = Offset(x3, y3),
                    radius = w * 0.84f
                ),
                radius = w * 0.84f,
                center = Offset(x3, y3)
            )
        }

        // Light optical contrast veil so the blurred song poster glows clearly behind glass UI
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x28000000),
                            Color(0x1404060E),
                            Color(0x5803040A)
                        )
                    )
                )
        )
    }
}

private fun fastBlurFallback(src: android.graphics.Bitmap, radius: Int): android.graphics.Bitmap {
    val scale = 0.22f
    val sw = (src.width * scale).toInt().coerceAtLeast(16)
    val sh = (src.height * scale).toInt().coerceAtLeast(16)
    val bmp = android.graphics.Bitmap.createScaledBitmap(src, sw, sh, true)
    val w = bmp.width
    val h = bmp.height
    val pixels = IntArray(w * h)
    val temp = IntArray(w * h)
    bmp.getPixels(pixels, 0, w, 0, 0, w, h)
    val r = radius.coerceIn(2, 16)
    val div = r * 2 + 1
    // Two-pass separable box blur (fast ~1 ms on tiny downscaled poster)
    repeat(2) {
        for (y in 0 until h) {
            var rSum = 0; var gSum = 0; var bSum = 0
            for (i in -r..r) {
                val p = pixels[y * w + i.coerceIn(0, w - 1)]
                rSum += (p ushr 16) and 0xFF
                gSum += (p ushr 8) and 0xFF
                bSum += p and 0xFF
            }
            for (x in 0 until w) {
                temp[y * w + x] = (0xFF shl 24) or ((rSum / div) shl 16) or ((gSum / div) shl 8) or (bSum / div)
                val outP = pixels[y * w + (x - r).coerceIn(0, w - 1)]
                val inP = pixels[y * w + (x + r + 1).coerceIn(0, w - 1)]
                rSum += ((inP ushr 16) and 0xFF) - ((outP ushr 16) and 0xFF)
                gSum += ((inP ushr 8) and 0xFF) - ((outP ushr 8) and 0xFF)
                bSum += (inP and 0xFF) - (outP and 0xFF)
            }
        }
        for (x in 0 until w) {
            var rSum = 0; var gSum = 0; var bSum = 0
            for (i in -r..r) {
                val p = temp[i.coerceIn(0, h - 1) * w + x]
                rSum += (p ushr 16) and 0xFF
                gSum += (p ushr 8) and 0xFF
                bSum += p and 0xFF
            }
            for (y in 0 until h) {
                pixels[y * w + x] = (0xFF shl 24) or ((rSum / div) shl 16) or ((gSum / div) shl 8) or (bSum / div)
                val outP = temp[(y - r).coerceIn(0, h - 1) * w + x]
                val inP = temp[(y + r + 1).coerceIn(0, h - 1) * w + x]
                rSum += ((inP ushr 16) and 0xFF) - ((outP ushr 16) and 0xFF)
                gSum += ((inP ushr 8) and 0xFF) - ((outP ushr 8) and 0xFF)
                bSum += (inP and 0xFF) - (outP and 0xFF)
            }
        }
    }
    bmp.setPixels(pixels, 0, w, 0, 0, w, h)
    return bmp
}

/**
 * Fluid bouncy liquid-glass touch feedback modifier:
 * elastic press squash + spring overshoot bounce + crisp haptic tick at 120 Hz.
 */
fun Modifier.liquidTouch(
    pressedScale: Float = 0.92f,
    enableHaptic: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.46f, stiffness = 450f),
        label = "liquidScale"
    )
    val sheenAlpha by animateFloatAsState(
        targetValue = if (pressed) 0.22f else 0f,
        animationSpec = tween(durationMillis = if (pressed) 80 else 220),
        label = "liquidSheen"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .drawBehind {
            if (sheenAlpha > 0.005f) {
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = sheenAlpha),
                            Color(0xFFF2C977).copy(alpha = sheenAlpha * 0.35f),
                            Color.Transparent
                        )
                    )
                )
            }
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = {
                if (enableHaptic) {
                    runCatching { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
                }
                onClick()
            }
        )
}

/**
 * Non-intercepting bouncy press scale for Material3 Buttons, OutlinedButtons, IconButtons, and FilterChips.
 */
fun Modifier.bouncyPress(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.91f
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.44f, stiffness = 470f),
        label = "bouncyPress"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Dual-tone Liquid Glass refraction border mimicking curved optical crystal catching light.
 */
fun glassBorderBrush(
    tint: Color = Color.White,
    topAlpha: Float = 0.38f,
    bottomAlpha: Float = 0.08f
): Brush = Brush.linearGradient(
    colors = listOf(
        Color.White.copy(alpha = topAlpha),
        tint.copy(alpha = (topAlpha * 0.55f).coerceAtLeast(0.12f)),
        Color.White.copy(alpha = 0.07f),
        Color.White.copy(alpha = (bottomAlpha * 1.9f).coerceAtMost(0.22f))
    )
)

fun glassFillBrush(
    tint: Color = Color.White,
    topAlpha: Float = 0.13f,
    bottomAlpha: Float = 0.05f
): Brush = Brush.verticalGradient(
    colors = listOf(
        tint.copy(alpha = topAlpha),
        Color(0xFF101628).copy(alpha = 0.46f),
        Color(0xFF070A14).copy(alpha = 0.56f),
        tint.copy(alpha = bottomAlpha)
    )
)

/**
 * Modifier adding frosted Liquid Glass fill + diagonal iridescent rim.
 */
fun Modifier.glassPanel(
    shape: Shape,
    tint: Color = Color.White,
    borderTint: Color = Color.White,
    fillAlphaTop: Float = 0.13f,
    fillAlphaBottom: Float = 0.05f,
    borderTopAlpha: Float = 0.34f,
    borderWidth: Dp = 0.85.dp
): Modifier = this
    .clip(shape)
    .background(glassFillBrush(tint, fillAlphaTop, fillAlphaBottom))
    .border(borderWidth, glassBorderBrush(borderTint, borderTopAlpha), shape)

/**
 * Flagship Liquid Glass Card with crystal refraction edge, convex upper specular sheen,
 * and optional fluid liquid-touch press bounce.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    tint: Color = Color.White,
    borderTint: Color = Color.White,
    elevated: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && pressed) 0.952f else 1f,
        animationSpec = spring(dampingRatio = 0.44f, stiffness = 460f),
        label = "glassCardPress"
    )
    val borderAlpha by animateFloatAsState(
        targetValue = if (onClick != null && pressed) 0.72f else if (elevated) 0.56f else 0.38f,
        animationSpec = tween(durationMillis = if (pressed) 80 else 200),
        label = "glassCardBorderPulse"
    )
    val baseFill = if (elevated) {
        Color(0xFF1A2236).copy(alpha = if (onClick != null && pressed) 0.56f else 0.44f)
    } else {
        Color(0xFF101624).copy(alpha = if (onClick != null && pressed) 0.46f else 0.34f)
    }
    val border = BorderStroke(
        width = if (elevated || (onClick != null && pressed)) 1.25.dp else 1.05.dp,
        brush = Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = (borderAlpha + 0.14f).coerceAtMost(0.92f)),
                borderTint.copy(alpha = if (elevated || pressed) 0.54f else 0.28f),
                Color.White.copy(alpha = if (pressed) 0.22f else 0.10f),
                borderTint.copy(alpha = if (elevated) 0.28f else 0.15f)
            )
        )
    )
    val view = LocalView.current
    val innerMod = Modifier
        .background(
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = if (onClick != null && pressed) 0.30f else if (elevated) 0.24f else 0.16f),
                    tint.copy(alpha = if (elevated) 0.10f else 0.045f),
                    Color.Transparent,
                    Color.Black.copy(alpha = 0.12f)
                )
            )
        )
        .drawBehind {
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = if (elevated || pressed) 0.80f else 0.56f),
                        tint.copy(alpha = if (elevated || pressed) 0.48f else 0.28f),
                        Color.Transparent
                    )
                ),
                start = Offset(size.width * 0.06f, 1.3f),
                end = Offset(size.width * 0.94f, 1.3f),
                strokeWidth = 2.1f
            )
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = if (elevated) 0.22f else 0.12f),
                        Color.Transparent
                    )
                ),
                start = Offset(size.width * 0.16f, size.height - 1.2f),
                end = Offset(size.width * 0.84f, size.height - 1.2f),
                strokeWidth = 1.2f
            )
        }

    Surface(
        shape = shape,
        color = baseFill,
        border = border,
        shadowElevation = if (elevated) 14.dp else 6.dp,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .let { m ->
                if (onClick != null) {
                    m.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = {
                            runCatching { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
                            onClick()
                        }
                    )
                } else m
            }
    ) {
        Box(modifier = innerMod, content = content)
    }
}

/**
 * Glossy circular Liquid Glass lens button with elastic spring touch + convex sheen bloom + haptic tick.
 */
@Composable
fun LiquidGlassCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    tint: Color = Color.White,
    content: @Composable BoxScope.() -> Unit
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.84f else 1f,
        animationSpec = spring(dampingRatio = 0.44f, stiffness = 470f),
        label = "lensPress"
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (pressed) 0.56f else 0.30f,
        animationSpec = tween(if (pressed) 80 else 180),
        label = "lensGlow"
    )

    Surface(
        shape = CircleShape,
        color = Color(0xFF1F2732).copy(alpha = if (pressed) 0.68f else 0.40f),
        border = BorderStroke(
            if (pressed) 1.4.dp else 1.15.dp,
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = if (pressed) 0.98f else 0.70f),
                    tint.copy(alpha = if (pressed) 0.78f else 0.42f),
                    Color.White.copy(alpha = if (pressed) 0.24f else 0.14f),
                    Color.White.copy(alpha = 0.34f)
                )
            )
        ),
        shadowElevation = if (pressed) 4.dp else 10.dp,
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    runCatching { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
                    onClick()
                }
            )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = glowAlpha),
                            Color.White.copy(alpha = if (pressed) 0.10f else 0.04f),
                            Color.Transparent,
                            tint.copy(alpha = if (pressed) 0.22f else 0.12f)
                        )
                    )
                )
                .drawBehind {
                    drawArc(
                        color = Color.White.copy(alpha = if (pressed) 0.72f else 0.34f),
                        startAngle = 212f,
                        sweepAngle = 116f,
                        useCenter = false,
                        topLeft = Offset(size.toPx() * 0.10f, size.toPx() * 0.06f),
                        size = androidx.compose.ui.geometry.Size(size.toPx() * 0.80f, size.toPx() * 0.48f),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = if (pressed) 1.8f else 1.4f)
                    )
                },
            content = content
        )
    }
}
