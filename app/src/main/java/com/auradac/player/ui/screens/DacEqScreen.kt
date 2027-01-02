package com.auradac.player.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auradac.player.audio.dac.DacTestToneType
import com.auradac.player.audio.dac.UsbDacInfo
import com.auradac.player.audio.dsp.AudioDspProcessor
import com.auradac.player.audio.model.BitDepthPreference
import com.auradac.player.audio.model.DacBufferProfile
import com.auradac.player.audio.model.DacPerformanceMode
import com.auradac.player.audio.model.DigitalFilterMode
import com.auradac.player.audio.model.DitherMode
import com.auradac.player.audio.model.DspSettings
import com.auradac.player.audio.model.EqFilterType
import com.auradac.player.audio.model.EqPreset
import com.auradac.player.audio.model.GainStageMode
import com.auradac.player.audio.model.MeterLevels
import com.auradac.player.audio.model.ParametricBand
import com.auradac.player.audio.model.ReplayGainMode
import com.auradac.player.audio.model.SampleRatePolicy
import com.auradac.player.audio.model.SignalPathInfo
import com.auradac.player.audio.model.formatSampleRate
import com.auradac.player.ui.components.GlassSegmentedTabs
import com.auradac.player.ui.components.SpecBadge
import com.auradac.player.ui.theme.AuraColors
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.auradac.player.R
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.ui.text.style.TextOverflow
import com.auradac.player.audio.model.ChannelRouteMode
import com.auradac.player.audio.model.PolarityMode
import com.auradac.player.audio.model.ResampleQuality
import com.auradac.player.audio.model.RoomAmbienceMode
import com.auradac.player.audio.model.SpatialAudioMode
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.ui.text.font.FontFamily
import com.auradac.player.ui.theme.GlassCard
import com.auradac.player.ui.theme.MonoStyle
import com.auradac.player.ui.theme.bouncyPress
import com.auradac.player.ui.theme.liquidTouch
import kotlin.math.ln
import kotlin.math.pow

