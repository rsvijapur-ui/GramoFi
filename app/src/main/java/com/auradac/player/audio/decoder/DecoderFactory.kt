package com.auradac.player.audio.decoder

import android.content.Context
import com.auradac.player.audio.model.AudioFormatType

object DecoderFactory {
    fun open(
        context: Context,
        uriString: String,
        format: AudioFormatType,
        knownBitDepth: Int = 16,
        preserveRawPcm: Boolean = true,
        useDopForDsd: Boolean = false,
        dsdTargetPcmRateHz: Int = 88200,
        dsdGainDb: Float = 3f
    ): HiResAudioDecoder = when (format) {
        AudioFormatType.WAV -> {
            val src = FileChannelSource.openUri(context, uriString)
            WavDecoder(src, preserveRawPcm = preserveRawPcm)
        }
        AudioFormatType.AIFF -> {
            val src = FileChannelSource.openUri(context, uriString)
            AiffDecoder(src)
        }
        AudioFormatType.DSF, AudioFormatType.DFF -> {
            val src = FileChannelSource.openUri(context, uriString)
            DsdDecoder(
                source = src,
                useDop = useDopForDsd,
                targetPcmRateHz = dsdTargetPcmRateHz,
                dsdGainDb = dsdGainDb
            )
        }
        else -> {
            MediaCodecDecoder(
                context = context,
                uriString = uriString,
                formatLabel = format.label,
                knownBitDepth = knownBitDepth,
                preserveRawPcm = preserveRawPcm
            )
        }
    }
}
