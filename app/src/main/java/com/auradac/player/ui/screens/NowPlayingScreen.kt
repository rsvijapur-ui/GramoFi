package com.auradac.player.ui.screens

import android.content.Context
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auradac.player.audio.model.DspSettings
import com.auradac.player.audio.model.MeterLevels
import com.auradac.player.audio.model.OutputRouteMode
import com.auradac.player.audio.model.RoomAmbienceMode
import com.auradac.player.audio.model.SignalPathInfo
import com.auradac.player.audio.model.SpatialAudioMode
import com.auradac.player.audio.model.VolumeControlMode
import com.auradac.player.audio.model.formatDuration
import com.auradac.player.audio.model.formatSampleRate
import com.auradac.player.audio.model.formatShortBadge
import com.auradac.player.data.db.TrackEntity
import com.auradac.player.ui.RepeatMode
import com.auradac.player.ui.components.AlbumArtwork
import com.auradac.player.ui.components.SpecBadge
import com.auradac.player.ui.theme.AuraColors
import com.auradac.player.ui.theme.GlassCard
import com.auradac.player.ui.theme.LiquidGlassCircleButton
import com.auradac.player.ui.theme.MonoStyle
import com.auradac.player.ui.theme.liquidTouch
import kotlin.math.abs

// Retro-Tactile Hi-Fi (RTF) palette: warm cream, vintage brushed amber, smoked obsidian glass
private val RtfCream = Color(0xFFF6EFE2)
private val RtfAmber = Color(0xFFF2C977)
private val RtfAmberDim = Color(0xFF3A2B15).copy(alpha = 0.68f)
private val RtfBrushed = Color(0xFFC5CDD8)

enum class DeckStyle(val shortLabel: String, val fullLabel: String, val hintName: String) {
    TAPE("TAPE", "Retro Cassette Tape", "Tape"),
    DISC("DISC", "Vinyl / CD Disc", "Disc"),
    REEL("REEL", "Reel-to-Reel Studio", "Reel"),
    GLASS("GLASS", "Liquid Glass Poster", "Poster"),
    METER("VU", "Analog VU Meters", "Meter");

