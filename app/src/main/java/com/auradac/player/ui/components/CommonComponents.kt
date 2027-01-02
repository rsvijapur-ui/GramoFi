package com.auradac.player.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auradac.player.audio.model.MeterLevels
import com.auradac.player.audio.model.formatDuration
import com.auradac.player.audio.model.formatSampleRate
import com.auradac.player.audio.model.formatShortBadge
import com.auradac.player.data.db.PlaylistEntity
import com.auradac.player.data.db.TrackEntity
import com.auradac.player.ui.theme.AuraColors
import com.auradac.player.ui.theme.MonoStyle
import com.auradac.player.ui.theme.liquidTouch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun AlbumArtwork(
    artworkPath: String?,
    title: String,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 10.dp
) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, artworkPath) {
        value = if (artworkPath.isNullOrBlank()) null else withContext(Dispatchers.IO) {
            runCatching { BitmapFactory.decodeFile(artworkPath)?.asImageBitmap() }.getOrNull()
        }
    }

    val palette = remember(title) {
        val h = abs(title.hashCode())
        when (h % 4) {
            0 -> listOf(Color(0xFF282014), Color(0xFF151924))
            1 -> listOf(Color(0xFF12283A), Color(0xFF121620))
            2 -> listOf(Color(0xFF142A24), Color(0xFF121620))
            else -> listOf(Color(0xFF261A2B), Color(0xFF131722))
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(Brush.linearGradient(palette)),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = AuraColors.Gold.copy(alpha = 0.72f),
                modifier = Modifier.fillMaxSize(0.45f)
            )
        }
    }
}

@Composable
fun SpecBadge(
    text: String,
    accent: Color = AuraColors.Gold,
    background: Color = AuraColors.GoldDim,
    modifier: Modifier = Modifier
) {
    val safeBg = if (background == AuraColors.SurfaceHighlight) {
        Color(0xD6182032)
    } else {
        background.copy(alpha = background.alpha.coerceIn(0.68f, 0.90f))
    }
    Surface(
        modifier = modifier,
        color = safeBg,
        shape = RoundedCornerShape(50),
        border = BorderStroke(0.75.dp, accent.copy(alpha = 0.52f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(color = accent),
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
            maxLines = 1
        )
    }
}

@Composable
fun LiveSpectrumBar(
    meters: MeterLevels,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    height: Dp = 44.dp
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val bars = meters.spectrum
        val count = bars.size.coerceAtLeast(1)
        val gap = 4.dp.toPx()
        val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)

        for (i in 0 until count) {
            val raw = if (isPlaying) bars[i] else 0.04f
            val h = (raw.coerceIn(0.04f, 1f)) * size.height
            val x = i * (barWidth + gap)
            val y = size.height - h
            val color = when {
                raw > 0.85f -> AuraColors.Gold
                i > count * 0.65 -> AuraColors.Cyan.copy(alpha = 0.85f)
                else -> AuraColors.Gold.copy(alpha = 0.75f)
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(x, y),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun StereoVuMeters(
    meters: MeterLevels,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        VuRow("L", meters.rmsLeftDb, meters.peakLeftDb, meters.isClipping)
        VuRow("R", meters.rmsRightDb, meters.peakRightDb, meters.isClipping)
    }
}

@Composable
private fun VuRow(channel: String, rmsDb: Float, peakDb: Float, clip: Boolean) {
    val rmsNorm = ((rmsDb + 60f) / 60f).coerceIn(0f, 1f)
    val peakNorm = ((peakDb + 60f) / 60f).coerceIn(0f, 1f)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(channel, style = MonoStyle.copy(fontSize = 10.sp, color = AuraColors.TextMuted, fontWeight = FontWeight.Bold))
        Canvas(modifier = Modifier.weight(1f).height(6.dp)) {
            drawRoundRect(
                color = AuraColors.SurfaceHighlight,
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )
            if (rmsNorm > 0f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(AuraColors.Emerald, AuraColors.Gold, AuraColors.Rose)
                    ),
                    size = Size(size.width * rmsNorm, size.height),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )
            }
            if (peakNorm > 0.02f) {
                val px = (size.width * peakNorm).coerceIn(2f, size.width - 2f)
                drawLine(
                    color = if (clip) AuraColors.Rose else AuraColors.TextPrimary,
                    start = Offset(px, 0f),
                    end = Offset(px, size.height),
                    strokeWidth = 2.dp.toPx()
                )
            }
        }
        Text(
            text = String.format("%+3.0f", peakDb.coerceAtLeast(-60f)).replace("+0", " 0"),
            style = MonoStyle.copy(
                fontSize = 10.sp,
                color = if (clip) AuraColors.Rose else AuraColors.TextSecondary
            ),
            modifier = Modifier.width(28.dp)
        )
    }
}

