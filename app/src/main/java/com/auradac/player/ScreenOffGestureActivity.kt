package com.auradac.player

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auradac.player.audio.PlayableTrack
import com.auradac.player.audio.PlaybackService
import com.auradac.player.ui.theme.AuraColors
import com.auradac.player.ui.theme.MonoStyle
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Pure #000000 True-Black OLED Gesture Screen engineered for universal reliability across
 * Samsung Galaxy S24 / S24 Ultra / S25 / S25 Ultra (One UI 6.1 / 7, Android 14–16),
 * Pixel, OnePlus, Xiaomi, and all Android 8–16 devices:
 * - Single unified dp-scaled awaitEachGesture state machine (no pixel-scale bugs on QHD+ panels!)
 * - System edge-gesture exclusion protecting horizontal Next/Prev swipes from One UI Back swipe
 * - Proper display cutout, lock-screen flags, 120 Hz LTPO digitizer keep-alive & safe OLED dim
 * - Linear-motor predefined haptics with fallback
 */
class ScreenOffGestureActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyDarkLockWindowFlags()
        requestHighRefreshRate()
        hideSystemBars()

        val app = application as AuraDacApplication

        setContent {
            val isPlaying by app.audioEngine.isPlaying.collectAsState()
            val signalPath by app.audioEngine.signalPath.collectAsState()
            var volumePct by remember {
                mutableIntStateOf((app.usbDacManager.getSystemVolumeFraction() * 100f).toInt().coerceIn(0, 100))
            }

            BackHandler {
                pulseHaptic(HapticKind.EXIT)
                finish()
            }

            ScreenOffGestureSurface(
                isPlaying = isPlaying,
                getTrack = { app.audioEngine.currentTrack },
                volumePct = volumePct,
                routeLabel = signalPath.outputRoute.label,
                onSwipeNext = {
                    pulseHaptic(HapticKind.SWIPE)
                    sendServiceAction(PlaybackService.ACTION_NEXT)
                },
                onSwipePrev = {
                    pulseHaptic(HapticKind.SWIPE)
                    sendServiceAction(PlaybackService.ACTION_PREV)
                },
                onTogglePlayPause = {
                    pulseHaptic(HapticKind.PLAY_PAUSE)
                    sendServiceAction(PlaybackService.ACTION_PLAY_PAUSE)
                },
                onVolumeStep = { delta ->
                    stepVolumeSafely(app, delta)
                    volumePct = (app.usbDacManager.getSystemVolumeFraction() * 100f).toInt().coerceIn(0, 100)
                    pulseHaptic(HapticKind.TICK)
                },
                onExit = {
                    pulseHaptic(HapticKind.EXIT)
                    finish()
                }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        applyDarkLockWindowFlags()
        requestHighRefreshRate()
        hideSystemBars()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemBars()
        }
    }

    private fun applyDarkLockWindowFlags() {
        // Modern API 27+ lock-screen & wake control
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        // Legacy fallback flags also respected by Samsung One UI lock-screen manager
        @Suppress("DEPRECATION")
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_FULLSCREEN
        )
        runCatching {
            val lp = window.attributes
            // 0.01f keeps every #000000 OLED pixel off while preventing One UI Extra-Dim / LTPO touch stalls
            lp.screenBrightness = 0.01f
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            window.attributes = lp
        }
        window.decorView.setBackgroundColor(android.graphics.Color.BLACK)
    }

    private fun requestHighRefreshRate() {
        runCatching {
            val curDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            } ?: return
            val active = curDisplay.mode
            val best = curDisplay.supportedModes
                .filter { it.physicalWidth == active.physicalWidth && it.physicalHeight == active.physicalHeight }
                .maxByOrNull { it.refreshRate }
            if (best != null && best.refreshRate > active.refreshRate + 1f) {
                val lp = window.attributes
                lp.preferredDisplayModeId = best.modeId
                window.attributes = lp
            }
        }
    }

    private fun hideSystemBars() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.setDecorFitsSystemWindows(false)
                window.insetsController?.let { ctrl ->
                    ctrl.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                    ctrl.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                }
            } else {
                @Suppress("DEPRECATION")
                window.decorView.systemUiVisibility = (
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                        View.SYSTEM_UI_FLAG_FULLSCREEN or
                        View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                        View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                        View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                        View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    )
            }
        }
    }

    private fun stepVolumeSafely(app: AuraDacApplication, delta: Int) {
        val ok = runCatching { app.usbDacManager.stepSystemVolume(delta) }.isSuccess
        if (!ok) {
            runCatching {
                val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
                val dir = if (delta >= 0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, 0)
            }
        }
    }

    private fun sendServiceAction(action: String) {
        val app = application as AuraDacApplication
        val handledDirectly = when (action) {
            PlaybackService.ACTION_NEXT -> app.darkSwipeNextHandler?.invoke()?.let { true } ?: false
            PlaybackService.ACTION_PREV -> app.darkSwipePrevHandler?.invoke()?.let { true } ?: false
            PlaybackService.ACTION_PLAY_PAUSE -> app.darkSwipePlayPauseHandler?.invoke()?.let { true } ?: false
            else -> false
        }
        if (!handledDirectly) {
            val intent = Intent(this, PlaybackService::class.java).setAction(action)
            runCatching { startForegroundService(intent) }
                .onFailure { runCatching { startService(intent) } }
        }
    }

    private enum class HapticKind { TICK, SWIPE, PLAY_PAUSE, EXIT }

    private fun pulseHaptic(kind: HapticKind) {
        runCatching {
            val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(VIBRATOR_SERVICE) as Vibrator
            }
            if (!vib.hasVibrator()) return@runCatching
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val eff = when (kind) {
                    HapticKind.TICK -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
                    HapticKind.SWIPE -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
                    HapticKind.PLAY_PAUSE -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK)
                    HapticKind.EXIT -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK)
                }
                vib.vibrate(eff)
            } else {
                when (kind) {
                    HapticKind.TICK -> vib.vibrate(VibrationEffect.createOneShot(14L, VibrationEffect.DEFAULT_AMPLITUDE))
                    HapticKind.SWIPE -> vib.vibrate(VibrationEffect.createOneShot(28L, VibrationEffect.DEFAULT_AMPLITUDE))
                    HapticKind.PLAY_PAUSE -> vib.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 22, 48, 28), -1))
                    HapticKind.EXIT -> vib.vibrate(VibrationEffect.createOneShot(45L, VibrationEffect.DEFAULT_AMPLITUDE))
                }
            }
        }
    }
}

