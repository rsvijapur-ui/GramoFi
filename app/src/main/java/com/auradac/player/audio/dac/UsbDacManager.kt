package com.auradac.player.audio.dac

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioMixerAttributes
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class UsbDacInfo(
    val connected: Boolean = false,
    val productName: String = "No USB DAC",
    val manufacturerName: String = "",
    val vendorId: Int = 0,
    val productId: Int = 0,
    val uacVersion: String = "—",
    val isoSyncMode: String = "—",
    val isoOutInterval: Int = 0,
    val interfaceCount: Int = 0,
    val isoOutMaxPacketSize: Int = 0,
    val hasUsbPermission: Boolean = false,
    val supportsBitPerfectApi: Boolean = false,
    val bitPerfectFormatsCount: Int = 0,
    val supportsDop: Boolean = false,
    val hardwareMaxSampleRateHz: Int = 0,
    val hardwareMaxBitDepth: Int = 0,
    val supportedSampleRates: List<Int> = emptyList(),
    val supportedBitDepths: List<Int> = emptyList(),
    val maxChannels: Int = 2,
    val activeAudioDeviceName: String = "Internal Speaker",
    val activeDeviceTypeLabel: String = "Built-in",
    val activeMixerBehaviorLabel: String = "System Mixer",
    val isBluetoothConnected: Boolean = false,
    val connectedBtName: String = ""
) {
    val vidPidHex: String
        get() = if (vendorId == 0 && productId == 0) "—" else String.format("%04X:%04X", vendorId, productId)
}

/**
 * Parses USB Audio Class (UAC 1.0 & UAC 2.0) raw descriptors including isochronous OUT endpoint
 * details, monitors hot-plug events, manages USB host permissions, and negotiates Android 14+
 * MIXER_BEHAVIOR_BIT_PERFECT attributes on connected USB DACs.
 */
class UsbDacManager(private val context: Context) {

    companion object {
        const val ACTION_USB_PERMISSION = "com.byraghu.gramofi.USB_PERMISSION"
        private val STANDARD_RATES = listOf(44100, 48000, 88200, 96000, 176400, 192000, 352800, 384000)
    }

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager

    private val _dacInfo = MutableStateFlow(UsbDacInfo())
    val dacInfo: StateFlow<UsbDacInfo> = _dacInfo.asStateFlow()

    @Volatile
    private var currentUsbAudioDevice: AudioDeviceInfo? = null
    @Volatile
    private var activeBitPerfectDevice: AudioDeviceInfo? = null
    @Volatile
    private var activeAudioAttributes: AudioAttributes? = null
    @Volatile
    private var wasConnected: Boolean = false