@Composable
fun DacEqScreen(
    initialTab: Int = 0,
    initialTabNonce: Int = 0,
    dacInfo: UsbDacInfo,
    signalPath: SignalPathInfo,
    meters: MeterLevels,
    dspSettings: DspSettings,
    presets: List<EqPreset>,
    batteryUnrestricted: Boolean,
    onRequestUsbPermission: () -> Unit,
    onRefreshDac: () -> Unit,
    onForceResyncDac: () -> Unit,
    onPlayTestTone: (DacTestToneType) -> Unit,
    onApplyPlanarProfile: () -> Unit,
    onDisablePlanarProfile: () -> Unit = {},
    onToggleFullPowerDac: (Boolean) -> Unit = {},
    onSetSpatialMode: (SpatialAudioMode) -> Unit = {},
    onResetDefaults: () -> Unit,
    onRequestBatteryUnrestricted: () -> Unit,
    onResetClipCounter: () -> Unit,
    onSetBitPerfect: (Boolean) -> Unit,
    onSetDspEnabled: (Boolean) -> Unit,
    onUpdateDsp: ((DspSettings) -> DspSettings) -> Unit,
    onUpdateBand: (Int, (ParametricBand) -> ParametricBand) -> Unit,
    onApplyPreset: (EqPreset) -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    onSetReplayGain: (ReplayGainMode) -> Unit
) {
    var selectedTab by remember(initialTab, initialTabNonce) { mutableIntStateOf(initialTab) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "DAC & AUDIO",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.8.sp,
                            fontSize = 20.sp,
                            color = Color(0xFFF6EFE2)
                        )
                    )
                    SpecBadge(
                        text = "42+ PRO",
                        accent = Color(0xFFF2C977),
                        background = Color(0xFF3A2B15)
                    )
                }
                Text(
                    when {
                        dspSettings.bitPerfectMode && !dspSettings.enabled && !dspSettings.hiResUpsampleEnabled -> "Bit-Perfect Mode Active"
                        dspSettings.hiResUpsampleEnabled && signalPath.isResampled -> "Hi-Res Upsample (${formatSampleRate(signalPath.outputRateHz)}) • 64-bit DSP"
                        dspSettings.spatialMode != SpatialAudioMode.OFF -> "${dspSettings.spatialMode.label} • 64-bit DSP"
                        dspSettings.dacFullPowerEnabled -> "Full Power • 64-bit Zero-Clip DSP"
                        else -> "RTF 64-bit Anti-Distortion Pipeline"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (dspSettings.bitPerfectMode && !dspSettings.enabled && !dspSettings.hiResUpsampleEnabled) AuraColors.Emerald else Color(0xFFF2C977)
                )
            }
            com.auradac.player.ui.theme.LiquidGlassCircleButton(onClick = onRefreshDac, size = 38.dp, tint = AuraColors.Cyan) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh DAC", tint = AuraColors.Cyan, modifier = Modifier.size(19.dp))
            }
        }

        GlassSegmentedTabs(
            tabs = listOf("USB DAC & Protection", "Parametric EQ"),
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it },
            accentColor = if (selectedTab == 0) AuraColors.Emerald else AuraColors.Gold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )

        if (selectedTab == 0) {
            DacOutputTab(
                dacInfo = dacInfo,
                signalPath = signalPath,
                meters = meters,
                dspSettings = dspSettings,
                batteryUnrestricted = batteryUnrestricted,
                onRequestUsbPermission = onRequestUsbPermission,
                onForceResyncDac = onForceResyncDac,
                onPlayTestTone = onPlayTestTone,
                onApplyPlanarProfile = onApplyPlanarProfile,
                onDisablePlanarProfile = onDisablePlanarProfile,
                onToggleFullPowerDac = onToggleFullPowerDac,
                onSetSpatialMode = onSetSpatialMode,
                onResetDefaults = onResetDefaults,
                onRequestBatteryUnrestricted = onRequestBatteryUnrestricted,
                onResetClipCounter = onResetClipCounter,
                onSetBitPerfect = onSetBitPerfect,
                onUpdateDsp = onUpdateDsp,
                onSetReplayGain = onSetReplayGain
            )
        } else {
            ParametricEqTab(
                dspSettings = dspSettings,
                presets = presets,
                onSetDspEnabled = onSetDspEnabled,
                onUpdateDsp = onUpdateDsp,
                onUpdateBand = onUpdateBand,
                onApplyPreset = onApplyPreset,
                onSaveCustomPreset = onSaveCustomPreset
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DacOutputTab(
    dacInfo: UsbDacInfo,
    signalPath: SignalPathInfo,
    meters: MeterLevels,
    dspSettings: DspSettings,
    batteryUnrestricted: Boolean,
    onRequestUsbPermission: () -> Unit,
    onForceResyncDac: () -> Unit,
    onPlayTestTone: (DacTestToneType) -> Unit,
    onApplyPlanarProfile: () -> Unit,
    onDisablePlanarProfile: () -> Unit,
    onToggleFullPowerDac: (Boolean) -> Unit,
    onSetSpatialMode: (SpatialAudioMode) -> Unit,
    onResetDefaults: () -> Unit,
    onRequestBatteryUnrestricted: () -> Unit,
    onResetClipCounter: () -> Unit,
    onSetBitPerfect: (Boolean) -> Unit,
    onUpdateDsp: ((DspSettings) -> DspSettings) -> Unit,
    onSetReplayGain: (ReplayGainMode) -> Unit
) {
    var resyncedTick by remember { mutableStateOf(false) }
    var resetTick by remember { mutableStateOf(false) }
    var showCreatorPhotoDialog by remember { mutableStateOf(false) }
    LaunchedEffect(resyncedTick) {
        if (resyncedTick) { delay(2200); resyncedTick = false }
    }
    LaunchedEffect(resetTick) {
        if (resetTick) { delay(2200); resetTick = false }
    }
    val isPlanarActive = !dspSettings.bitPerfectMode &&
        dspSettings.enabled &&
        dspSettings.sibilanceGuardEnabled &&
        dspSettings.harmonicAirEnabled &&
        dspSettings.subBassGuardEnabled &&
        dspSettings.truePeakLimiterEnabled &&
        dspSettings.bassMonoAnchorEnabled &&
        dspSettings.activePresetName == "CCA PLA13 Planar"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // USB DAC Hardware Glass Card
        GlassCard(
            cornerRadius = 22.dp,
            tint = if (dacInfo.connected) AuraColors.Emerald else Color.White,
            borderTint = if (dacInfo.connected) AuraColors.Emerald else Color.White,
            elevated = true,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Usb,
                            null,
                            tint = if (dacInfo.connected) AuraColors.Emerald else AuraColors.TextMuted,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                if (dacInfo.connected) dacInfo.productName else "No USB DAC Connected",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 2,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                            Text(
                                if (dacInfo.connected) "${dacInfo.uacVersion} • VID:PID ${dacInfo.vidPidHex}"
                                else "Active: ${dacInfo.activeAudioDeviceName} (${dacInfo.activeDeviceTypeLabel})",
                                style = MonoStyle.copy(fontSize = 11.sp, color = AuraColors.TextSecondary)
                            )
                        }
                    }
                    SpecBadge(
                        text = if (dacInfo.connected) "CONNECTED" else "STANDBY",
                        accent = if (dacInfo.connected) AuraColors.Emerald else AuraColors.TextSecondary,
                        background = if (dacInfo.connected) AuraColors.EmeraldDim else Color(0xD6182032)
                    )
                }

                if (dacInfo.connected) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SpecBadge(
                            text = if (dacInfo.supportsBitPerfectApi) {
                                if (dacInfo.bitPerfectFormatsCount > 0) "BIT-PERFECT (${dacInfo.bitPerfectFormatsCount})" else "BIT-PERFECT API"
                            } else "DIRECT USB",
                            accent = if (dacInfo.supportsBitPerfectApi) AuraColors.Emerald else AuraColors.Cyan,
                            background = if (dacInfo.supportsBitPerfectApi) AuraColors.EmeraldDim else AuraColors.CyanDim
                        )
                        if (dacInfo.isoSyncMode != "—") {
                            SpecBadge(
                                text = "ISO ${dacInfo.isoSyncMode.uppercase()}",
                                accent = if (dacInfo.isoSyncMode == "Async") AuraColors.Emerald else AuraColors.Cyan,
                                background = if (dacInfo.isoSyncMode == "Async") AuraColors.EmeraldDim else AuraColors.CyanDim
                            )
                        }
                        if (dacInfo.supportsDop) {
                            SpecBadge("DoP READY", accent = AuraColors.Gold, background = AuraColors.GoldDim)
                        }
                        if (dacInfo.hardwareMaxSampleRateHz > 0) {
                            SpecBadge(
                                text = "MAX ${formatSampleRate(dacInfo.hardwareMaxSampleRateHz)}/${dacInfo.hardwareMaxBitDepth}b",
                                accent = AuraColors.Gold,
                                background = AuraColors.GoldDim
                            )
                        }
                    }
                    if (dacInfo.manufacturerName.isNotBlank() || dacInfo.isoOutMaxPacketSize > 0) {
                        Text(
                            buildString {
                                if (dacInfo.manufacturerName.isNotBlank()) append("${dacInfo.manufacturerName} • ")
                                append("Interfaces: ${dacInfo.interfaceCount}")
                                if (dacInfo.isoOutMaxPacketSize > 0) append(" • Iso OUT: ${dacInfo.isoOutMaxPacketSize} B")
                                if (dacInfo.isoOutInterval > 0) append(" (bInt ${dacInfo.isoOutInterval})")
                            },
                            style = MonoStyle.copy(fontSize = 10.5.sp, color = AuraColors.TextMuted)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!dacInfo.hasUsbPermission) {
                            OutlinedButton(onClick = onRequestUsbPermission, shape = RoundedCornerShape(50)) {
                                Text("Grant USB Access", color = AuraColors.Cyan, fontSize = 12.sp)
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                onForceResyncDac()
                                resyncedTick = true
                            },
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, if (resyncedTick) AuraColors.Emerald else AuraColors.Emerald.copy(alpha = 0.55f))
                        ) {
                            Icon(
                                if (resyncedTick) Icons.Rounded.CheckCircle else Icons.Rounded.Sync,
                                null,
                                tint = AuraColors.Emerald,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (resyncedTick) "Synced ✓" else "Re-sync DAC", color = AuraColors.Emerald, fontSize = 12.sp)
                        }
                    }
                }

                if (dacInfo.supportedSampleRates.isNotEmpty()) {
                    Text("SUPPORTED SAMPLE RATES", style = MaterialTheme.typography.labelMedium, color = AuraColors.TextMuted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        dacInfo.supportedSampleRates.forEach { rate ->
                            SpecBadge(
                                text = formatSampleRate(rate),
                                accent = AuraColors.Cyan,
                                background = AuraColors.CyanDim.copy(alpha = 0.55f)
                            )
                        }
                    }
                }
                Text(
                    "Buffer: ${signalPath.bufferLatencyMs} ms  •  Underruns: ${signalPath.underrunCount}  •  Mode: ${signalPath.performanceModeLabel}  •  ${dacInfo.activeMixerBehaviorLabel}",
                    style = MonoStyle.copy(fontSize = 10.5.sp, color = AuraColors.TextSecondary)
                )
            }
        }

        // Background Stability / Battery Protection Glass Card
        GlassCard(
            cornerRadius = 20.dp,
            borderTint = if (batteryUnrestricted) AuraColors.Emerald else AuraColors.Gold,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    Icons.Rounded.BatteryChargingFull,
                    null,
                    tint = if (batteryUnrestricted) AuraColors.Emerald else AuraColors.Gold,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text("Background Playback Protection", style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp))
                    Text(
                        if (batteryUnrestricted) "Unrestricted battery active + WakeLock engaged during playback."
                        else "Allow unrestricted battery so Android never stops Hi-Res playback in background.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (!batteryUnrestricted) {
                    Button(
                        onClick = onRequestBatteryUnrestricted,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = AuraColors.Gold)
                    ) { Text("Allow", fontSize = 12.sp) }
                } else {
                    SpecBadge("ACTIVE", accent = AuraColors.Emerald, background = AuraColors.EmeraldDim)
                }
            }
        }

        // Apple-inspired Liquid Glass Appearance Studio Card (Live Preview!)
        GlassCard(
            cornerRadius = 22.dp,
            tint = com.auradac.player.ui.theme.LocalLiquidGlassConfig.current.accentTint,
            borderTint = Color.White,
            elevated = true,
            modifier = Modifier.fillMaxWidth()
        ) {
            val activeGlass = com.auradac.player.ui.theme.LocalLiquidGlassConfig.current
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "LIQUID GLASS APPEARANCE",
                            style = MaterialTheme.typography.labelMedium,
                            color = activeGlass.accentTint
                        )
                        Text(
                            "Drag Clear ↔ Frosted to morph cards, tabs, Mini-Player & Dock live.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AuraColors.TextSecondary
                        )
                    }
                    SpecBadge(
                        text = when {
                            dspSettings.glassClarityPercent <= 25 -> "CLEAR ${dspSettings.glassClarityPercent}%"
                            dspSettings.glassClarityPercent >= 75 -> "FROST ${dspSettings.glassClarityPercent}%"
                            else -> "LIQUID ${dspSettings.glassClarityPercent}%"
                        },
                        accent = activeGlass.accentTint,
                        background = Color(0xD6182032)
                    )
                }

                // Clear <-> Frosted Transparency Slider (iOS 27-style)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Clear", style = MonoStyle.copy(fontSize = 10.sp, color = AuraColors.TextMuted))
                    Slider(
                        value = dspSettings.glassClarityPercent.toFloat(),
                        onValueChange = { v ->
                            onUpdateDsp { it.copy(glassClarityPercent = v.toInt().coerceIn(10, 100)) }
                        },
                        valueRange = 10f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = activeGlass.accentTint,
                            inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Text("Frosted", style = MonoStyle.copy(fontSize = 10.sp, color = AuraColors.TextMuted))
                }

                // Quick presets: Clear / Liquid / Frosted
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("Clear" to 15, "Liquid" to 45, "Frosted" to 85).forEach { (label, pct) ->
                        val selected = kotlin.math.abs(dspSettings.glassClarityPercent - pct) <= 8
                        FilterChip(
                            selected = selected,
                            onClick = { onUpdateDsp { it.copy(glassClarityPercent = pct) } },
                            label = { Text(label, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = activeGlass.accentTint.copy(alpha = 0.28f),
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Optical Refraction & Specular Sheen Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Optical Refraction & Rim Sheen", style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.5.sp))
                        Text("Curved specular meniscus highlights & chromatic crystal rims", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(
                        checked = dspSettings.liquidRefractionEnabled,
                        onCheckedChange = { on -> onUpdateDsp { it.copy(liquidRefractionEnabled = on) } }
                    )
                }

                // Glass Tint Theme chips
                Text("GLASS TINT THEME", style = MaterialTheme.typography.labelMedium, color = AuraColors.TextMuted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        0 to "Adaptive",
                        1 to "Crystal",
                        2 to "Emerald",
                        3 to "Amethyst"
                    ).forEach { (id, label) ->
                        val selected = dspSettings.glassTintTheme == id
                        val chipTint = when (id) {
                            1 -> Color(0xFFE4ECFF)
                            2 -> AuraColors.Emerald
                            3 -> Color(0xFFC599FF)
                            else -> AuraColors.Gold
                        }
                        FilterChip(
                            selected = selected,
                            onClick = { onUpdateDsp { it.copy(glassTintTheme = id) } },
                            label = { Text(label, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = chipTint.copy(alpha = 0.28f),
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                // Display Glass Mode: Adaptive Blur / Dark Blur / AMOLED True-Black Glass
                Text("DISPLAY & AMOLED GLASS MODE", style = MaterialTheme.typography.labelMedium, color = AuraColors.TextMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(
                        0 to "Adaptive",
                        1 to "Dark Blur",
                        2 to "AMOLED"
                    ).forEach { (mode, label) ->
                        val selected = dspSettings.displayGlassMode == mode
                        val modeTint = when (mode) {
                            2 -> AuraColors.Cyan
                            1 -> Color(0xFFB594FF)
                            else -> AuraColors.Gold
                        }
                        FilterChip(
                            selected = selected,
                            onClick = { onUpdateDsp { it.copy(displayGlassMode = mode) } },
                            label = {
                                Text(
                                    label,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = modeTint.copy(alpha = 0.28f),
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Text(
                    when (dspSettings.displayGlassMode) {
                        2 -> "Pure #000000 AMOLED true-black background with subtle adaptive album glow & liquid glass touch."
                        1 -> "Deep cinema dark glass blended softly over blurred album artwork."
                        else -> "Luminous adaptive blurred album artwork matching every track."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = AuraColors.TextMuted
                )
            }
        }

        // Live Signal Path Chain Glass Card
        GlassCard(
            cornerRadius = 20.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("LIVE SIGNAL PATH", style = MaterialTheme.typography.labelMedium, color = AuraColors.Gold)
                    SpecBadge(
                        text = when {
                            signalPath.isBitPerfectActive -> "BIT-PERFECT VERIFIED"
                            signalPath.isResampled -> "RESAMPLED"
                            else -> "ACTIVE"
                        },
                        accent = when {
                            signalPath.isBitPerfectActive -> AuraColors.Emerald
                            signalPath.isResampled -> AuraColors.Gold
                            else -> AuraColors.Cyan
                        },
                        background = when {
                            signalPath.isBitPerfectActive -> AuraColors.EmeraldDim
                            signalPath.isResampled -> AuraColors.GoldDim
                            else -> AuraColors.CyanDim
                        }
                    )
                }
                SignalNodeRow("1. Source", "${signalPath.sourceFormat} • ${if (signalPath.isDsd) signalPath.dsdRateLabel else "${signalPath.sourceBitDepth}-bit / ${formatSampleRate(signalPath.sourceRateHz)}"}", AuraColors.Gold)
                SignalNodeRow("2. Processing", signalPath.processingMode, if (signalPath.isBitPerfectActive) AuraColors.Emerald else AuraColors.Cyan)
                SignalNodeRow("3. Output", "${signalPath.outputDeviceName} • ${if (signalPath.outputRateHz > 0) "${signalPath.outputBitDepth}-bit / ${formatSampleRate(signalPath.outputRateHz)}" else "Idle"}", AuraColors.TextPrimary)
                HorizontalDivider(color = AuraColors.Border, modifier = Modifier.padding(vertical = 2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = String.format("PHASE %+.2f", meters.phaseCorrelation),
                        style = MonoStyle.copy(
                            fontSize = 10.sp,
                            color = if (meters.phaseCorrelation >= 0f) AuraColors.Emerald else AuraColors.Rose
                        )
                    )
                    if (dspSettings.lowJitterPllEnabled && signalPath.isUsbDacConnected) {
                        SpecBadge("PLL LOCK", accent = AuraColors.Emerald, background = AuraColors.EmeraldDim)
                    }
                    Text(
                        text = String.format("CREST / DR %.1f dB", meters.crestFactorDb),
                        style = MonoStyle.copy(fontSize = 10.sp, color = AuraColors.Gold)
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.10f))
                ) {
                    val norm = ((meters.phaseCorrelation + 1f) * 0.5f).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(norm.coerceAtLeast(0.04f))
                            .height(5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        AuraColors.Rose,
                                        AuraColors.Gold,
                                        AuraColors.Emerald
                                    )
                                )
                            )
                    )
                }
            }
        }

        // Premium DAC Mastering & Diagnostics Console
        GlassCard(
            cornerRadius = 20.dp,
            borderTint = AuraColors.Gold,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("PREMIUM DAC FEATURES", style = MaterialTheme.typography.labelMedium, color = AuraColors.Gold)

                Text("Digital Reconstruction Filter", style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.5.sp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DigitalFilterMode.entries.forEach { mode ->
                        val sel = dspSettings.digitalFilterMode == mode
                        FilterChip(
                            selected = sel,
                            onClick = { onUpdateDsp { it.copy(digitalFilterMode = mode, bitPerfectMode = if (mode != DigitalFilterMode.LINEAR_FAST) false else it.bitPerfectMode) } },
                            shape = RoundedCornerShape(50),
                            leadingIcon = if (sel) {{ Icon(Icons.Rounded.Check, null, tint = AuraColors.Gold, modifier = Modifier.size(14.dp)) }} else null,
                            label = { Text(mode.label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AuraColors.GoldDim,
                                selectedLabelColor = AuraColors.Gold
                            )
                        )
                    }
                }
                Text(dspSettings.digitalFilterMode.description, style = MaterialTheme.typography.bodySmall)

                HorizontalDivider(color = AuraColors.Border)
                Text("Gain Stage / Impedance Match", style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.5.sp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GainStageMode.entries.forEach { stage ->
                        val sel = dspSettings.gainStageMode == stage
                        FilterChip(
                            selected = sel,
                            onClick = { onUpdateDsp { it.copy(gainStageMode = stage, bitPerfectMode = if (stage != GainStageMode.STANDARD) false else it.bitPerfectMode) } },
                            shape = RoundedCornerShape(50),
                            leadingIcon = if (sel) {{ Icon(Icons.Rounded.Check, null, tint = AuraColors.Cyan, modifier = Modifier.size(14.dp)) }} else null,
                            label = { Text(stage.label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AuraColors.CyanDim,
                                selectedLabelColor = AuraColors.Cyan
                            )
                        )
                    }
                }
                Text(dspSettings.gainStageMode.description, style = MaterialTheme.typography.bodySmall)

                HorizontalDivider(color = AuraColors.Border)
                Text(
                    "Analog Tube Warmth (Even Harmonics): ${dspSettings.tubeWarmthPercent}%",
                    style = MonoStyle.copy(fontSize = 11.5.sp, color = AuraColors.Gold)
                )
                Slider(
                    value = dspSettings.tubeWarmthPercent.toFloat(),
                    onValueChange = { v -> onUpdateDsp { it.copy(tubeWarmthPercent = v.toInt().coerceIn(0, 40), bitPerfectMode = if (v > 0f) false else it.bitPerfectMode) } },
                    valueRange = 0f..40f,
                    colors = SliderDefaults.colors(thumbColor = AuraColors.Gold, activeTrackColor = AuraColors.Gold)
                )

                HorizontalDivider(color = AuraColors.Border)
                Text("Polarity Matrix (Phase Test)", style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.5.sp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PolarityMode.entries.forEach { pm ->
                        val sel = dspSettings.polarityMode == pm
                        FilterChip(
                            selected = sel,
                            onClick = {
                                onUpdateDsp {
                                    it.copy(
                                        polarityMode = pm,
                                        phaseInvert = (pm == PolarityMode.INVERT_BOTH),
                                        bitPerfectMode = if (pm != PolarityMode.NORMAL) false else it.bitPerfectMode
                                    )
                                }
                            },
                            shape = RoundedCornerShape(50),
                            leadingIcon = if (sel) {{ Icon(Icons.Rounded.Check, null, tint = AuraColors.Cyan, modifier = Modifier.size(14.dp)) }} else null,
                            label = { Text(pm.label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AuraColors.CyanDim, selectedLabelColor = AuraColors.Cyan)
                        )
                    }
                }
                Text("Channel Router (Stereo / IEM Test)", style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.5.sp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChannelRouteMode.entries.forEach { rm ->
                        val sel = dspSettings.channelRouteMode == rm
                        FilterChip(
                            selected = sel,
                            onClick = {
                                onUpdateDsp {
                                    it.copy(
                                        channelRouteMode = rm,
                                        swapChannels = (rm == ChannelRouteMode.SWAP_LR),
                                        monoSum = (rm == ChannelRouteMode.MONO_SUM),
                                        bitPerfectMode = if (rm != ChannelRouteMode.STEREO) false else it.bitPerfectMode
                                    )
                                }
                            },
                            shape = RoundedCornerShape(50),
                            leadingIcon = if (sel) {{ Icon(Icons.Rounded.Check, null, tint = AuraColors.Gold, modifier = Modifier.size(14.dp)) }} else null,
                            label = { Text(rm.label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AuraColors.GoldDim, selectedLabelColor = AuraColors.Gold)
                        )
                    }
                }

                HorizontalDivider(color = AuraColors.Border)
                SettingSwitchRow(
                    title = "Remember Per-DAC Profile",
                    subtitle = "Auto-saves & restores Bit-Perfect, DoP, Filter, Punch, Width, Dither & Buffer per USB DAC VID:PID.",
                    checked = dspSettings.rememberPerDacProfile,
                    onCheckedChange = { v -> onUpdateDsp { it.copy(rememberPerDacProfile = v) } },
                    accent = AuraColors.Emerald
                )

                HorizontalDivider(color = AuraColors.Border)
                Text("DAC Hardware Verification Tones (-12 dBFS)", style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.5.sp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DacTestToneType.entries.forEach { tone ->
                        val toneSrc = remember { MutableInteractionSource() }
                        OutlinedButton(
                            onClick = { onPlayTestTone(tone) },
                            interactionSource = toneSrc,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.bouncyPress(toneSrc, 0.90f)
                        ) {
                            Text(tone.label, fontSize = 11.sp, color = AuraColors.Cyan)
                        }
                    }
                }
            }
        }

        // 5.1 Surround Sound & Atmos 3D Spatial Audio Glass Card
        val isSpatialActive = dspSettings.spatialMode != SpatialAudioMode.OFF
        GlassCard(
            cornerRadius = 22.dp,
            tint = if (isSpatialActive) AuraColors.Cyan else AuraColors.Gold,
            borderTint = if (isSpatialActive) AuraColors.Cyan else Color.White,
            elevated = isSpatialActive,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.SurroundSound,
                            null,
                            tint = if (isSpatialActive) AuraColors.Cyan else AuraColors.Gold,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                if (isSpatialActive) "${dspSettings.spatialMode.label.uppercase()} • ACTIVE ✓" else "SPATIAL AUDIO • 5.1 & ATMOS 3D*",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSpatialActive) AuraColors.Cyan else AuraColors.Gold
                            )
                            Text(
                                dspSettings.spatialMode.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = AuraColors.TextSecondary
                            )
                        }
                    }
                    if (isSpatialActive) {
                        val disSrc = remember { MutableInteractionSource() }
                        OutlinedButton(
                            onClick = { onSetSpatialMode(SpatialAudioMode.OFF) },
                            interactionSource = disSrc,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, AuraColors.Rose.copy(alpha = 0.72f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.bouncyPress(disSrc, 0.89f)
                        ) {
                            Text("Disable", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = AuraColors.Rose)
                        }
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SpatialAudioMode.entries.forEach { mode ->
                        val sel = dspSettings.spatialMode == mode
                        val chipSrc = remember { MutableInteractionSource() }
                        FilterChip(
                            selected = sel,
                            onClick = { onSetSpatialMode(mode) },
                            interactionSource = chipSrc,
                            shape = RoundedCornerShape(50),
                            leadingIcon = if (sel) {{ Icon(Icons.Rounded.Check, null, tint = AuraColors.Cyan, modifier = Modifier.size(14.dp)) }} else null,
                            label = { Text(mode.label, fontSize = 11.5.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AuraColors.CyanDim,
                                selectedLabelColor = AuraColors.Cyan
                            ),
                            modifier = Modifier.bouncyPress(chipSrc, 0.90f)
                        )
                    }
                }
                if (isSpatialActive) {
                    Text(
                        "Spatial Immersion Depth: ${dspSettings.spatialStrengthPercent}%",
                        style = MonoStyle.copy(fontSize = 11.5.sp, color = AuraColors.Cyan)
                    )
                    Slider(
                        value = dspSettings.spatialStrengthPercent.toFloat(),
                        onValueChange = { v -> onUpdateDsp { it.copy(spatialStrengthPercent = v.toInt().coerceIn(20, 100)) } },
                        valueRange = 20f..100f,
                        colors = SliderDefaults.colors(thumbColor = AuraColors.Cyan, activeTrackColor = AuraColors.Cyan)
                    )
                }
                Text(
                    "*64-bit acoustic binaural DSP virtualization (Center vocal, 95 Hz LFE punch, Ls/Rs rear & Atmos-style overhead height air) — zero hardware Dolby license needed.",
                    style = MonoStyle.copy(fontSize = 9.5.sp, color = AuraColors.TextMuted)
                )
            }
        }

        // CCA PLA13 Planar Magnetic IEM Apply / Disable Studio Profile Glass Card
        GlassCard(
            cornerRadius = 20.dp,
            tint = if (isPlanarActive) AuraColors.Emerald else AuraColors.Gold,
            borderTint = if (isPlanarActive) AuraColors.Emerald else AuraColors.Gold,
            elevated = true,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column {
                    Text(
                        if (isPlanarActive) "CCA PLA13 PLANAR • ACTIVE ✓" else "CCA PLA13 PLANAR IEM • STUDIO TUNING",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isPlanarActive) AuraColors.Emerald else AuraColors.Gold
                    )
                    Text(
                        "Balanced sub-bass, rich mids, tamed 7.6 kHz peak, airy 13.5 kHz treble, mono-anchored bass & ISP zero-clip guard.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AuraColors.TextSecondary
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val applySrc = remember { MutableInteractionSource() }
                    Button(
                        onClick = onApplyPlanarProfile,
                        interactionSource = applySrc,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isPlanarActive) AuraColors.Emerald else AuraColors.Gold,
                            contentColor = Color(0xFF071314)
                        ),
                        modifier = Modifier.weight(1f).bouncyPress(applySrc, 0.90f)
                    ) {
                        if (isPlanarActive) {
                            Icon(Icons.Rounded.CheckCircle, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Applied ✓", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        } else {
                            Text("Apply Profile", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (isPlanarActive) {
                        val disableSrc = remember { MutableInteractionSource() }
                        OutlinedButton(
                            onClick = onDisablePlanarProfile,
                            interactionSource = disableSrc,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, AuraColors.Rose.copy(alpha = 0.78f)),
                            modifier = Modifier.bouncyPress(disableSrc, 0.89f)
                        ) {
                            Icon(Icons.Rounded.Close, null, tint = AuraColors.Rose, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Disable", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AuraColors.Rose)
                        }
                    }
                }
            }
        }

        // Full Potential DAC Power Mode Glass Card
        GlassCard(
            cornerRadius = 20.dp,
            tint = if (dspSettings.dacFullPowerEnabled) AuraColors.Cyan else Color.White,
            borderTint = if (dspSettings.dacFullPowerEnabled) AuraColors.Cyan else Color.White,
            elevated = dspSettings.dacFullPowerEnabled,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Bolt,
                            null,
                            tint = if (dspSettings.dacFullPowerEnabled) AuraColors.Cyan else AuraColors.TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                if (dspSettings.dacFullPowerEnabled) "FULL POTENTIAL DAC POWER • ACTIVE ✓" else "FULL POTENTIAL DAC POWER",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (dspSettings.dacFullPowerEnabled) AuraColors.Cyan else AuraColors.TextPrimary
                            )
                            Text(
                                "Pure zero-overdrive 32-bit/Float low-latency Hi-Res path with -1.5 dBFS ISP protection.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AuraColors.TextSecondary
                            )
                        }
                    }
                    Switch(
                        checked = dspSettings.dacFullPowerEnabled,
                        onCheckedChange = onToggleFullPowerDac,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = AuraColors.Cyan,
                            checkedTrackColor = AuraColors.CyanDim
                        )
                    )
                }
                Text(
                    "Active path: ${signalPath.outputBitDepth}-bit / ${formatSampleRate(signalPath.outputRateHz)} • ${signalPath.performanceModeLabel} (physical amp power depends on connected USB DAC hardware).",
                    style = MonoStyle.copy(fontSize = 10.sp, color = AuraColors.TextMuted)
                )
            }
        }

        // Zero-Distortion Protection & Safe Volume Glass Card
        GlassCard(
            cornerRadius = 20.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Shield, null, tint = AuraColors.Emerald, modifier = Modifier.size(18.dp))
                        Text("PUNCH, CLARITY & PROTECTION", style = MaterialTheme.typography.labelMedium, color = AuraColors.Emerald)
                    }
                    TextButton(onClick = onResetClipCounter) {
                        Text("${meters.clipEventsCount} Clip / ${meters.ispEventsCount} ISP", style = MonoStyle.copy(fontSize = 10.sp, color = AuraColors.Cyan))
                    }
                }
                SettingSwitchRow(
                    title = "Tabla & Jhenkar Punch Engine",
                    subtitle = "Lively 125 Hz bayan thump, 3 kHz dayan snap & 9.5 kHz jhenkar/treble sparkle!",
                    checked = dspSettings.punchModeEnabled,
                    onCheckedChange = { v -> onUpdateDsp { it.copy(punchModeEnabled = v, bitPerfectMode = if (v) false else it.bitPerfectMode) } },
                    accent = AuraColors.Gold
                )
                HorizontalDivider(color = AuraColors.Border)
                SettingSwitchRow(
                    title = "Crystal Clarity Engine",
                    subtitle = "Cleans 240 Hz mud (-1.2 dB) & adds airy 11.5 kHz transparency.",
                    checked = dspSettings.clarityModeEnabled,
                    onCheckedChange = { v -> onUpdateDsp { it.copy(clarityModeEnabled = v, bitPerfectMode = if (v) false else it.bitPerfectMode) } },
                    accent = AuraColors.Gold
                )
                HorizontalDivider(color = AuraColors.Border)
                SettingSwitchRow(
                    title = "7.6 kHz Sibilance Guard (PLA13)",
                    subtitle = "Smooths sharp planar treble peaks (s/sh/cymbals) at loud volume — zero harshness.",
                    checked = dspSettings.sibilanceGuardEnabled,
                    onCheckedChange = { v -> onUpdateDsp { it.copy(sibilanceGuardEnabled = v, bitPerfectMode = if (v) false else it.bitPerfectMode) } },
                    accent = AuraColors.Cyan
                )
                HorizontalDivider(color = AuraColors.Border)
                SettingSwitchRow(
                    title = "13.5 kHz Micro-Detail Air",
                    subtitle = "Gentle open-air treble shelf for crisp vocals, ghungroo & acoustic sparkle.",
                    checked = dspSettings.harmonicAirEnabled,
                    onCheckedChange = { v -> onUpdateDsp { it.copy(harmonicAirEnabled = v, bitPerfectMode = if (v) false else it.bitPerfectMode) } },
                    accent = AuraColors.Cyan
                )
                HorizontalDivider(color = AuraColors.Border)
                SettingSwitchRow(
                    title = "30 Hz Clean Sub-Bass Guard",
                    subtitle = "Removes inaudible sub-30 Hz rumble that distorts planar bass at high volume.",
                    checked = dspSettings.subBassGuardEnabled,
                    onCheckedChange = { v -> onUpdateDsp { it.copy(subBassGuardEnabled = v, bitPerfectMode = if (v) false else it.bitPerfectMode) } },
                    accent = AuraColors.Emerald
                )
                HorizontalDivider(color = AuraColors.Border)
                Text(
                    "Mid/Side Stereo Soundstage Width: ${dspSettings.stereoWidthPercent}%",
                    style = MonoStyle.copy(fontSize = 12.sp, color = AuraColors.Cyan)
                )
                Slider(
                    value = dspSettings.stereoWidthPercent.toFloat(),
                    onValueChange = { v -> onUpdateDsp { it.copy(stereoWidthPercent = v.toInt().coerceIn(50, 150), bitPerfectMode = if (v.toInt() != 100) false else it.bitPerfectMode) } },
                    valueRange = 50f..150f,
                    colors = SliderDefaults.colors(thumbColor = AuraColors.Cyan, activeTrackColor = AuraColors.Cyan)
                )
                SettingSwitchRow(
                    title = "110 Hz M/S Bass Mono Anchor",
                    subtitle = "Keeps sub/bayan bass dead-center while widening vocals, tabla & jhenkar treble.",
                    checked = dspSettings.bassMonoAnchorEnabled,
                    onCheckedChange = { v -> onUpdateDsp { it.copy(bassMonoAnchorEnabled = v) } },
                    accent = AuraColors.Cyan
                )
                HorizontalDivider(color = AuraColors.Border)
                SettingSwitchRow(
                    title = "Zero-Distortion Limiter (-1.5 dBFS)",
                    subtitle = "0.12 ms fast attack & 55 ms smooth release — crystal clear at 100% volume.",
                    checked = dspSettings.softLimiterEnabled,
                    onCheckedChange = { v -> onUpdateDsp { it.copy(softLimiterEnabled = v) } },
                    accent = AuraColors.Emerald
                )
                HorizontalDivider(color = AuraColors.Border)
                SettingSwitchRow(
                    title = "2× True-Peak Intersample Guard",
                    subtitle = "Catches intersample peaks between DAC samples to eliminate reconstruction distortion.",
                    checked = dspSettings.truePeakLimiterEnabled,
                    onCheckedChange = { v -> onUpdateDsp { it.copy(truePeakLimiterEnabled = v) } },
                    accent = AuraColors.Emerald
                )
                HorizontalDivider(color = AuraColors.Border)
                SettingSwitchRow(
                    title = "5 Hz DC Offset Blocker",
                    subtitle = "Removes subsonic DC bias to preserve speaker headroom and prevent thumps.",
                    checked = dspSettings.dcBlockerEnabled,
                    onCheckedChange = { v -> onUpdateDsp { it.copy(dcBlockerEnabled = v) } },
                    accent = AuraColors.Cyan
                )
                HorizontalDivider(color = AuraColors.Border)
                SettingSwitchRow(
                    title = "Anti-Pop Fade Ramps",
                    subtitle = "5 ms cosine micro-fade on Play, Resume, and Seek eliminates clicks/pops.",
                    checked = dspSettings.antiPopRampEnabled,
                    onCheckedChange = { v -> onUpdateDsp { it.copy(antiPopRampEnabled = v) } },
                    accent = AuraColors.Cyan
                )
                HorizontalDivider(color = AuraColors.Border)
                Text(
                    "Safe Max Volume Limit: ${dspSettings.maxVolumeLimitPercent}%",
                    style = MonoStyle.copy(fontSize = 12.sp, color = AuraColors.Gold)
                )
                Slider(
                    value = dspSettings.maxVolumeLimitPercent.toFloat(),
                    onValueChange = { v -> onUpdateDsp { it.copy(maxVolumeLimitPercent = v.toInt().coerceIn(40, 100)) } },
                    valueRange = 40f..100f,
                    colors = SliderDefaults.colors(thumbColor = AuraColors.Gold, activeTrackColor = AuraColors.Gold)
                )
            }
        }

        // Expanded DAC & Output Configuration Glass Card
        GlassCard(
            cornerRadius = 20.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingSwitchRow(
                    title = "Bit-Perfect Exclusive Mode",
                    subtitle = "Uses Android 14+ MIXER_BEHAVIOR_BIT_PERFECT on USB DACs. Bypasses EQ & software volume.",
                    checked = dspSettings.bitPerfectMode,
                    onCheckedChange = onSetBitPerfect,
                    accent = AuraColors.Emerald
                )
                HorizontalDivider(color = AuraColors.Border)
                SettingSwitchRow(
                    title = "DoP (DSD over PCM v1.1)",
                    subtitle = "Send native DSD64/128/256 bitstream with 0x05/0xFA markers when Bit-Perfect is active.",
                    checked = dspSettings.dopEnabled,
                    onCheckedChange = { enabled -> onUpdateDsp { it.copy(dopEnabled = enabled) } },
                    accent = AuraColors.Gold
                )
                HorizontalDivider(color = AuraColors.Border)
                SettingSwitchRow(
                    title = "Auto-Pause on USB DAC Unplug",
                    subtitle = "Immediately pauses playback when cable disconnects so sound never blasts from speaker.",
                    checked = dspSettings.autoPauseOnDacUnplug,
                    onCheckedChange = { v -> onUpdateDsp { it.copy(autoPauseOnDacUnplug = v) } },
                    accent = AuraColors.Cyan
                )
                HorizontalDivider(color = AuraColors.Border)
                SettingSwitchRow(
                    title = "Auto-Resume on USB DAC Plug-in",
                    subtitle = "Resume playback automatically when reconnecting the USB DAC.",
                    checked = dspSettings.autoResumeOnDacPlug,
                    onCheckedChange = { v -> onUpdateDsp { it.copy(autoResumeOnDacPlug = v) } },
                    accent = AuraColors.Cyan
                )
                HorizontalDivider(color = AuraColors.Border)
                Text("DAC Output Buffer Size (Dropout Protection)", style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.5.sp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DacBufferProfile.entries.forEach { prof ->
                        val sel = dspSettings.bufferProfile == prof
                        FilterChip(
                            selected = sel,
                            onClick = { onUpdateDsp { it.copy(bufferProfile = prof) } },
                            shape = RoundedCornerShape(50),
                            leadingIcon = if (sel) {{ Icon(Icons.Rounded.Check, null, tint = AuraColors.Emerald, modifier = Modifier.size(14.dp)) }} else null,
                            label = { Text(prof.label, fontSize = 11.5.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AuraColors.EmeraldDim,
                                selectedLabelColor = AuraColors.Emerald
                            )
                        )
                    }
                }
                Text(dspSettings.bufferProfile.description, style = MaterialTheme.typography.bodySmall)
                HorizontalDivider(color = AuraColors.Border)
                Text("AudioTrack Performance Mode", style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.5.sp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DacPerformanceMode.entries.forEach { pm ->
                        val sel = dspSettings.performanceMode == pm
                        FilterChip(
                            selected = sel,
                            onClick = { onUpdateDsp { it.copy(performanceMode = pm) } },
                            shape = RoundedCornerShape(50),
                            leadingIcon = if (sel) {{ Icon(Icons.Rounded.Check, null, tint = AuraColors.Cyan, modifier = Modifier.size(14.dp)) }} else null,
                            label = { Text(pm.label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AuraColors.CyanDim,
                                selectedLabelColor = AuraColors.Cyan
                            )
                        )
                    }
                }
                Text(dspSettings.performanceMode.description, style = MaterialTheme.typography.bodySmall)
                HorizontalDivider(color = AuraColors.Border)
                Text("Sample Rate Policy (DSP Mode)", style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.5.sp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SampleRatePolicy.entries.forEach { pol ->
                        val sel = dspSettings.sampleRatePolicy == pol
                        FilterChip(
                            selected = sel,
                            onClick = { onUpdateDsp { it.copy(sampleRatePolicy = pol) } },
                            shape = RoundedCornerShape(50),
                            leadingIcon = if (sel) {{ Icon(Icons.Rounded.Check, null, tint = AuraColors.Cyan, modifier = Modifier.size(14.dp)) }} else null,
                            label = { Text(pol.label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AuraColors.CyanDim,
                                selectedLabelColor = AuraColors.Cyan
                            )
                        )
                    }
                }
                HorizontalDivider(color = AuraColors.Border)
                Text("Preferred Output Bit Depth", style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.5.sp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BitDepthPreference.entries.forEach { pref ->
                        val sel = dspSettings.bitDepthPreference == pref
                        FilterChip(
                            selected = sel,
                            onClick = { onUpdateDsp { it.copy(bitDepthPreference = pref) } },
                            shape = RoundedCornerShape(50),
                            leadingIcon = if (sel) {{ Icon(Icons.Rounded.Check, null, tint = AuraColors.Gold, modifier = Modifier.size(14.dp)) }} else null,
                            label = { Text(pref.label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AuraColors.GoldDim,
                                selectedLabelColor = AuraColors.Gold
                            )
                        )
                    }
                }
                HorizontalDivider(color = AuraColors.Border)
                SettingSwitchRow(
                    title = "Sample-Accurate Gapless Playback",
                    subtitle = "Lookahead pre-buffer chains matching tracks with zero gap or click.",
                    checked = dspSettings.gaplessEnabled,
                    onCheckedChange = { enabled -> onUpdateDsp { it.copy(gaplessEnabled = enabled) } },
                    accent = AuraColors.Cyan
                )
                HorizontalDivider(color = AuraColors.Border)
                Text("Dither Algorithm (16/24-bit PCM)", style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.5.sp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DitherMode.entries.forEach { dm ->
                        val sel = dspSettings.ditherMode == dm
                        FilterChip(
                            selected = sel,
                            onClick = { onUpdateDsp { it.copy(ditherMode = dm, ditherEnabled = (dm != DitherMode.OFF)) } },
                            shape = RoundedCornerShape(50),
                            leadingIcon = if (sel) {{ Icon(Icons.Rounded.Check, null, tint = AuraColors.Cyan, modifier = Modifier.size(14.dp)) }} else null,
                            label = { Text(dm.label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AuraColors.CyanDim,
                                selectedLabelColor = AuraColors.Cyan
                            )
                        )
                    }
                }
                Text(dspSettings.ditherMode.description, style = MaterialTheme.typography.bodySmall)
                HorizontalDivider(color = AuraColors.Border)
                Text("DSD → PCM Conversion Rate", style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.5.sp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(88200, 176400).forEach { rate ->
                        val sel = dspSettings.dsdTargetSampleRate == rate
                        FilterChip(
                            selected = sel,
                            onClick = { onUpdateDsp { it.copy(dsdTargetSampleRate = rate) } },
                            shape = RoundedCornerShape(50),
                            leadingIcon = if (sel) {{ Icon(Icons.Rounded.Check, null, tint = AuraColors.Cyan, modifier = Modifier.size(14.dp)) }} else null,
                            label = { Text(formatSampleRate(rate)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AuraColors.CyanDim,
                                selectedLabelColor = AuraColors.Cyan
                            )
                        )
                    }
                }
                Text("DSD Gain Compensation: +${dspSettings.dsdGainDb.toInt()} dB", style = MonoStyle.copy(fontSize = 11.5.sp, color = AuraColors.TextSecondary))
                Slider(
                    value = dspSettings.dsdGainDb,
                    onValueChange = { v -> onUpdateDsp { it.copy(dsdGainDb = v) } },
                    valueRange = 0f..6f,
                    steps = 5,
                    colors = SliderDefaults.colors(thumbColor = AuraColors.Gold, activeTrackColor = AuraColors.Gold)
                )
                HorizontalDivider(color = AuraColors.Border)
                Text("ReplayGain Mode", style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.5.sp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReplayGainMode.entries.forEach { mode ->
                        val sel = dspSettings.replayGainMode == mode
                        FilterChip(
                            selected = sel,
                            onClick = { onSetReplayGain(mode) },
                            shape = RoundedCornerShape(50),
                            leadingIcon = if (sel) {{ Icon(Icons.Rounded.Check, null, tint = AuraColors.Gold, modifier = Modifier.size(14.dp)) }} else null,
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AuraColors.GoldDim,
                                selectedLabelColor = AuraColors.Gold
                            )
                        )
                    }
                }
            }
        }

        // ═══ TWS & BLUETOOTH HI-RES UPSCALER (GramoFi v2.6.2) ═══
        val btActiveNow = dspSettings.btUpscaleMode != com.auradac.player.audio.model.BtUpscaleMode.OFF &&
            (dspSettings.btUpscaleMode != com.auradac.player.audio.model.BtUpscaleMode.AUTO || dacInfo.isBluetoothConnected)
        RtfAccordionCard(
            title = "TWS & BLUETOOTH HI-RES UPSCALER",
            subtitle = if (dacInfo.isBluetoothConnected) {
                "Connected: ${dacInfo.connectedBtName.ifBlank { "Bluetooth" }} • ${dspSettings.btUpscaleMode.label}"
            } else {
                "Budget TWS rescue • SBR treble recovery • Anti-clip BT headroom"
            },
            activeCount = if (btActiveNow) 1 else 0,
            accent = if (dacInfo.isBluetoothConnected) AuraColors.Cyan else AuraColors.Gold,
            initiallyExpanded = true
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        if (dacInfo.isBluetoothConnected) "Bluetooth / TWS Active" else "Ready for Any TWS / BT Device",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    )
                    Text(
                        dspSettings.btUpscaleMode.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = AuraColors.TextSecondary
                    )
                }
                SpecBadge(
                    text = when {
                        dacInfo.isBluetoothConnected && btActiveNow -> dspSettings.btUpscaleMode.badge
                        dacInfo.isBluetoothConnected -> "BT LIVE"
                        btActiveNow -> "FORCED"
                        else -> "AUTO"
                    },
                    accent = if (dacInfo.isBluetoothConnected || btActiveNow) AuraColors.Cyan else AuraColors.Gold,
                    background = if (dacInfo.isBluetoothConnected || btActiveNow) AuraColors.CyanDim else AuraColors.GoldDim
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                com.auradac.player.audio.model.BtUpscaleMode.entries.forEach { mode ->
                    val sel = dspSettings.btUpscaleMode == mode
                    FilterChip(
                        selected = sel,
                        onClick = {
                            onUpdateDsp {
                                it.copy(
                                    btUpscaleMode = mode,
                                    bitPerfectMode = if (mode != com.auradac.player.audio.model.BtUpscaleMode.OFF && mode != com.auradac.player.audio.model.BtUpscaleMode.AUTO) false else it.bitPerfectMode
                                )
                            }
                        },
                        shape = RoundedCornerShape(50),
                        leadingIcon = if (sel) {{ Icon(Icons.Rounded.Check, null, tint = AuraColors.Cyan, modifier = Modifier.size(14.dp)) }} else null,
                        label = { Text(mode.label, fontSize = 11.5.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AuraColors.CyanDim,
                            selectedLabelColor = AuraColors.Cyan
                        )
                    )
                }
            }
            if (dspSettings.btUpscaleMode != com.auradac.player.audio.model.BtUpscaleMode.OFF) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Upscale Intensity",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                    )
                    Text(
                        "${dspSettings.btUpscaleStrengthPercent}%",
                        style = MonoStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = AuraColors.Cyan)
                    )
                }
                Slider(
                    value = dspSettings.btUpscaleStrengthPercent.toFloat(),
                    onValueChange = { v -> onUpdateDsp { it.copy(btUpscaleStrengthPercent = v.toInt().coerceIn(20, 100)) } },
                    valueRange = 20f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = AuraColors.Cyan,
                        activeTrackColor = AuraColors.Cyan
                    )
                )
            }
            Text(
                "Adds -2.5 dBFS BT encoder guard + 34 Hz rattle protection + SBC/AAC de-mud + SBR harmonic air so even budget TWS sound clean & crisp at full volume.",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                color = AuraColors.TextMuted
            )
        }

        // ═══ PRO USB DAC SUITE 0: HI-RES UPSAMPLER & RESTORATION (GramoFi v2.4.0) ═══
        val upsampleCount = listOf(
            dspSettings.hiResUpsampleEnabled,
            dspSettings.deClipperEnabled,
            dspSettings.exciterPercent > 0,
            dspSettings.dynamicBassPercent > 0,
            dspSettings.haasDepthPercent > 0,
            dspSettings.boxCutEnabled,
            dspSettings.safeHearingDb < 0,
            dspSettings.usbHighPriorityEnabled
        ).count { it }
        RtfAccordionCard(
            title = "HI-RES UPSAMPLER & RESTORATION",
            subtitle = "44.1→88.2/96/192k • De-Clip • Exciter • DynBass • Haas • Safe Cap",
            activeCount = upsampleCount,
            accent = AuraColors.Cyan,
            initiallyExpanded = false
        ) {
            SettingSwitchRow(
                title = "Hi-Res Upsample Engine",
                subtitle = "Converts 44.1/48 kHz songs to 88.2/96/192 kHz 32-bit float via Catmull-Rom spline for smoother DAC headroom (does not invent lost studio data).",
                checked = dspSettings.hiResUpsampleEnabled,
                onCheckedChange = { v -> onUpdateDsp { it.copy(hiResUpsampleEnabled = v, bitPerfectMode = if (v) false else it.bitPerfectMode) } },
                accent = AuraColors.Cyan
            )
            if (dspSettings.hiResUpsampleEnabled) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 4.dp, bottom = 6.dp)
                ) {
                    listOf(
                        0 to "Auto 2× (88.2/96k)",
                        96000 to "96 kHz",
                        192000 to "192 kHz"
                    ).forEach { (rateHz, label) ->
                        val selected = dspSettings.hiResUpsampleTargetHz == rateHz
                        FilterChip(
                            selected = selected,
                            onClick = { onUpdateDsp { it.copy(hiResUpsampleTargetHz = rateHz, bitPerfectMode = false) } },
                            label = { Text(label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AuraColors.Cyan.copy(alpha = 0.24f),
                                selectedLabelColor = AuraColors.Cyan
                            )
                        )
                    }
                }
            }
            HorizontalDivider(color = AuraColors.Border)
            SettingSwitchRow(
                title = "Soft Peak De-Clipper",
                subtitle = "Gently rounds harsh clipped peaks on hot MP3/AAC tracks before DSP.",
                checked = dspSettings.deClipperEnabled,
                onCheckedChange = { v -> onUpdateDsp { it.copy(deClipperEnabled = v, bitPerfectMode = if (v) false else it.bitPerfectMode) } },
                accent = AuraColors.Emerald
            )
            HorizontalDivider(color = AuraColors.Border)
            SettingSwitchRow(
                title = "340 Hz Boxiness Cleaner",
                subtitle = "Precision -1.8 dB Q=1.8 cut removes hollow low-mid congestion.",
                checked = dspSettings.boxCutEnabled,
                onCheckedChange = { v -> onUpdateDsp { it.copy(boxCutEnabled = v, bitPerfectMode = if (v) false else it.bitPerfectMode) } },
                accent = AuraColors.Cyan
            )
            HorizontalDivider(color = AuraColors.Border)
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Harmonic Clarity Exciter (>3.8 kHz)", style = MaterialTheme.typography.bodyMedium)
                    Text("${dspSettings.exciterPercent}%", style = MonoStyle.copy(fontSize = 11.5.sp, color = AuraColors.Cyan))
                }
                Slider(
                    value = dspSettings.exciterPercent.toFloat(),
                    onValueChange = { v -> onUpdateDsp { it.copy(exciterPercent = v.toInt().coerceIn(0, 100), bitPerfectMode = if (v > 0f) false else it.bitPerfectMode) } },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(thumbColor = AuraColors.Cyan, activeTrackColor = AuraColors.Cyan)
                )
            }
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Dynamic Bass Boost (Zero-Clip)", style = MaterialTheme.typography.bodyMedium)
                    Text("${dspSettings.dynamicBassPercent}%", style = MonoStyle.copy(fontSize = 11.5.sp, color = Color(0xFFF2C977)))
                }
                Slider(
                    value = dspSettings.dynamicBassPercent.toFloat(),
                    onValueChange = { v -> onUpdateDsp { it.copy(dynamicBassPercent = v.toInt().coerceIn(0, 100), bitPerfectMode = if (v > 0f) false else it.bitPerfectMode) } },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(thumbColor = Color(0xFFF2C977), activeTrackColor = Color(0xFFF2C977))
                )
            }
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Haas Micro-Depth Stereo", style = MaterialTheme.typography.bodyMedium)
                    Text("${dspSettings.haasDepthPercent}%", style = MonoStyle.copy(fontSize = 11.5.sp, color = AuraColors.Emerald))
                }
                Slider(
                    value = dspSettings.haasDepthPercent.toFloat(),
                    onValueChange = { v -> onUpdateDsp { it.copy(haasDepthPercent = v.toInt().coerceIn(0, 100), bitPerfectMode = if (v > 0f) false else it.bitPerfectMode) } },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(thumbColor = AuraColors.Emerald, activeTrackColor = AuraColors.Emerald)
                )
            }
            HorizontalDivider(color = AuraColors.Border)
            Column(modifier = Modifier.padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Safe Hearing Ceiling (IEM Fatigue Guard)", style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to "Off", -3 to "-3 dB", -6 to "-6 dB").forEach { (db, label) ->
                        val selected = dspSettings.safeHearingDb == db
                        FilterChip(
                            selected = selected,
                            onClick = { onUpdateDsp { it.copy(safeHearingDb = db, bitPerfectMode = if (db < 0) false else it.bitPerfectMode) } },
                            label = { Text(label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AuraColors.Emerald.copy(alpha = 0.24f),
                                selectedLabelColor = AuraColors.Emerald
                            )
                        )
                    }
                }
            }
            HorizontalDivider(color = AuraColors.Border)
            SettingSwitchRow(
                title = "USB Urgent Audio Priority",
                subtitle = "Pins audio thread to THREAD_PRIORITY_URGENT_AUDIO for rock-steady USB DAC output.",
                checked = dspSettings.usbHighPriorityEnabled,
                onCheckedChange = { v -> onUpdateDsp { it.copy(usbHighPriorityEnabled = v) } },
                accent = AuraColors.Emerald
            )
            HorizontalDivider(color = AuraColors.Border)
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Micro-Detail Transient Restorer", style = MaterialTheme.typography.bodyMedium)
                    Text("${dspSettings.detailRestorePercent}%", style = MonoStyle.copy(fontSize = 11.5.sp, color = AuraColors.Gold))
                }
                Text(
                    "Gently brings back quiet pluck, tabla & room-decay nuances crushed by loud mastering.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AuraColors.TextMuted
                )
                Slider(
                    value = dspSettings.detailRestorePercent.toFloat(),
                    onValueChange = { v -> onUpdateDsp { it.copy(detailRestorePercent = v.toInt().coerceIn(0, 100), bitPerfectMode = if (v > 0f) false else it.bitPerfectMode) } },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(thumbColor = AuraColors.Gold, activeTrackColor = AuraColors.Gold)
                )
            }
            HorizontalDivider(color = AuraColors.Border)
            SettingSwitchRow(
                title = "Binaural Center Focus (USB DAC)",
                subtitle = "Locks center vocal & instrument image (+1.3 dB @ 2.2 kHz mid-only, zero side harshness).",
                checked = dspSettings.binauralFocusEnabled,
                onCheckedChange = { v -> onUpdateDsp { it.copy(binauralFocusEnabled = v, bitPerfectMode = if (v) false else it.bitPerfectMode) } },
                accent = AuraColors.Cyan
            )
            val usbRefActive = dspSettings.hiResUpsampleEnabled && dspSettings.truePeakLimiterEnabled &&
                dspSettings.dcBlockerEnabled && dspSettings.lowJitterPllEnabled &&
                dspSettings.detailRestorePercent >= 20 && dspSettings.binauralFocusEnabled
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        onUpdateDsp {
                            it.copy(
                                bitPerfectMode = false,
                                hiResUpsampleEnabled = true,
                                deClipperEnabled = true,
                                subBassGuardEnabled = true,
                                dcBlockerEnabled = true,
                                softLimiterEnabled = true,
                                truePeakLimiterEnabled = true,
                                lowJitterPllEnabled = true,
                                usbHighPriorityEnabled = true,
                                detailRestorePercent = 25,
                                binauralFocusEnabled = true,
                                bassMonoAnchorEnabled = true
                            )
                        }
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (usbRefActive) AuraColors.Emerald else AuraColors.Cyan,
                        contentColor = Color(0xFF061316)
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        if (usbRefActive) "USB Reference Master ✓" else "Apply USB Reference Master",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (usbRefActive) {
                    OutlinedButton(
                        onClick = {
                            onUpdateDsp {
                                it.copy(
                                    detailRestorePercent = 0,
                                    binauralFocusEnabled = false
                                )
                            }
                        },
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, AuraColors.Rose.copy(alpha = 0.72f))
                    ) {
                        Text("Off", fontSize = 11.sp, color = AuraColors.Rose, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // ═══ PRO USB DAC SUITE A: ANALOG & MUSICALITY ENGINE ═══
        val analogCount = listOf(
            dspSettings.loudnessContourEnabled,
            dspSettings.vocalFocusEnabled,
            dspSettings.vinylWarmthEnabled,
            kotlin.math.abs(dspSettings.tiltEqDb) > 0.05f,
            dspSettings.bassHarmonicsPercent > 0,
            dspSettings.transientPunchPercent > 0,
            dspSettings.nightDrcEnabled
        ).count { it }
        RtfAccordionCard(
            title = "ANALOG & MUSICALITY SUITE",
            subtitle = "Loudness • Vocal • Vinyl Warmth • Tilt EQ • Harmonics • DRC",
            activeCount = analogCount,
            accent = Color(0xFFF2C977),
            initiallyExpanded = false
        ) {
            SettingSwitchRow(
                title = "ISO 226 Loudness Contour",
                subtitle = "Gentle low-volume warmth (+2.2 dB @ 55 Hz, +1.4 dB @ 12 kHz).",
                checked = dspSettings.loudnessContourEnabled,
                onCheckedChange = { v -> onUpdateDsp { it.copy(loudnessContourEnabled = v, bitPerfectMode = if (v) false else it.bitPerfectMode) } },
                accent = Color(0xFFF2C977)
            )
            HorizontalDivider(color = AuraColors.Border)
            SettingSwitchRow(
                title = "Vocal Presence Enhancer",
                subtitle = "Brings singers forward (+1.8 dB @ 1.8 kHz, -0.8 dB @ 380 Hz).",
                checked = dspSettings.vocalFocusEnabled,
                onCheckedChange = { v -> onUpdateDsp { it.copy(vocalFocusEnabled = v, bitPerfectMode = if (v) false else it.bitPerfectMode) } },
                accent = Color(0xFFF2C977)
            )
            HorizontalDivider(color = AuraColors.Border)
            SettingSwitchRow(
                title = "Vinyl Tape Analog Warmth",
                subtitle = "Soft 2nd/3rd console harmonics + silky 15 kHz tape sheen.",
                checked = dspSettings.vinylWarmthEnabled,
                onCheckedChange = { v -> onUpdateDsp { it.copy(vinylWarmthEnabled = v, bitPerfectMode = if (v) false else it.bitPerfectMode) } },
                accent = Color(0xFFF2C977)
            )
            HorizontalDivider(color = AuraColors.Border)
            SettingSwitchRow(
                title = "Night Dynamics / DRC Leveler",
                subtitle = "Transparent RMS leveling for clear late-night vocals & soft peaks.",
                checked = dspSettings.nightDrcEnabled,
                onCheckedChange = { v -> onUpdateDsp { it.copy(nightDrcEnabled = v, bitPerfectMode = if (v) false else it.bitPerfectMode) } },
                accent = AuraColors.Cyan
            )
            HorizontalDivider(color = AuraColors.Border)
            Text(
                text = String.format("Baxandall Spectral Tilt EQ: %+.1f dB (%s)", dspSettings.tiltEqDb, when {
                    dspSettings.tiltEqDb < -0.1f -> "Warmer"
                    dspSettings.tiltEqDb > 0.1f -> "Brighter"
                    else -> "Neutral"
                }),
                style = MonoStyle.copy(fontSize = 11.5.sp, color = Color(0xFFF2C977))
            )
            Slider(
                value = dspSettings.tiltEqDb,
                onValueChange = { v ->
                    val snapped = kotlin.math.round(v * 2f) / 2f
                    onUpdateDsp { it.copy(tiltEqDb = snapped.coerceIn(-3f, 3f), bitPerfectMode = if (kotlin.math.abs(snapped) > 0.05f) false else it.bitPerfectMode) }
                },
                valueRange = -3f..3f,
                colors = SliderDefaults.colors(thumbColor = Color(0xFFF2C977), activeTrackColor = Color(0xFFF2C977))
            )
            Text(
                "Bass Harmonic Synthesizer (Missing Fundamental): ${dspSettings.bassHarmonicsPercent}%",
                style = MonoStyle.copy(fontSize = 11.5.sp, color = AuraColors.Gold)
            )
            Slider(
                value = dspSettings.bassHarmonicsPercent.toFloat(),
                onValueChange = { v -> onUpdateDsp { it.copy(bassHarmonicsPercent = v.toInt().coerceIn(0, 100), bitPerfectMode = if (v.toInt() > 0) false else it.bitPerfectMode) } },
                valueRange = 0f..100f,
                colors = SliderDefaults.colors(thumbColor = AuraColors.Gold, activeTrackColor = AuraColors.Gold)
            )
            Text(
                "Transient Micro-Dynamics Punch: ${dspSettings.transientPunchPercent}%",
                style = MonoStyle.copy(fontSize = 11.5.sp, color = AuraColors.Cyan)
            )
            Slider(
                value = dspSettings.transientPunchPercent.toFloat(),
                onValueChange = { v -> onUpdateDsp { it.copy(transientPunchPercent = v.toInt().coerceIn(0, 100), bitPerfectMode = if (v.toInt() > 0) false else it.bitPerfectMode) } },
                valueRange = 0f..100f,
                colors = SliderDefaults.colors(thumbColor = AuraColors.Cyan, activeTrackColor = AuraColors.Cyan)
            )
        }

        // ═══ PRO USB DAC SUITE B: ACOUSTIC SPACE & PRECISION FILTERS ═══
        val spaceCount = listOf(
            dspSettings.roomAmbienceMode != RoomAmbienceMode.OFF,
            dspSettings.subSonicFreqHz > 0,
            dspSettings.ultrasonicFilterEnabled,
            dspSettings.resampleQuality == ResampleQuality.STUDIO,
            dspSettings.lowJitterPllEnabled
        ).count { it }
        RtfAccordionCard(
            title = "ACOUSTIC SPACE & PRECISION FILTERS",
            subtitle = "Room Ambience • Sub-Sonic HPF • 22 kHz Ultrasonic • PLL Lock",
            activeCount = spaceCount,
            accent = AuraColors.Cyan,
            initiallyExpanded = false
        ) {
            Text("Acoustic Room Ambience", style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.5.sp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                RoomAmbienceMode.entries.forEach { rm ->
                    val sel = dspSettings.roomAmbienceMode == rm
                    FilterChip(
                        selected = sel,
                        onClick = { onUpdateDsp { it.copy(roomAmbienceMode = rm, bitPerfectMode = if (rm != RoomAmbienceMode.OFF) false else it.bitPerfectMode) } },
                        shape = RoundedCornerShape(50),
                        leadingIcon = if (sel) {{ Icon(Icons.Rounded.Check, null, tint = AuraColors.Cyan, modifier = Modifier.size(14.dp)) }} else null,
                        label = { Text(rm.label, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AuraColors.CyanDim, selectedLabelColor = AuraColors.Cyan)
                    )
                }
            }
            Text(dspSettings.roomAmbienceMode.description, style = MaterialTheme.typography.bodySmall)
            HorizontalDivider(color = AuraColors.Border)
            Text("Selectable Sub-Sonic Rumble Filter (Butterworth HPF)", style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.5.sp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0 to "Auto", 20 to "20 Hz", 30 to "30 Hz", 40 to "40 Hz", 50 to "50 Hz").forEach { (hz, label) ->
                    val sel = dspSettings.subSonicFreqHz == hz
                    FilterChip(
                        selected = sel,
                        onClick = { onUpdateDsp { it.copy(subSonicFreqHz = hz, bitPerfectMode = if (hz > 0) false else it.bitPerfectMode) } },
                        shape = RoundedCornerShape(50),
                        leadingIcon = if (sel) {{ Icon(Icons.Rounded.Check, null, tint = AuraColors.Emerald, modifier = Modifier.size(14.dp)) }} else null,
                        label = { Text(label, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AuraColors.EmeraldDim, selectedLabelColor = AuraColors.Emerald)
                    )
                }
            }
            HorizontalDivider(color = AuraColors.Border)
            SettingSwitchRow(
                title = "22 kHz Ultrasonic Noise Filter",
                subtitle = "Removes ultrasonic DAC imaging noise from high-rate masters & DSD.",
                checked = dspSettings.ultrasonicFilterEnabled,
                onCheckedChange = { v -> onUpdateDsp { it.copy(ultrasonicFilterEnabled = v, bitPerfectMode = if (v) false else it.bitPerfectMode) } },
                accent = AuraColors.Emerald
            )
            HorizontalDivider(color = AuraColors.Border)
            Text("DSP Engine Precision Mode", style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.5.sp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ResampleQuality.entries.forEach { rq ->
                    val sel = dspSettings.resampleQuality == rq
                    FilterChip(
                        selected = sel,
                        onClick = { onUpdateDsp { it.copy(resampleQuality = rq, ultrasonicFilterEnabled = if (rq == ResampleQuality.STUDIO) true else it.ultrasonicFilterEnabled) } },
                        shape = RoundedCornerShape(50),
                        leadingIcon = if (sel) {{ Icon(Icons.Rounded.Check, null, tint = AuraColors.Gold, modifier = Modifier.size(14.dp)) }} else null,
                        label = { Text(rq.label, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AuraColors.GoldDim, selectedLabelColor = AuraColors.Gold)
                    )
                }
            }
            Text(dspSettings.resampleQuality.description, style = MaterialTheme.typography.bodySmall)
            HorizontalDivider(color = AuraColors.Border)
            SettingSwitchRow(
                title = "Low-Jitter PLL Clock Discipline",
                subtitle = "Engages steady rate-lock telemetry badge & disciplined buffering on USB DAC.",
                checked = dspSettings.lowJitterPllEnabled,
                onCheckedChange = { v -> onUpdateDsp { it.copy(lowJitterPllEnabled = v) } },
                accent = AuraColors.Emerald
            )
            HorizontalDivider(color = AuraColors.Border)
            SettingSwitchRow(
                title = "Analog Meter Peak Hold",
                subtitle = "Retains transient peak & dynamic crest indicators clearly.",
                checked = dspSettings.peakHoldEnabled,
                onCheckedChange = { v -> onUpdateDsp { it.copy(peakHoldEnabled = v) } },
                accent = AuraColors.Cyan
            )
        }

        // ═══ PRO USB DAC SUITE C: MASTERING DESK & TIME ALIGNMENT ═══
        val masterCount = listOf(
            kotlin.math.abs(dspSettings.midGainDb) > 0.05f,
            kotlin.math.abs(dspSettings.sideGainDb) > 0.05f,
            dspSettings.channelDelayUs != 0
        ).count { it }
        RtfAccordionCard(
            title = "MASTERING DESK & TIME ALIGNMENT",
            subtitle = "Mid/Side Matrix Trim • L/R Microsecond Delay Alignment",
            activeCount = masterCount,
            accent = AuraColors.Emerald,
            initiallyExpanded = false
        ) {
            Text(
                text = String.format("M/S Mid Center Trim (Vocals / Kick): %+.1f dB", dspSettings.midGainDb),
                style = MonoStyle.copy(fontSize = 11.5.sp, color = AuraColors.Emerald)
            )
            Slider(
                value = dspSettings.midGainDb,
                onValueChange = { v ->
                    val s = kotlin.math.round(v * 2f) / 2f
                    onUpdateDsp { it.copy(midGainDb = s.coerceIn(-3f, 3f), bitPerfectMode = if (kotlin.math.abs(s) > 0.05f) false else it.bitPerfectMode) }
                },
                valueRange = -3f..3f,
                colors = SliderDefaults.colors(thumbColor = AuraColors.Emerald, activeTrackColor = AuraColors.Emerald)
            )
            Text(
                text = String.format("M/S Side Width Trim (Instruments): %+.1f dB", dspSettings.sideGainDb),
                style = MonoStyle.copy(fontSize = 11.5.sp, color = AuraColors.Cyan)
            )
            Slider(
                value = dspSettings.sideGainDb,
                onValueChange = { v ->
                    val s = kotlin.math.round(v * 2f) / 2f
                    onUpdateDsp { it.copy(sideGainDb = s.coerceIn(-3f, 3f), bitPerfectMode = if (kotlin.math.abs(s) > 0.05f) false else it.bitPerfectMode) }
                },
                valueRange = -3f..3f,
                colors = SliderDefaults.colors(thumbColor = AuraColors.Cyan, activeTrackColor = AuraColors.Cyan)
            )
            Text(
                text = "L/R Time Alignment Delay: ${if (dspSettings.channelDelayUs > 0) "Delay L +${dspSettings.channelDelayUs} µs" else if (dspSettings.channelDelayUs < 0) "Delay R +${-dspSettings.channelDelayUs} µs" else "0 µs (Centered)"}",
                style = MonoStyle.copy(fontSize = 11.5.sp, color = Color(0xFFF2C977))
            )
            Slider(
                value = dspSettings.channelDelayUs.toFloat(),
                onValueChange = { v ->
                    val snapped = ((v / 25f).toInt() * 25).coerceIn(-500, 500)
                    onUpdateDsp { it.copy(channelDelayUs = snapped, bitPerfectMode = if (snapped != 0) false else it.bitPerfectMode) }
                },
                valueRange = -500f..500f,
                colors = SliderDefaults.colors(thumbColor = Color(0xFFF2C977), activeTrackColor = Color(0xFFF2C977))
            )
        }

        // Reset Audio Settings & Creator Showcase Glass Card
        GlassCard(
            cornerRadius = 22.dp,
            tint = AuraColors.Gold,
            borderTint = AuraColors.Gold,
            elevated = true,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Full uncropped portrait glass frame (1024x577 native ratio — face, body & bike clearly visible!)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF0A0E18),
                    border = BorderStroke(
                        1.0.dp,
                        com.auradac.player.ui.theme.glassBorderBrush(AuraColors.Gold, 0.65f, 0.16f)
                    ),
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1024f / 577f)
                        .liquidTouch(pressedScale = 0.97f) { showCreatorPhotoDialog = true }
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = R.drawable.creator_photo),
                            contentDescription = "ByRaghu Sound",
                            contentScale = ContentScale.Crop,
                            alignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize()
                        )
                        // Subtle bottom glass scrim for crisp credit legibility without covering face or body
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color(0xBB050810))
                                    )
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "ByRaghu Sound",
                                    style = MonoStyle.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AuraColors.Gold
                                    )
                                )
                                SpecBadge(
                                    text = "CREATOR",
                                    accent = AuraColors.Cyan,
                                    background = Color(0xAA0A1020)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("GramoFi v2.7.0", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        Text(
                            "Created by ByRaghu Sound",
                            style = MonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AuraColors.Gold)
                        )
                        Text(
                            "Liquid Glass Hi-Fi • 42+ Pro DAC Suite • Hi-Res Upsampler",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    val resetSrc = remember { MutableInteractionSource() }
                    OutlinedButton(
                        onClick = {
                            onResetDefaults()
                            resetTick = true
                        },
                        interactionSource = resetSrc,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, if (resetTick) AuraColors.Emerald else AuraColors.Cyan.copy(alpha = 0.6f)),
                        modifier = Modifier.bouncyPress(resetSrc, 0.89f)
                    ) {
                        if (resetTick) {
                            Icon(Icons.Rounded.CheckCircle, null, tint = AuraColors.Emerald, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reset ✓", fontSize = 11.5.sp, color = AuraColors.Emerald)
                        } else {
                            Text("Reset Audio", fontSize = 11.5.sp, color = AuraColors.Cyan)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(168.dp))
    }

    if (showCreatorPhotoDialog) {
        Dialog(
            onDismissRequest = { showCreatorPhotoDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xE804060D))
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.2.dp, AuraColors.Gold.copy(alpha = 0.65f)),
                        shadowElevation = 24.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1024f / 577f)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.creator_photo),
                            contentDescription = "ByRaghu Sound Full Photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Text(
                        "ByRaghu Sound",
                        style = MaterialTheme.typography.titleLarge.copy(color = AuraColors.Gold, fontWeight = FontWeight.Bold)
                    )
                    Text(
                        "GramoFi v2.7.0 • Glass & Retro Decks, AMOLED Glass & Pro USB DAC",
                        style = MaterialTheme.typography.bodySmall,
                        color = AuraColors.TextSecondary
                    )
                    com.auradac.player.ui.theme.LiquidGlassCircleButton(
                        onClick = { showCreatorPhotoDialog = false },
                        size = 44.dp
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun RtfAccordionCard(
    title: String,
    subtitle: String,
    activeCount: Int,
    accent: Color,
    initiallyExpanded: Boolean = false,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    GlassCard(
        cornerRadius = 20.dp,
        tint = if (activeCount > 0) accent else Color.White,
        borderTint = if (activeCount > 0 || expanded) accent else Color.White,
        elevated = expanded,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidTouch(pressedScale = 0.97f) { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = accent,
                                letterSpacing = 0.8.sp
                            )
                        )
                        if (activeCount > 0) {
                            SpecBadge(
                                text = "$activeCount ON",
                                accent = accent,
                                background = accent.copy(alpha = 0.18f)
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                        color = AuraColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            androidx.compose.animation.AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    content = content
                )
            }
        }
    }
}

