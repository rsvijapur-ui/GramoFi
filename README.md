<p align="center">
  <img src="gramofi-icon.png" width="132" height="132" alt="GramoFi Icon" />
</p>

<h1 align="center">GramoFi</h1>

<p align="center">
  <strong>Offline Hi-Res USB DAC &amp; Liquid Glass Music Player for Android</strong><br />
  64-bit Anti-Distortion DSP &bull; True-Black Dark Swipe Mode &bull; IEM &amp; Planar Tuning<br />
  Crafted by <strong>ByRaghu Sound</strong>
</p>

<p align="center">
  <a href="https://github.com/rsvijapur-ui/GramoFi/releases/latest">
    <img src="https://img.shields.io/github/v/release/rsvijapur-ui/GramoFi?style=flat-square&color=7EA6FF&label=Release" alt="Latest Release" />
  </a>
  <img src="https://img.shields.io/badge/Orion%20Store-Approved-34E6A8?style=flat-square" alt="Orion Store Approved" />
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026--35)-B594FF?style=flat-square" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/PCM-32--bit%20%2F%20384%20kHz-F2C977?style=flat-square" alt="32-bit 384 kHz" />
  <img src="https://img.shields.io/badge/DSP-64--bit%20Float-34E6A8?style=flat-square" alt="64-bit Float DSP" />
  <img src="https://img.shields.io/badge/Mode-100%25%20Offline%20%E2%80%A2%20No%20Ads-7EA6FF?style=flat-square" alt="Offline No Ads" />
</p>

---

## Screenshots (`v2.5.0` Liquid Glass Edition)

<p align="center">
  <img src="screenshots/gramofi-screenshot-1-player-orb.jpg" width="19%" alt="Now Playing — Liquid Glass ORB" />
  <img src="screenshots/gramofi-screenshot-2-parametric-eq.jpg" width="19%" alt="10-Band Parametric EQ" />
  <img src="screenshots/gramofi-screenshot-3-upsampler.jpg" width="19%" alt="Hi-Res Upsampler &amp; Restoration" />
  <img src="screenshots/gramofi-screenshot-4-dsp-protection.jpg" width="19%" alt="Punch, Clarity &amp; Protection" />
  <img src="screenshots/gramofi-screenshot-5-spatial-dac.jpg" width="19%" alt="Spatial Audio &amp; Full Power DAC" />
</p>

---

## Highlights at a Glance

| Pillar | What You Get in GramoFi |
| :--- | :--- |
| **🌙 Dark Swipe Mode** | Pure `#000000` OLED screen-off gesture control for bedtime, travel & pocket listening (Samsung S24 / S25 Ultra ready) |
| **🔌 Direct USB DAC** | Native UAC 1.0/2.0 hardware parsing, Async/Sync readout, Android 14+ Bit-Perfect API, hot-plug auto-profiles |
| **🎚️ Sound Quality** | 64-bit Float internal DSP, auto-preamp & `-1.5 dBFS` True-Peak limiter — **zero distortion even at 100% volume** |
| **🎧 Every Audio Format** | Lossless Hi-Res (`FLAC`, `WAV`, `ALAC`, `AIFF`), 1-bit DSD (`DSF`, `DFF`), and daily formats (`MP3`, `AAC`, `OGG`, `OPUS`) |
| **📊 Bitrate &amp; Hi-Res DAC** | Up to **32-bit / 384 kHz PCM**, DSD/DoP passthrough &amp; Catmull-Rom 2×/4× upsampler with live signal path readout |
| **🎵 IEM &amp; Planar Tuning** | Dedicated **CCA PLA13 Planar** studio profile, 5 gain stages (`-6 dB` to `+2 dB` guarded), 10-band Parametric EQ |
| **✨ Crystal Liquid Glass (`v2.8.0`)** | **Full-app 3D optical glass** with aqua caustic refraction across every card, tab, Mini-Player &amp; floating capsule dock, **11 pure Glass &amp; Retro decks**, **`AMOLED` mode**, **120 Hz fluid swipes** |
| **🎧 TWS / BT Upscaler** | Rescues **any Bluetooth headphones or budget TWS** with SBC/AAC de-mud, SBR treble air recovery &amp; `-2.5 dBFS` anti-clip headroom |

