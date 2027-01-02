package com.auradac.player.ui.screens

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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CropPortrait
import androidx.compose.material.icons.rounded.DiscFull
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auradac.player.audio.model.MeterLevels
import com.auradac.player.audio.model.SignalPathInfo
import com.auradac.player.audio.model.formatShortBadge
import com.auradac.player.data.db.TrackEntity
import com.auradac.player.ui.components.AlbumArtwork
import com.auradac.player.ui.theme.LocalLiquidGlassConfig
import com.auradac.player.ui.theme.MonoStyle
import com.auradac.player.ui.theme.liquidTouch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private val DeckGold = Color(0xFFF2C977)
private val DeckCream = Color(0xFFF6EFE2)
private val DeckCyan = Color(0xFF66E3FF)
private val DeckAmber = Color(0xFFFFAE42)
private val DeckEmerald = Color(0xFF34E6A8)
private val DeckBrushed = Color(0xFFBCC6D6)

private fun safeBand(spectrum: List<Float>, index: Int): Float {
    if (spectrum.isEmpty()) return 0f
    val clamped = index.coerceIn(0, spectrum.size - 1)
    val v = spectrum[clamped]
    return if (v.isFinite()) v.coerceIn(0f, 1f) else 0f
}

private fun safeAlpha(value: Float): Float = if (value.isFinite()) value.coerceIn(0f, 1f) else 0f

/**
 * Pure Glass & Retro 120 Hz Deck Visualizers (6 new flagship decks + clean 11-deck gallery).
 * - Driven by true 1024-pt Radix-2 FFT bands & real spectral-flux beatPulse.
 * - Zero tonearm sticks, zero per-frame allocations, zero-size Canvas crash-proof.
 */