@Composable
private fun SignalNodeRow(label: String, detail: String, color: Color) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(96.dp))
        Text(detail, style = MonoStyle.copy(fontSize = 11.5.sp, color = color), modifier = Modifier.weight(1f))
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    accent: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .liquidTouch(pressedScale = 0.98f) { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = accent, checkedTrackColor = accent.copy(alpha = 0.35f))
        )
    }
}

@Composable
private fun ParametricEqTab(
    dspSettings: DspSettings,
    presets: List<EqPreset>,
    onSetDspEnabled: (Boolean) -> Unit,
    onUpdateDsp: ((DspSettings) -> DspSettings) -> Unit,
    onUpdateBand: (Int, (ParametricBand) -> ParametricBand) -> Unit,
    onApplyPreset: (EqPreset) -> Unit,
    onSaveCustomPreset: (String) -> Unit
) {
    var selectedBandIndex by remember { mutableIntStateOf(0) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var presetNameInput by remember { mutableStateOf("") }
    val selectedBand = dspSettings.bands.getOrNull(selectedBandIndex) ?: dspSettings.bands.first()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (dspSettings.bitPerfectMode && !dspSettings.enabled) {
            Surface(
                color = AuraColors.EmeraldDim.copy(alpha = 0.65f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(0.75.dp, AuraColors.Emerald.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.WarningAmber, null, tint = AuraColors.Emerald, modifier = Modifier.size(20.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("EQ Bypassed in Bit-Perfect Mode", style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.5.sp))
                        Text("Switch to 64-bit DSP mode to activate Parametric EQ & Crossfeed.", style = MaterialTheme.typography.bodySmall)
                    }
                    Button(
                        onClick = { onSetDspEnabled(true) },
                        colors = ButtonDefaults.buttonColors(containerColor = AuraColors.Gold)
                    ) { Text("Enable EQ", fontSize = 12.sp) }
                }
            }
        } else {
            Surface(
                color = AuraColors.Surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(0.6.dp, AuraColors.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = if (dspSettings.enabled) AuraColors.Gold else AuraColors.TextMuted, modifier = Modifier.size(18.dp))
                        Text(
                            if (dspSettings.enabled) "Parametric EQ Active (${dspSettings.activePresetName})" else "EQ Disabled",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.5.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (dspSettings.enabled) {
                            val eqDisSrc = remember { MutableInteractionSource() }
                            OutlinedButton(
                                onClick = {
                                    onSetDspEnabled(false)
                                    presets.firstOrNull { it.name == "Flat" }?.let { flat ->
                                        onUpdateDsp { it.copy(enabled = false, activePresetName = "Flat", preampDb = 0f, bands = flat.bands) }
                                    }
                                },
                                interactionSource = eqDisSrc,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, AuraColors.Rose.copy(alpha = 0.7f)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.bouncyPress(eqDisSrc, 0.89f)
                            ) {
                                Text("Disable", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AuraColors.Rose)
                            }
                        }
                        Switch(
                            checked = dspSettings.enabled,
                            onCheckedChange = onSetDspEnabled,
                            colors = SwitchDefaults.colors(checkedThumbColor = AuraColors.Gold, checkedTrackColor = AuraColors.GoldDim)
                        )
                    }
                }
            }
        }

        Surface(
            color = AuraColors.Surface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(0.7.dp, AuraColors.Border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("FREQUENCY RESPONSE (20 Hz – 20 kHz)", style = MaterialTheme.typography.labelMedium, color = AuraColors.TextMuted)
                    Text("+12 / -12 dB", style = MonoStyle.copy(fontSize = 10.sp, color = AuraColors.TextMuted))
                }
                Spacer(Modifier.height(8.dp))
                FrequencyResponseCurve(
                    bands = dspSettings.bands,
                    selectedIndex = selectedBandIndex,
                    enabled = dspSettings.enabled,
                    modifier = Modifier.fillMaxWidth().height(145.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            presets.forEach { preset ->
                val isSelected = dspSettings.activePresetName == preset.name && (preset.name == "Flat" || dspSettings.enabled)
                val pSrc = remember { MutableInteractionSource() }
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        if (isSelected && preset.name != "Flat") {
                            presets.firstOrNull { it.name == "Flat" }?.let { flat ->
                                onUpdateDsp { it.copy(enabled = false, activePresetName = "Flat", preampDb = 0f, bands = flat.bands) }
                            } ?: onSetDspEnabled(false)
                        } else {
                            onApplyPreset(preset)
                        }
                    },
                    interactionSource = pSrc,
                    leadingIcon = if (isSelected) {{ Icon(Icons.Rounded.Check, null, modifier = Modifier.size(16.dp)) }} else null,
                    label = { Text(preset.name, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AuraColors.GoldDim,
                        selectedLabelColor = AuraColors.Gold,
                        selectedLeadingIconColor = AuraColors.Gold
                    ),
                    modifier = Modifier.bouncyPress(pSrc, 0.90f)
                )
            }
            OutlinedButton(onClick = { showSaveDialog = true }) {
                Icon(Icons.Rounded.BookmarkAdd, null, tint = AuraColors.Cyan, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Save", color = AuraColors.Cyan, fontSize = 12.sp)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            dspSettings.bands.forEachIndexed { idx, band ->
                val selected = idx == selectedBandIndex
                Surface(
                    color = if (selected) AuraColors.GoldDim else AuraColors.Surface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        if (selected) 1.dp else 0.5.dp,
                        if (selected) AuraColors.Gold else AuraColors.Border
                    ),
                    modifier = Modifier.clickable { selectedBandIndex = idx }
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "B${idx + 1} ${band.type.shortLabel}",
                            style = MonoStyle.copy(fontSize = 9.5.sp, color = if (selected) AuraColors.Gold else AuraColors.TextMuted)
                        )
                        Text(
                            formatFreq(band.frequencyHz),
                            style = MonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AuraColors.TextPrimary)
                        )
                        Text(
                            String.format("%+.1f", band.gainDb),
                            style = MonoStyle.copy(fontSize = 10.sp, color = if (band.gainDb > 0) AuraColors.Gold else if (band.gainDb < 0) AuraColors.Cyan else AuraColors.TextSecondary)
                        )
                    }
                }
            }
        }

        GlassCard(
            cornerRadius = 20.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Band ${selectedBandIndex + 1} • ${selectedBand.type.label}",
                        style = MaterialTheme.typography.titleMedium,
                        color = AuraColors.Gold
                    )
                    Switch(
                        checked = selectedBand.enabled,
                        onCheckedChange = { en -> onUpdateBand(selectedBandIndex) { it.copy(enabled = en) } },
                        colors = SwitchDefaults.colors(checkedThumbColor = AuraColors.Gold, checkedTrackColor = AuraColors.GoldDim)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EqFilterType.entries.forEach { ft ->
                        val isSelected = selectedBand.type == ft
                        FilterChip(
                            selected = isSelected,
                            onClick = { onUpdateBand(selectedBandIndex) { it.copy(type = ft) } },
                            shape = RoundedCornerShape(50),
                            leadingIcon = if (isSelected) {{ Icon(Icons.Rounded.Check, null, modifier = Modifier.size(16.dp)) }} else null,
                            label = { Text(ft.shortLabel, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AuraColors.CyanDim,
                                selectedLabelColor = AuraColors.Cyan,
                                selectedLeadingIconColor = AuraColors.Cyan
                            )
                        )
                    }
                }

                val logMin = ln(20f)
                val logMax = ln(20000f)
                val freqNorm = ((ln(selectedBand.frequencyHz.coerceIn(20f, 20000f)) - logMin) / (logMax - logMin)).coerceIn(0f, 1f)
                SliderLabel("Frequency", formatFreq(selectedBand.frequencyHz))
                Slider(
                    value = freqNorm,
                    onValueChange = { t ->
                        val hz = kotlin.math.exp(logMin + t * (logMax - logMin))
                        onUpdateBand(selectedBandIndex) { it.copy(frequencyHz = hz) }
                    },
                    colors = SliderDefaults.colors(thumbColor = AuraColors.Cyan, activeTrackColor = AuraColors.Cyan)
                )

                SliderLabel("Gain", String.format("%+.1f dB", selectedBand.gainDb))
                Slider(
                    value = selectedBand.gainDb,
                    onValueChange = { g -> onUpdateBand(selectedBandIndex) { it.copy(gainDb = g) } },
                    valueRange = -12f..12f,
                    colors = SliderDefaults.colors(thumbColor = AuraColors.Gold, activeTrackColor = AuraColors.Gold)
                )

                SliderLabel("Q Factor (Bandwidth)", String.format("%.2f", selectedBand.q))
                Slider(
                    value = selectedBand.q,
                    onValueChange = { q -> onUpdateBand(selectedBandIndex) { it.copy(q = q) } },
                    valueRange = 0.25f..12f,
                    colors = SliderDefaults.colors(thumbColor = AuraColors.Emerald, activeTrackColor = AuraColors.Emerald)
                )
            }
        }

        GlassCard(
            cornerRadius = 20.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("MASTER DSP STAGE", style = MaterialTheme.typography.labelMedium, color = AuraColors.Cyan)
                SettingSwitchRow(
                    title = "Auto-Preamp Headroom",
                    subtitle = "Automatically attenuates peak boost + 0.5 dB safety margin to prevent distortion.",
                    checked = dspSettings.autoPreamp,
                    onCheckedChange = { a -> onUpdateDsp { it.copy(autoPreamp = a) } },
                    accent = AuraColors.Emerald
                )
                SliderLabel("Manual Preamp", String.format("%+.1f dB", dspSettings.preampDb))
                Slider(
                    value = dspSettings.preampDb,
                    onValueChange = { p -> onUpdateDsp { it.copy(preampDb = p, bitPerfectMode = if (kotlin.math.abs(p) > 0.05f) false else it.bitPerfectMode) } },
                    valueRange = -12f..6f,
                    colors = SliderDefaults.colors(thumbColor = AuraColors.Gold, activeTrackColor = AuraColors.Gold)
                )
                SliderLabel(
                    "Channel Balance",
                    when {
                        dspSettings.balance < -0.02f -> String.format("L %.0f%%", -dspSettings.balance * 100)
                        dspSettings.balance > 0.02f -> String.format("R %.0f%%", dspSettings.balance * 100)
                        else -> "Center"
                    }
                )
                Slider(
                    value = dspSettings.balance,
                    onValueChange = { b -> onUpdateDsp { it.copy(balance = b, bitPerfectMode = if (kotlin.math.abs(b) > 0.02f) false else it.bitPerfectMode) } },
                    valueRange = -1f..1f,
                    colors = SliderDefaults.colors(thumbColor = AuraColors.Cyan, activeTrackColor = AuraColors.Cyan)
                )
                HorizontalDivider(color = AuraColors.Border)
                SettingSwitchRow(
                    title = "Headphone Crossfeed",
                    subtitle = "Natural speaker-like stereo blending — works independently even with EQ off.",
                    checked = dspSettings.crossfeedEnabled,
                    onCheckedChange = { c -> onUpdateDsp { it.copy(crossfeedEnabled = c, bitPerfectMode = if (c) false else it.bitPerfectMode) } },
                    accent = AuraColors.Cyan
                )
                if (dspSettings.crossfeedEnabled) {
                    SliderLabel("Crossfeed Strength", "${(dspSettings.crossfeedStrength * 100).toInt()}%")
                    Slider(
                        value = dspSettings.crossfeedStrength,
                        onValueChange = { v -> onUpdateDsp { it.copy(crossfeedStrength = v, bitPerfectMode = false) } },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(thumbColor = AuraColors.Cyan, activeTrackColor = AuraColors.Cyan)
                    )
                }
            }
        }

        Spacer(Modifier.height(168.dp))
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = AuraColors.SurfaceElevated,
            title = { Text("Save Custom EQ Preset") },
            text = {
                OutlinedTextField(
                    value = presetNameInput,
                    onValueChange = { presetNameInput = it },
                    label = { Text("Preset name (e.g. IEM Reference)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (presetNameInput.isNotBlank()) {
                            onSaveCustomPreset(presetNameInput)
                            presetNameInput = ""
                        }
                        showSaveDialog = false
                    }
                ) { Text("Save", color = AuraColors.Gold) }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancel", color = AuraColors.TextSecondary) }
            }
        )
    }
}