@Composable
fun GlassSegmentedTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    accentColor: Color = AuraColors.Gold,
    modifier: Modifier = Modifier
) {
    val glass = com.auradac.player.ui.theme.LocalLiquidGlassConfig.current
    val caustic = if (glass.refractionEnabled) glass.causticTint else Color(0xFFD6EAFF)
    val count = tabs.size.coerceAtLeast(1)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = RoundedCornerShape(50),
        color = glass.baseGlassColor.copy(alpha = glass.tabTrackAlpha.coerceIn(0.12f, 0.38f)),
        border = BorderStroke(
            if (glass.refractionEnabled) 1.3.dp else 1.0.dp,
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.90f),
                    Color(0xFFD9EEFF).copy(alpha = 0.36f),
                    Color.White.copy(alpha = 0.16f),
                    caustic.copy(alpha = 0.62f)
                )
            )
        ),
        shadowElevation = if (glass.refractionEnabled) 14.dp else 8.dp
    ) {
        androidx.compose.foundation.layout.BoxWithConstraints(
            modifier = Modifier.fillMaxSize()
        ) {
            // Optical meniscus sheen & inner left/right cap glass thickness arcs
            androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (w <= 8f || h <= 8f) return@Canvas
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.28f * glass.sheenScale),
                            Color.White.copy(alpha = 0.08f * glass.sheenScale),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = h * 0.50f
                    ),
                    topLeft = androidx.compose.ui.geometry.Offset(2.dp.toPx(), 1.2.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(w - 4.dp.toPx(), h * 0.46f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(h / 2f)
                )
                if (glass.refractionEnabled) {
                    drawArc(
                        color = caustic.copy(alpha = 0.42f),
                        startAngle = 115f,
                        sweepAngle = 130f,
                        useCenter = false,
                        topLeft = androidx.compose.ui.geometry.Offset(3.dp.toPx(), 3.dp.toPx()),
                        size = androidx.compose.ui.geometry.Size(h - 6.dp.toPx(), h - 6.dp.toPx()),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.4.dp.toPx())
                    )
                    drawArc(
                        color = caustic.copy(alpha = 0.42f),
                        startAngle = -65f,
                        sweepAngle = 130f,
                        useCenter = false,
                        topLeft = androidx.compose.ui.geometry.Offset(w - h + 3.dp.toPx(), 3.dp.toPx()),
                        size = androidx.compose.ui.geometry.Size(h - 6.dp.toPx(), h - 6.dp.toPx()),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.4.dp.toPx())
                    )
                }
            }

            val totalWidth = maxWidth
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(3.5.dp)
            ) {
                val segWidth = (totalWidth - 7.dp) / count
                val dropletOffset by androidx.compose.animation.core.animateDpAsState(
                    targetValue = segWidth * selectedIndex.coerceIn(0, count - 1),
                    animationSpec = spring(dampingRatio = 0.50f, stiffness = 410f),
                    label = "glassTabDroplet"
                )
                // Crystal clear water-droplet sliding bubble with aqua caustic ring
                Box(
                    modifier = Modifier
                        .offset(x = dropletOffset)
                        .width(segWidth)
                        .fillMaxSize()
                        .clip(RoundedCornerShape(50))
                ) {
                    androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                        val bw = size.width
                        val bh = size.height
                        if (bw <= 8f || bh <= 8f) return@Canvas
                        val cr = androidx.compose.ui.geometry.CornerRadius(bh / 2f)
                        drawRoundRect(
                            brush = Brush.radialGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.16f),
                                    caustic.copy(alpha = 0.08f),
                                    caustic.copy(alpha = 0.28f)
                                ),
                                center = androidx.compose.ui.geometry.Offset(bw * 0.5f, bh * 0.42f),
                                radius = bw * 0.62f
                            ),
                            cornerRadius = cr
                        )
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.52f), Color.Transparent),
                                startY = 0f,
                                endY = bh * 0.46f
                            ),
                            topLeft = androidx.compose.ui.geometry.Offset(bw * 0.08f, 1.dp.toPx()),
                            size = androidx.compose.ui.geometry.Size(bw * 0.84f, bh * 0.42f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(bh * 0.24f)
                        )
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.90f),
                                    caustic.copy(alpha = 0.68f),
                                    Color(0xFF0A3A48).copy(alpha = 0.30f),
                                    caustic.copy(alpha = 0.72f),
                                    Color.White.copy(alpha = 0.78f)
                                )
                            ),
                            topLeft = androidx.compose.ui.geometry.Offset(1.8.dp.toPx(), 1.8.dp.toPx()),
                            size = androidx.compose.ui.geometry.Size(bw - 3.6.dp.toPx(), bh - 3.6.dp.toPx()),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius((bh - 3.6.dp.toPx()) / 2f),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.0.dp.toPx())
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val labelShadow = androidx.compose.ui.graphics.Shadow(
                        color = Color(0xCC000000),
                        offset = androidx.compose.ui.geometry.Offset(0f, 1.2f),
                        blurRadius = 5f
                    )
                    tabs.forEachIndexed { idx, label ->
                        val selected = idx == selectedIndex
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(50))
                                .liquidTouch(pressedScale = 0.92f) { onSelect(idx) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (selected) accentColor else Color.White.copy(alpha = 0.88f),
                                    letterSpacing = 0.15.sp,
                                    shadow = labelShadow
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MiniPlayerBar(
    track: TrackEntity,
    isPlaying: Boolean,
    positionMs: Long,
    isBitPerfect: Boolean,
    onOpenNowPlaying: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = if (track.durationMs > 0L) (positionMs.toFloat() / track.durationMs).coerceIn(0f, 1f) else 0f
    var rawDragX by remember { mutableFloatStateOf(0f) }
    var rawDragY by remember { mutableFloatStateOf(0f) }
    val animOffsetX by animateFloatAsState(
        targetValue = rawDragX,
        animationSpec = spring(dampingRatio = 0.50f, stiffness = 380f),
        label = "miniSwipeX"
    )
    val animOffsetY by animateFloatAsState(
        targetValue = rawDragY,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = 380f),
        label = "miniSwipeY"
    )
    val accent = if (isBitPerfect) AuraColors.Emerald else AuraColors.Gold
    val latestOnNext by androidx.compose.runtime.rememberUpdatedState(onNext)
    val latestOnPrev by androidx.compose.runtime.rememberUpdatedState(onPrev)
    val latestOnOpen by androidx.compose.runtime.rememberUpdatedState(onOpenNowPlaying)
    val view = androidx.compose.ui.platform.LocalView.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val swipeUpThresholdPx = with(density) { 30.dp.toPx() }
    val swipeSideThresholdPx = with(density) { 42.dp.toPx() }
    val touchSlopPx = with(density) { 10.dp.toPx() }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .graphicsLayer {
                translationX = animOffsetX * 0.78f
                translationY = animOffsetY * 0.62f
                rotationZ = (animOffsetX / 180f) * 1.4f
                val shrink = (1f - abs(animOffsetX) / 2600f).coerceIn(0.94f, 1f)
                val upLift = if (animOffsetY < 0f) (1f + (-animOffsetY / 1800f)).coerceAtMost(1.045f) else 1f
                scaleX = shrink * upLift
                scaleY = shrink * upLift
            }
            .pointerInput(swipeUpThresholdPx, swipeSideThresholdPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var totalDx = 0f
                    var totalDy = 0f
                    var lastDx = 0f
                    var lastDy = 0f
                    var axis = 0 // 0=undecided, 1=horizontal, 2=verticalUp
                    var prevPos = down.position

                    while (true) {
                        val ev = awaitPointerEvent()
                        val change = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            when (axis) {
                                1 -> {
                                    when {
                                        rawDragX < -swipeSideThresholdPx || (rawDragX < -touchSlopPx * 2f && lastDx < -12f) -> {
                                            runCatching { view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK) }
                                            latestOnNext()
                                        }
                                        rawDragX > swipeSideThresholdPx || (rawDragX > touchSlopPx * 2f && lastDx > 12f) -> {
                                            runCatching { view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK) }
                                            latestOnPrev()
                                        }
                                    }
                                }
                                2 -> {
                                    if (rawDragY < -swipeUpThresholdPx || (rawDragY < -touchSlopPx * 1.5f && lastDy < -10f)) {
                                        runCatching { view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK) }
                                        latestOnOpen()
                                    }
                                }
                                else -> Unit
                            }
                            rawDragX = 0f
                            rawDragY = 0f
                            break
                        }

                        val dx = change.position.x - prevPos.x
                        val dy = change.position.y - prevPos.y
                        prevPos = change.position
                        totalDx += dx
                        totalDy += dy
                        lastDx = dx
                        lastDy = dy

                        if (axis == 0 && (abs(totalDx) > touchSlopPx || abs(totalDy) > touchSlopPx)) {
                            axis = when {
                                abs(totalDx) >= abs(totalDy) -> 1
                                totalDy < 0f -> 2
                                else -> 0
                            }
                        }

                        when (axis) {
                            1 -> {
                                change.consume()
                                val damp = 1f - (abs(rawDragX) / 280f).coerceIn(0f, 0.55f)
                                rawDragX = (rawDragX + dx * damp).coerceIn(-190f, 190f)
                            }
                            2 -> {
                                change.consume()
                                val damp = 1f - (abs(rawDragY) / 220f).coerceIn(0f, 0.58f)
                                rawDragY = (rawDragY + dy * damp).coerceIn(-150f, 0f)
                            }
                        }
                    }
                }
            }
            .clickable { onOpenNowPlaying() },
        shape = RoundedCornerShape(50),
        color = com.auradac.player.ui.theme.LocalLiquidGlassConfig.current.let { g ->
            if (g.isAmoled) Color(0xFF0A0D14).copy(alpha = 0.42f)
            else g.baseGlassColor.copy(alpha = (g.miniBarBaseAlpha * 0.42f).coerceIn(0.18f, 0.44f))
        },
        border = BorderStroke(
            if (com.auradac.player.ui.theme.LocalLiquidGlassConfig.current.refractionEnabled) 1.35.dp else 1.0.dp,
            when {
                rawDragY < -20f -> Brush.linearGradient(listOf(Color(0xFFF2C977), Color.White.copy(alpha = 0.95f)))
                rawDragX < -50f -> Brush.linearGradient(listOf(Color(0xFFF0C674), Color(0xFFF0C674).copy(alpha = 0.65f)))
                rawDragX > 50f -> Brush.linearGradient(listOf(AuraColors.Cyan, AuraColors.Cyan.copy(alpha = 0.65f)))
                else -> Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.88f),
                        Color(0xFFD6EEFF).copy(alpha = 0.34f),
                        Color.White.copy(alpha = 0.16f),
                        Color(0xFF9DE8FF).copy(alpha = 0.52f)
                    )
                )
            }
        ),
        shadowElevation = 18.dp
    ) {
        val gSheen = com.auradac.player.ui.theme.LocalLiquidGlassConfig.current.sheenScale
        val gCaustic = com.auradac.player.ui.theme.LocalLiquidGlassConfig.current.causticTint
        Box(
            modifier = Modifier.background(
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = (if (rawDragY < -18f) 0.34f else 0.24f) * gSheen),
                        Color.White.copy(alpha = 0.05f * gSheen),
                        Color.Transparent,
                        gCaustic.copy(alpha = 0.07f * gSheen),
                        Color.White.copy(alpha = 0.12f * gSheen)
                    )
                )
            )
        ) {
            androidx.compose.foundation.Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                if (w <= 12f || h <= 12f) return@Canvas
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.72f * gSheen),
                            gCaustic.copy(alpha = 0.36f * gSheen),
                            Color.Transparent
                        )
                    ),
                    start = androidx.compose.ui.geometry.Offset(w * 0.08f, 1.3.dp.toPx()),
                    end = androidx.compose.ui.geometry.Offset(w * 0.92f, 1.3.dp.toPx()),
                    strokeWidth = 1.6.dp.toPx()
                )
                drawArc(
                    brush = Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.50f * gSheen), gCaustic.copy(alpha = 0.34f * gSheen), Color.White.copy(alpha = 0.38f * gSheen))
                    ),
                    startAngle = 115f,
                    sweepAngle = 130f,
                    useCenter = false,
                    topLeft = androidx.compose.ui.geometry.Offset(3.dp.toPx(), 3.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(h - 6.dp.toPx(), h - 6.dp.toPx()),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx())
                )
                drawArc(
                    brush = Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.50f * gSheen), gCaustic.copy(alpha = 0.34f * gSheen), Color.White.copy(alpha = 0.38f * gSheen))
                    ),
                    startAngle = -65f,
                    sweepAngle = 130f,
                    useCenter = false,
                    topLeft = androidx.compose.ui.geometry.Offset(w - h + 3.dp.toPx(), 3.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(h - 6.dp.toPx(), h - 6.dp.toPx()),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx())
                )
            }
            // Subtle top swipe-up handle cue inside MiniPlayerBar
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 4.dp)
                    .size(width = 28.dp, height = 2.5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = if (rawDragY < -16f) 0.78f else 0.28f))
            )
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 6.dp, top = 10.dp, bottom = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AlbumArtwork(
                        artworkPath = track.artworkPath,
                        title = track.title,
                        modifier = Modifier.size(42.dp),
                        cornerRadius = 11.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                rawDragY < -28f -> "↑ Release to open Player"
                                rawDragX < -85f -> "Release for Next →"
                                rawDragX > 85f -> "← Release for Previous"
                                else -> track.title
                            },
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = when {
                                    rawDragY < -28f -> Color(0xFFF2C977)
                                    rawDragX < -85f -> AuraColors.Gold
                                    rawDragX > 85f -> AuraColors.Cyan
                                    else -> AuraColors.TextPrimary
                                }
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(1.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = track.artist,
                                style = MaterialTheme.typography.bodySmall.copy(color = AuraColors.TextSecondary),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            SpecBadge(
                                text = formatShortBadge(track.formatType, track.sampleRateHz, track.bitDepth, track.dsdRateHz),
                                accent = accent,
                                background = if (isBitPerfect) AuraColors.EmeraldDim else AuraColors.GoldDim
                            )
                        }
                    }
                    IconButton(onClick = onTogglePlayPause, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    IconButton(onClick = onNext, modifier = Modifier.size(38.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next",
                            tint = AuraColors.TextPrimary.copy(alpha = 0.9f),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .height(2.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.12f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(accent, AuraColors.Cyan, Color.White.copy(alpha = 0.92f))
                                )
                            )
                    )
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

@Composable
fun TrackRow(
    track: TrackEntity,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onInspectTags: () -> Unit,
    onDeleteTrack: ((TrackEntity) -> Unit)? = null,
    showDate: Boolean = false,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = if (isCurrent) 10.dp else 4.dp, vertical = if (isCurrent) 2.dp else 1.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (isCurrent) Color.White.copy(alpha = 0.09f) else Color.Transparent
            )
            .liquidTouch(pressedScale = 0.975f, onClick = onClick)
            .padding(horizontal = if (isCurrent) 10.dp else 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AlbumArtwork(
            artworkPath = track.artworkPath,
            title = track.title,
            modifier = Modifier.size(48.dp),
            cornerRadius = 11.dp
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 14.5.sp,
                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (isCurrent) AuraColors.Gold else AuraColors.TextPrimary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (showDate && track.dateAddedMs > 0L) {
                        "${track.artist} • ${formatShortDate(track.dateAddedMs)}"
                    } else {
                        "${track.artist} • ${track.album}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (track.isHiRes) {
                    SpecBadge(
                        text = formatShortBadge(track.formatType, track.sampleRateHz, track.bitDepth, track.dsdRateHz),
                        accent = if (track.formatType.isDsd) AuraColors.Cyan else AuraColors.Gold,
                        background = if (track.formatType.isDsd) AuraColors.CyanDim else AuraColors.GoldDim
                    )
                } else {
                    SpecBadge(
                        text = track.formatType.label,
                        accent = AuraColors.TextSecondary,
                        background = Color(0xD6182032)
                    )
                }
            }
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = formatDuration(track.durationMs),
            style = MonoStyle.copy(fontSize = 11.5.sp, color = AuraColors.TextMuted)
        )
        Box {
            IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "Options", tint = AuraColors.TextSecondary, modifier = Modifier.size(18.dp))
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = AuraColors.SurfaceElevated
            ) {
                DropdownMenuItem(
                    text = { Text("Play Next") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, null, tint = AuraColors.Cyan) },
                    onClick = { menuExpanded = false; onPlayNext() }
                )
                DropdownMenuItem(
                    text = { Text("Add to Queue") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null, tint = AuraColors.TextPrimary) },
                    onClick = { menuExpanded = false; onAddToQueue() }
                )
                DropdownMenuItem(
                    text = { Text("Add to Playlist") },
                    leadingIcon = { Icon(Icons.Rounded.MusicNote, null, tint = AuraColors.Gold) },
                    onClick = { menuExpanded = false; onAddToPlaylist() }
                )
                DropdownMenuItem(
                    text = { Text(if (track.isFavorite) "Remove Favorite" else "Add to Favorites") },
                    leadingIcon = {
                        Icon(
                            if (track.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            null,
                            tint = AuraColors.Rose
                        )
                    },
                    onClick = { menuExpanded = false; onToggleFavorite() }
                )
                DropdownMenuItem(
                    text = { Text("Audio Specs & Tags") },
                    leadingIcon = { Icon(Icons.Rounded.Info, null, tint = AuraColors.TextSecondary) },
                    onClick = { menuExpanded = false; onInspectTags() }
                )
                if (onDeleteTrack != null) {
                    HorizontalDivider(color = AuraColors.Border)
                    DropdownMenuItem(
                        text = { Text("Delete from Device", color = AuraColors.Rose, fontWeight = FontWeight.SemiBold) },
                        leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = AuraColors.Rose) },
                        onClick = { menuExpanded = false; onDeleteTrack(track) }
                    )
                }
            }
        }
    }
}