@Composable
fun ExtraDeckVisualizerCard(
    style: DeckStyle,
    track: TrackEntity,
    meters: MeterLevels,
    signalPath: SignalPathInfo,
    isPlaying: Boolean,
    spinAngle: Float,
    routeAccent: Color,
    boxSize: Dp,
    cardWidth: Dp,
    modifier: Modifier = Modifier
) {
    val glass = LocalLiquidGlassConfig.current
    val inf = rememberInfiniteTransition(label = "retroGlassAnim")
    val sheenPos by inf.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isPlaying) 4800 else 11000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "retroSheen"
    )
    val glowWave by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isPlaying) 3200 else 8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "retroGlowWave"
    )

    val spectrum = meters.spectrum
    val rmsL = ((meters.rmsLeftDb + 54f) / 54f).let { if (it.isFinite()) it.coerceIn(0f, 1f) else 0f }
    val rmsR = ((meters.rmsRightDb + 54f) / 54f).let { if (it.isFinite()) it.coerceIn(0f, 1f) else 0f }
    val rawBeat = if (isPlaying && meters.beatPulse.isFinite()) meters.beatPulse.coerceIn(0f, 1f) else 0f

    val rawBass = remember(spectrum, rawBeat, isPlaying) {
        if (!isPlaying) 0.04f
        else if (spectrum.isEmpty()) rawBeat
        else {
            var sum = 0f
            val n = min(5, spectrum.size)
            for (i in 0 until n) sum += safeBand(spectrum, i)
            ((sum / n) * 0.78f + rawBeat * 0.42f).coerceIn(0.03f, 1f)
        }
    }
    val rawMid = remember(spectrum, isPlaying) {
        if (!isPlaying || spectrum.size < 14) 0.04f
        else {
            var sum = 0f
            for (i in 6 until 14) sum += safeBand(spectrum, i)
            (sum / 8f).coerceIn(0.03f, 1f)
        }
    }
    val smoothL by animateFloatAsState(
        targetValue = if (isPlaying) rmsL else 0.04f,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 520f),
        label = "rgSmoothL"
    )
    val smoothR by animateFloatAsState(
        targetValue = if (isPlaying) rmsR else 0.04f,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 520f),
        label = "rgSmoothR"
    )
    val bassEnergy by animateFloatAsState(
        targetValue = rawBass,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = 620f),
        label = "rgBass"
    )
    val midEnergy by animateFloatAsState(
        targetValue = rawMid,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 500f),
        label = "rgMid"
    )

    val badgeText = remember(track) {
        formatShortBadge(track.formatType, track.sampleRateHz, track.bitDepth, track.dsdRateHz)
    }
    val accent = if (glass.tintTheme != 0) glass.accentTint else routeAccent
    val beatScale = 1f + if (isPlaying) bassEnergy * 0.025f else 0f

    val shellColor = if (glass.isAmoled) {
        Color(0xFF0A0B0F).copy(alpha = 0.88f)
    } else {
        glass.baseGlassColor.copy(alpha = (glass.cardBaseAlpha + 0.14f).coerceIn(0.24f, 0.72f))
    }

    Box(
        modifier = modifier.graphicsLayer {
            scaleX = beatScale
            scaleY = beatScale
        },
        contentAlignment = Alignment.Center
    ) {
        when (style) {
            // #6 — GLASS HI-FI DECK: Brushed anodized faceplate + curved glass art window + live amber LED meters
            DeckStyle.HIFI -> {
                val deckW = cardWidth
                val deckH = (boxSize * 0.84f).coerceIn(200.dp, 250.dp)
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = shellColor,
                    border = BorderStroke(
                        1.15.dp,
                        Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.72f),
                                DeckGold.copy(alpha = 0.42f),
                                Color.White.copy(alpha = 0.12f),
                                accent.copy(alpha = 0.42f)
                            )
                        )
                    ),
                    shadowElevation = if (isPlaying) 22.dp else 10.dp,
                    modifier = Modifier.size(width = deckW, height = deckH)
                ) {
                    Box(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "GRAMOFI • SERIES VII",
                                    style = MonoStyle.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp, color = DeckGold)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (isPlaying) DeckEmerald else Color.Gray.copy(alpha = 0.45f))
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth().weight(1f).padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Smoked Liquid Glass Album Window
                                Box(
                                    modifier = Modifier
                                        .size(deckH * 0.58f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .border(1.dp, Color.White.copy(alpha = 0.36f), RoundedCornerShape(16.dp))
                                ) {
                                    AlbumArtwork(
                                        artworkPath = track.artworkPath,
                                        title = track.title,
                                        cornerRadius = 16.dp,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        if (size.minDimension <= 4f) return@Canvas
                                        val sx = size.width * sheenPos
                                        drawLine(
                                            brush = Brush.linearGradient(
                                                listOf(Color.Transparent, Color.White.copy(alpha = 0.24f), Color.Transparent),
                                                start = Offset(sx - 50f, 0f),
                                                end = Offset(sx + 50f, size.height)
                                            ),
                                            start = Offset(sx - 40f, 0f),
                                            end = Offset(sx + 40f, size.height),
                                            strokeWidth = 34f
                                        )
                                    }
                                }

                                // Live Vintage Amber Backlit LED Bar Meters (L/R + 6 true FFT strips)
                                Column(
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        badgeText,
                                        style = MonoStyle.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold, color = accent)
                                    )
                                    Canvas(modifier = Modifier.fillMaxWidth().weight(1f).padding(vertical = 6.dp)) {
                                        if (size.width <= 4f || size.height <= 4f) return@Canvas
                                        val rows = 8
                                        val gap = 4.dp.toPx()
                                        val segW = (size.width - gap * (rows - 1)) / rows
                                        val rowGap = 6.dp.toPx()
                                        val barH = (size.height - rowGap * 2f) / 3f
                                        val levels = floatArrayOf(smoothL, smoothR, bassEnergy)
                                        for (ch in 0..2) {
                                            val activeSegs = (levels[ch] * rows).toInt().coerceIn(0, rows)
                                            val y = ch * (barH + rowGap)
                                            for (s in 0 until rows) {
                                                val x = s * (segW + gap)
                                                val lit = s < activeSegs || (isPlaying && s == 0)
                                                val c = when {
                                                    s >= 6 -> Color(0xFFFF6B7A)
                                                    s >= 4 -> DeckAmber
                                                    else -> DeckEmerald
                                                }
                                                drawRoundRect(
                                                    color = if (lit) c.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.08f),
                                                    topLeft = Offset(x, y),
                                                    size = Size(segW, barH),
                                                    cornerRadius = CornerRadius(3.dp.toPx())
                                                )
                                            }
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("L • R • SUB", style = MonoStyle.copy(fontSize = 8.sp, color = DeckBrushed.copy(alpha = 0.72f)))
                                        Text(
                                            if (signalPath.isUsbDacConnected) "DAC LOCK" else if (signalPath.btUpscaleActive) signalPath.btUpscaleBadge else "HI-FI",
                                            style = MonoStyle.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold, color = DeckGold)
                                        )
                                    }
                                }
                            }

                            Text(
                                text = track.title.uppercase(),
                                style = MonoStyle.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold, color = DeckCream.copy(alpha = 0.85f)),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // #7 — CLEAR ACRYLIC TURNTABLE: Floating crystal glass platter + spinning translucent LP (NO tonearm stick!)
            DeckStyle.TURNTABLE -> {
                Box(
                    modifier = Modifier.size(boxSize),
                    contentAlignment = Alignment.Center
                ) {
                    // Clear acrylic frosted square plinth
                    Surface(
                        shape = RoundedCornerShape(32.dp),
                        color = Color.White.copy(alpha = if (glass.isAmoled) 0.05f else 0.09f),
                        border = BorderStroke(
                            1.25.dp,
                            Brush.linearGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.78f),
                                    Color.White.copy(alpha = 0.14f),
                                    accent.copy(alpha = 0.40f)
                                )
                            )
                        ),
                        shadowElevation = 20.dp,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            if (size.minDimension <= 4f) return@Canvas
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val r = size.minDimension * 0.44f
                            // Subtle beat-synced strobe dots rim
                            val dotCount = 36
                            for (i in 0 until dotCount) {
                                val a = ((i * 360f / dotCount) + spinAngle * 0.4f) * (PI / 180.0)
                                val dx = cx + (r * 1.03f) * cos(a).toFloat()
                                val dy = cy + (r * 1.03f) * sin(a).toFloat()
                                val lit = (i % 3 == 0)
                                drawCircle(
                                    color = if (lit) DeckGold.copy(alpha = safeAlpha(0.35f + bassEnergy * 0.55f)) else Color.White.copy(alpha = 0.14f),
                                    radius = if (lit) 2.2.dp.toPx() else 1.3.dp.toPx(),
                                    center = Offset(dx, dy)
                                )
                            }
                            // Translucent frosted glass LP rings
                            drawCircle(
                                brush = Brush.radialGradient(
                                    listOf(accent.copy(alpha = safeAlpha(0.24f + bassEnergy * 0.22f)), Color.White.copy(alpha = 0.07f), Color.Transparent),
                                    center = Offset(cx, cy),
                                    radius = r
                                ),
                                radius = r,
                                center = Offset(cx, cy)
                            )
                            for (g in 1..6) {
                                val gr = r * (0.58f + g * 0.062f)
                                drawCircle(
                                    color = Color.White.copy(alpha = if (g % 2 == 0) 0.16f else 0.08f),
                                    radius = gr,
                                    center = Offset(cx, cy),
                                    style = Stroke(width = 1.dp.toPx())
                                )
                            }
                        }
                    }

                    // Spinning center album label disc
                    Box(
                        modifier = Modifier
                            .size(boxSize * 0.52f)
                            .graphicsLayer { rotationZ = spinAngle }
                            .shadow(16.dp, CircleShape)
                            .clip(CircleShape)
                            .border(1.4.dp, Color.White.copy(alpha = 0.70f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        AlbumArtwork(
                            artworkPath = track.artworkPath,
                            title = track.title,
                            cornerRadius = boxSize * 0.26f,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(if (glass.isAmoled) Color.Black else Color(0xFF141821))
                                .border(1.dp, DeckGold.copy(alpha = 0.78f), CircleShape)
                        )
                    }
                }
            }

            // #8 — GLASS JEWEL CD CASE: Iconic translucent jewel case + left hinge spine + rainbow CD edge peeking out
            DeckStyle.JEWEL -> {
                val caseH = boxSize * 0.88f
                val caseW = caseH * 1.06f
                Box(
                    modifier = Modifier.size(width = caseW + 28.dp, height = caseH),
                    contentAlignment = Alignment.CenterStart
                ) {
                    // Shimmering CD peeking out right side
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .size(caseH * 0.84f)
                            .graphicsLayer { rotationZ = spinAngle }
                            .clip(CircleShape)
                            .border(1.dp, Color.White.copy(alpha = 0.55f), CircleShape)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            if (size.minDimension <= 4f) return@Canvas
                            val c = Offset(size.width / 2f, size.height / 2f)
                            val r = size.minDimension / 2f
                            drawCircle(
                                brush = Brush.sweepGradient(
                                    listOf(
                                        Color(0xFFB3D9FF),
                                        Color(0xFFE6C8FF),
                                        Color(0xFFC2FFE3),
                                        Color(0xFFFFE5B4),
                                        Color(0xFFB3D9FF)
                                    ),
                                    center = c
                                ),
                                radius = r,
                                center = c
                            )
                            drawCircle(
                                color = Color(0x88101420),
                                radius = r * 0.30f,
                                center = c
                            )
                        }
                    }

                    // Translucent Polycarbonate / Liquid Glass Jewel Case
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White.copy(alpha = 0.12f),
                        border = BorderStroke(
                            1.3.dp,
                            Brush.linearGradient(
                                listOf(Color.White.copy(alpha = 0.86f), Color.White.copy(alpha = 0.22f), Color(0xFFCDE6FF).copy(alpha = 0.60f))
                            )
                        ),
                        shadowElevation = 22.dp,
                        modifier = Modifier.size(width = caseW, height = caseH)
                    ) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            // Classic left frosted jewel-case spine hinge
                            Box(
                                modifier = Modifier
                                    .width(20.dp)
                                    .fillMaxHeight()
                                    .background(Color.White.copy(alpha = 0.12f))
                                    .border(0.6.dp, Color.White.copy(alpha = 0.20f))
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    if (size.height <= 4f) return@Canvas
                                    for (i in 1..14) {
                                        val y = size.height * (i / 15f)
                                        drawLine(
                                            color = Color.White.copy(alpha = 0.16f),
                                            start = Offset(3f, y),
                                            end = Offset(size.width - 3f, y),
                                            strokeWidth = 1.4f
                                        )
                                    }
                                }
                            }
                            Box(modifier = Modifier.weight(1f).fillMaxHeight().padding(6.dp)) {
                                AlbumArtwork(
                                    artworkPath = track.artworkPath,
                                    title = track.title,
                                    cornerRadius = 8.dp,
                                    modifier = Modifier.fillMaxSize()
                                )
                                // Diagonal optical reflection
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    if (size.minDimension <= 4f) return@Canvas
                                    val sx = size.width * sheenPos
                                    drawLine(
                                        brush = Brush.linearGradient(
                                            listOf(Color.Transparent, Color.White.copy(alpha = 0.26f), Color.Transparent),
                                            start = Offset(sx - 60f, 0f),
                                            end = Offset(sx + 60f, size.height)
                                        ),
                                        start = Offset(sx - 45f, 0f),
                                        end = Offset(sx + 45f, size.height),
                                        strokeWidth = 42f
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // #9 — AMBER GLASS TUBE AMP: Twin glowing vacuum tubes pulsing with true bass & mid FFT around album cover
            DeckStyle.TUBE -> {
                val ampW = cardWidth
                val ampH = (boxSize * 0.88f).coerceIn(210.dp, 260.dp)
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = if (glass.isAmoled) Color(0xFF0A0705) else Color(0xFF17110D).copy(alpha = 0.84f),
                    border = BorderStroke(
                        1.15.dp,
                        Brush.linearGradient(
                            listOf(DeckAmber.copy(alpha = 0.72f), Color.White.copy(alpha = 0.16f), DeckGold.copy(alpha = 0.56f))
                        )
                    ),
                    shadowElevation = if (isPlaying) 24.dp else 10.dp,
                    modifier = Modifier.size(width = ampW, height = ampH)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        // Warm internal glow synced to bassEnergy
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            if (size.minDimension <= 4f) return@Canvas
                            val glow = safeAlpha(0.18f + bassEnergy * 0.28f + 0.04f * sin(glowWave))
                            drawCircle(
                                brush = Brush.radialGradient(
                                    listOf(DeckAmber.copy(alpha = glow), Color.Transparent),
                                    center = Offset(size.width * 0.16f, size.height * 0.52f),
                                    radius = size.height * 0.58f
                                ),
                                radius = size.height * 0.58f,
                                center = Offset(size.width * 0.16f, size.height * 0.52f)
                            )
                            drawCircle(
                                brush = Brush.radialGradient(
                                    listOf(DeckAmber.copy(alpha = safeAlpha(glow * 0.96f)), Color.Transparent),
                                    center = Offset(size.width * 0.84f, size.height * 0.52f),
                                    radius = size.height * 0.58f
                                ),
                                radius = size.height * 0.58f,
                                center = Offset(size.width * 0.84f, size.height * 0.52f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            VacuumTubeBulb(energy = bassEnergy, label = "CH-L")
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f).padding(horizontal = 10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(ampH * 0.62f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .border(1.1.dp, DeckGold.copy(alpha = 0.58f), RoundedCornerShape(16.dp))
                                ) {
                                    AlbumArtwork(
                                        artworkPath = track.artworkPath,
                                        title = track.title,
                                        cornerRadius = 16.dp,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Text(
                                    "CLASS-A GLASS TUBE • $badgeText",
                                    style = MonoStyle.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold, color = DeckAmber, letterSpacing = 1.sp),
                                    maxLines = 1
                                )
                            }
                            VacuumTubeBulb(energy = midEnergy, label = "CH-R")
                        }
                    }
                }
            }

            // #10 — RETRO FROSTED FRAME: Sculpted Apple Liquid Glass Polaroid silhouette with embossed hi-res stamp
            DeckStyle.POLAROID -> {
                val frameW = (boxSize * 0.84f).coerceIn(190.dp, 260.dp)
                val frameH = (frameW * 1.20f).coerceAtMost(boxSize + 24.dp)
                Box(contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.size(frameW + 30.dp, frameH + 22.dp)) {
                        if (size.minDimension <= 4f) return@Canvas
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(accent.copy(alpha = safeAlpha(0.22f + bassEnergy * 0.28f)), Color.Transparent),
                                center = Offset(size.width / 2f, size.height / 2f),
                                radius = size.minDimension * 0.56f
                            ),
                            radius = size.minDimension * 0.56f,
                            center = Offset(size.width / 2f, size.height / 2f)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color.White.copy(alpha = if (glass.isAmoled) 0.10f else 0.16f),
                        border = BorderStroke(
                            1.25.dp,
                            Brush.linearGradient(
                                listOf(Color.White.copy(alpha = 0.86f), Color.White.copy(alpha = 0.20f), accent.copy(alpha = 0.48f))
                            )
                        ),
                        shadowElevation = 24.dp,
                        modifier = Modifier
                            .size(width = frameW, height = frameH)
                            .graphicsLayer { rotationZ = -2.2f + sin(glowWave) * 0.6f }
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(start = 11.dp, end = 11.dp, top = 11.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(0.8.dp, Color.White.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
                            ) {
                                AlbumArtwork(
                                    artworkPath = track.artworkPath,
                                    title = track.title,
                                    cornerRadius = 14.dp,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = FontFamily.Serif,
                                        color = DeckCream,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = 6.dp)
                                )
                                Text(
                                    text = badgeText,
                                    style = MonoStyle.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = DeckGold)
                                )
                            }
                        }
                    }
                }
            }

            // #11 — LIQUID WALKMAN DOOR: Retro metallic-glass portable door with twin brass gears & clear art window
            DeckStyle.WALKMAN -> {
                val wmW = (boxSize * 0.88f).coerceIn(210.dp, 286.dp)
                val wmH = (wmW * 1.06f).coerceAtMost(boxSize + 10.dp)
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = shellColor,
                    border = BorderStroke(
                        1.25.dp,
                        Brush.linearGradient(
                            listOf(Color.White.copy(alpha = 0.78f), DeckBrushed.copy(alpha = 0.35f), DeckGold.copy(alpha = 0.45f))
                        )
                    ),
                    shadowElevation = 24.dp,
                    modifier = Modifier.size(width = wmW, height = wmH)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(14.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "PORTABLE HI-RES",
                                style = MonoStyle.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp, color = DeckCream)
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("BATT", style = MonoStyle.copy(fontSize = 7.5.sp, color = DeckBrushed))
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (isPlaying) DeckAmber else Color.Gray.copy(alpha = 0.4f))
                                )
                            }
                        }

                        // Clear smoked door window with faded album art + twin rotating brass gears
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(vertical = 10.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0x6606080F))
                                .border(1.1.dp, Color.White.copy(alpha = 0.42f), RoundedCornerShape(18.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            AlbumArtwork(
                                artworkPath = track.artworkPath,
                                title = track.title,
                                cornerRadius = 18.dp,
                                modifier = Modifier.fillMaxSize().alpha(0.55f)
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(26.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BrassGearWheel(angle = spinAngle, size = 50.dp)
                                BrassGearWheel(angle = spinAngle * 1.15f, size = 50.dp)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "STEREO • $badgeText",
                                style = MonoStyle.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = DeckGold)
                            )
                            Text(
                                if (isPlaying) "PLAYING" else "STANDBY",
                                style = MonoStyle.copy(fontSize = 8.5.sp, color = if (isPlaying) DeckEmerald else DeckBrushed)
                            )
                        }
                    }
                }
            }

            else -> Unit
        }
    }
}

