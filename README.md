<div align="center">

<img src="retcam-logo-rounded.png" alt="RetCam app icon" width="112">

# RetCam

<!-- ### REMOVE_BEFORE_FIRST_RELEASE_START ### -->
> **Note:** App is yet to be released. This project is currently under active development—no official release is available yet.
<!-- ### REMOVE_BEFORE_FIRST_RELEASE_END ### -->

### Free, open-source, offline-first instant film camera for Android.

Shoot tactile 8-shot instant film packs with real-time OpenGL film shaders, Pro Mode manual controls, ejection animations, shake-to-develop physics, and flip-to-write back-side notes. No ads, no accounts, no cloud: everything stays on your phone.

<p>
  <a href="https://github.com/nobrocoding/RetCam/releases/latest"><img src="https://img.shields.io/badge/Download-RetCam-FF5A2B?style=for-the-badge&logo=android&logoColor=white" alt="Download the latest RetCam"></a>
  <a href="https://github.com/nobrocoding/RetCam/issues/new/choose"><img src="https://img.shields.io/badge/Report-an%20issue-111111?style=for-the-badge&logo=github&logoColor=white" alt="Report a problem or request a feature"></a>
</p>

<p>
  <a href="https://github.com/nobrocoding/RetCam/releases">All releases</a>
  · <a href="https://github.com/nobrocoding/RetCam/issues">Issues</a>
  · <a href="#build-and-run-from-source">Build from source</a>
</p>

<p>
  <a href="https://github.com/nobrocoding/RetCam/stargazers"><img src="https://img.shields.io/github/stars/nobrocoding/RetCam?style=flat-square&color=FF9F0A" alt="GitHub stars"></a>
  <a href="https://github.com/nobrocoding/RetCam/network/members"><img src="https://img.shields.io/github/forks/nobrocoding/RetCam?style=flat-square&color=64D2FF" alt="GitHub forks"></a>
  <a href="https://github.com/nobrocoding/RetCam/releases/latest"><img src="https://img.shields.io/github/v/release/nobrocoding/RetCam?include_prereleases&style=flat-square&color=0A84FF&label=latest%20release" alt="Latest release"></a>
  <a href="https://github.com/nobrocoding/RetCam/releases"><img src="https://img.shields.io/github/downloads/nobrocoding/RetCam/total?style=flat-square&color=BF5AF2&label=installs" alt="Total installs from GitHub releases"></a>
  <img src="https://img.shields.io/badge/status-alpha-FF9F0A?style=flat-square" alt="Alpha">
  <img src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 7.0 or newer">
  <img src="https://img.shields.io/badge/built%20with-Kotlin%20%26%20Compose-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin and Jetpack Compose">
  <a href="#license"><img src="https://img.shields.io/badge/license-MIT%20%2F%20Apache--2.0-111111?style=flat-square" alt="License: MIT or Apache-2.0"></a>
</p>

<h3>Star history</h3>

<a href="https://star-history.com/#nobrocoding/RetCam&Date">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/svg?repos=nobrocoding/RetCam&type=Date&theme=dark">
    <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/svg?repos=nobrocoding/RetCam&type=Date">
    <img alt="Star history of RetCam" src="https://api.star-history.com/svg?repos=nobrocoding/RetCam&type=Date" width="480">
  </picture>
</a>

</div>

**RetCam** brings the deliberate, tactile ritual of instant film photography to Android. Every pack gives you 8 shots—tracked on a retro seven-segment LED counter—processed through a custom OpenGL ES film shader pipeline and saved locally in Room with zero cloud sync or tracking.

> **Alpha Release Notice:** RetCam is currently in **alpha**. Core camera capture, Pro Mode controls, film shaders, shake-to-develop, and local gallery features are actively evolving—expect occasional rough edges and frequent updates.

## What you can do

### Pro Mode & Viewfinder Overlays

- Toggle **Pro Mode** (`ProControlsPanel`, `ProCoreStrip`, `ProCamera2Helper`) for manual camera control over ISO, shutter speed, focus, and white balance.
- Built-in **live Spirit Level** (`SpiritLevelSensor`) and precision viewfinder overlays (`ProViewfinderOverlays`) for level framing.

### 8-Shot Film Packs & Cartridge Swaps

- Shoot with an intentional **8-shot limit** (`8/8` down to `0/8`) displayed on a `SevenSegmentLedCounter`.
- Swap between curated film stocks in `FilmPackSheet` with smooth carousel snapping, an animated cartridge swap overlay (`FilmCartridgeSwapOverlay`), and pack reload flow (`PackReloadDialog`).
- Choose from **Classic (`1:1`)**, **Mini (`3:4`)**, **Wide (`4:3`)**, and **Photo Booth (4-Shot Strip)** formats (`AspectFormat`).

### Tactile Ejection, Shake-to-Develop, Sound & Haptics

- Captured photos slide out of the camera slot with a smooth **instant-film development** animation, synthesized shutter/motor audio (`RetCamSoundEngine`), and ringer-aware haptic feedback (`RingerModeHapticFeedback`).
- **Shake your phone** (`ShakeDetector` via `TYPE_ACCELEROMETER`) to speed up the gradual chemical development of your print.

### Flip-to-Write Back-Side Notes & Themes

- Tap any print (`PolaroidCard`) to flip it 180° in 3D and **write a custom note on the back** using a handwritten-style font (`caveat.ttf`).
- Browse, flip, and export your developed prints to your device gallery (`PrintMediaExporter`) from `GalleryScreen` and `PrintDetailScreen`.
- Switch between **System**, **Light**, and **Dark** themes (`ThemeMode`) and view app info in `CameraSettingsDialog`.

### Real-Time OpenGL Film Shaders & `.cube` LUTs