@Composable
fun TagInspectorDialog(
    track: TrackEntity,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AuraColors.SurfaceElevated,
        title = {
            Text(
                text = "Audio Specs & Metadata",
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp)
            )
        },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    SpecDetailRow("Title", track.title)
                    SpecDetailRow("Artist", track.artist)
                    SpecDetailRow("Album", track.album)
                    if (track.genre.isNotBlank()) SpecDetailRow("Genre", track.genre)
                    if (track.year > 0) SpecDetailRow("Year", track.year.toString())
                    if (track.trackNumber > 0) SpecDetailRow("Track", "${track.trackNumber} (Disc ${track.discNumber})")
                    HorizontalDivider(color = AuraColors.Border, modifier = Modifier.padding(vertical = 6.dp))
                    SpecDetailRow("Format", "${track.formatType.label} (${if (track.formatType.isLossless) "Lossless" else "Lossy"})", highlight = AuraColors.Gold)
                    SpecDetailRow(
                        "Sample Rate",
                        if (track.dsdRateHz > 0) formatSampleRate(track.dsdRateHz) else formatSampleRate(track.sampleRateHz),
                        highlight = AuraColors.Cyan
                    )
                    SpecDetailRow(
                        "Bit Depth",
                        if (track.formatType.isDsd) "1-bit Delta-Sigma" else "${track.bitDepth}-bit"
                    )
                    SpecDetailRow("Channels", if (track.channels == 1) "Mono" else "${track.channels}.0 Stereo")
                    if (track.bitrateKbps > 0) SpecDetailRow("Bitrate", "${track.bitrateKbps} kbps")
                    SpecDetailRow("Duration", formatDuration(track.durationMs))
                    SpecDetailRow("File Size", String.format("%.2f MB", track.fileSizeBytes / 1_048_576.0))
                    track.replayGainTrackDb?.let { SpecDetailRow("ReplayGain Track", String.format("%+.2f dB", it)) }
                    track.replayGainAlbumDb?.let { SpecDetailRow("ReplayGain Album", String.format("%+.2f dB", it)) }
                    HorizontalDivider(color = AuraColors.Border, modifier = Modifier.padding(vertical = 6.dp))
                    SpecDetailRow("Path", track.filePath)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = AuraColors.Gold)
            }
        }
    )
}

