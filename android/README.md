# VideoFetch Android (Standalone)

Standalone Kotlin + Jetpack Compose Android app for **VideoFetch** using a **Convx-inspired Liquid Glass** UI (`dev.chrisbanes.haze:haze` frosted blur, dark-mode white-lift glass, specular rims, elastic pill buttons, and a floating bottom nav bar with a spring-animated sliding puck).

## Features Included
- **On-device `yt-dlp` + `FFmpeg`** via `io.github.junkfood02.youtubedl-android:0.18.1` (no backend server required)
- **Metadata Extraction:** title, uploader, duration, extractor, high-res thumbnail
- **Multi-Format Selection:** 4K, 1440p, 1080p, 720p, 480p, 360p (MP4), and **MP3** audio extraction
- **Video Trimming:** interactive start/end range slider using FFmpeg `--download-sections`
- **Inline Preview:** Media3 ExoPlayer preview card
- **Background Downloads:** Foreground service with progress notification & cancel action
- **MediaStore Saving:** Videos saved to `Movies/VideoFetch`, audio to `Music/VideoFetch`
- **Share Sheet Integration:** Share any URL directly from YouTube/Browser → VideoFetch
- **Clipboard Auto-Paste:** Suggests copied video URLs on launch
- **Download History:** Persistent local history (DataStore) with Open/Delete/Clear actions
- **Themes & Glass Settings:** Cyber Cyan, Electric Purple, Sunset Orange, Neon Lime + Dark/Light mode + Liquid Glass & High Blur toggles
- **On-Device `yt-dlp` Updater:** Keep extractors working without reinstalling the APK
- **DRM Blocklist:** Ported directly from `server/src/utils/blocklist.js`

## Build & Run
1. Open `D:\Projects\VideoFetch\android` in **Android Studio**.
   - `local.properties` is pre-configured with your SDK path (`C:\Users\arpan\AppData\Local\Android\Sdk`).
   - Use Android Studio's **OpenJDK 21** (`jbr`) as the Gradle JDK.
2. Let Gradle sync (downloads dependencies including `youtubedl-android` and `haze`).
3. Run on a device/emulator (API 24+, `arm64-v8a` or `armeabi-v7a`) or build a split APK:
   - **Build → Generate Signed Bundle / APK → APK** (ABI splits produce compact `arm64-v8a` APKs).

> **Attribution:** Glassmorphism/Liquid Glass design tokens (dark white-lift fill, specular rim gradients, floating capsule nav with sliding puck) are adapted from [Convx](https://github.com/cosmictaserdev-creator/Convx) (GPL-3.0).
