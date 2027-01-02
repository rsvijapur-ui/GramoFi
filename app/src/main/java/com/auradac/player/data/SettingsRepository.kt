package com.auradac.player.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.auradac.player.audio.model.BitDepthPreference
import com.auradac.player.audio.model.DacBufferProfile
import com.auradac.player.audio.model.DacDeviceProfile
import com.auradac.player.audio.model.DacPerformanceMode
import com.auradac.player.audio.model.DigitalFilterMode
import com.auradac.player.audio.model.DitherMode
import com.auradac.player.audio.model.DspSettings
import com.auradac.player.audio.model.EqFilterType
import com.auradac.player.audio.model.EqPreset
import com.auradac.player.audio.model.GainStageMode
import com.auradac.player.audio.model.ParametricBand
import com.auradac.player.audio.model.ReplayGainMode
import com.auradac.player.audio.model.SampleRatePolicy
import com.auradac.player.audio.model.VolumeControlMode
import com.auradac.player.audio.model.defaultEqBands
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.auraDataStore by preferencesDataStore(name = "auradac_prefs")

data class SavedPlaybackState(
    val queueTrackIds: List<Long> = emptyList(),
    val currentTrackId: Long = -1L,
    val positionMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = 0
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val DSP_SETTINGS = stringPreferencesKey("dsp_settings_json")
        val CUSTOM_PRESETS = stringPreferencesKey("custom_eq_presets_json")
        val PLAYBACK_STATE = stringPreferencesKey("playback_state_json")
        val DAC_PROFILES = stringPreferencesKey("dac_profiles_json")
        val SCAN_FILTER_VERSION = intPreferencesKey("scan_filter_version")
        val DARK_SWIPE_DISCLAIMER_SEEN = androidx.datastore.preferences.core.booleanPreferencesKey("dark_swipe_disclaimer_seen")
    }

    companion object {
        const val CURRENT_SCAN_FILTER_VERSION = 4
    }

    val darkSwipeDisclaimerSeenFlow: Flow<Boolean> = context.auraDataStore.data.map { prefs ->
        prefs[Keys.DARK_SWIPE_DISCLAIMER_SEEN] ?: false
    }

    suspend fun markDarkSwipeDisclaimerSeen() {
        context.auraDataStore.edit { it[Keys.DARK_SWIPE_DISCLAIMER_SEEN] = true }
    }

    val dspSettingsFlow: Flow<DspSettings> = context.auraDataStore.data.map { prefs ->
        val raw = prefs[Keys.DSP_SETTINGS]
        if (raw.isNullOrBlank()) DspSettings() else decodeDspSettings(raw)
    }

    val customPresetsFlow: Flow<List<EqPreset>> = context.auraDataStore.data.map { prefs ->
        val raw = prefs[Keys.CUSTOM_PRESETS]
        if (raw.isNullOrBlank()) emptyList() else decodePresets(raw)
    }

    val dacProfilesFlow: Flow<Map<String, DacDeviceProfile>> = context.auraDataStore.data.map { prefs ->
        decodeDacProfiles(prefs[Keys.DAC_PROFILES])
    }

    suspend fun needsMusicFilterRescan(): Boolean {
        val v = context.auraDataStore.data.first()[Keys.SCAN_FILTER_VERSION] ?: 0
        return v < CURRENT_SCAN_FILTER_VERSION
    }

    suspend fun markMusicFilterRescanDone() {
        context.auraDataStore.edit { it[Keys.SCAN_FILTER_VERSION] = CURRENT_SCAN_FILTER_VERSION }
    }

    suspend fun saveDspSettings(settings: DspSettings) {
        context.auraDataStore.edit { prefs ->
            prefs[Keys.DSP_SETTINGS] = encodeDspSettings(settings)
        }
    }

    suspend fun saveCustomPresets(presets: List<EqPreset>) {
        context.auraDataStore.edit { prefs ->
            prefs[Keys.CUSTOM_PRESETS] = encodePresets(presets)
        }
    }

    suspend fun saveDacProfile(profile: DacDeviceProfile) {
        val existing = decodeDacProfiles(context.auraDataStore.data.first()[Keys.DAC_PROFILES]).toMutableMap()
        existing[profile.vidPid] = profile
        val arr = JSONArray()
        existing.values.forEach { p ->
            arr.put(JSONObject().apply {
                put("vidPid", p.vidPid)
                put("name", p.name)
                put("bitPerfectMode", p.bitPerfectMode)
                put("dopEnabled", p.dopEnabled)
                put("bufferProfile", p.bufferProfile.name)
                put("gainStageMode", p.gainStageMode.name)
                put("digitalFilterMode", p.digitalFilterMode.name)
                put("punchModeEnabled", p.punchModeEnabled)
                put("clarityModeEnabled", p.clarityModeEnabled)
                put("stereoWidthPercent", p.stereoWidthPercent)
                put("ditherMode", p.ditherMode.name)
                put("performanceMode", p.performanceMode.name)
            })
        }
        context.auraDataStore.edit { it[Keys.DAC_PROFILES] = arr.toString() }
    }

    suspend fun getDacProfile(vidPid: String): DacDeviceProfile? =
        decodeDacProfiles(context.auraDataStore.data.first()[Keys.DAC_PROFILES])[vidPid]

    private fun decodeDacProfiles(raw: String?): Map<String, DacDeviceProfile> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val arr = JSONArray(raw)
            val map = linkedMapOf<String, DacDeviceProfile>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val id = o.optString("vidPid")
                if (id.isBlank()) continue
                map[id] = DacDeviceProfile(
                    vidPid = id,
                    name = o.optString("name", "USB DAC"),
                    bitPerfectMode = o.optBoolean("bitPerfectMode", true),
                    dopEnabled = o.optBoolean("dopEnabled", true),
                    bufferProfile = runCatching { DacBufferProfile.valueOf(o.optString("bufferProfile", "SAFE_ANTI_DROP")) }
                        .getOrDefault(DacBufferProfile.SAFE_ANTI_DROP),
                    gainStageMode = runCatching { GainStageMode.valueOf(o.optString("gainStageMode", "STANDARD")) }
                        .getOrDefault(GainStageMode.STANDARD),
                    digitalFilterMode = runCatching { DigitalFilterMode.valueOf(o.optString("digitalFilterMode", "LINEAR_FAST")) }
                        .getOrDefault(DigitalFilterMode.LINEAR_FAST),
                    punchModeEnabled = o.optBoolean("punchModeEnabled", false),
                    clarityModeEnabled = o.optBoolean("clarityModeEnabled", false),
                    stereoWidthPercent = o.optInt("stereoWidthPercent", 100).coerceIn(50, 150),
                    ditherMode = runCatching { DitherMode.valueOf(o.optString("ditherMode", "TPDF")) }
                        .getOrDefault(DitherMode.TPDF),
                    performanceMode = runCatching { DacPerformanceMode.valueOf(o.optString("performanceMode", "BALANCED")) }
                        .getOrDefault(DacPerformanceMode.BALANCED)
                )
            }
            map
        }.getOrDefault(emptyMap())
    }

    suspend fun loadPlaybackState(): SavedPlaybackState {
        val raw = context.auraDataStore.data.first()[Keys.PLAYBACK_STATE] ?: return SavedPlaybackState()
        return runCatching {
            val obj = JSONObject(raw)
            val arr = obj.optJSONArray("queue") ?: JSONArray()
            val ids = List(arr.length()) { arr.getLong(it) }
            SavedPlaybackState(
                queueTrackIds = ids,
                currentTrackId = obj.optLong("currentId", -1L),
                positionMs = obj.optLong("posMs", 0L),
                shuffleEnabled = obj.optBoolean("shuffle", false),
                repeatMode = obj.optInt("repeat", 0)
            )
        }.getOrDefault(SavedPlaybackState())
    }

    suspend fun savePlaybackState(state: SavedPlaybackState) {
        val obj = JSONObject().apply {
            val arr = JSONArray()
            state.queueTrackIds.forEach { arr.put(it) }
            put("queue", arr)
            put("currentId", state.currentTrackId)
            put("posMs", state.positionMs)
            put("shuffle", state.shuffleEnabled)
            put("repeat", state.repeatMode)
        }
        context.auraDataStore.edit { prefs ->
            prefs[Keys.PLAYBACK_STATE] = obj.toString()
        }
    }

    private fun encodeDspSettings(s: DspSettings): String = JSONObject().apply {
        put("enabled", s.enabled)
        put("bitPerfectMode", s.bitPerfectMode)
        put("dopEnabled", s.dopEnabled)
        put("dsdTargetSampleRate", s.dsdTargetSampleRate)
        put("dsdGainDb", s.dsdGainDb.toDouble())
        put("ditherEnabled", s.ditherEnabled)
        put("ditherMode", s.ditherMode.name)
        put("preampDb", s.preampDb.toDouble())
        put("autoPreamp", s.autoPreamp)
        put("softLimiterEnabled", s.softLimiterEnabled)
        put("truePeakLimiterEnabled", s.truePeakLimiterEnabled)
        put("subBassGuardEnabled", s.subBassGuardEnabled)
        put("punchModeEnabled", s.punchModeEnabled)
        put("clarityModeEnabled", s.clarityModeEnabled)
        put("stereoWidthPercent", s.stereoWidthPercent)
        put("bassMonoAnchorEnabled", s.bassMonoAnchorEnabled)
        put("dcBlockerEnabled", s.dcBlockerEnabled)
        put("antiPopRampEnabled", s.antiPopRampEnabled)
        put("balance", s.balance.toDouble())
        put("crossfeedEnabled", s.crossfeedEnabled)
        put("crossfeedStrength", s.crossfeedStrength.toDouble())
        put("digitalFilterMode", s.digitalFilterMode.name)
        put("gainStageMode", s.gainStageMode.name)
        put("tubeWarmthPercent", s.tubeWarmthPercent)
        put("sibilanceGuardEnabled", s.sibilanceGuardEnabled)
        put("harmonicAirEnabled", s.harmonicAirEnabled)
        put("dacFullPowerEnabled", s.dacFullPowerEnabled)
        put("spatialMode", s.spatialMode.name)
        put("spatialStrengthPercent", s.spatialStrengthPercent)
        put("phaseInvert", s.phaseInvert)
        put("swapChannels", s.swapChannels)
        put("monoSum", s.monoSum)
        put("subSonicFreqHz", s.subSonicFreqHz)
        put("ultrasonicFilterEnabled", s.ultrasonicFilterEnabled)
        put("loudnessContourEnabled", s.loudnessContourEnabled)
        put("nightDrcEnabled", s.nightDrcEnabled)
        put("vocalFocusEnabled", s.vocalFocusEnabled)
        put("vinylWarmthEnabled", s.vinylWarmthEnabled)
        put("tiltEqDb", s.tiltEqDb.toDouble())
        put("transientPunchPercent", s.transientPunchPercent)
        put("bassHarmonicsPercent", s.bassHarmonicsPercent)
        put("roomAmbienceMode", s.roomAmbienceMode.name)
        put("midGainDb", s.midGainDb.toDouble())
        put("sideGainDb", s.sideGainDb.toDouble())
        put("channelDelayUs", s.channelDelayUs)
        put("polarityMode", s.polarityMode.name)
        put("channelRouteMode", s.channelRouteMode.name)
        put("lowJitterPllEnabled", s.lowJitterPllEnabled)
        put("resampleQuality", s.resampleQuality.name)
        put("peakHoldEnabled", s.peakHoldEnabled)
        put("hiResUpsampleEnabled", s.hiResUpsampleEnabled)
        put("hiResUpsampleTargetHz", s.hiResUpsampleTargetHz)
        put("deClipperEnabled", s.deClipperEnabled)
        put("exciterPercent", s.exciterPercent)
        put("haasDepthPercent", s.haasDepthPercent)
        put("boxCutEnabled", s.boxCutEnabled)
        put("dynamicBassPercent", s.dynamicBassPercent)
        put("safeHearingDb", s.safeHearingDb)
        put("usbHighPriorityEnabled", s.usbHighPriorityEnabled)
        put("rememberPerDacProfile", s.rememberPerDacProfile)
        put("autoScreenOffGesture", s.autoScreenOffGesture)
        put("glassClarityPercent", s.glassClarityPercent)
        put("liquidRefractionEnabled", s.liquidRefractionEnabled)
        put("glassTintTheme", s.glassTintTheme)
        put("displayGlassMode", s.displayGlassMode)
        put("btUpscaleMode", s.btUpscaleMode.name)
        put("btUpscaleStrengthPercent", s.btUpscaleStrengthPercent)
        put("detailRestorePercent", s.detailRestorePercent)
        put("binauralFocusEnabled", s.binauralFocusEnabled)
        put("replayGainMode", s.replayGainMode.name)
        put("replayGainPreampDb", s.replayGainPreampDb.toDouble())
        put("crossfadeSeconds", s.crossfadeSeconds.toDouble())
        put("gaplessEnabled", s.gaplessEnabled)
        put("bufferProfile", s.bufferProfile.name)
        put("performanceMode", s.performanceMode.name)
        put("sampleRatePolicy", s.sampleRatePolicy.name)
        put("bitDepthPreference", s.bitDepthPreference.name)
        put("autoPauseOnDacUnplug", s.autoPauseOnDacUnplug)
        put("autoResumeOnDacPlug", s.autoResumeOnDacPlug)
        put("volumeMode", s.volumeMode.name)
        put("softwareVolumeDb", s.softwareVolumeDb.toDouble())
        put("maxVolumeLimitPercent", s.maxVolumeLimitPercent)
        put("isMuted", s.isMuted)
        put("activePresetName", s.activePresetName)
        put("bands", encodeBands(s.bands))
    }.toString()

    private fun decodeDspSettings(raw: String): DspSettings = runCatching {
        val o = JSONObject(raw)
        DspSettings(
            enabled = o.optBoolean("enabled", false),
            bitPerfectMode = o.optBoolean("bitPerfectMode", true),
            dopEnabled = o.optBoolean("dopEnabled", true),
            dsdTargetSampleRate = o.optInt("dsdTargetSampleRate", 88200),
            dsdGainDb = o.optDouble("dsdGainDb", 3.0).toFloat(),
            ditherEnabled = o.optBoolean("ditherEnabled", true),
            ditherMode = runCatching { DitherMode.valueOf(o.optString("ditherMode", "TPDF")) }
                .getOrDefault(DitherMode.TPDF),
            preampDb = o.optDouble("preampDb", 0.0).toFloat(),
            autoPreamp = o.optBoolean("autoPreamp", true),
            softLimiterEnabled = o.optBoolean("softLimiterEnabled", true),
            truePeakLimiterEnabled = o.optBoolean("truePeakLimiterEnabled", true),
            subBassGuardEnabled = o.optBoolean("subBassGuardEnabled", true),
            punchModeEnabled = o.optBoolean("punchModeEnabled", false),
            clarityModeEnabled = o.optBoolean("clarityModeEnabled", false),
            stereoWidthPercent = o.optInt("stereoWidthPercent", 100).coerceIn(50, 150),
            bassMonoAnchorEnabled = o.optBoolean("bassMonoAnchorEnabled", true),
            dcBlockerEnabled = o.optBoolean("dcBlockerEnabled", true),
            antiPopRampEnabled = o.optBoolean("antiPopRampEnabled", true),
            balance = o.optDouble("balance", 0.0).toFloat(),
            crossfeedEnabled = o.optBoolean("crossfeedEnabled", false),
            crossfeedStrength = o.optDouble("crossfeedStrength", 0.35).toFloat(),
            digitalFilterMode = runCatching { DigitalFilterMode.valueOf(o.optString("digitalFilterMode", "LINEAR_FAST")) }
                .getOrDefault(DigitalFilterMode.LINEAR_FAST),
            gainStageMode = runCatching { GainStageMode.valueOf(o.optString("gainStageMode", "STANDARD")) }
                .getOrDefault(GainStageMode.STANDARD),
            tubeWarmthPercent = o.optInt("tubeWarmthPercent", 0).coerceIn(0, 40),
            sibilanceGuardEnabled = o.optBoolean("sibilanceGuardEnabled", false),
            harmonicAirEnabled = o.optBoolean("harmonicAirEnabled", false),
            dacFullPowerEnabled = o.optBoolean("dacFullPowerEnabled", false),
            spatialMode = runCatching {
                com.auradac.player.audio.model.SpatialAudioMode.valueOf(o.optString("spatialMode", "OFF"))
            }.getOrDefault(com.auradac.player.audio.model.SpatialAudioMode.OFF),
            spatialStrengthPercent = o.optInt("spatialStrengthPercent", 75).coerceIn(20, 100),
            phaseInvert = o.optBoolean("phaseInvert", false),
            swapChannels = o.optBoolean("swapChannels", false),
            monoSum = o.optBoolean("monoSum", false),
            subSonicFreqHz = o.optInt("subSonicFreqHz", 0).coerceIn(0, 80),
            ultrasonicFilterEnabled = o.optBoolean("ultrasonicFilterEnabled", false),
            loudnessContourEnabled = o.optBoolean("loudnessContourEnabled", false),
            nightDrcEnabled = o.optBoolean("nightDrcEnabled", false),
            vocalFocusEnabled = o.optBoolean("vocalFocusEnabled", false),
            vinylWarmthEnabled = o.optBoolean("vinylWarmthEnabled", false),
            tiltEqDb = o.optDouble("tiltEqDb", 0.0).toFloat().coerceIn(-3f, 3f),
            transientPunchPercent = o.optInt("transientPunchPercent", 0).coerceIn(0, 100),
            bassHarmonicsPercent = o.optInt("bassHarmonicsPercent", 0).coerceIn(0, 100),
            roomAmbienceMode = runCatching {
                com.auradac.player.audio.model.RoomAmbienceMode.valueOf(o.optString("roomAmbienceMode", "OFF"))
            }.getOrDefault(com.auradac.player.audio.model.RoomAmbienceMode.OFF),
            midGainDb = o.optDouble("midGainDb", 0.0).toFloat().coerceIn(-3f, 3f),
            sideGainDb = o.optDouble("sideGainDb", 0.0).toFloat().coerceIn(-3f, 3f),
            channelDelayUs = o.optInt("channelDelayUs", 0).coerceIn(-500, 500),
            polarityMode = runCatching {
                com.auradac.player.audio.model.PolarityMode.valueOf(o.optString("polarityMode", "NORMAL"))
            }.getOrDefault(com.auradac.player.audio.model.PolarityMode.NORMAL),
            channelRouteMode = runCatching {
                com.auradac.player.audio.model.ChannelRouteMode.valueOf(o.optString("channelRouteMode", "STEREO"))
            }.getOrDefault(com.auradac.player.audio.model.ChannelRouteMode.STEREO),
            lowJitterPllEnabled = o.optBoolean("lowJitterPllEnabled", true),
            resampleQuality = runCatching {
                com.auradac.player.audio.model.ResampleQuality.valueOf(o.optString("resampleQuality", "HIGH"))
            }.getOrDefault(com.auradac.player.audio.model.ResampleQuality.HIGH),
            peakHoldEnabled = o.optBoolean("peakHoldEnabled", true),
            hiResUpsampleEnabled = o.optBoolean("hiResUpsampleEnabled", true),
            hiResUpsampleTargetHz = o.optInt("hiResUpsampleTargetHz", 0),
            deClipperEnabled = o.optBoolean("deClipperEnabled", true),
            exciterPercent = o.optInt("exciterPercent", 0).coerceIn(0, 100),
            haasDepthPercent = o.optInt("haasDepthPercent", 0).coerceIn(0, 100),
            boxCutEnabled = o.optBoolean("boxCutEnabled", false),
            dynamicBassPercent = o.optInt("dynamicBassPercent", 0).coerceIn(0, 100),
            safeHearingDb = o.optInt("safeHearingDb", 0).coerceIn(-6, 0),
            usbHighPriorityEnabled = o.optBoolean("usbHighPriorityEnabled", true),
            rememberPerDacProfile = o.optBoolean("rememberPerDacProfile", true),
            autoScreenOffGesture = o.optBoolean("autoScreenOffGesture", true),
            glassClarityPercent = o.optInt("glassClarityPercent", 45).coerceIn(10, 100),
            liquidRefractionEnabled = o.optBoolean("liquidRefractionEnabled", true),
            glassTintTheme = o.optInt("glassTintTheme", 0).coerceIn(0, 3),
            displayGlassMode = o.optInt("displayGlassMode", 0).coerceIn(0, 2),
            btUpscaleMode = runCatching {
                com.auradac.player.audio.model.BtUpscaleMode.valueOf(o.optString("btUpscaleMode", "AUTO"))
            }.getOrDefault(com.auradac.player.audio.model.BtUpscaleMode.AUTO),
            btUpscaleStrengthPercent = o.optInt("btUpscaleStrengthPercent", 80).coerceIn(20, 100),
            detailRestorePercent = o.optInt("detailRestorePercent", 0).coerceIn(0, 100),
            binauralFocusEnabled = o.optBoolean("binauralFocusEnabled", false),
            replayGainMode = runCatching { ReplayGainMode.valueOf(o.optString("replayGainMode", "OFF")) }
                .getOrDefault(ReplayGainMode.OFF),
            replayGainPreampDb = o.optDouble("replayGainPreampDb", 0.0).toFloat(),
            crossfadeSeconds = o.optDouble("crossfadeSeconds", 0.0).toFloat(),
            gaplessEnabled = o.optBoolean("gaplessEnabled", true),
            bufferProfile = runCatching { DacBufferProfile.valueOf(o.optString("bufferProfile", "SAFE_ANTI_DROP")) }
                .getOrDefault(DacBufferProfile.SAFE_ANTI_DROP),
            performanceMode = runCatching { DacPerformanceMode.valueOf(o.optString("performanceMode", "BALANCED")) }
                .getOrDefault(DacPerformanceMode.BALANCED),
            sampleRatePolicy = runCatching { SampleRatePolicy.valueOf(o.optString("sampleRatePolicy", "NATIVE_MATCH")) }
                .getOrDefault(SampleRatePolicy.NATIVE_MATCH),
            bitDepthPreference = runCatching { BitDepthPreference.valueOf(o.optString("bitDepthPreference", "AUTO_NATIVE")) }
                .getOrDefault(BitDepthPreference.AUTO_NATIVE),
            autoPauseOnDacUnplug = o.optBoolean("autoPauseOnDacUnplug", true),
            autoResumeOnDacPlug = o.optBoolean("autoResumeOnDacPlug", false),
            volumeMode = runCatching { VolumeControlMode.valueOf(o.optString("volumeMode", "SYSTEM")) }
                .getOrDefault(VolumeControlMode.SYSTEM),
            softwareVolumeDb = o.optDouble("softwareVolumeDb", 0.0).toFloat().coerceIn(-60f, 0f),
            maxVolumeLimitPercent = o.optInt("maxVolumeLimitPercent", 100).coerceIn(40, 100),
            isMuted = o.optBoolean("isMuted", false),
            activePresetName = o.optString("activePresetName", "Flat"),
            bands = o.optJSONArray("bands")?.let { decodeBands(it) } ?: defaultEqBands()
        )
    }.getOrDefault(DspSettings())

    private fun encodeBands(bands: List<ParametricBand>): JSONArray = JSONArray().apply {
        bands.forEach { b ->
            put(JSONObject().apply {
                put("index", b.index)
                put("enabled", b.enabled)
                put("type", b.type.name)
                put("freq", b.frequencyHz.toDouble())
                put("gain", b.gainDb.toDouble())
                put("q", b.q.toDouble())
            })
        }
    }

    private fun decodeBands(arr: JSONArray): List<ParametricBand> {
        val list = mutableListOf<ParametricBand>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val t = runCatching { EqFilterType.valueOf(o.optString("type", "PEAK")) }
                .getOrDefault(EqFilterType.PEAK)
            list.add(
                ParametricBand(
                    index = o.optInt("index", i),
                    enabled = o.optBoolean("enabled", true),
                    type = t,
                    frequencyHz = o.optDouble("freq", 1000.0).toFloat(),
                    gainDb = o.optDouble("gain", 0.0).toFloat(),
                    q = o.optDouble("q", 1.41).toFloat()
                )
            )
        }
        return if (list.size == 10) list else defaultEqBands()
    }

    private fun encodePresets(presets: List<EqPreset>): String = JSONArray().apply {
        presets.forEach { p ->
            put(JSONObject().apply {
                put("name", p.name)
                put("preamp", p.preampDb.toDouble())
                put("bands", encodeBands(p.bands))
            })
        }
    }.toString()

    private fun decodePresets(raw: String): List<EqPreset> = runCatching {
        val arr = JSONArray(raw)
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            EqPreset(
                name = o.optString("name", "Custom ${i + 1}"),
                isBuiltIn = false,
                preampDb = o.optDouble("preamp", 0.0).toFloat(),
                bands = o.optJSONArray("bands")?.let { decodeBands(it) } ?: defaultEqBands()
            )
        }
    }.getOrDefault(emptyList())
}