---

## 1. Dark Swipe Mode (True-Black OLED Gesture Control)

Turn your display completely black (`#000000`) while keeping music right at your fingertips — **zero screen glare at night, near-zero OLED battery drain, and zero accidental touches.**

### How to Control in Dark Swipe Mode (Step by Step)

| Gesture | Action |
| :--- | :--- |
| **Swipe Left (`←`)** | Next track |
| **Swipe Right (`→`)** | Previous track |
| **Swipe Up (`↑`)** | Volume Up |
| **Swipe Down (`↓`)** | Volume Down |
| **Double-Tap (`2× Tap`)** | Play / Pause |
| **Long-Press** | Exit Dark Swipe Mode back to Player |

- **One-Time First-Launch Guide:** Shows a clean gesture guide disclaimer the very first time you enable Dark Swipe — never pops up again afterward.
- **Galaxy S24 / S24 Ultra / S25 / S25 Ultra Compatibility:** Protects horizontal Next/Previous swipes from One UI system edge-back gestures.
- **Crisp Haptic Feedback:** Subtle linear-motor vibration confirms every track change, pause, and volume step without looking at the screen.
- **1-Tap Launch:** Tap the **`Dark Swipe`** moon button directly inside the **Now Playing** screen.

---

## 2. Direct USB DAC &amp; Useful Hardware Features

GramoFi communicates directly with external USB-C dongle DACs and desktop DAC/amps to get the cleanest possible signal out of your Android phone:

- **UAC 1.0 &amp; UAC 2.0 Descriptor Parsing:** Inspects raw hardware descriptors including **VID:PID**, manufacturer name, interface count, isochronous OUT packet size, polling interval (`bInt`), and clock mode (**`ISO ASYNC`** / **`ISO SYNC`**).
- **Android 14+ Bit-Perfect Mixer API:** Negotiates `MIXER_BEHAVIOR_BIT_PERFECT` automatically when supported by your OS and DAC hardware.
- **Automatic Per-DAC Profile Memory:** Remembers your preferred settings by **VID:PID** and restores them whenever you plug the same DAC back in.
- **Hot-Plug Protection:** Auto-pause on unplug (protects your ears and phone speaker) + optional auto-resume on plug-in.
- **Urgent Audio Thread Priority:** High-priority USB streaming thread with selectable anti-dropout buffers (`Low` 2×, `Balanced` 4×, `Safe` 6×, `Ultra` 8×) for zero crackle or underruns.
- **Full Potential DAC Power Mode:** Unlocks a clean 32-bit / low-latency Hi-Res output path with `-1.5 dBFS` intersample peak protection *(actual analog output power depends on your connected DAC hardware)*.
- **Background Playback Protection:** WakeLock + unrestricted battery prompt keeps Hi-Res playback rock-solid even with the screen off.
- **Built-in Diagnostic Test Tones:** Quickly verify L/R channels, polarity, frequency sweep, and DAC stability.

---

## 3. Sound Quality &amp; 64-Bit Anti-Distortion Pipeline

Every sample passes through a **64-bit internal precision DSP engine** engineered for clean punch, instrument separation, and **zero harshness or clipping at 100% volume**:

