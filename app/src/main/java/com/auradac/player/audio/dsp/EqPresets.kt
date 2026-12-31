package com.auradac.player.audio.dsp

import com.auradac.player.audio.model.EqFilterType
import com.auradac.player.audio.model.EqPreset
import com.auradac.player.audio.model.ParametricBand
import com.auradac.player.audio.model.defaultEqBands

object EqPresets {
    val builtIn: List<EqPreset> = listOf(
        EqPreset(
            name = "Flat",
            preampDb = 0f,
            bands = defaultEqBands()
        ),
        EqPreset(
            name = "CCA PLA13 Planar",
            preampDb = -3.2f,
            bands = listOf(
                ParametricBand(0, true, EqFilterType.LOW_SHELF, 31f, 0.8f, 0.71f),
                ParametricBand(1, true, EqFilterType.PEAK, 63f, 1.4f, 1.1f),
                ParametricBand(2, true, EqFilterType.PEAK, 125f, 0.6f, 1.3f),
                ParametricBand(3, true, EqFilterType.PEAK, 250f, -1.0f, 1.4f),
                ParametricBand(4, true, EqFilterType.PEAK, 500f, 1.2f, 1.1f),
                ParametricBand(5, true, EqFilterType.PEAK, 1000f, 1.4f, 1.2f),
                ParametricBand(6, true, EqFilterType.PEAK, 2000f, 0.4f, 1.4f),
                ParametricBand(7, true, EqFilterType.PEAK, 4000f, -1.4f, 1.6f),
                ParametricBand(8, true, EqFilterType.PEAK, 8000f, -2.8f, 2.2f),
                ParametricBand(9, true, EqFilterType.HIGH_SHELF, 16000f, 1.4f, 0.71f)
            )
        ),
        EqPreset(
            name = "Tabla & Jhenkar Punch",
            preampDb = -2.0f,
            bands = listOf(
                ParametricBand(0, true, EqFilterType.HIGH_PASS, 28f, 0f, 0.71f),
                ParametricBand(1, true, EqFilterType.PEAK, 65f, 1.2f, 1.2f),
                ParametricBand(2, true, EqFilterType.PEAK, 125f, 1.8f, 1.5f),
                ParametricBand(3, true, EqFilterType.PEAK, 250f, -1.0f, 1.4f),
                ParametricBand(4, true, EqFilterType.PEAK, 1200f, 0.8f, 1.4f),
                ParametricBand(5, true, EqFilterType.PEAK, 3000f, 2.2f, 1.4f),
                ParametricBand(6, true, EqFilterType.PEAK, 5800f, 1.6f, 1.6f),
                ParametricBand(7, true, EqFilterType.PEAK, 9500f, 2.4f, 1.3f),
                ParametricBand(8, true, EqFilterType.PEAK, 12500f, 1.8f, 1.3f),
                ParametricBand(9, true, EqFilterType.HIGH_SHELF, 14500f, 2.0f, 0.71f)
            )
        ),
        EqPreset(
            name = "Planar IEM Clarity",
            preampDb = -2.0f,
            bands = listOf(
                ParametricBand(0, true, EqFilterType.HIGH_PASS, 28f, 0f, 0.71f),
                ParametricBand(1, true, EqFilterType.PEAK, 68f, 1.2f, 1.2f),
                ParametricBand(2, true, EqFilterType.PEAK, 130f, 1.4f, 1.5f),
                ParametricBand(3, true, EqFilterType.PEAK, 260f, -0.8f, 1.4f),
                ParametricBand(4, true, EqFilterType.PEAK, 1100f, 0.4f, 1.41f),
                ParametricBand(5, true, EqFilterType.PEAK, 2900f, 1.8f, 1.5f),
                ParametricBand(6, true, EqFilterType.PEAK, 5000f, 1.2f, 1.8f),
                ParametricBand(7, true, EqFilterType.PEAK, 7200f, -0.4f, 3.0f),
                ParametricBand(8, true, EqFilterType.PEAK, 10500f, 1.8f, 1.3f),
                ParametricBand(9, true, EqFilterType.HIGH_SHELF, 14500f, 2.0f, 0.71f)
            )
        ),
        EqPreset(
            name = "Planar Reference",
            preampDb = -1.5f,
            bands = listOf(
                ParametricBand(0, true, EqFilterType.HIGH_PASS, 25f, 0f, 0.71f),
                ParametricBand(1, true, EqFilterType.PEAK, 80f, 0.8f, 1.2f),
                ParametricBand(2, true, EqFilterType.PEAK, 220f, -0.6f, 1.4f),
                ParametricBand(3, true, EqFilterType.PEAK, 500f, 0f, 1.41f),
                ParametricBand(4, true, EqFilterType.PEAK, 1000f, 0.3f, 1.41f),
                ParametricBand(5, true, EqFilterType.PEAK, 2600f, 1.2f, 1.5f),
                ParametricBand(6, true, EqFilterType.PEAK, 4800f, 0.8f, 1.8f),
                ParametricBand(7, true, EqFilterType.PEAK, 8500f, 1.0f, 1.6f),
                ParametricBand(8, true, EqFilterType.PEAK, 12000f, 1.2f, 1.4f),
                ParametricBand(9, true, EqFilterType.HIGH_SHELF, 15500f, 1.4f, 0.71f)
            )
        ),
        EqPreset(
            name = "Harman Target",
            preampDb = -3.5f,
            bands = listOf(
                ParametricBand(0, true, EqFilterType.LOW_SHELF, 40f, 3.5f, 0.71f),
                ParametricBand(1, true, EqFilterType.PEAK, 80f, 1.5f, 1.0f),
                ParametricBand(2, true, EqFilterType.PEAK, 220f, -1.2f, 1.2f),
                ParametricBand(3, true, EqFilterType.PEAK, 450f, -0.5f, 1.5f),
                ParametricBand(4, true, EqFilterType.PEAK, 1000f, 0f, 1.41f),
                ParametricBand(5, true, EqFilterType.PEAK, 2500f, 2.0f, 1.6f),
                ParametricBand(6, true, EqFilterType.PEAK, 4500f, 1.2f, 1.8f),
                ParametricBand(7, true, EqFilterType.PEAK, 7000f, -1.0f, 3.0f),
                ParametricBand(8, true, EqFilterType.PEAK, 10000f, 1.0f, 1.4f),
                ParametricBand(9, true, EqFilterType.HIGH_SHELF, 14000f, 1.5f, 0.71f)
            )
        ),
        EqPreset(
            name = "Audiophile Warm",
            preampDb = -2.5f,
            bands = listOf(
                ParametricBand(0, true, EqFilterType.LOW_SHELF, 60f, 2.2f, 0.71f),
                ParametricBand(1, true, EqFilterType.PEAK, 120f, 1.8f, 1.1f),
                ParametricBand(2, true, EqFilterType.PEAK, 250f, 1.2f, 1.2f),
                ParametricBand(3, true, EqFilterType.PEAK, 500f, 0.3f, 1.4f),
                ParametricBand(4, true, EqFilterType.PEAK, 1000f, 0f, 1.41f),
                ParametricBand(5, true, EqFilterType.PEAK, 2400f, -0.6f, 1.5f),
                ParametricBand(6, true, EqFilterType.PEAK, 4500f, -1.2f, 1.6f),
                ParametricBand(7, true, EqFilterType.PEAK, 7500f, -1.5f, 2.0f),
                ParametricBand(8, true, EqFilterType.PEAK, 11000f, -0.5f, 1.4f),
                ParametricBand(9, true, EqFilterType.HIGH_SHELF, 15000f, 0.5f, 0.71f)
            )
        ),
        EqPreset(
            name = "Vocal Clarity",
            preampDb = -2.5f,
            bands = listOf(
                ParametricBand(0, true, EqFilterType.LOW_SHELF, 55f, -1.5f, 0.71f),
                ParametricBand(1, true, EqFilterType.PEAK, 130f, -1.0f, 1.2f),
                ParametricBand(2, true, EqFilterType.PEAK, 260f, -0.8f, 1.4f),
                ParametricBand(3, true, EqFilterType.PEAK, 600f, 0.6f, 1.4f),
                ParametricBand(4, true, EqFilterType.PEAK, 1200f, 1.8f, 1.5f),
                ParametricBand(5, true, EqFilterType.PEAK, 2500f, 2.6f, 1.4f),
                ParametricBand(6, true, EqFilterType.PEAK, 4200f, 1.5f, 1.6f),
                ParametricBand(7, true, EqFilterType.PEAK, 6500f, -0.8f, 2.5f),
                ParametricBand(8, true, EqFilterType.PEAK, 10000f, 0.8f, 1.4f),
                ParametricBand(9, true, EqFilterType.HIGH_SHELF, 14000f, 1.2f, 0.71f)
            )
        ),
        EqPreset(
            name = "Deep Sub-Bass",
            preampDb = -5.5f,
            bands = listOf(
                ParametricBand(0, true, EqFilterType.LOW_SHELF, 38f, 5.5f, 0.71f),
                ParametricBand(1, true, EqFilterType.PEAK, 68f, 3.8f, 1.0f),
                ParametricBand(2, true, EqFilterType.PEAK, 125f, 1.2f, 1.2f),
                ParametricBand(3, true, EqFilterType.PEAK, 250f, -0.8f, 1.4f),
                ParametricBand(4, true, EqFilterType.PEAK, 500f, -0.5f, 1.4f),
                ParametricBand(5, true, EqFilterType.PEAK, 1000f, 0f, 1.41f),
                ParametricBand(6, true, EqFilterType.PEAK, 2500f, 0.8f, 1.5f),
                ParametricBand(7, true, EqFilterType.PEAK, 5000f, 1.2f, 1.5f),
                ParametricBand(8, true, EqFilterType.PEAK, 9000f, 1.0f, 1.4f),
                ParametricBand(9, true, EqFilterType.HIGH_SHELF, 14000f, 0.8f, 0.71f)
            )
        ),
        EqPreset(
            name = "Classical Hall",
            preampDb = -2.0f,
            bands = listOf(
                ParametricBand(0, true, EqFilterType.LOW_SHELF, 48f, 1.5f, 0.71f),
                ParametricBand(1, true, EqFilterType.PEAK, 110f, 1.0f, 1.1f),
                ParametricBand(2, true, EqFilterType.PEAK, 240f, 0.4f, 1.3f),
                ParametricBand(3, true, EqFilterType.PEAK, 500f, -0.6f, 1.4f),
                ParametricBand(4, true, EqFilterType.PEAK, 1000f, -0.4f, 1.4f),
                ParametricBand(5, true, EqFilterType.PEAK, 2200f, 0.8f, 1.5f),
                ParametricBand(6, true, EqFilterType.PEAK, 4000f, 1.2f, 1.6f),
                ParametricBand(7, true, EqFilterType.PEAK, 7500f, 1.6f, 1.4f),
                ParametricBand(8, true, EqFilterType.PEAK, 12000f, 2.0f, 1.2f),
                ParametricBand(9, true, EqFilterType.HIGH_SHELF, 16000f, 2.2f, 0.71f)
            )
        ),
        EqPreset(
            name = "Bright Detail",
            preampDb = -3.0f,
            bands = listOf(
                ParametricBand(0, true, EqFilterType.LOW_SHELF, 45f, -0.5f, 0.71f),
                ParametricBand(1, true, EqFilterType.PEAK, 90f, 0f, 1.2f),
                ParametricBand(2, true, EqFilterType.PEAK, 220f, -1.0f, 1.3f),
                ParametricBand(3, true, EqFilterType.PEAK, 500f, -0.5f, 1.4f),
                ParametricBand(4, true, EqFilterType.PEAK, 1200f, 0.4f, 1.4f),
                ParametricBand(5, true, EqFilterType.PEAK, 3000f, 1.8f, 1.5f),
                ParametricBand(6, true, EqFilterType.PEAK, 5500f, 2.5f, 1.5f),
                ParametricBand(7, true, EqFilterType.PEAK, 8500f, 2.8f, 1.4f),
                ParametricBand(8, true, EqFilterType.PEAK, 12000f, 3.0f, 1.2f),
                ParametricBand(9, true, EqFilterType.HIGH_SHELF, 15500f, 2.5f, 0.71f)
            )
        )
    )
}