@Composable
private fun SliderLabel(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = AuraColors.TextSecondary)
        Text(value, style = MonoStyle.copy(fontSize = 11.5.sp, color = AuraColors.TextPrimary))
    }
}

@Composable
private fun FrequencyResponseCurve(
    bands: List<ParametricBand>,
    selectedIndex: Int,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val midY = h / 2f
        val logMin = ln(20.0)
        val logMax = ln(20000.0)

        fun freqToX(f: Double): Float = (((ln(f.coerceIn(20.0, 20000.0)) - logMin) / (logMax - logMin)) * w).toFloat()
        fun dbToY(db: Float): Float = midY - (db.coerceIn(-12f, 12f) / 12f) * (h * 0.44f)

        listOf(50.0, 100.0, 250.0, 500.0, 1000.0, 2000.0, 5000.0, 10000.0).forEach { f ->
            val x = freqToX(f)
            drawLine(AuraColors.Border.copy(alpha = 0.55f), Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
        }
        listOf(-6f, 0f, 6f).forEach { db ->
            val y = dbToY(db)
            drawLine(
                color = if (db == 0f) AuraColors.TextMuted.copy(alpha = 0.5f) else AuraColors.Border.copy(alpha = 0.4f),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = if (db == 0f) 1.5f else 1f,
                pathEffect = if (db != 0f) PathEffect.dashPathEffect(floatArrayOf(6f, 6f)) else null
            )
        }

        val curvePath = Path()
        val fillPath = Path()
        val steps = 96
        for (i in 0..steps) {
            val t = i.toDouble() / steps
            val f = 20.0 * (20000.0 / 20.0).pow(t)
            val db = AudioDspProcessor.evaluateMagnitudeDb(bands, f, 96000.0)
            val x = (t * w).toFloat()
            val y = dbToY(db)
            if (i == 0) {
                curvePath.moveTo(x, y)
                fillPath.moveTo(x, midY)
                fillPath.lineTo(x, y)
            } else {
                curvePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(w, midY)
        fillPath.close()

        val curveColor = if (enabled) AuraColors.Gold else AuraColors.TextMuted
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                listOf(curveColor.copy(alpha = 0.25f), Color.Transparent)
            )
        )
        drawPath(
            path = curvePath,
            color = curveColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )

        bands.forEachIndexed { idx, band ->
            val x = freqToX(band.frequencyHz.toDouble())
            val y = dbToY(band.gainDb)
            val isSel = idx == selectedIndex
            drawCircle(
                color = if (isSel) AuraColors.Cyan else if (band.enabled) curveColor else AuraColors.TextMuted,
                radius = if (isSel) 6.dp.toPx() else 3.5.dp.toPx(),
                center = Offset(x, y)
            )
            if (isSel) {
                drawCircle(
                    color = AuraColors.Cyan.copy(alpha = 0.25f),
                    radius = 12.dp.toPx(),
                    center = Offset(x, y)
                )
            }
        }
    }
}

private fun formatFreq(hz: Float): String = when {
    hz >= 1000f -> String.format("%.1fk", hz / 1000f).replace(".0k", "k")
    else -> "${hz.toInt()} Hz"
}