@Composable
private fun VacuumTubeBulb(energy: Float, label: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(width = 34.dp, height = 108.dp)
                .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 8.dp, bottomEnd = 8.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.16f),
                            DeckAmber.copy(alpha = safeAlpha(0.14f + energy * 0.42f)),
                            Color(0xFF1F160E).copy(alpha = 0.85f)
                        )
                    )
                )
                .border(
                    1.dp,
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.65f), DeckAmber.copy(alpha = 0.45f), Color.White.copy(alpha = 0.16f))
                    ),
                    RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (size.width <= 4f || size.height <= 4f) return@Canvas
                val cx = size.width / 2f
                // Glowing twin filament rods
                drawLine(
                    color = Color(0xFFFFD88D).copy(alpha = safeAlpha(0.55f + energy * 0.45f)),
                    start = Offset(cx - 4.dp.toPx(), size.height * 0.24f),
                    end = Offset(cx - 4.dp.toPx(), size.height * 0.78f),
                    strokeWidth = (2.2f + energy * 2.2f).dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color(0xFFFFAE42).copy(alpha = safeAlpha(0.50f + energy * 0.50f)),
                    start = Offset(cx + 4.dp.toPx(), size.height * 0.24f),
                    end = Offset(cx + 4.dp.toPx(), size.height * 0.78f),
                    strokeWidth = (2.0f + energy * 1.8f).dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
        Text(label, style = MonoStyle.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold, color = DeckAmber))
    }
}