- **Zero-Clip Headroom Architecture:** Smart **auto-preamp**, soft saturation guard, and **`-1.5 dBFS` 2× intersample True-Peak (ISP) limiter** keep peaks clean even on loud tracks.
- **DC Blocker &amp; Anti-Pop Cosine Ramp:** Eliminates low-frequency DC offset and annoying start/stop/seek pops.
- **Soft Peak De-Clipper:** Gently rounds harsh flat-topped peaks found in overly compressed MP3/AAC tracks before EQ/DSP.
- **30 Hz Clean Sub-Bass Guard:** Removes inaudible sub-30 Hz rumble that steals headroom and muddies IEM drivers at high volume.
- **Tabla &amp; Jhenkar Punch Engine:** Adds lively `125 Hz` bayan thump, `3 kHz` dayan rim snap, and `9.5 kHz` sparkle without booming bass.
- **Crystal Clarity &amp; 340 Hz Boxiness Cleaner:** Removes hollow low-mid congestion and adds open upper-air transparency.
- **Dynamic Bass Boost (Zero-Clip):** Envelope-aware sub-62 Hz lift that adds weight smoothly only when needed.
- **Harmonic Clarity Exciter (`>3.8 kHz`):** Subtle overtone detail restoration for crisp strings, vocals, and percussion on lossy tracks.
- **Haas Micro-Depth &amp; M/S Stereo Width:** Widens soundstage (`50%–150%`) while keeping `<110 Hz` bass locked **dead-center (Mono Anchor)**.
- **Safe Hearing Ceiling (`Off / -3 dB / -6 dB`):** Gentle fatigue protection for long IEM listening sessions.
- **Spatial Audio (`5.1 Surround` &amp; `Atmos 3D*`):** 64-bit binaural DSP virtualization with Center vocal focus, `95 Hz` LFE punch, rear ambience, and overhead height air *(acoustic virtualization; no hardware Dolby license required)*.
- **Extra Mastering Controls:** Tube/Vinyl Warmth, Tilt EQ, Vocal Focus, Night DRC, ISO 226 Loudness Contour, Transient Punch, Ultrasonic Filter (`22 kHz`), Channel Balance, Polarity Invert, L/R Swap, Mono Sum, and micro-delay alignment.

---

## 4. Supported Audio Formats

GramoFi plays virtually every lossless, studio master, and everyday audio file stored offline on your device:

| Category | Format | File Extensions | Best For |
| :--- | :--- | :--- | :--- |
| **Lossless Hi-Res PCM** | **FLAC** | `.flac` | Archival studio Hi-Res libraries (`16/24/32-bit`) |
| **Lossless Uncompressed** | **WAV** | `.wav`, `.wave`, `.rf64` | Pure PCM masters &amp; RF64 large studio files |
| **Lossless Apple** | **ALAC** | `.alac`, `.m4a` | Apple Lossless collections with full metadata |
| **Lossless Studio** | **AIFF** | `.aif`, `.aiff`, `.aifc` | Studio uncompressed PCM audio |
| **1-Bit Master DSD** | **DSF** | `.dsf` | Native **DoP** passthrough or FIR PCM decimation |
| **1-Bit Master DSD** | **DFF** | `.dff` | DSDIFF master files (DoP / PCM decimation) |
| **Everyday Lossy** | **MP3** | `.mp3` | Classic offline libraries (enhanced via De-Clipper &amp; Exciter) |
| **Everyday Lossy** | **AAC** | `.aac`, `.m4a` | Efficient high-clarity compressed music |
| **Everyday Lossy** | **OGG Vorbis** | `.ogg`, `.oga` | Open-source compressed audio |
| **Everyday Lossy** | **OPUS** | `.opus` | Ultra-efficient modern low-bitrate clarity |

---

## 5. Bitrate, Sample Rate, Bit-Depth &amp; Hi-Res Upsampler

