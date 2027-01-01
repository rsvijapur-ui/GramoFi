<p align="center">
  <img src="gramofi-icon.png" width="128" height="128" alt="GramoFi Icon" />
</p>

<h1 align="center">GramoFi</h1>

<p align="center">
  <strong>Offline Hi-Res USB DAC &amp; Liquid Glass Music Player for Android</strong><br />
  Crafted by <strong>ByRaghu Sound</strong>
</p>

<p align="center">
  <a href="https://github.com/rsvijapur-ui/GramoFi/releases/latest">
    <img src="https://img.shields.io/github/v/release/rsvijapur-ui/GramoFi?style=flat-square&color=7EA6FF&label=Release" alt="Latest Release" />
  </a>
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026--35)-34E6A8?style=flat-square" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/DSP-64--bit%20Float-F2C977?style=flat-square" alt="64-bit Float DSP" />
</p>

---

## Screenshots

<p align="center">
  <img src="screenshots/gramofi-screenshot-1-player-orb.jpg" width="19%" alt="Now Playing — Liquid Glass ORB" />
  <img src="screenshots/gramofi-screenshot-2-parametric-eq.jpg" width="19%" alt="10-Band Parametric EQ" />
  <img src="screenshots/gramofi-screenshot-3-upsampler.jpg" width="19%" alt="Hi-Res Upsampler &amp; Restoration" />
  <img src="screenshots/gramofi-screenshot-4-dsp-protection.jpg" width="19%" alt="Punch, Clarity &amp; Protection" />
  <img src="screenshots/gramofi-screenshot-5-spatial-dac.jpg" width="19%" alt="Spatial Audio &amp; Full Power DAC" />
</p>

---

## Key Features

- **Apple-Inspired Liquid Glass Edition (`v2.5.0`):** Optical rim refraction, curved specular meniscus highlights, domed glass buttons, morphing tab/dock lens, live **Clear ↔ Frosted** transparency slider (`10%–100%`), **Optical Refraction & Rim Sheen** toggle, and **4 Glass Tint Themes** (`Adaptive`, `Crystal`, `Emerald`, `Amethyst`) at locked 120 Hz.
- **Direct USB DAC & Bit-Perfect Audio:** Supports PCM up to 32-bit / 384 kHz, DSD / DoP passthrough, Android 14+ Bit-Perfect Mixer API, async/sync USB inspection, and automatic profile saving.
- **Hi-Res Catmull-Rom Upsampler:** Phase-continuous 4-point Cubic Hermite upsampling (44.1 / 48 kHz → 88.2 / 96 / 192 kHz 32-bit Float pipeline) with safe fallback. *(Improves playback headroom and avoids coarse OS SRC; does not invent missing studio master frequencies.)*
- **42+ Pro DSP & Mastering Controls:** 10-band Parametric EQ, Soft Peak De-Clipper, 340 Hz Boxiness Cleaner, Harmonic Clarity Exciter, Dynamic Bass Boost (zero-clip), Haas Micro-Depth Stereo, Safe Hearing Ceiling (`Off / -3 / -6 dB`), USB Urgent Audio Priority, Tabla & Jhenkar Punch, Vocal Focus, Vinyl Warmth, Tilt EQ, 5.1 / Atmos 3D* spatialization, and CCA PLA13 Planar preset.
- **Zero-Distortion at 100% Volume:** 64-bit internal precision DSP, smart auto-preamp headroom, and `-1.5 dBFS` 2× intersample True-Peak limiter.
- **5 Fit-to-Screen Deck Modes:** Retro Type IV Cassette Tape (`TAPE`), Vinyl / CD Disc (`DISC`), Liquid Glass Poster (`GLASS`), Prism Liquid Glass (`PRISM`), and Liquid Glass Orb (`ORB`) — with eject-to-side / drop-from-top swap animations and vertical swipe-down / swipe-up navigation.
- **Offline Library & Dark Swipe Mode:** Excludes call recordings and voice notes, deduplicates library entries, supports New→Old / Old→New sorting, no-repeat Fisher-Yates shuffle, and true-black `#000000` Screen-Off **Dark Swipe Mode** gestures (Samsung S24/S25 Ultra compatible).

---

## Download & Auto-Updates

- **Orion Store:** Available directly in **Orion Store** (`id: gramofi`)
- **Latest APK:** Download from [GitHub Releases](https://github.com/rsvijapur-ui/GramoFi/releases/latest)
- **Obtainium:** Import [`gramofi-obtainium-export.json`](gramofi-obtainium-export.json) in Obtainium (**Import/Export → Obtainium import**) or add `https://github.com/rsvijapur-ui/GramoFi` directly.

Package ID: `com.byraghu.gramofi`

---

## Tech Stack

- Kotlin • Jetpack Compose • Material 3 • Coroutines / Flow
- Room Database • DataStore Preferences
- Custom 64-bit DSP & Hi-Res Decoder Pipeline (FLAC, WAV, AIFF, DSD/DSF/DFF, MP3/AAC/M4A/Opus)

---

## Creator

**ByRaghu Sound**
