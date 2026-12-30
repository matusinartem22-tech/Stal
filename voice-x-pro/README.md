# VOICE X PRO (prototype 0.1.0)

Android prototype for POCO F6 / Android 8+.

## Included
- Microphone permission flow.
- Live microphone capture and headphone playback inside the app.
- Voice profile controls (pitch-style resampling presets).
- Basic gate and DC/low-frequency cleanup.
- Android audio routing support for wired headsets and Bluetooth communication audio.

## Important platform limitation
A normal third-party Android app cannot publish its processed microphone stream as the system microphone input for unrelated apps such as Discord, MAX or PUBG Mobile. This prototype therefore does **not** claim cross-app voice replacement. It provides in-app monitoring and an initial processing pipeline. Cross-app use needs supported system-level integration or compatible external audio hardware that exposes the processed signal as a microphone.

The current pitch control is a simple resampling effect, not a high-quality formant-preserving voice changer. The “video sample” profile is a placeholder for later calibration from supplied audio samples; no video audio has been extracted or matched yet.

## Build
Open this folder in Android Studio, or run `gradle assembleDebug` from this folder with Android SDK installed.


## Build trigger
A follow-up commit ensures the Android workflow is picked up on this branch.
