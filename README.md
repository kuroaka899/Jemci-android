<div align="center">
  <img src="app/src/main/res/drawable-nodpi/jemci_logo.png" alt="Jemci logo" width="112" />
  <h1>Jemci</h1>
  <p><strong>A music player with an iOS-inspired feel.</strong></p>
  <p>Liquid Glass details · Dynamic Island · Music, your way</p>

  <img src="https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white" alt="Android" />
  <img src="https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/Language-Kotlin-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Version-1.0.0-informational" alt="Version 1.0.0" />
</div>

---

## About Jemci

Jemci is an Android music player built with Kotlin and Jetpack Compose. It combines a clean, iOS-inspired visual direction with expressive glass effects and a floating music capsule that keeps playback close at hand.

> Jemci is an Android application. “iOS-inspired” describes its visual design; it is not an iOS app.

## Preview

<div align="center">
  <img src="docs/screenshots/home.jpg" alt="Jemci home screen" width="230" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/player.jpg" alt="Jemci player screen" width="230" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/lyrics.jpg" alt="Jemci lyrics screen" width="230" />
</div>

<div align="center">
  <sub>Home · Now Playing · Lyrics</sub>
</div>

### Liquid Glass Dynamic Island

A closer look at Jemci's floating music capsule and expanded playback card, with a vivid glass-inspired frame.

<div align="center">
  <img src="docs/screenshots/dynamic-island-liquid-glass.jpg" alt="Jemci Liquid Glass Dynamic Island in compact and expanded states" width="680" />
  <br />
  <sub>Compact on-screen capsule · Expanded playback card</sub>
</div>

## Highlights

- **Liquid Glass UI** — translucent surfaces, layered blur, highlights and fluid glass-inspired interactions.
- **iOS-inspired design** — a carefully styled interface with considered spacing, typography and smooth transitions.
- **Dynamic Island** — a floating playback capsule that can appear over other apps and show the currently playing track. Overlay permission is required for this feature.
- **Now Playing** — a dedicated player experience with playback controls and track information.
- **Lyrics** — a focused lyrics view while listening.
- **Explore** — discover music and browse available content.
- **Radio** — a dedicated radio experience.
- **Customisable glass controls** — glass-related appearance and interaction settings.

## Screenshots

| Explore | Radio |
|:---:|:---:|
| <img src="docs/screenshots/explore.jpg" alt="Explore screen" width="240" /> | <img src="docs/screenshots/radio.jpg" alt="Radio screen" width="240" /> |

## Build from source

### Requirements

- Android Studio with a compatible Android SDK
- JDK 17
- Android NDK and CMake (required by the native components)

### Build a development APK

```bash
chmod +x ./gradlew
./gradlew :app:assembleDev
```

The development APK is generated under:

```text
app/build/outputs/apk/dev/
```

To build the release variant:

```bash
./gradlew :app:assembleRelease
```

A release build intended for distribution must be signed with the project's release keystore. Keep the keystore and its passwords private; never commit them to the repository.

## GitHub Actions

The repository includes GitHub Actions workflows for automated builds. Pushes to `main` or `master` trigger the development build workflow. Release builds are configured to run for version tags matching `v*` or through manual workflow dispatch. A signed release requires the signing secrets configured in the repository.

## Project details

| Detail | Value |
|---|---|
| Application | Jemci |
| Application ID | `dev.jelan.jemci` |
| Platform | Android 8.0 (API 26) and newer |
| Language | Kotlin |
| UI toolkit | Jetpack Compose |
| Current version in source | `1.0.0` |

## Notes

- Dynamic Island uses Android's display-over-other-apps capability. Enable the requested overlay permission in Android settings to use the floating capsule.
- Some playback sources and services may have their own availability, account, network or regional requirements.
- Third-party components retain their respective licenses. See the license notices and documentation included in this repository.

## Contributing

Issues and contributions are welcome. When reporting a bug, include your Android version, device model, steps to reproduce and relevant logs (remove personal information first).

## License

Check the license files and notices in this repository for the terms that apply to Jemci and its bundled components.

---

<div align="center">
  <strong>Jemci</strong><br />
  <sub>Made for the love of music.</sub>
</div>