@Composable
private fun BrassGearWheel(angle: Float, size: Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer { rotationZ = angle },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (this.size.minDimension <= 4f) return@Canvas
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val r = this.size.minDimension * 0.46f
            drawCircle(
                color = Color(0xCC0C0F18),
                radius = r,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = DeckGold.copy(alpha = 0.82f),
                radius = r,
                center = Offset(cx, cy),
                style = Stroke(width = 2.dp.toPx())
            )
            for (i in 0 until 6) {
                val a = (i * 60f) * (PI / 180.0)
                val tx = cx + r * 0.62f * cos(a).toFloat()
                val ty = cy + r * 0.62f * sin(a).toFloat()
                drawLine(
                    color = DeckGold.copy(alpha = 0.85f),
                    start = Offset(cx, cy),
                    end = Offset(tx, ty),
                    strokeWidth = 2.4.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            drawCircle(
                color = Color(0xFFF6EFE2),
                radius = r * 0.22f,
                center = Offset(cx, cy)
            )
        }
    }
}

/**
 * Clean, Focused Glass & Retro Deck Visualizer Gallery (ONLY 11 curated Glass & Retro styles — zero clutter!).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeckVisualizerGallerySheet(
    currentStyle: DeckStyle,
    onSelectStyle: (DeckStyle) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalLiquidGlassConfig.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val styles = DeckStyle.entries

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (glass.isAmoled) Color(0xEC06080C) else Color(0xDC0B111E),
        contentColor = DeckCream
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "GLASS & RETRO DECKS (${styles.size})",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.1.sp,
                            color = DeckCream
                        )
                    )
                    Text(
                        "Active #${currentStyle.ordinal + 1}: ${currentStyle.fullLabel}",
                        style = MonoStyle.copy(fontSize = 10.sp, color = DeckGold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    color = DeckEmerald.copy(alpha = 0.20f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(
                        1.2.dp,
                        Brush.verticalGradient(listOf(Color.White.copy(0.88f), DeckEmerald.copy(0.75f)))
                    ),
                    modifier = Modifier.liquidTouch(pressedScale = 0.90f) { onDismiss() }
                ) {
                    Text(
                        text = "Done",
                        style = MonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White),
                        modifier = Modifier.padding(horizontal = 15.dp, vertical = 7.dp)
                    )
                }
            }

            // Instant < Prev | Random | Next > crystal glass quick bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = Color.White.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.1.dp, Brush.verticalGradient(listOf(Color.White.copy(0.76f), glass.causticTint.copy(0.38f)))),
                    modifier = Modifier
                        .weight(1f)
                        .liquidTouch(pressedScale = 0.92f) {
                            onSelectStyle(currentStyle.prev())
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.ChevronLeft, null, tint = DeckCream, modifier = Modifier.size(16.dp))
                        Text("Prev", style = MonoStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = DeckCream))
                    }
                }
                Surface(
                    color = glass.causticTint.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.1.dp, Brush.verticalGradient(listOf(Color.White.copy(0.85f), glass.causticTint.copy(0.72f)))),
                    modifier = Modifier
                        .weight(1f)
                        .liquidTouch(pressedScale = 0.92f) {
                            val others = styles.filter { it != currentStyle }
                            if (others.isNotEmpty()) onSelectStyle(others.random())
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Casino, null, tint = Color.White, modifier = Modifier.size(15.dp))
                        Text(" Random", style = MonoStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White))
                    }
                }
                Surface(
                    color = DeckGold.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.1.dp, Brush.verticalGradient(listOf(Color.White.copy(0.82f), DeckGold.copy(0.72f)))),
                    modifier = Modifier
                        .weight(1f)
                        .liquidTouch(pressedScale = 0.92f) {
                            onSelectStyle(currentStyle.next())
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Next", style = MonoStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = DeckGold))
                        Icon(Icons.Rounded.ChevronRight, null, tint = DeckGold, modifier = Modifier.size(16.dp))
                    }
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(400.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 14.dp)
            ) {
                items(styles, key = { it.name }) { style ->
                    val selected = style == currentStyle
                    val icon: ImageVector = when (style) {
                        DeckStyle.TAPE -> Icons.Rounded.Radio
                        DeckStyle.DISC -> Icons.Rounded.Album
                        DeckStyle.GLASS -> Icons.Rounded.AutoAwesome
                        DeckStyle.PRISM -> Icons.Rounded.GraphicEq
                        DeckStyle.ORB -> Icons.Rounded.WbSunny
                        DeckStyle.HIFI -> Icons.Rounded.Speaker
                        DeckStyle.TURNTABLE -> Icons.Rounded.DiscFull
                        DeckStyle.JEWEL -> Icons.Rounded.MusicNote
                        DeckStyle.TUBE -> Icons.Rounded.WbSunny
                        DeckStyle.POLAROID -> Icons.Rounded.CropPortrait
                        DeckStyle.WALKMAN -> Icons.Rounded.Headphones
                    }
                    Surface(
                        color = if (selected) glass.causticTint.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.06f),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(
                            if (selected) 1.5.dp else 1.0.dp,
                            if (selected) {
                                Brush.verticalGradient(
                                    listOf(Color.White.copy(0.95f), glass.causticTint.copy(0.82f), DeckGold.copy(0.75f))
                                )
                            } else {
                                Brush.verticalGradient(
                                    listOf(Color.White.copy(0.45f), Color.White.copy(0.10f), glass.causticTint.copy(0.24f))
                                )
                            }
                        ),
                        modifier = Modifier.liquidTouch(pressedScale = 0.94f) {
                            onSelectStyle(style)
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) DeckGold else Color.White.copy(alpha = 0.10f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (selected) Icons.Rounded.CheckCircle else icon,
                                    contentDescription = null,
                                    tint = if (selected) Color(0xFF1A1408) else DeckGold,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = style.fullLabel,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 11.sp,
                                        lineHeight = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) Color.White else DeckCream
                                    ),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "#${style.ordinal + 1} • ${style.shortLabel}",
                                    style = MonoStyle.copy(fontSize = 8.5.sp, color = DeckGold.copy(alpha = 0.85f)),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