    fun next(): DeckStyle = entries[(ordinal + 1) % entries.size]
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    track: TrackEntity?,
    isPlaying: Boolean,
    positionMs: Long,
    signalPath: SignalPathInfo,
    meters: MeterLevels,
    dspSettings: DspSettings,
    systemVolume: Float,
    shuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    sleepTimerMinutes: Int?,
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenDac: () -> Unit,
    onOpenEq: () -> Unit,
    onInspectTags: () -> Unit,
    onSetSleepTimer: (Int?) -> Unit,
    onOpenDarkSwipe: () -> Unit,
    onSetVolumeMode: (VolumeControlMode) -> Unit,
    onSetSystemVolume: (Float) -> Unit,
    onStepSystemVolume: (Int) -> Unit,
    onSetSoftwareVolumeDb: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onDeleteTrack: () -> Unit = {}
) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("gramofi_ui", Context.MODE_PRIVATE) }
    var deckStyle by remember {
        val saved = prefs.getString("deck_style", null)
        val initial = saved?.let { name -> runCatching { DeckStyle.valueOf(name) }.getOrNull() }
            ?: if (prefs.getBoolean("deck_cassette_mode", true)) DeckStyle.TAPE else DeckStyle.DISC
        mutableStateOf(initial)
    }
    val setDeckStyle: (DeckStyle) -> Unit = { style ->
        deckStyle = style
        prefs.edit()
            .putString("deck_style", style.name)
            .putBoolean("deck_cassette_mode", style == DeckStyle.TAPE)
            .apply()
    }

    var showSleepDialog by remember { mutableStateOf(false) }
    var showMoreSheet by remember { mutableStateOf(false) }
    var isDraggingSeek by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    // Ultra-fluid left/right cassette/disc swap & vertical swipe-down-to-Library state
    var artDragX by remember { mutableFloatStateOf(0f) }
    var dismissDragY by remember { mutableFloatStateOf(0f) }
    var swipeDir by remember { mutableIntStateOf(1) }
    var isDraggingDisc by remember { mutableStateOf(false) }

    val animArtOffset by animateFloatAsState(
        targetValue = artDragX,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 340f),
        label = "discSwipeOffset"
    )
    val animDismissY by animateFloatAsState(
        targetValue = dismissDragY,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 340f),
        label = "playerDismissY"
    )
    // Gentle spring breath when playing vs paused
    val discScale by animateFloatAsState(
        targetValue = if (isPlaying && !isDraggingDisc) 1.0f else 0.95f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 240f),
        label = "discPlayScale"
    )

    // Continuous smooth Vinyl/CD & Cassette Reel rotation (holds exact angle on pause + coasts gently)
    var discAngle by remember { mutableFloatStateOf(0f) }
    var angularVelocity by remember { mutableFloatStateOf(0f) }
    val latestIsPlaying by rememberUpdatedState(isPlaying)
    LaunchedEffect(Unit) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { nowNs ->
                if (lastNs != 0L) {
                    val dt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    val targetVel = if (latestIsPlaying && !isDraggingDisc) 38f else 0f
                    val accel = if (targetVel > angularVelocity) 3.4f else 2.2f
                    angularVelocity += (targetVel - angularVelocity) * (accel * dt).coerceIn(0f, 1f)
                    if (angularVelocity > 0.15f) {
                        discAngle = (discAngle + angularVelocity * dt) % 360f
                    }
                }
                lastNs = nowNs
            }
        }
    }

    val routeAccent = when (signalPath.outputRoute) {
        OutputRouteMode.BIT_PERFECT -> AuraColors.Emerald
        OutputRouteMode.DIRECT_USB -> AuraColors.Cyan
        OutputRouteMode.DSP_PIPELINE -> RtfAmber
        OutputRouteMode.SYSTEM_AUDIO -> RtfBrushed
    }
    val routeBg = when (signalPath.outputRoute) {
        OutputRouteMode.BIT_PERFECT -> AuraColors.EmeraldDim
        OutputRouteMode.DIRECT_USB -> AuraColors.CyanDim
        OutputRouteMode.DSP_PIPELINE -> RtfAmberDim
        OutputRouteMode.SYSTEM_AUDIO -> Color.White.copy(alpha = 0.10f)
    }
    val view = LocalView.current
    val density = LocalDensity.current
    val latestOnBack by rememberUpdatedState(onBack)
    val latestOnNext by rememberUpdatedState(onNext)
    val latestOnPrev by rememberUpdatedState(onPrev)
    val latestPosMs by rememberUpdatedState(positionMs)
    val dismissThresholdPx = with(density) { 54.dp.toPx() }
    val swapThresholdPx = with(density) { 38.dp.toPx() }
    val touchSlopPx = with(density) { 10.dp.toPx() }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = animDismissY * 0.82f
                val shrink = (1f - (animDismissY / 2400f)).coerceIn(0.92f, 1f)
                scaleX = shrink
                scaleY = shrink
                alpha = (1f - (animDismissY / 900f)).coerceIn(0.68f, 1f)
            }
            .padding(horizontal = 20.dp)
    ) {
        val compact = maxHeight < 710.dp
        val availForDisc = (maxHeight - (if (compact) 368.dp else 408.dp)).coerceAtLeast(180.dp)
        val widthForDisc = maxWidth * (if (compact) 0.78f else 0.84f)
        val bezelSize = minOf(widthForDisc, availForDisc).coerceIn(186.dp, 326.dp)
        val discSize = bezelSize - 16.dp
        val cassetteWidth = minOf(maxWidth * 0.98f, bezelSize * 1.24f).coerceIn(260.dp, 356.dp)

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Minimal centered top swipe-down handle bar + header dismiss gesture zone
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(dismissThresholdPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var prevPos = down.position
                            var totalDy = 0f
                            var lastDy = 0f
                            var dragging = false
                            while (true) {
                                val ev = awaitPointerEvent()
                                val change = ev.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    if (dragging && (dismissDragY > dismissThresholdPx || (dismissDragY > touchSlopPx * 2f && lastDy > 11f))) {
                                        runCatching { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
                                        dismissDragY = 0f
                                        latestOnBack()
                                    } else {
                                        dismissDragY = 0f
                                    }
                                    break
                                }
                                val dy = change.position.y - prevPos.y
                                prevPos = change.position
                                totalDy += dy
                                lastDy = dy
                                if (!dragging && totalDy > touchSlopPx) {
                                    dragging = true
                                }
                                if (dragging && totalDy > 0f) {
                                    change.consume()
                                    dismissDragY = (totalDy * 0.88f).coerceIn(0f, 320f)
                                }
                            }
                        }
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = if (compact) 4.dp else 8.dp, bottom = if (compact) 4.dp else 6.dp)
                        .size(width = if (dismissDragY > 18f) 54.dp else 40.dp, height = 4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (dismissDragY > 18f) RtfAmber.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.30f))
                        .clickable { onBack() }
                )

                // ═══ RTF TOP BAR: Back • GRAMOFI/Route • Tape/Disc Toggle • Favorite • More ═══
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f).padding(end = 6.dp)
                    ) {
                        LiquidGlassCircleButton(onClick = onBack, size = if (compact) 35.dp else 37.dp, tint = RtfCream) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Swipe down or tap to return to Library",
                                tint = RtfCream,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                text = "GRAMOFI",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = FontFamily.Serif,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp,
                                    letterSpacing = 2.4.sp,
                                    color = RtfCream
                                ),
                                maxLines = 1
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.clickable { onOpenDac() }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(routeAccent)
                                )
                                Text(
                                    text = buildString {
                                        append(if (signalPath.isUsbDacConnected) "USB DAC" else signalPath.outputRoute.label.uppercase())
                                        if (dspSettings.lowJitterPllEnabled && signalPath.isUsbDacConnected) append(" • PLL")
                                    },
                                    style = MonoStyle.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = routeAccent),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        // Compact 5-Mode Retro / Glass Deck Style Cycle Pill
                        Surface(
                            color = RtfAmberDim,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(0.95.dp, RtfAmber.copy(alpha = 0.66f)),
                            modifier = Modifier.liquidTouch(pressedScale = 0.91f) { setDeckStyle(deckStyle.next()) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Album,
                                    contentDescription = "Cycle Deck Style",
                                    tint = RtfAmber,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = deckStyle.shortLabel,
                                    style = MonoStyle.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold, color = RtfAmber)
                                )
                            }
                        }
                        if (track != null) {
                            LiquidGlassCircleButton(
                                onClick = onToggleFavorite,
                                size = if (compact) 35.dp else 37.dp,
                                tint = if (track.isFavorite) AuraColors.Rose else RtfCream
                            ) {
                                Icon(
                                    imageVector = if (track.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = "Favorite",
                                    tint = if (track.isFavorite) AuraColors.Rose else RtfCream,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        LiquidGlassCircleButton(
                            onClick = { showMoreSheet = true },
                            size = if (compact) 35.dp else 37.dp,
                            tint = if (sleepTimerMinutes != null) RtfAmber else RtfCream
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreHoriz,
                                contentDescription = "More Options",
                                tint = RtfCream,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }

            if (track == null) {
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Rounded.Usb,
                            contentDescription = null,
                            tint = RtfAmber.copy(alpha = 0.72f),
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text("No record playing", style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Serif, color = RtfCream))
                        Spacer(Modifier.height(6.dp))
                        Text("Choose a Hi-Res track from your Library", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                return@Column
            }

            Spacer(Modifier.weight(1f))

            // ═══ HERO CASSETTE / VINYL DECK: Swipe ←/→ Eject & Drop-From-Top, Swipe ↓ Library! ═══
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(track.id) {
                        detectTapGestures(
                            onDoubleTap = { offset ->
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val pos = latestPosMs
                                when {
                                    offset.x < w * 0.32f -> onSeek((pos - 10_000L).coerceAtLeast(0L))
                                    offset.x > w * 0.68f -> onSeek((pos + 10_000L).coerceAtMost(track.durationMs.coerceAtLeast(0L)))
                                    else -> onTogglePlayPause()
                                }
                            }
                        )
                    }
                    .pointerInput(dismissThresholdPx, swapThresholdPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var prevPos = down.position
                            var totalDx = 0f
                            var totalDy = 0f
                            var lastDx = 0f
                            var lastDy = 0f
                            var axis = 0 // 0=undecided, 1=horizontal(cassette swap), 2=verticalDown(back to library)

                            while (true) {
                                val ev = awaitPointerEvent()
                                val change = ev.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    isDraggingDisc = false
                                    when (axis) {
                                        1 -> {
                                            when {
                                                artDragX < -swapThresholdPx || (artDragX < -touchSlopPx * 2f && lastDx < -11f) -> {
                                                    swipeDir = 1
                                                    runCatching { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
                                                    latestOnNext()
                                                }
                                                artDragX > swapThresholdPx || (artDragX > touchSlopPx * 2f && lastDx > 11f) -> {
                                                    swipeDir = -1
                                                    runCatching { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
                                                    latestOnPrev()
                                                }
                                            }
                                            artDragX = 0f
                                        }
                                        2 -> {
                                            if (dismissDragY > dismissThresholdPx || (dismissDragY > touchSlopPx * 2f && lastDy > 11f)) {
                                                runCatching { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
                                                dismissDragY = 0f
                                                latestOnBack()
                                            } else {
                                                dismissDragY = 0f
                                            }
                                        }
                                        else -> {
                                            artDragX = 0f
                                            dismissDragY = 0f
                                        }
                                    }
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
                                        abs(totalDx) >= abs(totalDy) -> {
                                            isDraggingDisc = true
                                            1
                                        }
                                        totalDy > 0f -> 2
                                        else -> 0
                                    }
                                }

                                when (axis) {
                                    1 -> {
                                        change.consume()
                                        val damp = 1f - (abs(artDragX) / 360f).coerceIn(0f, 0.48f)
                                        artDragX = (artDragX + dx * damp).coerceIn(-250f, 250f)
                                    }
                                    2 -> {
                                        change.consume()
                                        dismissDragY = (totalDy * 0.88f).coerceIn(0f, 320f)
                                    }
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                val effectiveSpinAngle = discAngle + animArtOffset * 0.16f

                // Recessed brushed-metal RTF base plinth (only shown in Disc mode; other decks have their own custom bay!)
                if (deckStyle == DeckStyle.DISC) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0x5210141A),
                        border = BorderStroke(
                            1.2.dp,
                            Brush.linearGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.56f),
                                    RtfAmber.copy(alpha = 0.40f),
                                    Color.White.copy(alpha = 0.10f),
                                    RtfBrushed.copy(alpha = 0.28f)
                                )
                            )
                        ),
                        shadowElevation = if (isPlaying) 28.dp else 12.dp,
                        modifier = Modifier.size(bezelSize)
                    ) {}
                }

                // ═══ DECK EJECT-TO-SIDE & DROP-FROM-TOP SWAP TRANSITION (ALL 5 MODES!) ═══
                AnimatedContent(
                    targetState = Pair(track, deckStyle),
                    transitionSpec = {
                        // New deck DROPS IN FROM THE TOP and seats with a spring bounce!
                        val enter = slideInVertically(
                            animationSpec = spring(
                                dampingRatio = 0.62f,
                                stiffness = 280f
                            )
                        ) { fullH -> -(fullH * 1.18f).toInt() } +
                            scaleIn(
                                initialScale = 0.90f,
                                animationSpec = spring(dampingRatio = 0.66f, stiffness = 310f)
                            ) +
                            fadeIn(tween(180))

                        // Old deck EJECTS OUT TO THE SIDE!
                        val exit = slideOutHorizontally(
                            animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing)
                        ) { fullW -> if (swipeDir >= 0) -(fullW * 1.15f).toInt() else (fullW * 1.15f).toInt() } +
                            scaleOut(
                                targetScale = 0.86f,
                                animationSpec = tween(240)
                            ) +
                            fadeOut(tween(200))

                        ContentTransform(
                            targetContentEnter = enter,
                            initialContentExit = exit,
                            sizeTransform = SizeTransform(clip = false)
                        )
                    },
                    label = "deckEjectAndDropIn"
                ) { (shownTrack, shownStyle) ->
                    val cardDragMod = Modifier.graphicsLayer {
                        translationX = animArtOffset * 0.86f
                        rotationZ = (animArtOffset / 240f) * 7.5f
                        val dragShrink = (1f - abs(animArtOffset) / 1800f).coerceIn(0.91f, 1f)
                        scaleX = discScale * dragShrink
                        scaleY = discScale * dragShrink
                        alpha = (1f - abs(animArtOffset) / 680f).coerceIn(0.68f, 1f)
                    }
                    when (shownStyle) {
                        DeckStyle.TAPE -> Box(
                            modifier = Modifier.fillMaxWidth().height(bezelSize),
                            contentAlignment = Alignment.Center
                        ) {
                            CassetteTapeCard(
                                track = shownTrack,
                                reelAngle = effectiveSpinAngle,
                                isPlaying = isPlaying,
                                routeAccent = routeAccent,
                                cardWidth = cassetteWidth,
                                modifier = cardDragMod
                            )
                        }
                        DeckStyle.REEL -> Box(
                            modifier = Modifier.fillMaxWidth().height(bezelSize),
                            contentAlignment = Alignment.Center
                        ) {
                            ReelToReelCard(
                                track = shownTrack,
                                reelAngle = effectiveSpinAngle,
                                isPlaying = isPlaying,
                                routeAccent = routeAccent,
                                cardWidth = cassetteWidth,
                                modifier = cardDragMod
                            )
                        }
                        DeckStyle.GLASS -> Box(
                            modifier = Modifier.fillMaxWidth().height(bezelSize),
                            contentAlignment = Alignment.Center
                        ) {
                            LiquidGlassPosterCard(
                                track = shownTrack,
                                isPlaying = isPlaying,
                                routeAccent = routeAccent,
                                cardSize = (bezelSize - 6.dp).coerceAtMost(298.dp),
                                modifier = cardDragMod
                            )
                        }
                        DeckStyle.METER -> Box(
                            modifier = Modifier.fillMaxWidth().height(bezelSize),
                            contentAlignment = Alignment.Center
                        ) {
                            AnalogVuMeterCard(
                                track = shownTrack,
                                meters = meters,
                                isPlaying = isPlaying,
                                routeAccent = routeAccent,
                                cardWidth = cassetteWidth,
                                modifier = cardDragMod
                            )
                        }
                        DeckStyle.DISC -> {
                        Box(
                            modifier = Modifier.size(bezelSize),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(discSize)
                                    .graphicsLayer {
                                        translationX = animArtOffset * 0.78f
                                        rotationZ = effectiveSpinAngle
                                        val dragShrink = (1f - abs(animArtOffset) / 1800f).coerceIn(0.91f, 1f)
                                        scaleX = discScale * dragShrink
                                        scaleY = discScale * dragShrink
                                        alpha = (1f - abs(animArtOffset) / 700f).coerceIn(0.70f, 1f)
                                    }
                                    .shadow(
                                        elevation = if (isPlaying) 26.dp else 10.dp,
                                        shape = CircleShape,
                                        ambientColor = routeAccent.copy(alpha = 0.52f),
                                        spotColor = RtfAmber.copy(alpha = 0.36f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                        // Glossy obsidian vinyl/CD disc surface with fine micro-grooves & specular light cones
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val rOuter = size.minDimension / 2f

                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFF23272E),
                                        Color(0xFF0E1015),
                                        Color(0xFF171A21),
                                        Color(0xFF090A0D)
                                    ),
                                    center = Offset(cx, cy),
                                    radius = rOuter
                                ),
                                radius = rOuter,
                                center = Offset(cx, cy)
                            )

                            // Opposite anisotropic shimmering reflection cones (classic retro LP / CD sheen)
                            for (startDeg in listOf(32f, 212f)) {
                                drawArc(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.White.copy(alpha = 0.11f),
                                            RtfAmber.copy(alpha = 0.05f),
                                            Color.Transparent
                                        ),
                                        center = Offset(cx, cy),
                                        radius = rOuter * 0.98f
                                    ),
                                    startAngle = startDeg,
                                    sweepAngle = 46f,
                                    useCenter = true,
                                    topLeft = Offset(cx - rOuter * 0.98f, cy - rOuter * 0.98f),
                                    size = Size(rOuter * 1.96f, rOuter * 1.96f)
                                )
                            }

                            // Crisp fine concentric micro-grooves & track bands
                            val gStart = rOuter * 0.61f
                            val gEnd = rOuter * 0.96f
                            val count = 22
                            for (i in 0..count) {
                                val t = i.toFloat() / count
                                val r = gStart + (gEnd - gStart) * t
                                val sep = i == 6 || i == 13 || i == 19
                                drawCircle(
                                    color = when {
                                        sep -> Color.White.copy(alpha = 0.16f)
                                        i % 2 == 0 -> Color.White.copy(alpha = 0.06f)
                                        else -> Color.Black.copy(alpha = 0.42f)
                                    },
                                    radius = r,
                                    center = Offset(cx, cy),
                                    style = Stroke(width = if (sep) 1.5f else 0.9f)
                                )
                            }

                            // Brushed chrome/amber outer edge ring
                            drawCircle(
                                color = Color(0x66DCE2EA),
                                radius = rOuter - 2f,
                                center = Offset(cx, cy),
                                style = Stroke(width = 2.6f)
                            )
                            // Thin golden ring framing the circular album artwork label
                            drawCircle(
                                color = RtfAmber.copy(alpha = 0.62f),
                                radius = rOuter * 0.595f,
                                center = Offset(cx, cy),
                                style = Stroke(width = 2.4f)
                            )
                        }

                        // Large circular spinning Album Artwork label
                        Box(
                            modifier = Modifier
                                .size(discSize * 0.585f)
                                .clip(CircleShape)
                                .background(Color(0xFF141820)),
                            contentAlignment = Alignment.Center
                        ) {
                            AlbumArtwork(
                                artworkPath = shownTrack.artworkPath,
                                title = shownTrack.title,
                                cornerRadius = discSize * 0.30f,
                                modifier = Modifier.fillMaxSize()
                            )
                            // Crisp retro center spindle ring + dark hub hole (subtle when fallback icon is shown)
                            val hasArt = !shownTrack.artworkPath.isNullOrBlank()
                            Box(
                                modifier = Modifier
                                    .size(if (hasArt) 20.dp else 14.dp)
                                    .clip(CircleShape)
                                    .background(if (hasArt) Color(0xDD0B0D11) else Color.Transparent)
                                    .drawBehind {
                                        drawCircle(
                                            color = RtfCream.copy(alpha = if (hasArt) 0.72f else 0.30f),
                                            radius = size.minDimension / 2f - 1.2f,
                                            style = Stroke(width = if (hasArt) 1.6f else 1.1f)
                                        )
                                    }
                            )
                        }
                    }
                    }
                    }
                }
            }

            // Floating swipe indicator pill while dragging disc/cassette
            androidx.compose.animation.AnimatedVisibility(
                visible = abs(artDragX) > 36f,
                enter = fadeIn(tween(110)),
                exit = fadeOut(tween(150)),
                modifier = Modifier
                    .align(if (artDragX < 0f) Alignment.CenterEnd else Alignment.CenterStart)
                    .padding(horizontal = 6.dp)
            ) {
                val isNext = artDragX < 0f
                Surface(
                    color = Color(0xDC0F131A),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, if (isNext) RtfAmber else AuraColors.Cyan),
                    shadowElevation = 12.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            if (isNext) Icons.Rounded.SkipNext else Icons.Rounded.SkipPrevious,
                            null,
                            tint = if (isNext) RtfAmber else AuraColors.Cyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            if (isNext) "NEXT" else "PREV",
                            style = MonoStyle.copy(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isNext) RtfAmber else AuraColors.Cyan
                            )
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(if (compact) 4.dp else 8.dp))
        Text(
            text = "Swipe ←/→ Swap ${deckStyle.hintName}  •  Swipe ↓ Library  •  2× Tap ±10s",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.5.sp, color = Color.White.copy(alpha = 0.44f))
        )
        Spacer(Modifier.weight(1f))

        Spacer(Modifier.height(14.dp))

        // ═══ RTF TRACK INFO & LIVE AUDIO SIGNAL TELEMETRY ═══
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold,
                            color = RtfCream,
                            letterSpacing = (-0.2).sp
                        ),
                        maxLines = 1,
                        modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 15.sp,
                            color = Color.White.copy(alpha = 0.72f)
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (track.isHiRes || dspSettings.spatialMode != SpatialAudioMode.OFF) {
                    SpecBadge(
                        text = when {
                            dspSettings.spatialMode != SpatialAudioMode.OFF && !signalPath.isBitPerfectActive -> dspSettings.spatialMode.badge
                            track.formatType.isDsd -> "DSD"
                            else -> "HI-RES"
                        },
                        accent = if (dspSettings.spatialMode != SpatialAudioMode.OFF) AuraColors.Cyan else RtfAmber,
                        background = if (dspSettings.spatialMode != SpatialAudioMode.OFF) AuraColors.CyanDim else RtfAmberDim
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Compact RTF Smoked-Glass Signal Telemetry Capsule
            GlassCard(
                cornerRadius = 16.dp,
                tint = routeAccent,
                borderTint = routeAccent,
                onClick = onOpenDac,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.weight(1f).padding(end = 6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = if (meters.clipEventsCount == 0) AuraColors.Emerald else AuraColors.Rose,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = buildString {
                                append(formatShortBadge(track.formatType, track.sampleRateHz, track.bitDepth, track.dsdRateHz))
                                append(" → ")
                                if (signalPath.outputRateHz > 0) {
                                    append("${formatSampleRate(signalPath.outputRateHz)}/${signalPath.outputBitDepth}b")
                                } else {
                                    append(signalPath.outputRoute.label)
                                }
                                if (dspSettings.roomAmbienceMode != RoomAmbienceMode.OFF && !signalPath.isBitPerfectActive) {
                                    append(" • ${dspSettings.roomAmbienceMode.label.uppercase()}")
                                }
                            },
                            style = MonoStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = RtfAmber),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = String.format("DR %.0f • %d clip", meters.crestFactorDb, meters.clipEventsCount),
                        style = MonoStyle.copy(
                            fontSize = 9.5.sp,
                            color = if (meters.clipEventsCount == 0) Color.White.copy(alpha = 0.62f) else AuraColors.Rose
                        )
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // ═══ LIQUID-TOUCH INTERACTIVE GLASS PROGRESS SCRUBBER ═══
        val duration = track.durationMs.coerceAtLeast(1L)
        val liveFrac = (positionMs.toFloat() / duration).coerceIn(0f, 1f)
        val shownFrac = if (isDraggingSeek) dragFraction else liveFrac
        val densityForSeek = LocalDensity.current

        val trackHeight by animateDpAsState(
            targetValue = if (isDraggingSeek) 12.dp else 6.dp,
            animationSpec = spring(dampingRatio = 0.44f, stiffness = 480f),
            label = "rtfSeekBarH"
        )
        val thumbScale by animateFloatAsState(
            targetValue = if (isDraggingSeek) 1.28f else 0.80f,
            animationSpec = spring(dampingRatio = 0.40f, stiffness = 460f),
            label = "rtfThumbScale"
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .pointerInput(duration) {
                    detectTapGestures(
                        onTap = { offset ->
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val f = (offset.x / w).coerceIn(0f, 1f)
                            runCatching { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
                            onSeek((f * duration).toLong())
                        }
                    )
                }
                .pointerInput(duration) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            isDraggingSeek = true
                            dragFraction = (offset.x / w).coerceIn(0f, 1f)
                            runCatching { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            dragFraction = (change.position.x / w).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            runCatching { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
                            onSeek((dragFraction * duration).toLong())
                            isDraggingSeek = false
                        },
                        onDragCancel = { isDraggingSeek = false }
                    )
                },
            contentAlignment = Alignment.CenterStart
        ) {
            val barWidthPx = with(densityForSeek) { maxWidth.toPx() }.coerceAtLeast(1f)
            val fillWidthPx = (barWidthPx * shownFrac).coerceIn(0f, barWidthPx)

            androidx.compose.animation.AnimatedVisibility(
                visible = isDraggingSeek,
                enter = fadeIn(tween(100)),
                exit = fadeOut(tween(150)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .graphicsLayer {
                        val tipW = 60.dp.toPx()
                        translationX = (fillWidthPx - tipW * 0.5f).coerceIn(0f, (barWidthPx - tipW).coerceAtLeast(0f))
                        translationY = -16.dp.toPx()
                    }
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xEE181D24),
                    border = BorderStroke(0.9.dp, RtfAmber.copy(alpha = 0.80f)),
                    shadowElevation = 10.dp
                ) {
                    Text(
                        text = formatDuration((shownFrac * duration).toLong()),
                        style = MonoStyle.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = RtfCream),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(trackHeight)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = if (isDraggingSeek) 0.25f else 0.16f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(shownFrac.coerceIn(0.005f, 1f))
                        .height(trackHeight)
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                listOf(RtfAmber, Color(0xFFDCE7F2), Color.White)
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height((trackHeight * 0.42f).coerceAtLeast(1.5.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.36f), Color.Transparent)
                            )
                        )
                )
            }

            Surface(
                shape = CircleShape,
                color = RtfCream,
                border = BorderStroke(1.2.dp, RtfAmber.copy(alpha = 0.88f)),
                shadowElevation = if (isDraggingSeek) 14.dp else 6.dp,
                modifier = Modifier
                    .size(16.dp)
                    .graphicsLayer {
                        val thumbHalf = 8.dp.toPx()
                        translationX = (fillWidthPx - thumbHalf).coerceIn(0f, (barWidthPx - 16.dp.toPx()).coerceAtLeast(0f))
                        scaleX = thumbScale
                        scaleY = thumbScale
                    }
            ) {}
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatDuration((shownFrac * duration).toLong()),
                style = MonoStyle.copy(
                    fontSize = 11.5.sp,
                    fontWeight = if (isDraggingSeek) FontWeight.Bold else FontWeight.Normal,
                    color = if (isDraggingSeek) RtfAmber else RtfCream.copy(alpha = 0.78f)
                )
            )
            Text(
                text = "-${formatDuration((duration - (shownFrac * duration).toLong()).coerceAtLeast(0L))}",
                style = MonoStyle.copy(fontSize = 11.5.sp, color = Color.White.copy(alpha = 0.56f))
            )
        }

        Spacer(Modifier.height(14.dp))

        // ═══ RTF HORIZONTAL TRANSPORT CONTROLS (DIRECTLY BELOW SEEK BAR!) ═══
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .liquidTouch(0.86f) { onToggleShuffle() }
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = "Shuffle",
                    tint = if (shuffleEnabled) RtfAmber else Color.White.copy(alpha = 0.50f),
                    modifier = Modifier.size(22.dp)
                )
            }

            LiquidGlassCircleButton(
                onClick = { swipeDir = -1; onPrev() },
                size = 54.dp,
                tint = RtfBrushed
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    tint = RtfCream,
                    modifier = Modifier.size(30.dp)
                )
            }

            val playInteraction = remember { MutableInteractionSource() }
            val playPressed by playInteraction.collectIsPressedAsState()
            val playScale by animateFloatAsState(
                targetValue = if (playPressed) 0.88f else 1f,
                animationSpec = spring(dampingRatio = 0.44f, stiffness = 500f),
                label = "rtfPlayScale"
            )
            Surface(
                shape = CircleShape,
                color = Color.Transparent,
                border = BorderStroke(
                    1.5.dp,
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.96f),
                            RtfAmber.copy(alpha = 0.86f),
                            RtfBrushed.copy(alpha = 0.60f)
                        )
                    )
                ),
                shadowElevation = 22.dp,
                modifier = Modifier
                    .size(72.dp)
                    .graphicsLayer {
                        scaleX = playScale
                        scaleY = playScale
                    }
                    .clickable(
                        interactionSource = playInteraction,
                        indication = null,
                        onClick = {
                            runCatching { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
                            onTogglePlayPause()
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
                                    RtfCream,
                                    Color(0xFFEDE2CE),
                                    Color(0xFFDFC798)
                                )
                            )
                        )
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = Color(0xFF14110D),
                        modifier = Modifier.size(38.dp)
                    )
                }
            }

            LiquidGlassCircleButton(
                onClick = { swipeDir = 1; onNext() },
                size = 54.dp,
                tint = RtfAmber
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = RtfCream,
                    modifier = Modifier.size(30.dp)
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .liquidTouch(0.86f) { onCycleRepeat() }
            ) {
                Icon(
                    imageVector = if (repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    contentDescription = "Repeat",
                    tint = if (repeatMode != RepeatMode.OFF) RtfAmber else Color.White.copy(alpha = 0.50f),
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Spacer(Modifier.height(if (compact) 10.dp else 16.dp))

        // ═══ RTF BOTTOM UTILITY STRIP (EQ • Dark Swipe • DAC • Queue) ═══
        GlassCard(
            cornerRadius = 50.dp,
            borderTint = Color.White,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                RtfBottomAction(Icons.Rounded.Equalizer, "EQ", AuraColors.Cyan, onOpenEq)
                RtfBottomAction(Icons.Rounded.Bedtime, "Dark Swipe", RtfAmber, onOpenDarkSwipe)
                RtfBottomAction(Icons.Rounded.Usb, "DAC", if (signalPath.isUsbDacConnected) AuraColors.Emerald else RtfBrushed, onOpenDac)
                RtfBottomAction(Icons.AutoMirrored.Rounded.QueueMusic, "Queue", RtfBrushed, onOpenQueue)
            }
        }

        Spacer(Modifier.height(if (compact) 6.dp else 10.dp))

        Text(
            text = if (signalPath.isUsbDacConnected) signalPath.outputDeviceName else "This phone",
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 11.sp,
                color = Color.White.copy(alpha = 0.50f),
                letterSpacing = 0.3.sp
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .clickable { onOpenDac() }
                .padding(bottom = if (compact) 8.dp else 14.dp)
        )
    }
    }

    // ═══ RTF MORE OPTIONS BOTTOM SHEET ═══
    if (showMoreSheet && track != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showMoreSheet = false },
            sheetState = sheetState,
            containerColor = Color(0xF2151920),
            scrimColor = Color.Black.copy(alpha = 0.58f),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(bottom = 4.dp)
                ) {
                    AlbumArtwork(
                        artworkPath = track.artworkPath,
                        title = track.title,
                        cornerRadius = 12.dp,
                        modifier = Modifier.size(48.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            track.title,
                            style = MaterialTheme.typography.titleMedium.copy(color = RtfCream, fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "${track.artist} • ${formatShortBadge(track.formatType, track.sampleRateHz, track.bitDepth, track.dsdRateHz)}",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                Text(
                    "DECK VISUALIZER STYLE",
                    style = MonoStyle.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = RtfAmber, letterSpacing = 1.sp),
                    modifier = Modifier.padding(top = 4.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DeckStyle.entries.forEach { style ->
                        val selected = style == deckStyle
                        Surface(
                            color = if (selected) RtfAmber.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                if (selected) 1.2.dp else 0.7.dp,
                                if (selected) RtfAmber else Color.White.copy(alpha = 0.18f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .liquidTouch(pressedScale = 0.91f) { setDeckStyle(style) }
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = style.shortLabel,
                                    style = MonoStyle.copy(
                                        fontSize = 9.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) RtfAmber else RtfCream.copy(alpha = 0.78f)
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                SheetActionRow(
                    icon = Icons.Rounded.Bedtime,
                    label = if (sleepTimerMinutes != null) "Sleep Timer ($sleepTimerMinutes min left)" else "Sleep Timer",
                    tint = if (sleepTimerMinutes != null) AuraColors.Cyan else RtfCream,
                    onClick = { showMoreSheet = false; showSleepDialog = true }
                )
                SheetActionRow(
                    icon = Icons.Rounded.Info,
                    label = "Audio Specs & Metadata",
                    tint = RtfCream,
                    onClick = { showMoreSheet = false; onInspectTags() }
                )
                SheetActionRow(
                    icon = Icons.Rounded.Equalizer,
                    label = "Equalizer & Spatial Audio",
                    tint = AuraColors.Cyan,
                    onClick = { showMoreSheet = false; onOpenEq() }
                )
                SheetActionRow(
                    icon = Icons.Rounded.Usb,
                    label = "USB DAC Suite (42+ Controls)",
                    tint = AuraColors.Emerald,
                    onClick = { showMoreSheet = false; onOpenDac() }
                )
                SheetActionRow(
                    icon = Icons.Rounded.Bedtime,
                    label = "Launch Dark Swipe Mode",
                    tint = RtfAmber,
                    onClick = { showMoreSheet = false; onOpenDarkSwipe() }
                )
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                SheetActionRow(
                    icon = Icons.Rounded.DeleteOutline,
                    label = "Delete from Device",
                    tint = AuraColors.Rose,
                    onClick = { showMoreSheet = false; onDeleteTrack() }
                )
            }
        }
    }

    if (showSleepDialog) {
        AlertDialog(
            onDismissRequest = { showSleepDialog = false },
            containerColor = AuraColors.SurfaceElevated,
            title = { Text("Sleep Timer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (sleepTimerMinutes != null) {
                        Text(
                            "Active: $sleepTimerMinutes min remaining",
                            color = AuraColors.Cyan,
                            style = MonoStyle.copy(fontSize = 12.sp)
                        )
                    }
                    listOf(15, 30, 45, 60, 90).forEach { mins ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSetSleepTimer(mins)
                                    showSleepDialog = false
                                },
                            color = AuraColors.SurfaceHighlight,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("$mins minutes", modifier = Modifier.padding(12.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { onSetSleepTimer(null); showSleepDialog = false }) {
                    Text("Turn Off", color = AuraColors.Rose)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSleepDialog = false }) {
                    Text("Close", color = AuraColors.TextSecondary)
                }
            }
        )
    }
}

/**
 * Vintage Liquid-Glass Hi-Res Type IV Cassette Tape Card with dual continuously spinning
 * magnetic tape reels, recessed artwork viewing window, precision corner screws,
 * and molded magnetic-head bridge.
 */
@Composable
private fun CassetteTapeCard(
    track: TrackEntity,
    reelAngle: Float,
    isPlaying: Boolean,
    routeAccent: Color,
    cardWidth: Dp,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF171B22).copy(alpha = 0.88f),
        border = BorderStroke(
            1.4.dp,
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.58f),
                    RtfAmber.copy(alpha = 0.52f),
                    Color.White.copy(alpha = 0.14f),
                    RtfBrushed.copy(alpha = 0.34f)
                )
            )
        ),
        shadowElevation = if (isPlaying) 28.dp else 14.dp,
        modifier = modifier
            .width(cardWidth)
            .aspectRatio(1.56f)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF282E38).copy(alpha = 0.82f),
                            Color(0xFF14181F).copy(alpha = 0.94f),
                            Color(0xFF0C0E13)
                        )
                    )
                )
        ) {
            // Subtle molded shell corner screws & inner specular glass line
            Canvas(modifier = Modifier.fillMaxSize()) {
                val inset = 12.dp.toPx()
                val screws = listOf(
                    Offset(inset, inset),
                    Offset(size.width - inset, inset),
                    Offset(inset, size.height - inset),
                    Offset(size.width - inset, size.height - inset)
                )
                screws.forEach { pt ->
                    drawCircle(Color(0xFF0B0D11), radius = 4.2.dp.toPx(), center = pt)
                    drawCircle(Color(0xFF9EA6B2), radius = 3.2.dp.toPx(), center = pt, style = Stroke(width = 1.dp.toPx()))
                    drawLine(
                        color = Color(0xFFDCE2EA),
                        start = Offset(pt.x - 2.dp.toPx(), pt.y - 1.dp.toPx()),
                        end = Offset(pt.x + 2.dp.toPx(), pt.y + 1.dp.toPx()),
                        strokeWidth = 0.9.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                // Top glossy rim highlight across polycarbonate shell
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = 0.42f), Color.Transparent)
                    ),
                    start = Offset(size.width * 0.08f, 2f),
                    end = Offset(size.width * 0.92f, 2f),
                    strokeWidth = 2f
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Vintage printed cassette label sticker + artwork tape window
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF211C16),
                    border = BorderStroke(1.dp, RtfAmber.copy(alpha = 0.48f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        // Subtle album artwork backdrop inside cassette label
                        AlbumArtwork(
                            artworkPath = track.artworkPath,
                            title = track.title,
                            cornerRadius = 14.dp,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { alpha = 0.56f }
                        )
                        // Smoked gradient scrim for crisp retro typography & spinning reels
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color(0xD8F2E6CE),
                                            Color(0x5512151B),
                                            Color(0xC80D1015)
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Classic cream paper label header band
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "GRAMOFI • TYPE IV",
                                    style = MonoStyle.copy(
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF23190D),
                                        letterSpacing = 0.9.sp
                                    )
                                )
                                Text(
                                    text = "SIDE A • ${formatShortBadge(track.formatType, track.sampleRateHz, track.bitDepth, track.dsdRateHz)}",
                                    style = MonoStyle.copy(
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF6B3E0B)
                                    )
                                )
                            }

                            // Dual Spinning Magnetic Tape Reels Window
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0xCC0D1016),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                                modifier = Modifier
                                    .fillMaxWidth(0.84f)
                                    .height(56.dp)
                                    .align(Alignment.CenterHorizontally)
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val cy = size.height / 2f
                                    val leftX = size.width * 0.26f
                                    val rightX = size.width * 0.74f
                                    val hubR = (size.height * 0.34f)
                                    val tapeRLeft = hubR * 1.62f
                                    val tapeRRight = hubR * 1.40f

                                    // Connecting brown/charcoal magnetic tape ribbon peek
                                    drawRoundRect(
                                        color = Color(0xFF2D1E14),
                                        topLeft = Offset(leftX, cy - hubR * 0.92f),
                                        size = Size(rightX - leftX, hubR * 1.84f),
                                        cornerRadius = CornerRadius(6f, 6f)
                                    )

                                    listOf(
                                        Triple(leftX, tapeRLeft, 1f),
                                        Triple(rightX, tapeRRight, 1f)
                                    ).forEach { (cx, tapeR, dir) ->
                                        // Wound magnetic oxide tape roll
                                        drawCircle(
                                            color = Color(0xFF332319),
                                            radius = tapeR,
                                            center = Offset(cx, cy)
                                        )
                                        drawCircle(
                                            color = Color(0xFF4A3323),
                                            radius = tapeR * 0.88f,
                                            center = Offset(cx, cy),
                                            style = Stroke(width = 1.4.dp.toPx())
                                        )
                                        // Rotating 6-spoke vintage reel hub
                                        rotate(degrees = reelAngle * dir, pivot = Offset(cx, cy)) {
                                            drawCircle(
                                                color = Color(0xFF14181F),
                                                radius = hubR,
                                                center = Offset(cx, cy)
                                            )
                                            drawCircle(
                                                color = RtfCream,
                                                radius = hubR,
                                                center = Offset(cx, cy),
                                                style = Stroke(width = 2.4.dp.toPx())
                                            )
                                            for (k in 0 until 6) {
                                                rotate(degrees = k * 60f, pivot = Offset(cx, cy)) {
                                                    drawLine(
                                                        color = RtfCream,
                                                        start = Offset(cx, cy - hubR + 1.dp.toPx()),
                                                        end = Offset(cx, cy - hubR * 0.48f),
                                                        strokeWidth = 2.2.dp.toPx(),
                                                        cap = StrokeCap.Round
                                                    )
                                                }
                                            }
                                            drawCircle(
                                                color = RtfAmber,
                                                radius = hubR * 0.28f,
                                                center = Offset(cx, cy)
                                            )
                                        }
                                    }
                                }
                            }

                            // Crisp track title printed on lower edge of cassette sticker
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = FontFamily.Serif,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp,
                                    color = RtfCream
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(9.dp))

                // Bottom Molded Magnetic-Head Bridge & Capstan Pin Holes
                Surface(
                    shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
                    color = Color(0xFF0E1117),
                    border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier
                        .fillMaxWidth(0.76f)
                        .height(22.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cy = size.height * 0.56f
                        val pts = listOf(0.14f, 0.34f, 0.66f, 0.86f)
                        pts.forEachIndexed { i, frac ->
                            val r = if (i == 1 || i == 2) 3.6.dp.toPx() else 2.8.dp.toPx()
                            drawCircle(Color(0xFF040507), r, Offset(size.width * frac, cy))
                            drawCircle(Color(0x55C5CDD8), r, Offset(size.width * frac, cy), style = Stroke(width = 1f))
                        }
                        if (isPlaying) {
                            drawLine(
                                color = routeAccent.copy(alpha = 0.85f),
                                start = Offset(size.width * 0.42f, cy),
                                end = Offset(size.width * 0.58f, cy),
                                strokeWidth = 2.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Open Reel-to-Reel Studio Tape Deck (`REEL`):
 * Twin spinning brushed-aluminum 10.5" NAB flanges, magnetic oxide ribbon path over 3 tension rollers,
 * and chrome record/repro play head bridge over subtle album artwork glow.
 */
@Composable
private fun ReelToReelCard(
    track: TrackEntity,
    reelAngle: Float,
    isPlaying: Boolean,
    routeAccent: Color,
    cardWidth: Dp,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color(0xFF141820).copy(alpha = 0.72f),
        border = BorderStroke(
            1.35.dp,
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.64f),
                    RtfAmber.copy(alpha = 0.56f),
                    Color.White.copy(alpha = 0.14f),
                    RtfBrushed.copy(alpha = 0.36f)
                )
            )
        ),
        shadowElevation = if (isPlaying) 28.dp else 14.dp,
        modifier = modifier
            .width(cardWidth)
            .aspectRatio(1.42f)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Subtle blurred artwork tint inside deck chassis
            AlbumArtwork(
                artworkPath = track.artworkPath,
                title = track.title,
                cornerRadius = 24.dp,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = 0.24f }
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xB81E242E),
                                Color(0xCC11141B),
                                Color(0xE80A0D12)
                            )
                        )
                    )
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val reelY = h * 0.42f
                val leftX = w * 0.28f
                val rightX = w * 0.72f
                val outerR = minOf(w * 0.245f, h * 0.34f)
                val tapeRLeft = outerR * 0.78f
                val tapeRRight = outerR * 0.64f

                // Magnetic oxide tape path running down over 3 chrome tension rollers & center head block
                val guideLX = w * 0.16f
                val guideRX = w * 0.84f
                val guideY = h * 0.78f
                val headCenterY = h * 0.82f
                val tapeColor = Color(0xFF6B4226)
                drawLine(tapeColor, Offset(leftX - outerR * 0.68f, reelY + outerR * 0.22f), Offset(guideLX, guideY), strokeWidth = 3.2.dp.toPx())
                drawLine(tapeColor, Offset(guideLX, guideY), Offset(w * 0.36f, headCenterY), strokeWidth = 3.2.dp.toPx())
                drawLine(tapeColor, Offset(w * 0.36f, headCenterY), Offset(w * 0.64f, headCenterY), strokeWidth = 3.2.dp.toPx())
                drawLine(tapeColor, Offset(w * 0.64f, headCenterY), Offset(guideRX, guideY), strokeWidth = 3.2.dp.toPx())
                drawLine(tapeColor, Offset(guideRX, guideY), Offset(rightX + outerR * 0.56f, reelY + outerR * 0.22f), strokeWidth = 3.2.dp.toPx())

                // Draw twin 10.5" brushed aluminum NAB reels
                listOf(Pair(leftX, tapeRLeft), Pair(rightX, tapeRRight)).forEach { (cx, tapeR) ->
                    // Wound magnetic oxide tape roll behind flange cutouts
                    drawCircle(Color(0xFF2E1E14), radius = tapeR, center = Offset(cx, reelY))
                    drawCircle(Color(0xFF473020), radius = tapeR * 0.86f, center = Offset(cx, reelY), style = Stroke(width = 1.4.dp.toPx()))

                    rotate(degrees = reelAngle, pivot = Offset(cx, reelY)) {
                        // Brushed aluminum rim flange
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(Color(0xFFD6DCE5), Color(0xFF8C94A0), Color(0xFF4F5661)),
                                center = Offset(cx, reelY),
                                radius = outerR
                            ),
                            radius = outerR,
                            center = Offset(cx, reelY),
                            style = Stroke(width = outerR * 0.16f)
                        )
                        // 3 classic studio flange spokes
                        for (k in 0 until 3) {
                            rotate(degrees = k * 120f, pivot = Offset(cx, reelY)) {
                                drawLine(
                                    color = Color(0xFFCFD6E0),
                                    start = Offset(cx, reelY - outerR * 0.24f),
                                    end = Offset(cx, reelY - outerR * 0.90f),
                                    strokeWidth = outerR * 0.22f,
                                    cap = StrokeCap.Butt
                                )
                                drawCircle(
                                    color = Color(0xFF141820),
                                    radius = outerR * 0.085f,
                                    center = Offset(cx, reelY - outerR * 0.62f)
                                )
                            }
                        }
                        // Center chrome NAB locking hub
                        drawCircle(Color(0xFFE7ECF2), radius = outerR * 0.28f, center = Offset(cx, reelY))
                        drawCircle(RtfAmber, radius = outerR * 0.15f, center = Offset(cx, reelY))
                        drawCircle(Color(0xFF11141B), radius = outerR * 0.07f, center = Offset(cx, reelY))
                    }
                }

                // Tension rollers + center chrome magnetic head block
                listOf(Offset(guideLX, guideY), Offset(guideRX, guideY)).forEach { pt ->
                    drawCircle(Color(0xFFCFD6E0), radius = 6.5.dp.toPx(), center = pt)
                    drawCircle(Color(0xFF181D24), radius = 2.6.dp.toPx(), center = pt)
                }
                drawRoundRect(
                    color = Color(0xFF232933),
                    topLeft = Offset(w * 0.36f, headCenterY - 8.dp.toPx()),
                    size = Size(w * 0.28f, 18.dp.toPx()),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
                drawRoundRect(
                    color = if (isPlaying) routeAccent.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.22f),
                    topLeft = Offset(w * 0.44f, headCenterY - 2.dp.toPx()),
                    size = Size(w * 0.12f, 4.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
            }

            // Tiny studio plate label
            Text(
                text = "STUDIO REEL • 15 IPS • ${formatShortBadge(track.formatType, track.sampleRateHz, track.bitDepth, track.dsdRateHz)}",
                style = MonoStyle.copy(
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = RtfAmber.copy(alpha = 0.90f),
                    letterSpacing = 0.8.sp
                ),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp)
            )
        }
    }
}