@Composable
private fun ScreenOffGestureSurface(
    isPlaying: Boolean,
    getTrack: () -> PlayableTrack?,
    volumePct: Int,
    routeLabel: String,
    onSwipeNext: () -> Unit,
    onSwipePrev: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onVolumeStep: (Int) -> Unit,
    onExit: () -> Unit
) {
    val view = LocalView.current
    val density = LocalDensity.current

    // Density-independent thresholds — IDENTICAL feel across FHD+, QHD+ (S24 Ultra / S25 Ultra), and tablets!
    val swipeDistPx = with(density) { 42.dp.toPx() }
    val flickDistPx = with(density) { 24.dp.toPx() }
    val volStepPx = with(density) { 28.dp.toPx() }
    val tapSlopPx = with(density) { 22.dp.toPx() }
    val topIgnorePx = with(density) { 18.dp.toPx() }

    var hintText by remember {
        mutableStateOf("Dark Swipe Ready\n← Next  •  Prev →  •  ↑↓ Volume\n2× Tap Play/Pause  •  Long-Press Exit")
    }
    var hintIcon by remember { mutableStateOf("INIT") }
    var hintVisible by remember { mutableStateOf(true) }
    var hintNonce by remember { mutableLongStateOf(0L) }
    var lastTapUpMs by remember { mutableLongStateOf(0L) }

    val trackSnap = remember(hintNonce, isPlaying) { getTrack() }
    val trackTitle = trackSnap?.title ?: "GramoFi Hi-Res"
    val trackArtist = trackSnap?.artist ?: ""
    val clockStr = remember(hintNonce) {
        java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
    }

    val latestIsPlaying by rememberUpdatedState(isPlaying)
    val latestVolumePct by rememberUpdatedState(volumePct)
    val latestOnNext by rememberUpdatedState(onSwipeNext)
    val latestOnPrev by rememberUpdatedState(onSwipePrev)
    val latestOnToggle by rememberUpdatedState(onTogglePlayPause)
    val latestOnVol by rememberUpdatedState(onVolumeStep)
    val latestOnExit by rememberUpdatedState(onExit)

    // Auto-fade to pure #000000 OLED black so screen looks genuinely off
    LaunchedEffect(hintNonce) {
        hintVisible = true
        delay(if (hintIcon == "INIT" || hintIcon == "INFO") 2600L else 1200L)
        hintVisible = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(swipeDistPx, volStepPx) {
                // Single unified gesture recognizer — zero conflict on Samsung S24/S25 240/480 Hz digitizers!
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // Avoid fighting top status-bar pull-down gesture
                    if (down.position.y < topIgnorePx) return@awaitEachGesture

                    val downTimeMs = System.currentTimeMillis()
                    var lastX = down.position.x
                    var lastY = down.position.y
                    var totalDx = 0f
                    var totalDy = 0f
                    var volAccumDy = 0f
                    var didVolAdjust = false
                    var didLongPress = false

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull() ?: break
                        if (!change.pressed) {
                            // Finger lifted
                            val elapsedMs = (System.currentTimeMillis() - downTimeMs).coerceAtLeast(1L)
                            val dist = hypot(totalDx, totalDy)
                            change.consume()

                            when {
                                didLongPress || didVolAdjust -> {
                                    // Already handled
                                }
                                abs(totalDx) > abs(totalDy) * 1.15f &&
                                    (abs(totalDx) >= swipeDistPx || (abs(totalDx) >= flickDistPx && elapsedMs < 260L)) -> {
                                    if (totalDx < 0f) {
                                        latestOnNext()
                                        hintIcon = "NEXT"
                                        hintText = "Next Track"
                                    } else {
                                        latestOnPrev()
                                        hintIcon = "PREV"
                                        hintText = "Previous Track"
                                    }
                                    hintNonce++
                                }
                                dist <= tapSlopPx -> {
                                    val now = System.currentTimeMillis()
                                    if (elapsedMs >= 620L) {
                                        runCatching { view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) }
                                        latestOnExit()
                                    } else if (now - lastTapUpMs in 50L..340L) {
                                        lastTapUpMs = 0L
                                        val wasPlaying = latestIsPlaying
                                        runCatching { view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) }
                                        latestOnToggle()
                                        hintIcon = if (wasPlaying) "PAUSE" else "PLAY"
                                        hintText = if (wasPlaying) "Paused" else "Playing"
                                        hintNonce++
                                    } else {
                                        lastTapUpMs = now
                                        hintIcon = "INFO"
                                        hintText = "← Next  •  Prev →  •  ↑↓ Vol (${latestVolumePct}%)\n2× Tap Play/Pause  •  Long-Press Exit"
                                        hintNonce++
                                    }
                                }
                            }
                            break
                        }

                        val dx = change.position.x - lastX
                        val dy = change.position.y - lastY
                        lastX = change.position.x
                        lastY = change.position.y
                        totalDx += dx
                        totalDy += dy
                        change.consume()

                        // Long-press Exit check (held steady for >= 680 ms)
                        val heldMs = System.currentTimeMillis() - downTimeMs
                        if (!didLongPress && !didVolAdjust && heldMs >= 680L && hypot(totalDx, totalDy) <= tapSlopPx) {
                            didLongPress = true
                            runCatching { view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) }
                            latestOnExit()
                            break
                        }

                        // Continuous smooth vertical Volume drag (dp-scaled for QHD+ S24/S25 Ultra!)
                        if (!didLongPress && abs(totalDy) > abs(totalDx) * 1.3f && abs(totalDy) > volStepPx * 0.6f) {
                            volAccumDy += dy
                            if (volAccumDy <= -volStepPx) {
                                volAccumDy = 0f
                                didVolAdjust = true
                                latestOnVol(1)
                                hintIcon = "VOL+"
                                hintText = "Volume Up"
                                hintNonce++
                            } else if (volAccumDy >= volStepPx) {
                                volAccumDy = 0f
                                didVolAdjust = true
                                latestOnVol(-1)
                                hintIcon = "VOL-"
                                hintText = "Volume Down"
                                hintNonce++
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Protect full-width central 200 dp band from Samsung One UI left/right Back gesture!
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .systemGestureExclusion()
        )

        AnimatedVisibility(
            visible = hintVisible,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(32.dp)
            ) {
                Text(
                    text = clockStr,
                    style = MonoStyle.copy(
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Light,
                        color = Color.White.copy(alpha = 0.34f)
                    )
                )
                Spacer(Modifier.height(10.dp))
                when (hintIcon) {
                    "NEXT" -> Icon(Icons.Rounded.SkipNext, null, tint = AuraColors.Gold.copy(alpha = 0.72f), modifier = Modifier.size(54.dp))
                    "PREV" -> Icon(Icons.Rounded.SkipPrevious, null, tint = AuraColors.Cyan.copy(alpha = 0.72f), modifier = Modifier.size(54.dp))
                    "PLAY" -> Icon(Icons.Rounded.PlayArrow, null, tint = AuraColors.Gold.copy(alpha = 0.72f), modifier = Modifier.size(54.dp))
                    "PAUSE" -> Icon(Icons.Rounded.Pause, null, tint = AuraColors.TextSecondary.copy(alpha = 0.62f), modifier = Modifier.size(54.dp))
                }
                Spacer(Modifier.height(8.dp))
                if (hintIcon == "VOL+" || hintIcon == "VOL-") {
                    Text(
                        text = "$volumePct%",
                        style = MonoStyle.copy(fontSize = 26.sp, fontWeight = FontWeight.Bold, color = AuraColors.Gold.copy(alpha = 0.62f))
                    )
                    Spacer(Modifier.height(4.dp))
                }
                Text(
                    text = hintText,
                    style = MonoStyle.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.36f)
                    ),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = trackTitle,
                    style = MonoStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.28f)),
                    maxLines = 1,
                    textAlign = TextAlign.Center
                )
                if (trackArtist.isNotBlank()) {
                    Text(
                        text = trackArtist,
                        style = MonoStyle.copy(fontSize = 10.sp, color = Color.White.copy(alpha = 0.20f)),
                        maxLines = 1,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "${routeLabel.uppercase()}  •  BYRAGHU SOUND",
                    style = MonoStyle.copy(fontSize = 9.5.sp, color = AuraColors.Emerald.copy(alpha = 0.34f))
                )
                Spacer(Modifier.height(18.dp))
                // Subtle Exit pill shown only during brief wake flash (in addition to Long-Press & Back)
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xFF141824).copy(alpha = 0.55f),
                    border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.22f)),
                    modifier = Modifier.clickable { onExit() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Close, null, tint = Color.White.copy(alpha = 0.48f), modifier = Modifier.size(14.dp))
                        Text("Exit Dark Mode", fontSize = 10.5.sp, color = Color.White.copy(alpha = 0.48f))
                    }
                }
            }
        }
    }
}
