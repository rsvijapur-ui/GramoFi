package com.auradac.player.ui.screens

import android.content.Context
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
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

enum class DeckStyle(
    val shortLabel: String,
    val fullLabel: String,
    val hintName: String
) {
    // Classic Glass & Retro (5)
    TAPE("TAPE", "Retro Cassette Tape", "Tape"),
    DISC("DISC", "Vinyl / CD Disc", "Disc"),
    GLASS("GLASS", "Liquid Glass Poster", "Poster"),
    PRISM("PRISM", "Prism Liquid Glass", "Prism"),
    ORB("ORB", "Liquid Glass Orb", "Orb"),

    // New Glass & Retro Flagships (6)
    HIFI("HI-FI", "Glass Hi-Fi Deck", "Hi-Fi"),
    TURNTABLE("ACRYL", "Clear Acrylic Platter", "Platter"),
    JEWEL("JEWEL", "Glass Jewel CD Case", "Jewel"),
    TUBE("TUBE", "Amber Glass Tube Amp", "Tube"),
    POLAROID("FRAME", "Retro Frosted Frame", "Frame"),
    WALKMAN("DOOR", "Liquid Walkman Door", "Door");

    fun next(): DeckStyle = entries[(ordinal + 1) % entries.size]
    fun prev(): DeckStyle = entries[(ordinal - 1 + entries.size) % entries.size]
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
        val initial = when (saved) {
            "REEL" -> DeckStyle.PRISM
            "METER" -> DeckStyle.ORB
            null -> if (prefs.getBoolean("deck_cassette_mode", true)) DeckStyle.TAPE else DeckStyle.DISC
            else -> runCatching { DeckStyle.valueOf(saved) }.getOrDefault(DeckStyle.GLASS)
        }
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
    var showDeckGallery by remember { mutableStateOf(false) }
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
                                        when {
                                            signalPath.isUsbDacConnected -> {
                                                append("USB DAC")
                                                if (dspSettings.lowJitterPllEnabled) append(" • PLL")
                                            }
                                            signalPath.isBluetoothConnected && signalPath.btUpscaleActive -> {
                                                append("BT • ${signalPath.btUpscaleBadge}")
                                            }
                                            signalPath.isBluetoothConnected -> append("BLUETOOTH")
                                            signalPath.btUpscaleActive -> append(signalPath.btUpscaleBadge)
                                            else -> append(signalPath.outputRoute.label.uppercase())
                                        }
                                    },
                                    style = MonoStyle.copy(
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (signalPath.btUpscaleActive && !signalPath.isUsbDacConnected) AuraColors.Cyan else routeAccent
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        // Effortless 3-tap Crystal Liquid Glass Deck Switcher: ‹ Prev | STYLE ▾ Gallery | › Next
                        Surface(
                            color = Color(0xFF101622).copy(alpha = 0.24f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(
                                1.25.dp,
                                Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(alpha = 0.92f),
                                        Color(0xFF4CE8FF).copy(alpha = 0.42f),
                                        Color.White.copy(alpha = 0.20f),
                                        Color(0xFF9BEAFF).copy(alpha = 0.68f)
                                    )
                                )
                            ),
                            shadowElevation = 12.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .liquidTouch(pressedScale = 0.84f) { setDeckStyle(deckStyle.prev()) }
                                        .padding(horizontal = 7.dp, vertical = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "‹",
                                        style = MonoStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = RtfAmber)
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .liquidTouch(pressedScale = 0.91f) { showDeckGallery = true }
                                        .padding(horizontal = 5.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "${deckStyle.shortLabel} ▾",
                                        style = MonoStyle.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold, color = RtfCream),
                                        maxLines = 1
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .liquidTouch(pressedScale = 0.84f) { setDeckStyle(deckStyle.next()) }
                                        .padding(horizontal = 7.dp, vertical = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "›",
                                        style = MonoStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = RtfAmber)
                                    )
                                }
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

                // ═══ DECK EJECT-TO-SIDE & DROP-FROM-TOP SWAP TRANSITION (SILKY 120 Hz!) ═══
                AnimatedContent(
                    targetState = Pair(track, deckStyle),
                    transitionSpec = {
                        val enter = slideInVertically(
                            animationSpec = spring(
                                dampingRatio = 0.72f,
                                stiffness = 310f
                            )
                        ) { fullH -> -(fullH * 1.08f).toInt() } +
                            scaleIn(
                                initialScale = 0.92f,
                                animationSpec = spring(dampingRatio = 0.74f, stiffness = 330f)
                            ) +
                            fadeIn(tween(200))

                        val exit = slideOutHorizontally(
                            animationSpec = spring(dampingRatio = 0.88f, stiffness = 340f)
                        ) { fullW -> if (swipeDir >= 0) -(fullW * 1.10f).toInt() else (fullW * 1.10f).toInt() } +
                            scaleOut(
                                targetScale = 0.88f,
                                animationSpec = tween(220)
                            ) +
                            fadeOut(tween(190))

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
                        DeckStyle.PRISM -> Box(
                            modifier = Modifier.fillMaxWidth().height(bezelSize),
                            contentAlignment = Alignment.Center
                        ) {
                            PrismLiquidGlassCard(
                                track = shownTrack,
                                meters = meters,
                                isPlaying = isPlaying,
                                routeAccent = routeAccent,
                                cardWidth = cassetteWidth,
                                cardHeight = (bezelSize - 8.dp).coerceAtMost(280.dp),
                                modifier = cardDragMod
                            )
                        }
                        DeckStyle.ORB -> Box(
                            modifier = Modifier.fillMaxWidth().height(bezelSize),
                            contentAlignment = Alignment.Center
                        ) {
                            LiquidGlassOrbCard(
                                track = shownTrack,
                                meters = meters,
                                isPlaying = isPlaying,
                                routeAccent = routeAccent,
                                orbSize = (bezelSize - 4.dp).coerceAtMost(296.dp),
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
                            if (size.minDimension <= 4f) return@Canvas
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
                    else -> Box(
                        modifier = Modifier.fillMaxWidth().height(bezelSize),
                        contentAlignment = Alignment.Center
                    ) {
                        ExtraDeckVisualizerCard(
                            style = shownStyle,
                            track = shownTrack,
                            meters = meters,
                            signalPath = signalPath,
                            isPlaying = isPlaying,
                            spinAngle = effectiveSpinAngle,
                            routeAccent = routeAccent,
                            boxSize = (bezelSize - 6.dp).coerceAtMost(294.dp),
                            cardWidth = cassetteWidth,
                            modifier = cardDragMod
                        )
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
                color = Color(0xFF0E1624).copy(alpha = 0.28f),
                border = BorderStroke(
                    1.6.dp,
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.98f),
                            Color(0xFF4CE8FF).copy(alpha = 0.62f),
                            Color.White.copy(alpha = 0.22f),
                            Color(0xFFB5ECFF).copy(alpha = 0.85f)
                        )
                    )
                ),
                shadowElevation = 24.dp,
                modifier = Modifier
                    .size(74.dp)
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
                    modifier = Modifier.fillMaxSize()
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        if (size.minDimension <= 8f) return@Canvas
                        val d = size.minDimension
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.22f),
                                    Color(0xFF4CE8FF).copy(alpha = 0.14f),
                                    Color(0xFF4CE8FF).copy(alpha = 0.34f)
                                )
                            ),
                            radius = d / 2f
                        )
                        drawCircle(
                            brush = Brush.linearGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.92f),
                                    Color(0xFF4CE8FF).copy(alpha = 0.72f),
                                    Color(0xFF0A3A48).copy(alpha = 0.36f),
                                    Color(0xFF4CE8FF).copy(alpha = 0.78f),
                                    Color.White.copy(alpha = 0.82f)
                                )
                            ),
                            radius = (d / 2f) - 2.6.dp.toPx(),
                            style = Stroke(width = 2.4.dp.toPx())
                        )
                        drawArc(
                            color = Color.White.copy(alpha = 0.78f),
                            startAngle = 212f,
                            sweepAngle = 116f,
                            useCenter = false,
                            topLeft = Offset(d * 0.12f, d * 0.07f),
                            size = Size(d * 0.76f, d * 0.44f),
                            style = Stroke(width = 2.0.dp.toPx())
                        )
                    }
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = if (isPlaying) RtfAmber else Color.White,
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
                    "DECK VISUALIZER STYLE (28 LIVE STYLES)",
                    style = MonoStyle.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = RtfAmber, letterSpacing = 1.sp),
                    modifier = Modifier.padding(top = 4.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = RtfAmber.copy(alpha = 0.20f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.1.dp, RtfAmber.copy(alpha = 0.72f)),
                        modifier = Modifier
                            .weight(1f)
                            .liquidTouch(pressedScale = 0.94f) {
                                showMoreSheet = false
                                showDeckGallery = true
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = deckStyle.fullLabel,
                                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = RtfCream),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Tap to browse 11 Glass & Retro decks",
                                    style = MonoStyle.copy(fontSize = 9.sp, color = RtfAmber)
                                )
                            }
                            Text(
                                text = "ALL 11 ›",
                                style = MonoStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = RtfAmber)
                            )
                        }
                    }
                    Surface(
                        color = AuraColors.Cyan.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, AuraColors.Cyan.copy(alpha = 0.65f)),
                        modifier = Modifier.liquidTouch(pressedScale = 0.90f) {
                            val others = DeckStyle.entries.filter { it != deckStyle }
                            setDeckStyle(others.random())
                        }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 13.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "SHUFFLE",
                                style = MonoStyle.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = AuraColors.Cyan)
                            )
                        }
                    }
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                SheetActionRow(
                    icon = Icons.Rounded.Bedtime,
                    label = if (sleepTimerMinutes != null) "Sleep Timer ($sleepTimerMinutes min • Fade)" else "Sleep Timer (Fade-Out)",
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

    if (showDeckGallery) {
        DeckVisualizerGallerySheet(
            currentStyle = deckStyle,
            onSelectStyle = { style ->
                setDeckStyle(style)
            },
            onDismiss = { showDeckGallery = false }
        )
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
 * Prism Liquid Glass Deck (`PRISM`):
 * Multi-layered optical crystal frame with live RMS-reactive prismatic halo,
 * slow 120 Hz sweeping specular liquid-glass sheen, and floating frosted telemetry pills.
 */
@Composable
private fun PrismLiquidGlassCard(
    track: TrackEntity,
    meters: MeterLevels,
    isPlaying: Boolean,
    routeAccent: Color,
    cardWidth: Dp,
    cardHeight: Dp,
    modifier: Modifier = Modifier
) {
    val energyRaw = if (isPlaying) (((meters.rmsLeftDb + meters.rmsRightDb) * 0.5f + 42f) / 42f).coerceIn(0f, 1f) else 0f
    val energy by animateFloatAsState(
        targetValue = energyRaw,
        animationSpec = spring(dampingRatio = 0.54f, stiffness = 240f),
        label = "prismEnergy"
    )
    val inf = androidx.compose.animation.core.rememberInfiniteTransition(label = "prismSheen")
    val sheenPos by inf.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = tween(durationMillis = if (isPlaying) 4200 else 9000, easing = androidx.compose.animation.core.LinearEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Restart
        ),
        label = "prismSheenPos"
    )

    Box(
        modifier = modifier.size(width = cardWidth, height = cardHeight),
        contentAlignment = Alignment.Center
    ) {
        // Soft live-energy prismatic halo behind the crystal glass frame
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.minDimension <= 4f) return@Canvas
            val r = size.minDimension * (0.46f + energy * 0.10f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        AuraColors.Gold.copy(alpha = 0.24f + energy * 0.24f),
                        AuraColors.Cyan.copy(alpha = 0.16f + energy * 0.16f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.34f, size.height * 0.44f),
                    radius = r
                ),
                radius = r,
                center = Offset(size.width * 0.34f, size.height * 0.44f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        routeAccent.copy(alpha = 0.20f + energy * 0.22f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.68f, size.height * 0.58f),
                    radius = r * 0.9f
                ),
                radius = r * 0.9f,
                center = Offset(size.width * 0.68f, size.height * 0.58f)
            )
        }

        // Outer sculpted Liquid Glass bezel
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = Color.White.copy(alpha = 0.08f),
            border = BorderStroke(
                width = (1.3f + energy * 0.6f).dp,
                brush = Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.88f),
                        AuraColors.Gold.copy(alpha = 0.62f + energy * 0.24f),
                        AuraColors.Cyan.copy(alpha = 0.52f),
                        routeAccent.copy(alpha = 0.58f),
                        Color.White.copy(alpha = 0.36f)
                    )
                )
            ),
            shadowElevation = if (isPlaying) 28.dp else 14.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .aspectRatio(1.06f)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.22f),
                                Color.White.copy(alpha = 0.05f),
                                Color(0xFF0A0E18).copy(alpha = 0.26f)
                            )
                        )
                    )
                    .padding(10.dp)
            ) {
                // Inner floating artwork glass pane
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xFF0F1420),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.38f)),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AlbumArtwork(
                            artworkPath = track.artworkPath,
                            title = track.title,
                            cornerRadius = 22.dp,
                            modifier = Modifier.fillMaxSize()
                        )
                        // Sweeping 120 Hz liquid-glass optical sheen highlight
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val sx = size.width * sheenPos
                            val bandW = size.width * 0.34f
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.White.copy(alpha = 0.16f + energy * 0.10f),
                                        AuraColors.Gold.copy(alpha = 0.08f),
                                        Color.Transparent
                                    ),
                                    start = Offset(sx - bandW, 0f),
                                    end = Offset(sx + bandW, size.height)
                                )
                            )
                            // Crisp upper specular rim line
                            drawLine(
                                brush = Brush.horizontalGradient(
                                    listOf(Color.Transparent, Color.White.copy(alpha = 0.72f), Color.Transparent)
                                ),
                                start = Offset(size.width * 0.10f, 1.5f),
                                end = Offset(size.width * 0.90f, 1.5f),
                                strokeWidth = 2f
                            )
                        }
                        // Floating top-left frosted format pill
                        Surface(
                            color = Color(0xB80E131E),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.44f)),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = formatShortBadge(track.formatType, track.sampleRateHz, track.bitDepth, track.dsdRateHz),
                                style = MonoStyle.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = RtfCream),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                        // Floating bottom-right live optical audio status pill
                        Surface(
                            color = Color(0xB80E131E),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(0.9.dp, routeAccent.copy(alpha = 0.56f)),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (meters.clipEventsCount == 0) AuraColors.Emerald else AuraColors.Rose)
                                )
                                Text(
                                    text = String.format("DR %.0f", meters.crestFactorDb),
                                    style = MonoStyle.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = RtfCream)
                                )
                            }
                        }
                    }
                }
            }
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
                color = Color(0xB80E131E),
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
 * Liquid Glass Orb Deck (`ORB`):
 * Spherical crystal bubble framing circular album art with thick chromatic refraction rings,
 * glossy convex dome crescent highlight, and live RMS-reactive liquid energy ring.
 */