/**
 * Floating Liquid Glass Poster Card (`GLASS`):
 * Crisp high-res album artwork framed in multi-stop optical crystal refraction rim
 * with convex diagonal sheen and embossed format pill.
 */
@Composable
private fun LiquidGlassPosterCard(
    track: TrackEntity,
    isPlaying: Boolean,
    routeAccent: Color,
    cardSize: Dp,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(30.dp),
        color = Color.White.copy(alpha = 0.08f),
        border = BorderStroke(
            1.6.dp,
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.86f),
                    routeAccent.copy(alpha = 0.62f),
                    Color.White.copy(alpha = 0.18f),
                    RtfAmber.copy(alpha = 0.48f)
                )
            )
        ),
        shadowElevation = if (isPlaying) 30.dp else 12.dp,
        modifier = modifier.size(cardSize)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AlbumArtwork(
                artworkPath = track.artworkPath,
                title = track.title,
                cornerRadius = 28.dp,
                modifier = Modifier.fillMaxSize()
            )
            // Subtle optical glass diagonal specular sheen
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.22f),
                                Color.White.copy(alpha = 0.04f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.18f)
                            )
                        )
                    )
            )
            // Top-left frosted format badge floating over glass poster
            Surface(
                color = Color(0x8810141C),
                shape = RoundedCornerShape(50),
                border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.46f)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
            ) {
                Text(
                    text = formatShortBadge(track.formatType, track.sampleRateHz, track.bitDepth, track.dsdRateHz),
                    style = MonoStyle.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold, color = RtfCream),
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }
    }
}