- **Direct PCM Support:** `44.1 kHz`, `48 kHz`, `88.2 kHz`, `96 kHz`, `176.4 kHz`, `192 kHz`, `352.8 kHz`, and **`384 kHz`** at **`16-bit`, `24-bit`, and `32-bit`** *(matches your connected DAC's real hardware limits)*.
- **DSD Pipeline:** Supports **DoP (DSD over PCM)** passthrough on compatible DACs, or precision **FIR decimation** to high-rate PCM (`88.2 kHz`+ with configurable `+3 dB` DSD gain compensation).
- **Phase-Continuous Catmull-Rom Upsampler:** Smoothly upsamples `44.1 / 48 kHz` tracks to **`88.2 / 96 / 192 kHz` 32-bit Float** using a 4-point Cubic Hermite spline with block phase carryover and safe fallback.
  > *Honest note: Upsampling improves digital processing headroom and avoids coarse OS resampling; it does not invent missing ultrasonic frequencies absent from the original recording.*
- **Live Signal Path Readout:** Always see the exact real-time chain inside Now Playing and DAC tabs — for example: **`24/48 → 96 kHz/32b • DR 10 • 0 clip`**.
- **Precision Dithering:** Selectable **`Off`**, **`TPDF`**, or **`Noise-Shaped`** dither for clean low-level detail decay.
- **Digital Filter Shaping (6 Modes):** `Linear Fast`, `Linear Slow`, `Min Phase`, `Warm NOS`, `Apodizing`, and `Super Slow`.

---

## 6. IEM &amp; Headphone Studio Tuning

Built especially for listeners using **In-Ear Monitors (IEMs)**, **Planar Magnetic drivers**, and **high-impedance headphones**:

- **Dedicated `CCA PLA13 Planar` Studio Profile (1-Tap Apply / Disable):**
  - Balanced sub-bass foundation with `<110 Hz` **Mono Anchor** for tight impact
  - Rich, natural midrange clarity for vocals and acoustic instruments
  - Surgical **`7.6 kHz` Sibilance Guard** notch to tame sharp planar treble peaks (`s`/`sh`/cymbals) at loud volume
  - Gentle **`13.5 kHz` Micro-Detail Air** shelf for open sparkle and ghungroo/hi-hat shimmer
  - Auto-paired with ISP True-Peak zero-clip protection
- **5 Hardware Gain Stages:**
  - `Sensitive IEM (-6 dB)` — whisper-quiet noise floor for high-sensitivity BA/dynamic IEMs
  - `Planar IEM (-2.5 dB)` — extra clean headroom for demanding planar magnetic drivers
  - `Standard (0 dB)` — pure unity reference level
  - `PLA13 Clean (0 dB)` — zero-distortion unity drive tuned for CCA PLA13
  - `High-Z (+2 dB)` — guarded extra drive for `150–300Ω` headphones (anti-clip protected)
- **10-Band Parametric EQ:** Full per-band control over **Filter Type** (`PK`, `LS`, `HS`, `LP`, `HP`, `NT`), **Frequency**, **Gain**, and **Q-Factor**, with real-time curve graph and custom preset saving.

---

## 7. Full Crystal 3D `Liquid Glass`, `AMOLED` &amp; 11 Glass &amp; Retro Decks (`v2.8.0`)

- **Full-App Crystal Optical Glass (`v2.8.0`):** Every card, button, segmented tab (`Songs / Albums / Artists`, `USB DAC / Parametric EQ`), Mini-Player, Deck Gallery sheet, Now Playing `‹ STYLE ▾ ›` pill, Play/Pause dome, and floating bottom capsule dock share the same **crystal-clear 3D glass bevel** with **aqua-cyan caustic refraction**, upper meniscus sheen, and drop-shadowed readability.
- **Silky 120 Hz Fluid Swipe Motion (`v2.8.0`):** Tuned damped springs across tab navigation, horizontal bottom-dock water-droplet drag stretch, Mini-Player swipe up/left/right, and Now Playing eject-to-side / drop-from-top deck swaps.
- **Live `Clear ↔ Frosted` Transparency Slider (`10%–100%`):** Instant presets (**`Clear`**, **`Liquid`**, **`Frosted`**) morph all glass surfaces in real time.
- **3 Display Glass Modes:** **`Adaptive`** (luminous album-matched blurred poster), **`Dark Blur`** (deep cinema glass), and **`AMOLED`** (true `#000000` black OLED background with subtle adaptive album glow).
- **4 Glass Tint Themes:** **`Adaptive`**, **`Crystal`**, **`Emerald`**, and **`Amethyst`**.
- **11 Pure Glass &amp; Retro Player Decks (Instant `‹ STYLE ▾ ›` Switcher):**
  - **5 Classics:** `TAPE` (Retro Cassette), `DISC` (Vinyl / CD), `GLASS` (Liquid Glass Poster), `PRISM` (Prism Liquid Glass), `ORB` (Liquid Glass Orb)
  - **6 New Flagships:** `HI-FI` (Glass Hi-Fi Deck with amber LED meters), `ACRYL` (Clear Acrylic Platter), `JEWEL` (Glass Jewel CD Case), `TUBE` (Amber Glass Tube Amp), `FRAME` (Retro Frosted Frame), `DOOR` (Liquid Walkman Door)
- **True 1024-pt Radix-2 FFT &amp; Beat Aura:** Zero-aliasing live spectrum analyzer &amp; spectral-flux beat detector drive deck visuals and subtle blurred-poster breathing at **120 Hz**.
- **TWS &amp; Bluetooth Hi-Res Upscaler:** Auto-detects Bluetooth headphones, neckbands &amp; budget TWS with **`Auto BT`**, **`Budget TWS`**, **`Hi-Res Air`**, and **`Vocal &amp; Bass`** modes (`-2.5 dBFS` anti-clip BT headroom).
- **USB DAC &amp; DSP Suite:** **Micro-Detail Transient Restorer**, **Binaural Center Focus**, 1-tap **`USB Reference Master`**, independent **Headphone Crossfeed**, zero-DC Tube/Vinyl warmth, smart RSS Auto-Preamp headroom, and gentle **Sleep Timer fade-out**.
- **Smart Offline Library:** Automatically excludes call recordings, voice notes &amp; ringtones, deduplicates tracks, supports **`New → Old` / `Old → New`** sorting, true **no-repeat Fisher-Yates shuffle**, queue editing, playlists, SAF custom folders, and **Delete from Device**.

---

## Step-by-Step Quick Start Guide

1. **Install GramoFi** from **Orion Store** (search `GramoFi`) or download `GramoFi.apk` from [GitHub Releases](https://github.com/rsvijapur-ui/GramoFi/releases/latest).
2. **Grant Storage / Audio Permission** so GramoFi can scan your offline music library *(call recordings &amp; voice notes are filtered out automatically)*.
3. **Protect Background Playback:** Open **`DAC / EQ`** tab → tap **`Allow`** on **Background Playback Protection** so Android never pauses Hi-Res playback when your screen turns off.
4. **Customize Your Liquid Glass / AMOLED Look:** Inside **`DAC / EQ` → `LIQUID GLASS APPEARANCE`**, pick **`Adaptive` / `Dark Blur` / `AMOLED`**, drag **Clear ↔ Frosted**, toggle **Optical Refraction**, and choose your tint theme.
5. **Connect Your USB DAC or TWS / Bluetooth Device:** Plug in your USB-C DAC for direct UAC / Bit-Perfect tuning (or tap **`Apply USB Reference Master`**), or connect any Bluetooth/TWS earbuds for automatic **`TWS &amp; Bluetooth Hi-Res Upscaling`**.
6. **Try Dark Swipe Mode:** Play any song, tap **`Dark Swipe`** on the Now Playing screen, read the one-time gesture guide once, and enjoy zero-glare control for bedtime or travel!

---

## Download &amp; Auto-Updates

- **Orion Store:** Search **`GramoFi`** inside Orion Store *(Catalogue ID: `gramofi`)*
- **Latest APK (Direct):** [GitHub Releases (`v2.8.0`)](https://github.com/rsvijapur-ui/GramoFi/releases/latest)
- **Obtainium:** Import [`gramofi-obtainium-export.json`](gramofi-obtainium-export.json) (**Import/Export → Obtainium import**) or add `https://github.com/rsvijapur-ui/GramoFi` directly.
- **Package ID:** `com.byraghu.gramofi`

---

## Tech Stack

- **UI &amp; Language:** Kotlin 2.0 &bull; Jetpack Compose &bull; Material 3 &bull; Coroutines / Flow
- **Storage:** Room Database &bull; DataStore Preferences
- **Audio Engine:** Custom 64-bit Float DSP &amp; Hi-Res PCM / DSD Decoder Pipeline (`AudioTrack`, Android 14+ Bit-Perfect Mixer API, USB Host UAC 1.0/2.0 Parser)

---

## Creator

**ByRaghu Sound**