@Composable
private fun SpecDetailRow(label: String, value: String, highlight: Color = AuraColors.TextPrimary) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(110.dp))
        Text(
            value,
            style = MonoStyle.copy(fontSize = 12.sp, color = highlight),
            modifier = Modifier.weight(1f),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun AddToPlaylistDialog(
    playlists: List<PlaylistEntity>,
    onSelect: (Long) -> Unit,
    onCreateNew: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AuraColors.SurfaceElevated,
        title = { Text("Add to Playlist") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (playlists.isEmpty()) {
                    Text("No playlists yet. Create one below.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    playlists.forEach { pl ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(pl.id); onDismiss() },
                            color = AuraColors.SurfaceHighlight,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                pl.name,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                androidx.compose.material3.OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("New playlist name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (newName.isNotBlank()) {
                        onCreateNew(newName)
                        newName = ""
                    }
                    onDismiss()
                }
            ) { Text("Create / Done", color = AuraColors.Gold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = AuraColors.TextSecondary) }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueBottomSheet(
    queue: List<TrackEntity>,
    currentTrackId: Long?,
    onPlayIndex: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveIndex: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AuraColors.Surface
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Playback Queue", style = MaterialTheme.typography.titleLarge)
                    Text("${queue.size} track${if (queue.size == 1) "" else "s"} • Gapless ready", style = MaterialTheme.typography.bodySmall)
                }
                if (queue.isNotEmpty()) {
                    TextButton(onClick = onClearQueue) {
                        Icon(Icons.Rounded.DeleteOutline, null, tint = AuraColors.Rose, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Clear", color = AuraColors.Rose)
                    }
                }
            }
            HorizontalDivider(color = AuraColors.Border)
            if (queue.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Queue is empty", style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth().height(380.dp)) {
                    itemsIndexed(queue, key = { idx, t -> "${t.id}_$idx" }) { idx, track ->
                        val isCur = track.id == currentTrackId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPlayIndex(idx) }
                                .background(if (isCur) AuraColors.SurfaceElevated else Color.Transparent)
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${idx + 1}",
                                style = MonoStyle.copy(fontSize = 11.sp, color = if (isCur) AuraColors.Gold else AuraColors.TextMuted),
                                modifier = Modifier.width(24.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    track.title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (isCur) AuraColors.Gold else AuraColors.TextPrimary,
                                    fontWeight = if (isCur) FontWeight.SemiBold else FontWeight.Normal
                                )
                                Text(
                                    "${track.artist} • ${formatShortBadge(track.formatType, track.sampleRateHz, track.bitDepth, track.dsdRateHz)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { if (idx > 0) onMoveItem(idx, idx - 1) },
                                enabled = idx > 0,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(Icons.Rounded.ArrowUpward, null, modifier = Modifier.size(16.dp))
                            }
                            IconButton(
                                onClick = { if (idx < queue.lastIndex) onMoveItem(idx, idx + 1) },
                                enabled = idx < queue.lastIndex,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(Icons.Rounded.ArrowDownward, null, modifier = Modifier.size(16.dp))
                            }
                            IconButton(
                                onClick = { onRemoveIndex(idx) },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(Icons.Rounded.Close, null, tint = AuraColors.TextMuted, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

fun formatShortDate(timestampMs: Long): String {
    if (timestampMs <= 0L) return ""
    val nowCal = java.util.Calendar.getInstance()
    val cal = java.util.Calendar.getInstance().apply { timeInMillis = timestampMs }
    val sameYear = nowCal.get(java.util.Calendar.YEAR) == cal.get(java.util.Calendar.YEAR)
    val dayDiff = ((nowCal.timeInMillis - timestampMs) / 86_400_000L).toInt()
    val sameDay = sameYear && nowCal.get(java.util.Calendar.DAY_OF_YEAR) == cal.get(java.util.Calendar.DAY_OF_YEAR)
    val yesterday = java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, -1) }
    val isYesterday = yesterday.get(java.util.Calendar.YEAR) == cal.get(java.util.Calendar.YEAR) &&
        yesterday.get(java.util.Calendar.DAY_OF_YEAR) == cal.get(java.util.Calendar.DAY_OF_YEAR)
    return when {
        sameDay -> "Today"
        isYesterday -> "Yesterday"
        dayDiff in 2..6 -> "${dayDiff}d ago"
        sameYear -> java.text.SimpleDateFormat("d MMM", java.util.Locale.US).format(java.util.Date(timestampMs))
        else -> java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale.US).format(java.util.Date(timestampMs))
    }
}

fun formatDateGroupHeader(timestampMs: Long): String {
    if (timestampMs <= 0L) return "Unknown Date"
    val nowCal = java.util.Calendar.getInstance()
    val cal = java.util.Calendar.getInstance().apply { timeInMillis = timestampMs }
    val sameYear = nowCal.get(java.util.Calendar.YEAR) == cal.get(java.util.Calendar.YEAR)
    val sameDay = sameYear && nowCal.get(java.util.Calendar.DAY_OF_YEAR) == cal.get(java.util.Calendar.DAY_OF_YEAR)
    val yesterday = java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, -1) }
    val isYesterday = yesterday.get(java.util.Calendar.YEAR) == cal.get(java.util.Calendar.YEAR) &&
        yesterday.get(java.util.Calendar.DAY_OF_YEAR) == cal.get(java.util.Calendar.DAY_OF_YEAR)
    val dayDiff = ((nowCal.timeInMillis - timestampMs) / 86_400_000L).toInt()
    val sameMonth = sameYear && nowCal.get(java.util.Calendar.MONTH) == cal.get(java.util.Calendar.MONTH)
    return when {
        sameDay -> "Today"
        isYesterday -> "Yesterday"
        dayDiff in 2..6 -> "This Week"
        sameMonth -> "This Month"
        else -> java.text.SimpleDateFormat("MMMM yyyy", java.util.Locale.US).format(java.util.Date(timestampMs))
    }
}