    private var onDeviceChangedCallback: ((dacPluggedIn: Boolean, dacUnplugged: Boolean) -> Unit)? = null
    private var isStarted: Boolean = false

    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            handleDeviceTopologyChange()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            handleDeviceTopologyChange()
        }
    }

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.action) {
                ACTION_USB_PERMISSION,
                UsbManager.ACTION_USB_DEVICE_ATTACHED,
                UsbManager.ACTION_USB_DEVICE_DETACHED -> handleDeviceTopologyChange()
            }
        }
    }

    private fun handleDeviceTopologyChange() {
        val prev = wasConnected
        refreshDevices()
        val now = _dacInfo.value.connected
        onDeviceChangedCallback?.invoke(!prev && now, prev && !now)
    }

    fun start(onDeviceChanged: (dacPluggedIn: Boolean, dacUnplugged: Boolean) -> Unit) {
        this.onDeviceChangedCallback = onDeviceChanged
        if (isStarted) {
            refreshDevices()
            return
        }
        isStarted = true
        audioManager.registerAudioDeviceCallback(audioDeviceCallback, null)
        val filter = IntentFilter().apply {
            addAction(ACTION_USB_PERMISSION)
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(usbReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(usbReceiver, filter)
        }
        refreshDevices()
        wasConnected = _dacInfo.value.connected
    }

    fun stop() {
        clearBitPerfectMixer()
        if (isStarted) {
            runCatching { audioManager.unregisterAudioDeviceCallback(audioDeviceCallback) }
            runCatching { context.unregisterReceiver(usbReceiver) }
            isStarted = false
        }
        onDeviceChangedCallback = null
    }

    fun forceResync() {
        clearBitPerfectMixer()
        refreshDevices()
        onDeviceChangedCallback?.invoke(false, false)
    }

    fun getPreferredUsbAudioDevice(): AudioDeviceInfo? = currentUsbAudioDevice

    fun getSystemVolumeFraction(): Float {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        return (cur.toFloat() / max.toFloat()).coerceIn(0f, 1f)
    }

    fun getSystemMaxSteps(): Int = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)

    fun setSystemVolumeFraction(fraction: Float) {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = kotlin.math.round(fraction.coerceIn(0f, 1f) * max).toInt().coerceIn(0, max)
        runCatching {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        }
    }

    fun stepSystemVolume(deltaSteps: Int) {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val target = (cur + deltaSteps).coerceIn(0, max)
        runCatching {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        }
    }

    fun requestUsbPermission() {
        val mgr = usbManager ?: return
        val usbDev = findFirstUsbAudioDevice(mgr) ?: return
        if (mgr.hasPermission(usbDev)) {
            refreshDevices()
            return
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val permIntent = Intent(ACTION_USB_PERMISSION).setPackage(context.packageName)
        val pi = PendingIntent.getBroadcast(context, 0, permIntent, flags)
        runCatching { mgr.requestPermission(usbDev, pi) }
    }

    fun refreshDevices() {
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val usbAudioOut = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_USB_ACCESSORY
        }
        currentUsbAudioDevice = usbAudioOut

        val btOut = outputs.firstOrNull { dev ->
            dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && dev.type == AudioDeviceInfo.TYPE_BLE_SPEAKER) ||
                dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
        }
        val primaryOut = usbAudioOut
            ?: outputs.firstOrNull { it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET }
            ?: btOut
            ?: outputs.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
        val isBtActive = (primaryOut != null && primaryOut === btOut)
        val btDeviceName = btOut?.productName?.toString()?.takeIf { it.isNotBlank() } ?: if (btOut != null) "Bluetooth Audio" else ""

        val deviceTypeLabel = when {
            primaryOut?.type == AudioDeviceInfo.TYPE_USB_DEVICE || primaryOut?.type == AudioDeviceInfo.TYPE_USB_HEADSET -> "USB DAC"
            primaryOut?.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || primaryOut?.type == AudioDeviceInfo.TYPE_WIRED_HEADSET -> "3.5mm Wired"
            isBtActive -> "Bluetooth"
            primaryOut?.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Speaker"
            else -> "System"
        }

        val mgr = usbManager
        val usbHostDev = mgr?.let { findFirstUsbAudioDevice(it) }
        val hasPerm = usbHostDev != null && mgr.hasPermission(usbHostDev)

        val parsedRates = linkedSetOf<Int>()
        val parsedBits = linkedSetOf<Int>()
        var uacVer = "—"
        var isoSync = "—"
        var isoInterval = 0
        var maxCh = 2
        var isoMaxPacket = 0

        if (usbAudioOut != null) {
            usbAudioOut.sampleRates.filter { it > 0 }.forEach { parsedRates.add(it) }
            usbAudioOut.encodings.forEach { enc ->
                when (enc) {
                    AudioFormat.ENCODING_PCM_16BIT -> parsedBits.add(16)
                    AudioFormat.ENCODING_PCM_24BIT_PACKED -> parsedBits.add(24)
                    AudioFormat.ENCODING_PCM_32BIT -> parsedBits.add(32)
                    AudioFormat.ENCODING_PCM_FLOAT -> parsedBits.add(32)
                }
            }
            if (usbAudioOut.channelCounts.isNotEmpty()) {
                maxCh = usbAudioOut.channelCounts.maxOrNull() ?: 2
            }
        }

        if (usbHostDev != null && hasPerm) {
            runCatching {
                val conn = mgr.openDevice(usbHostDev)
                if (conn != null) {
                    try {
                        val raw = conn.rawDescriptors
                        if (raw != null && raw.isNotEmpty()) {
                            val desc = parseUacDescriptors(raw)
                            if (desc.uacVersion != "—") uacVer = desc.uacVersion
                            if (desc.isoSyncMode != "—") isoSync = desc.isoSyncMode
                            isoInterval = desc.isoOutInterval
                            parsedRates.addAll(desc.sampleRates)
                            parsedBits.addAll(desc.bitDepths)
                            if (desc.maxChannels > maxCh) maxCh = desc.maxChannels
                            isoMaxPacket = desc.isoOutMaxPacketSize
                        }
                    } finally {
                        conn.close()
                    }
                }
            }
        }

        var supportsBitPerfect = false
        var bitPerfectCount = 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && usbAudioOut != null) {
            runCatching {
                val attrsList = audioManager.getSupportedMixerAttributes(usbAudioOut)
                val bpList = attrsList.filter {
                    it.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT
                }
                supportsBitPerfect = bpList.isNotEmpty()
                bitPerfectCount = bpList.size
                bpList.forEach { attr ->
                    val fmt = attr.format
                    if (fmt.sampleRate > 0) parsedRates.add(fmt.sampleRate)
                    when (fmt.encoding) {
                        AudioFormat.ENCODING_PCM_16BIT -> parsedBits.add(16)
                        AudioFormat.ENCODING_PCM_24BIT_PACKED -> parsedBits.add(24)
                        AudioFormat.ENCODING_PCM_32BIT -> parsedBits.add(32)
                    }
                }
            }
        }

        val connected = usbAudioOut != null || usbHostDev != null
        wasConnected = connected
        val displayProduct = usbHostDev?.productName?.takeIf { it.isNotBlank() }
            ?: usbAudioOut?.productName?.toString()?.takeIf { it.isNotBlank() }
            ?: if (connected) "USB Audio DAC" else "No USB DAC"

        val supportsDop = connected && (24 in parsedBits || 32 in parsedBits) &&
            (parsedRates.any { it >= 176400 } || supportsBitPerfect)

        val finalRates = if (parsedRates.isEmpty() && primaryOut != null) {
            primaryOut.sampleRates.filter { it > 0 }.sorted()
        } else {
            parsedRates.sorted()
        }
        val finalBits = parsedBits.sorted().ifEmpty { if (connected) listOf(16, 24) else listOf(16) }

        _dacInfo.value = UsbDacInfo(
            connected = connected,
            productName = displayProduct,
            manufacturerName = usbHostDev?.manufacturerName ?: "",
            vendorId = usbHostDev?.vendorId ?: 0,
            productId = usbHostDev?.productId ?: 0,
            uacVersion = if (uacVer != "—") uacVer else if (connected) "UAC Detected" else "—",
            isoSyncMode = isoSync,
            isoOutInterval = isoInterval,
            interfaceCount = usbHostDev?.interfaceCount ?: 0,
            isoOutMaxPacketSize = isoMaxPacket,
            hasUsbPermission = hasPerm,
            supportsBitPerfectApi = supportsBitPerfect,
            bitPerfectFormatsCount = bitPerfectCount,
            supportsDop = supportsDop,
            hardwareMaxSampleRateHz = finalRates.maxOrNull() ?: 0,
            hardwareMaxBitDepth = finalBits.maxOrNull() ?: 16,
            supportedSampleRates = finalRates.ifEmpty { if (connected) listOf(44100, 48000, 96000) else emptyList() },
            supportedBitDepths = finalBits,
            maxChannels = maxCh,
            activeAudioDeviceName = primaryOut?.productName?.toString()?.takeIf { it.isNotBlank() }
                ?: if (deviceTypeLabel == "Speaker") "Internal Speaker" else deviceTypeLabel,
            activeDeviceTypeLabel = deviceTypeLabel,
            activeMixerBehaviorLabel = when {
                activeBitPerfectDevice != null -> "Bit-Perfect Exclusive"
                usbAudioOut != null -> "Direct USB"
                isBtActive -> "Bluetooth TWS Ready"
                else -> "System Mixer"
            },
            isBluetoothConnected = isBtActive,
            connectedBtName = btDeviceName
        )
    }

    fun tryEngageBitPerfect(
        audioAttributes: AudioAttributes,
        desiredRateHz: Int,
        desiredBitDepth: Int
    ): NegotiatedFormat? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return null
        val dev = currentUsbAudioDevice ?: return null
        return runCatching {
            val supported = audioManager.getSupportedMixerAttributes(dev)
                .filter { it.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT }
            if (supported.isEmpty()) return null

            val desiredEncoding = bitDepthToEncoding(desiredBitDepth)
            val exact = supported.firstOrNull {
                it.format.sampleRate == desiredRateHz && it.format.encoding == desiredEncoding
            }
            val sameRateBestDepth = supported
                .filter { it.format.sampleRate == desiredRateHz }
                .maxByOrNull { encodingRank(it.format.encoding) }
            val nearestRate = supported
                .minByOrNull { kotlin.math.abs(it.format.sampleRate - desiredRateHz) }

            val chosen = exact ?: sameRateBestDepth ?: nearestRate ?: return null
            val ok = audioManager.setPreferredMixerAttributes(audioAttributes, dev, chosen)
            if (ok) {
                activeBitPerfectDevice = dev
                activeAudioAttributes = audioAttributes
                _dacInfo.value = _dacInfo.value.copy(activeMixerBehaviorLabel = "Bit-Perfect Exclusive")
                NegotiatedFormat(
                    sampleRateHz = chosen.format.sampleRate,
                    encoding = chosen.format.encoding,
                    bitDepth = encodingToBitDepth(chosen.format.encoding),
                    isBitPerfect = true,
                    device = dev
                )
            } else null
        }.getOrNull()
    }

    fun clearBitPerfectMixer() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val dev = activeBitPerfectDevice
            val attrs = activeAudioAttributes
            if (dev != null && attrs != null) {
                runCatching { audioManager.clearPreferredMixerAttributes(attrs, dev) }
            }
        }
        activeBitPerfectDevice = null
        activeAudioAttributes = null
        _dacInfo.value = _dacInfo.value.copy(
            activeMixerBehaviorLabel = if (currentUsbAudioDevice != null) "Direct USB" else "System Mixer"
        )
    }

    data class NegotiatedFormat(
        val sampleRateHz: Int,
        val encoding: Int,
        val bitDepth: Int,
        val isBitPerfect: Boolean,
        val device: AudioDeviceInfo?
    )

    private fun bitDepthToEncoding(bits: Int): Int = when {
        bits >= 32 -> AudioFormat.ENCODING_PCM_32BIT
        bits >= 24 -> AudioFormat.ENCODING_PCM_24BIT_PACKED
        else -> AudioFormat.ENCODING_PCM_16BIT
    }

    private fun encodingToBitDepth(enc: Int): Int = when (enc) {
        AudioFormat.ENCODING_PCM_32BIT, AudioFormat.ENCODING_PCM_FLOAT -> 32
        AudioFormat.ENCODING_PCM_24BIT_PACKED -> 24
        else -> 16
    }

    private fun encodingRank(enc: Int): Int = when (enc) {
        AudioFormat.ENCODING_PCM_32BIT -> 4
        AudioFormat.ENCODING_PCM_24BIT_PACKED -> 3
        AudioFormat.ENCODING_PCM_FLOAT -> 2
        AudioFormat.ENCODING_PCM_16BIT -> 1
        else -> 0
    }

    private fun findFirstUsbAudioDevice(mgr: UsbManager): UsbDevice? {
        return mgr.deviceList.values.firstOrNull { device ->
            (0 until device.interfaceCount).any { idx ->
                val intf = device.getInterface(idx)
                intf.interfaceClass == UsbConstants.USB_CLASS_AUDIO
            }
        }
    }

    private data class ParsedUac(
        val uacVersion: String,
        val isoSyncMode: String,
        val isoOutInterval: Int,
        val sampleRates: Set<Int>,
        val bitDepths: Set<Int>,
        val maxChannels: Int,
        val isoOutMaxPacketSize: Int
    )

    private fun parseUacDescriptors(raw: ByteArray): ParsedUac {
        var i = 0
        var uacVer = "UAC 1.0"
        var isoSyncMode = "—"
        var isoOutInterval = 0
        val rates = linkedSetOf<Int>()
        val bits = linkedSetOf<Int>()
        var maxCh = 2
        var isoOutMaxPacket = 0
        var currentIsAudioStreaming = false

        while (i + 2 <= raw.size) {
            val len = raw[i].toInt() and 0xFF
            if (len < 2 || i + len > raw.size) break
            val type = raw[i + 1].toInt() and 0xFF

            when (type) {
                0x04 -> { // INTERFACE descriptor
                    if (len >= 9) {
                        val intfClass = raw[i + 5].toInt() and 0xFF
                        val intfSub = raw[i + 6].toInt() and 0xFF
                        val intfProto = raw[i + 7].toInt() and 0xFF
                        currentIsAudioStreaming = (intfClass == 0x01 && intfSub == 0x02)
                        if (intfClass == 0x01 && intfProto == 0x20) {
                            uacVer = "UAC 2.0"
                        }
                    }
                }
                0x05 -> { // ENDPOINT descriptor
                    if (currentIsAudioStreaming && len >= 7) {
                        val epAddr = raw[i + 2].toInt() and 0xFF
                        val attr = raw[i + 3].toInt() and 0xFF
                        val isOut = (epAddr and 0x80) == 0
                        val isIso = (attr and 0x03) == 0x01
                        if (isOut && isIso) {
                            val maxPkt = (raw[i + 4].toInt() and 0xFF) or ((raw[i + 5].toInt() and 0xFF) shl 8)
                            if (maxPkt > isoOutMaxPacket) {
                                isoOutMaxPacket = maxPkt
                                isoOutInterval = raw[i + 6].toInt() and 0xFF
                                isoSyncMode = when ((attr ushr 2) and 0x03) {
                                    0x01 -> "Async"
                                    0x02 -> "Adaptive"
                                    0x03 -> "Sync"
                                    else -> "None"
                                }
                            }
                        }
                    }
                }
                0x24 -> { // CS_INTERFACE
                    if (currentIsAudioStreaming && len >= 6) {
                        val subType = raw[i + 2].toInt() and 0xFF
                        if (subType == 0x02) { // FORMAT_TYPE
                            val fmtType = raw[i + 3].toInt() and 0xFF
                            if (fmtType == 0x01) { // FORMAT_TYPE_I
                                if (uacVer == "UAC 2.0" && len >= 6) {
                                    val subSlot = raw[i + 4].toInt() and 0xFF
                                    val bitRes = raw[i + 5].toInt() and 0xFF
                                    if (bitRes in listOf(16, 24, 32)) bits.add(bitRes)
                                    else if (subSlot in listOf(2, 3, 4)) bits.add(subSlot * 8)
                                } else if (len >= 8) {
                                    val nrCh = raw[i + 4].toInt() and 0xFF
                                    if (nrCh in 1..8 && nrCh > maxCh) maxCh = nrCh
                                    val bitRes = raw[i + 6].toInt() and 0xFF
                                    if (bitRes in listOf(16, 24, 32)) bits.add(bitRes)
                                    val samFreqType = raw[i + 7].toInt() and 0xFF
                                    if (samFreqType == 0 && len >= 14) {
                                        val low = readU24LE(raw, i + 8)
                                        val high = readU24LE(raw, i + 11)
                                        STANDARD_RATES.filter { it in low..high }.forEach { rates.add(it) }
                                    } else {
                                        for (s in 0 until samFreqType) {
                                            val off = i + 8 + s * 3
                                            if (off + 3 <= i + len) {
                                                val r = readU24LE(raw, off)
                                                if (r in 8000..768000) rates.add(r)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            i += len
        }
        if (uacVer == "UAC 2.0" && rates.isEmpty()) {
            rates.addAll(STANDARD_RATES)
        }
        return ParsedUac(uacVer, isoSyncMode, isoOutInterval, rates, bits, maxCh, isoOutMaxPacket)
    }

    private fun readU24LE(b: ByteArray, o: Int): Int =
        (b[o].toInt() and 0xFF) or
            ((b[o + 1].toInt() and 0xFF) shl 8) or
            ((b[o + 2].toInt() and 0xFF) shl 16)
}