@Composable
private fun LiquidGlassOrbCard(
    track: TrackEntity,
    meters: MeterLevels,
    isPlaying: Boolean,
    routeAccent: Color,
    orbSize: Dp,
    modifier: Modifier = Modifier
) {
    val rmsAvg = if (isPlaying) (((meters.rmsLeftDb + meters.rmsRightDb) * 0.5f + 42f) / 42f).coerceIn(0f, 1f) else 0f
    val pulse by animateFloatAsState(
        targetValue = rmsAvg,
        animationSpec = spring(dampingRatio = 0.48f, stiffness = 230f),
        label = "orbPulse"
    )
    val inf = androidx.compose.animation.core.rememberInfiniteTransition(label = "orbOrbit")
    val orbitAngle by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = tween(durationMillis = if (isPlaying) 9000 else 18000, easing = androidx.compose.animation.core.LinearEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Restart
        ),
        label = "orbAngle"
    )

    Box(
        modifier = modifier.size(orbSize),
        contentAlignment = Alignment.Center
    ) {
        // Outer reactive chromatic liquid-energy wave rings
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.minDimension <= 4f) return@Canvas
            val cx = size.width / 2f
            val cy = size.height / 2f
            val baseR = size.minDimension * 0.44f
            val waveR = baseR + size.minDimension * (0.025f + pulse * 0.055f)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        AuraColors.Gold.copy(alpha = 0.22f + pulse * 0.24f),
                        AuraColors.Cyan.copy(alpha = 0.14f + pulse * 0.18f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = waveR * 1.18f
                ),
                radius = waveR * 1.18f,
                center = Offset(cx, cy)
            )
            // Rotating prismatic outer caustic ring
            rotate(degrees = orbitAngle, pivot = Offset(cx, cy)) {
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.72f),
                            AuraColors.Gold.copy(alpha = 0.56f),
                            AuraColors.Cyan.copy(alpha = 0.48f),
                            routeAccent.copy(alpha = 0.42f),
                            Color.Transparent,
                            Color.White.copy(alpha = 0.72f)
                        ),
                        center = Offset(cx, cy)
                    ),
                    radius = waveR,
                    center = Offset(cx, cy),
                    style = Stroke(width = (1.6f + pulse * 2.2f).dp.toPx())
                )
            }
        }

        // Inner sculpted spherical crystal lens holding circular album art
        Surface(
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.08f),
            border = BorderStroke(
                1.7.dp,
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.90f),
                        AuraColors.Gold.copy(alpha = 0.46f),
                        Color.White.copy(alpha = 0.16f),
                        AuraColors.Cyan.copy(alpha = 0.52f)
                    )
                )
            ),
            shadowElevation = if (isPlaying) 28.dp else 12.dp,
            modifier = Modifier
                .size(orbSize * 0.80f)
                .graphicsLayer {
                    val s = 1f + pulse * 0.032f
                    scaleX = s
                    scaleY = s
                }
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AlbumArtwork(
                    artworkPath = track.artworkPath,
                    title = track.title,
                    cornerRadius = orbSize * 0.45f,
                    modifier = Modifier.fillMaxSize()
                )
                // Glossy convex glass dome overlay + crescent top light reflection
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (size.minDimension <= 4f) return@Canvas
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val r = size.minDimension / 2f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.14f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.24f)
                            ),
                            center = Offset(cx * 0.78f, cy * 0.62f),
                            radius = r * 1.15f
                        ),
                        radius = r,
                        center = Offset(cx, cy)
                    )
                    // Curved upper-left liquid dome specular crescent
                    drawArc(
                        brush = Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.68f), Color.Transparent)
                        ),
                        startAngle = 205f,
                        sweepAngle = 118f,
                        useCenter = false,
                        topLeft = Offset(size.width * 0.10f, size.height * 0.07f),
                        size = Size(size.width * 0.80f, size.height * 0.56f),
                        style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                    )
                    // Soft bottom-right caustic bounce glint
                    drawArc(
                        color = AuraColors.Cyan.copy(alpha = 0.42f + pulse * 0.26f),
                        startAngle = 28f,
                        sweepAngle = 68f,
                        useCenter = false,
                        topLeft = Offset(size.width * 0.08f, size.height * 0.08f),
                        size = Size(size.width * 0.84f, size.height * 0.84f),
                        style = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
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
