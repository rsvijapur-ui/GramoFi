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
 * Live Apple-inspired Liquid Glass optical configuration (iOS 26 / iOS 27 style).
 * clarityPercent: 10 = ultra-clear glass, 45 = balanced Liquid Glass, 100 = tinted frosted.
 */
data class LiquidGlassConfig(
    val clarityPercent: Int = 45,
    val refractionEnabled: Boolean = true,
    val tintTheme: Int = 0, // 0=Adaptive Sapphire, 1=Crystal Silver, 2=Emerald Glass, 3=Amethyst Dusk
    val displayMode: Int = 0 // 0=Adaptive Blur, 1=Dark Blur, 2=AMOLED True-Black Glass
) {
    private val t: Float get() = ((clarityPercent.coerceIn(10, 100) - 10) / 90f).coerceIn(0f, 1f)

    val isAmoled: Boolean get() = displayMode == 2
    val isDarkBlur: Boolean get() = displayMode == 1
    val cardBaseAlpha: Float get() = when (displayMode) {
        2 -> 0.14f + t * 0.28f // Crisp OLED glass clarity
        1 -> 0.18f + t * 0.34f // Deep cinema dark blur glass
        else -> 0.11f + t * 0.32f // Crystal-clear optical Liquid Glass
    }
    val elevatedBaseAlpha: Float get() = when (displayMode) {
        2 -> 0.22f + t * 0.32f
        1 -> 0.24f + t * 0.36f
        else -> 0.17f + t * 0.34f
    }
    val dockBaseAlpha: Float get() = if (displayMode == 2) (0.30f + t * 0.24f) else (0.16f + t * 0.26f)
    val miniBarBaseAlpha: Float get() = if (displayMode == 2) (0.28f + t * 0.24f) else (0.16f + t * 0.26f)
    val tabTrackAlpha: Float get() = 0.13f + t * 0.24f
    val sheenScale: Float get() = if (refractionEnabled) 1.0f else 0.45f
    val borderTopAlpha: Float get() = if (refractionEnabled) (0.88f - t * 0.12f) else 0.42f
    val causticTint: Color
        get() = when (tintTheme) {
            2 -> Color(0xFF42F5B3) // Emerald glass caustic
            3 -> Color(0xFFD2A8FF) // Amethyst glass caustic
            else -> Color(0xFF4CE8FF) // Signature optical aqua/cyan caustic
        }
    val baseGlassColor: Color
        get() = when {
            displayMode == 2 -> Color(0xFF040507) // True AMOLED dark-glass base
            displayMode == 1 -> Color(0xFF090C14) // Deep dark blur tint
            tintTheme == 1 -> Color(0xFF1A1F2A)   // Crystal Silver
            tintTheme == 2 -> Color(0xFF0C1E22)   // Emerald Glass
            tintTheme == 3 -> Color(0xFF1D1530)   // Amethyst Dusk
            else -> Color(0xFF101628)             // Adaptive Sapphire
        }
    val accentTint: Color
        get() = when (tintTheme) {
            1 -> Color(0xFFE4ECFF)
            2 -> AuraColors.Emerald
            3 -> Color(0xFFC599FF)
            else -> AuraColors.Gold
        }
    val themeLabel: String
        get() = when (tintTheme) {
            1 -> "Crystal"
            2 -> "Emerald"
            3 -> "Amethyst"
            else -> "Adaptive"
        }
    val displayModeLabel: String
        get() = when (displayMode) {
            1 -> "Dark Blur"
            2 -> "AMOLED"
            else -> "Adaptive"
        }
}