/**
 * Dual Analog Backlit VU Meter Deck (`VU`):
 * Two warm-amber glowing vintage glass meters with spring-damped needles driven live
 * by RMS L/R levels, red overload arcs, peak LED indicators, and centered album badge.
 */
@Composable
private fun AnalogVuMeterCard(
    track: TrackEntity,
    meters: MeterLevels,
    isPlaying: Boolean,
    routeAccent: Color,
    cardWidth: Dp,
    modifier: Modifier = Modifier
) {
    val normL = if (isPlaying) ((meters.rmsLeftDb + 42f) / 42f).coerceIn(0f, 1f) else 0f
    val normR = if (isPlaying) ((meters.rmsRightDb + 42f) / 42f).coerceIn(0f, 1f) else 0f
    val needleL by animateFloatAsState(
        targetValue = normL,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 260f),
        label = "vuNeedleL"
    )
    val needleR by animateFloatAsState(
        targetValue = normR,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 260f),
        label = "vuNeedleR"
    )

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color(0xFF141820).copy(alpha = 0.66f),
        border = BorderStroke(
            1.35.dp,
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.62f),
                    RtfAmber.copy(alpha = 0.58f),
                    Color.White.copy(alpha = 0.14f),
                    routeAccent.copy(alpha = 0.34f)
                )
            )
        ),
        shadowElevation = if (isPlaying) 28.dp else 14.dp,
        modifier = modifier
            .width(cardWidth)
            .aspectRatio(1.48f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SingleVuDial(
                    label = "VU  L",
                    level = needleL,
                    peakHot = isPlaying && meters.peakLeftDb > -2.5f,
                    modifier = Modifier.weight(1f).fillMaxSize()
                )
                SingleVuDial(
                    label = "VU  R",
                    level = needleR,
                    peakHot = isPlaying && meters.peakRightDb > -2.5f,
                    modifier = Modifier.weight(1f).fillMaxSize()
                )
            }

            Spacer(Modifier.height(10.dp))

            // Compact brushed strip holding miniature poster art + track label
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0x660B0E14),
                border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.16f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AlbumArtwork(
                        artworkPath = track.artworkPath,
                        title = track.title,
                        cornerRadius = 8.dp,
                        modifier = Modifier.size(30.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            track.title,
                            style = MaterialTheme.typography.labelMedium.copy(color = RtfCream, fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            String.format("L %.1f dB  •  R %.1f dB", meters.rmsLeftDb, meters.rmsRightDb),
                            style = MonoStyle.copy(fontSize = 8.5.sp, color = RtfAmber.copy(alpha = 0.85f)),
                            maxLines = 1
                        )
                    }
                    SpecBadge(
                        text = if (meters.clipEventsCount == 0) "CLEAN" else "CLIP",
                        accent = if (meters.clipEventsCount == 0) AuraColors.Emerald else AuraColors.Rose,
                        background = if (meters.clipEventsCount == 0) AuraColors.EmeraldDim else AuraColors.RoseDim
                    )
                }
            }
        }
    }
}