- Live viewfinder (`CameraGLView`) and capture pipeline (`FilmShaderRenderer`, `FilmShaderSource`, `PolaroidFrameCompositor`, `CubeLutParser`) powered by **CameraX** and **OpenGL ES**.
- Data-driven film profiles (`film_packs.json`) with exposure bias, contrast, saturation, warmth, tint, lifted blacks, grain, vignette, and halation.

## Supported film stocks & formats

| Category | Film Packs | Aspect Formats |
|---|---|---|
| **Disposable 35mm** | `Fun 800`, `Snap 400` | `1:1` Classic, `3:4` Mini, `4:3` Wide |
| **35mm Color** | `Golden 200`, `Vivid 100`, `Pastel 400` | `1:1` Classic, `3:4` Mini, `4:3` Wide |
| **Black & White** | `Street 400`, `Sepia B&W` | `1:1` Classic, `3:4` Mini, `4:3` Wide |
| **Instant Film** | `Mini Crisp`, `Color 600`, `Flash 600`, `Flash 600 B&W` | `1:1` Classic, `3:4` Mini, `4:3` Wide |
| **Creative Effect** | `Double Vision`, `VHS Retro` | `1:1` Classic, `3:4` Mini, `4:3` Wide |
| **Photo Booth** | `Photo Booth (4-Shot Strip)` | 4-Shot Strip |

## Supported Android versions

- **Android 7.0 (API 24) or newer** is required for RetCam (target SDK 36).
- Package ID: `com.aistudio.retcam.v8k2pm`

## Download

<p>
  <a href="https://github.com/nobrocoding/RetCam/releases/latest"><img src="https://img.shields.io/badge/Go%20to-Latest%20Release-FF5A2B?style=for-the-badge&logo=github&logoColor=white" alt="Go to the latest release page"></a>
</p>

Open the release page and download the signed `.apk` from **Assets**, then install it on your Android device.

### Install the latest APK via ADB

On Windows (PowerShell):

```powershell
# 1 — download the latest APK
$url = (Invoke-RestMethod "https://api.github.com/repos/nobrocoding/RetCam/releases/latest").assets |
       Where-Object { $_.name -like "*.apk" } |
       Select-Object -First 1 -ExpandProperty browser_download_url
Invoke-WebRequest $url -OutFile retcam.apk

# 2 — install
adb install -r retcam.apk
```

## Privacy and network use

RetCam is designed as an **offline-first camera**. Your developed prints, film pack state, and back-side notes are stored locally on your device using **Room** and app-private storage / `MediaStore`—nothing is uploaded to any cloud server.

## Technology

- **Language:** Kotlin
- **UI:** Jetpack Compose & Material 3
- **Camera:** CameraX (`PreviewView`, `ImageCapture`, flash & lens switching) + Camera2 Pro controls (`ProCamera2Helper`)
- **Graphics:** OpenGL ES (`CameraGLView`, `FilmShaderRenderer`, `PolaroidFrameCompositor`, `CubeLutParser`)
- **Database:** Room (SQLite) + KSP
- **Sensors, Audio & Haptics:** `SensorManager` (`ShakeDetector`, `SpiritLevelSensor`), `RetCamSoundEngine` & `RingerModeHapticFeedback`

## Build and run from source

### Requirements

- Android Studio with JDK 11+ (JBR)
- Android SDK Platform 36

### Build a debug APK

```bash
git clone https://github.com/nobrocoding/RetCam.git
cd RetCam
gradle assembleDebug
```

> **Note:** `app/build.gradle.kts` expects a `debug.keystore` in the project root for debug builds.

The generated APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

### Project layout

```mermaid
flowchart TD
    Root["app/src/main/"] --> Assets["assets/<br/>film_packs.json · film_previews.json"]
    Root --> Audio["audio/<br/>RetCamSoundEngine · RingerModeHapticFeedback"]
    Root --> Data["data/<br/>RetCamDatabase · PrintDao · PrintEntity<br/>PrintMediaExporter · ProCameraModels · ThemeMode"]
    Root --> Graphics["graphics/<br/>CameraGLView · CubeLutParser · FilmShaderRenderer<br/>FilmShaderSource · PolaroidFrameCompositor"]
    Root --> Sensor["sensor/<br/>ShakeDetector · SpiritLevelSensor"]
    Root --> UI["ui/<br/>CameraScreen · GalleryScreen · PrintDetailScreen<br/>ProControlsPanel · ProCoreStrip · PolaroidCard<br/>SevenSegmentLedCounter · FilmPackSheet"]
```

## Contributing and support

Issues, ideas, and pull requests are welcome—especially during the alpha!

- [Report a bug](https://github.com/nobrocoding/RetCam/issues/new?template=bug_report.yml)
- [Request a feature](https://github.com/nobrocoding/RetCam/issues/new?template=feature_request.yml)
- [Browse all issues](https://github.com/nobrocoding/RetCam/issues)

If RetCam is useful to you, starring the repository helps others discover it.

## License

RetCam is dual-licensed under either of the following, at your option:

- **MIT License** — see [LICENSE-MIT](LICENSE-MIT)
- **Apache License, Version 2.0** — see [LICENSE-APACHE](LICENSE-APACHE)

## FAQ

<details>
<summary><strong>Does RetCam upload my photos to the cloud?</strong></summary>

No. RetCam is offline-first—all developed prints and back-side notes are stored locally on your device.
</details>

<details>
<summary><strong>Why is each film pack limited to 8 shots?</strong></summary>

Just like classic instant film cartridges, the 8-shot limit encourages intentional photography rather than endless snapping. You can reload a fresh pack anytime.
</details>

<details>
<summary><strong>What Android version do I need?</strong></summary>

Android 7.0 (API 24) or newer.
</details>

---

Built with ❤️ in India.