val LocalLiquidGlassConfig = androidx.compose.runtime.compositionLocalOf { LiquidGlassConfig() }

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
    beatPulse: Float = 0f,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlassConfig.current
    val smoothBeat by animateFloatAsState(
        targetValue = if (isPlaying && beatPulse.isFinite()) beatPulse.coerceIn(0f, 1f) else 0f,
        animationSpec = spring(dampingRatio = 0.60f, stiffness = 420f),
        label = "ambBeatPulse"
    )
    val c1 by animateColorAsState(
        when (glass.tintTheme) {
            1 -> Color(0xFF2B374E)
            2 -> Color(0xFF0F514C)
            3 -> Color(0xFF42246E)
            else -> palette.primary
        },
        tween(820),
        label = "ambPrimary"
    )
    val c2 by animateColorAsState(
        when (glass.tintTheme) {
            1 -> Color(0xFF1F2739)
            2 -> Color(0xFF143E60)
            3 -> Color(0xFF232660)
            else -> palette.secondary
        },
        tween(820),
        label = "ambSecondary"
    )
    val c3 by animateColorAsState(
        if (glass.tintTheme == 0) palette.accent else glass.accentTint,
        tween(820),
        label = "ambAccent"
    )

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
            animation = tween(durationMillis = if (isPlaying) 14000 else 28000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ambPhase"
    )

    val hasPoster = bgArtwork != null
    val strength = when {
        glass.isAmoled -> if (intense) (0.20f + smoothBeat * 0.12f) else (0.10f + smoothBeat * 0.06f)
        glass.isDarkBlur && hasPoster && intense -> 0.24f + smoothBeat * 0.10f
        glass.isDarkBlur -> 0.18f + smoothBeat * 0.08f
        hasPoster && intense -> 0.34f + smoothBeat * 0.14f
        hasPoster -> 0.25f + smoothBeat * 0.08f
        intense -> 0.66f + smoothBeat * 0.16f
        else -> 0.45f + smoothBeat * 0.10f
    }
    val baseBgColor = if (glass.isAmoled) Color.Black else AuraColors.Obsidian

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBgColor)
    ) {
        // Clearly visible blurred song poster wallpaper with silky crossfade & subtle beat breathing
        androidx.compose.animation.Crossfade(
            targetState = bgArtwork,
            animationSpec = tween(620),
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
                            val baseArtAlpha = when {
                                glass.isAmoled -> if (intense) 0.24f else 0.08f
                                glass.isDarkBlur -> if (intense) 0.44f else 0.24f
                                else -> if (intense) 0.72f else 0.42f
                            }
                            alpha = (baseArtAlpha + smoothBeat * 0.07f).coerceIn(0f, 0.90f)
                            val s = 1.18f + smoothBeat * 0.032f
                            scaleX = s
                            scaleY = s
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                compositingStrategy = CompositingStrategy.Offscreen
                                val blurR = if (glass.isAmoled) 68f else 48f
                                renderEffect = RenderEffect
                                    .createBlurEffect(blurR, blurR, Shader.TileMode.MIRROR)
                                    .asComposeRenderEffect()
                            }
                        }
                )
            }
        }

        // Ultra-fluid 120 Hz natively-soft radial gradient orbs synced to real FFT beat onset
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 4f || h <= 4f) return@Canvas

            val x1 = w * (0.20f + 0.15f * cos(phase))
            val y1 = h * (0.14f + 0.08f * sin(phase))
            val r1 = w * (if (glass.isAmoled) 0.72f else 0.98f + smoothBeat * 0.10f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(c1.copy(alpha = strength.coerceIn(0f, 0.92f)), c1.copy(alpha = (strength * 0.30f).coerceIn(0f, 0.6f)), Color.Transparent),
                    center = Offset(x1, y1),
                    radius = r1
                ),
                radius = r1,
                center = Offset(x1, y1)
            )

            val x2 = w * (0.84f + 0.14f * sin(phase * 0.85f))
            val y2 = h * (0.44f + 0.11f * cos(phase * 0.72f))
            val r2 = w * (if (glass.isAmoled) 0.66f else 0.94f + smoothBeat * 0.09f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(c2.copy(alpha = (strength * 0.92f).coerceIn(0f, 0.85f)), c2.copy(alpha = (strength * 0.24f).coerceIn(0f, 0.5f)), Color.Transparent),
                    center = Offset(x2, y2),
                    radius = r2
                ),
                radius = r2,
                center = Offset(x2, y2)
            )

            val x3 = w * (0.50f + 0.16f * sin(phase * 1.15f + 1.3f))
            val y3 = h * (0.86f + 0.05f * cos(phase * 0.92f))
            val r3 = w * (if (glass.isAmoled) 0.60f else 0.86f + smoothBeat * 0.12f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(c3.copy(alpha = ((strength * 0.36f) + smoothBeat * 0.12f).coerceIn(0f, 0.72f)), Color.Transparent),
                    center = Offset(x3, y3),
                    radius = r3
                ),
                radius = r3,
                center = Offset(x3, y3)
            )
        }

        // Apple Liquid Glass multi-stop optical contrast veil for seamless luminous blending
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = when {
                            glass.isAmoled -> listOf(
                                Color(0xBB000000),
                                Color(0x55000000),
                                Color(0xAA000000),
                                Color(0xEE000000)
                            )
                            glass.isDarkBlur -> listOf(
                                Color(0x66000000),
                                Color(0x3803050C),
                                Color(0x5502030A),
                                Color(0x99020308)
                            )
                            else -> listOf(
                                Color(0x22000000),
                                Color(0x0E050814),
                                Color(0x1C04060F),
                                Color(0x5203040A)
                            )
                        }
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
    val glass = LocalLiquidGlassConfig.current
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && pressed) 0.948f else 1f,
        animationSpec = spring(dampingRatio = 0.44f, stiffness = 460f),
        label = "glassCardPress"
    )
    val borderAlpha by animateFloatAsState(
        targetValue = if (onClick != null && pressed) 0.84f else if (elevated) glass.borderTopAlpha else (glass.borderTopAlpha - 0.16f).coerceAtLeast(0.28f),
        animationSpec = tween(durationMillis = if (pressed) 80 else 200),
        label = "glassCardBorderPulse"
    )
    val rawBase = if (elevated) glass.elevatedBaseAlpha else glass.cardBaseAlpha
    val baseFill = glass.baseGlassColor.copy(
        alpha = (rawBase + if (onClick != null && pressed) 0.08f else 0f).coerceIn(0.10f, 0.54f)
    )
    val sheen = glass.sheenScale
    val caustic = if (glass.refractionEnabled) glass.causticTint else Color(0xFFD6EAFF)
    val border = BorderStroke(
        width = if (elevated || (onClick != null && pressed)) 1.35.dp else if (glass.refractionEnabled) 1.15.dp else 0.9.dp,
        brush = Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = (borderAlpha + 0.08f).coerceAtMost(0.94f)),
                borderTint.copy(alpha = if (elevated || pressed) 0.44f else 0.24f * sheen),
                caustic.copy(alpha = if (glass.refractionEnabled) 0.26f else 0.10f),
                Color.White.copy(alpha = (if (elevated) 0.68f else 0.48f) * sheen)
            )
        )
    )
    val view = LocalView.current
    val innerMod = Modifier
        .background(
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = (if (onClick != null && pressed) 0.30f else if (elevated) 0.26f else 0.19f) * sheen),
                    tint.copy(alpha = if (elevated) 0.06f else 0.025f),
                    Color.Transparent,
                    caustic.copy(alpha = if (glass.refractionEnabled) 0.065f else 0.02f),
                    Color.White.copy(alpha = 0.09f * sheen)
                )
            )
        )
        .drawBehind {
            if (glass.refractionEnabled && size.width > 12f && size.height > 12f) {
                // Wide glossy upper meniscus specular streak (moulded crystal glass feel)
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = if (elevated || pressed) 0.86f else 0.64f),
                            Color(0xFFD8F4FF).copy(alpha = if (elevated || pressed) 0.54f else 0.34f),
                            Color.Transparent
                        )
                    ),
                    start = Offset(size.width * 0.05f, 1.3f),
                    end = Offset(size.width * 0.95f, 1.3f),
                    strokeWidth = 2.2f
                )
                // Inner lower optical bounce caustic
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            caustic.copy(alpha = if (elevated) 0.42f else 0.26f),
                            Color.White.copy(alpha = if (elevated) 0.36f else 0.20f),
                            caustic.copy(alpha = if (elevated) 0.42f else 0.26f),
                            Color.Transparent
                        )
                    ),
                    start = Offset(size.width * 0.10f, size.height - 1.3f),
                    end = Offset(size.width * 0.90f, size.height - 1.3f),
                    strokeWidth = 1.6f
                )
            }
        }

    Surface(
        shape = shape,
        color = baseFill,
        border = border,
        shadowElevation = if (elevated) 16.dp else 10.dp,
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
 * 3D Crystal Water-Droplet circular Liquid Glass button with aqua caustic refraction ring + meniscus gloss.
 */
@Composable
fun LiquidGlassCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    tint: Color = Color.White,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalLiquidGlassConfig.current
    val caustic = if (glass.refractionEnabled) glass.causticTint else Color(0xFFD6EAFF)
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.85f else 1f,
        animationSpec = spring(dampingRatio = 0.40f, stiffness = 490f),
        label = "lensPress"
    )
    val glowAlpha by animateFloatAsState(
        targetValue = (if (pressed) 0.66f else 0.42f) * glass.sheenScale,
        animationSpec = tween(if (pressed) 70 else 170),
        label = "lensGlow"
    )

    Surface(
        shape = CircleShape,
        color = glass.baseGlassColor.copy(alpha = (glass.elevatedBaseAlpha * 0.72f + if (pressed) 0.14f else 0f).coerceIn(0.14f, 0.56f)),
        border = BorderStroke(
            if (pressed) 1.55.dp else 1.3.dp,
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = if (pressed) 0.98f else 0.92f),
                    caustic.copy(alpha = if (pressed) 0.72f else 0.36f),
                    Color.White.copy(alpha = 0.18f),
                    Color.White.copy(alpha = if (glass.refractionEnabled) 0.78f else 0.36f)
                )
            )
        ),
        shadowElevation = if (pressed) 6.dp else 14.dp,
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
                    Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.12f * glass.sheenScale),
                            caustic.copy(alpha = 0.06f * glass.sheenScale),
                            caustic.copy(alpha = (if (pressed) 0.28f else 0.18f) * glass.sheenScale)
                        )
                    )
                )
                .drawBehind {
                    val px = this.size.minDimension
                    if (glass.refractionEnabled && px > 12f) {
                        // Inner optical aqua/cyan caustic ring matching the bottom-bar bubble
                        drawCircle(
                            brush = Brush.linearGradient(
                                listOf(
                                    Color.White.copy(alpha = glowAlpha),
                                    caustic.copy(alpha = 0.58f),
                                    Color(0xFF0A3A48).copy(alpha = 0.32f),
                                    caustic.copy(alpha = 0.65f),
                                    Color.White.copy(alpha = 0.64f)
                                )
                            ),
                            radius = (px / 2f) - 2.2.dp.toPx(),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.9.dp.toPx())
                        )
                        // Top domed crescent glass meniscus reflection
                        drawArc(
                            color = Color.White.copy(alpha = if (pressed) 0.90f else 0.64f),
                            startAngle = 212f,
                            sweepAngle = 116f,
                            useCenter = false,
                            topLeft = Offset(px * 0.12f, px * 0.07f),
                            size = androidx.compose.ui.geometry.Size(px * 0.76f, px * 0.44f),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = if (pressed) 2.2f else 1.7f)
                        )
                        // Lower internal caustic bounce arc
                        drawArc(
                            color = caustic.copy(alpha = 0.48f),
                            startAngle = 32f,
                            sweepAngle = 116f,
                            useCenter = false,
                            topLeft = Offset(px * 0.15f, px * 0.49f),
                            size = androidx.compose.ui.geometry.Size(px * 0.70f, px * 0.42f),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.25f)
                        )
                    }
                },
            content = content
        )
    }
}