@Composable
private fun SingleVuDial(
    label: String,
    level: Float,
    peakHot: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF1F160A),
        border = BorderStroke(1.1.dp, RtfAmber.copy(alpha = 0.50f)),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFF6D48A).copy(alpha = 0.34f),
                            Color(0xFF5A3B14).copy(alpha = 0.58f),
                            Color(0xFF181108)
                        )
                    )
                )
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                val cx = size.width * 0.5f
                val pivotY = size.height * 0.98f
                val r = minOf(size.width * 0.52f, size.height * 0.84f)

                // Main cream scale arc (-52° to +52° around vertical)
                drawArc(
                    color = Color(0xFFF6EFE2).copy(alpha = 0.72f),
                    startAngle = 224f,
                    sweepAngle = 68f,
                    useCenter = false,
                    topLeft = Offset(cx - r, pivotY - r),
                    size = Size(r * 2f, r * 2f),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
                // Red overload arc (+0..+3 dB zone)
                drawArc(
                    color = AuraColors.Rose,
                    startAngle = 292f,
                    sweepAngle = 24f,
                    useCenter = false,
                    topLeft = Offset(cx - r, pivotY - r),
                    size = Size(r * 2f, r * 2f),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
                // Tick marks
                for (i in 0..8) {
                    val deg = 224f + i * (92f / 8f)
                    val rad = Math.toRadians(deg.toDouble())
                    val cosA = kotlin.math.cos(rad).toFloat()
                    val sinA = kotlin.math.sin(rad).toFloat()
                    val innerR = r * (if (i % 2 == 0) 0.80f else 0.88f)
                    drawLine(
                        color = if (i >= 6) AuraColors.Rose else RtfCream,
                        start = Offset(cx + cosA * innerR, pivotY + sinA * innerR),
                        end = Offset(cx + cosA * r, pivotY + sinA * r),
                        strokeWidth = (if (i % 2 == 0) 1.6f else 1.0f).dp.toPx()
                    )
                }
                // Live spring-damped needle
                val needleDeg = 224f + level.coerceIn(0f, 1f) * 92f
                val radN = Math.toRadians(needleDeg.toDouble())
                val tipX = cx + kotlin.math.cos(radN).toFloat() * (r * 0.96f)
                val tipY = pivotY + kotlin.math.sin(radN).toFloat() * (r * 0.96f)
                drawLine(
                    color = if (level > 0.82f) AuraColors.Rose else Color(0xFFFFFAF0),
                    start = Offset(cx, pivotY),
                    end = Offset(tipX, tipY),
                    strokeWidth = 2.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCircle(Color(0xFF1A140D), radius = 6.dp.toPx(), center = Offset(cx, pivotY))
            }
            Text(
                text = label,
                style = MonoStyle.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = RtfAmber),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp)
            )
            // Peak red LED glow dot
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (peakHot) AuraColors.Rose else Color(0xFF3A1A1E))
            )
        }
    }
}

@Composable
private fun RtfBottomAction(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .liquidTouch(pressedScale = 0.88f, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint.copy(alpha = 0.92f),
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 9.5.sp,
            color = Color.White.copy(alpha = 0.64f),
            maxLines = 1
        )
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .liquidTouch(pressedScale = 0.97f, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(21.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                color = tint
            )
        )
    }
}
