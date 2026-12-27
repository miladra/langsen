# Langsen

A cross-platform (Android + iOS) language learning flashcard app built with Kotlin Multiplatform and Compose Multiplatform.

Users create decks of flashcards, then practice them through AI-generated conversational exercises. Supports OpenAI, Gemini, and Groq as AI providers, configurable in-app.

---

## Requirements

- JDK 17+
- Android Studio (for Android) or Xcode 15+ (for iOS)
- Android SDK with API 29+ installed
- Gradle 8.9 (via wrapper — no local install needed)
- Rust stable and `cargo-ndk` (required to package TinyASR for Android; install with `cargo install cargo-ndk`)
- Android NDK installed through SDK Manager (or set `ANDROID_NDK_HOME`)

---

## Build — Android

### Debug APK

```bash
./gradlew :androidApp:assembleDebug
```

Output: `androidApp/build/outputs/apk/debug/androidApp-debug.apk`

### Release APK

A signing keystore is required. Create one if you don't have one:

```bash
keytool -genkey -v -keystore langsen.keystore \
  -alias langsen -keyalg RSA -keysize 2048 -validity 10000
```

Then add signing config to `androidApp/build.gradle.kts`:

```kotlin
signingConfigs {
    create("release") {
        storeFile = file("../langsen.keystore")
        storePassword = "your_store_password"
        keyAlias = "langsen"
        keyPassword = "your_key_password"
    }
}
buildTypes {
    release {
        signingConfig = signingConfigs.getByName("release")
    }
}
```

Then build:

```bash
./gradlew :androidApp:assembleRelease
```

Output: `androidApp/build/outputs/apk/release/androidApp-release.apk`

### Install directly to a connected device

```bash
./gradlew :androidApp:installDebug
```

---

## Build — iOS

Xcode 15+ and a Mac are required.

### 1. Build the shared Kotlin framework

```bash
./gradlew :shared:linkDebugFrameworkIosSimulatorArm64
```

For a physical device (arm64):

```bash
./gradlew :shared:linkDebugFrameworkIosArm64
```

For release:

```bash
./gradlew :shared:linkReleaseFrameworkIosArm64
```

### 2. Create or open the Xcode project

An `iosApp.xcodeproj` is not included in this repository yet. Create a new iOS App project in Xcode, place it at `iosApp/iosApp.xcodeproj`, set the project target to use the shared framework in `shared/build/bin/ios*`, and reference the Swift sources in `iosApp/iosApp/`.

Alternatively, open an existing project you generated locally:

```bash
open iosApp/iosApp.xcodeproj
```

### 3. Build and run

Select an iOS 16+ simulator or connected device in Xcode and press **Cmd+R**, or build only with **Cmd+B**.

---

## Project structure

```
langsen/
├── shared/                  # KMP shared module
│   └── src/
│       ├── commonMain/      # Domain models, use cases, ViewModels, UI screens
│       ├── androidMain/     # Android platform actuals (DB driver, encrypted storage)
│       └── iosMain/         # iOS platform actuals (DB driver, NSUserDefaults storage)
├── androidApp/              # Android app shell (Application class, MainActivity, theme)
└── iosApp/                  # iOS app shell (iOSApp.swift, ContentView.swift)
```

## Tech stack

| Library | Purpose |
|---|---|
| Compose Multiplatform 1.7.3 | Shared UI |
| SQLDelight 2.0.2 | Cross-platform local database |
| Ktor 3.0.3 | HTTP calls to AI providers |
| Koin 4.0.0 | Dependency injection |
| Kotlinx Serialization 1.7.3 | JSON parsing |

## AI providers

Configure your provider, API key, and model name in the **Settings** screen inside the app.

| Provider | Example model |
|---|---|
| OpenAI | `gpt-4o` |
| Gemini | `gemini-1.5-flash` |
| Groq | `llama3-70b-8192` |

## Speech recognition

Speech-to-text can be switched between Whisper (through the selected AI provider) and TinyASR in Settings. TinyASR runs
on-device on Android, streams microphone audio, and downloads the required language model (about 30–40 MB) on first use.
Translation uses the configured first language; practice uses the deck's target language. TinyASR is not yet available
on iOS, which continues to use Whisper.

## License

Langsen is licensed under **GPL-3.0-or-later**; see [LICENSE](LICENSE). Android builds bundle TinyASR and its language
models under the same license, pinned to [upstream commit `39021c5372df3d311c9968583c60331e03ab097b`](https://github.com/dkaraush/tinyasr/tree/39021c5372df3d311c9968583c60331e03ab097b).

When redistributing a build, provide its corresponding source, including the Langsen/TinyASR integration and build
files, and preserve the applicable license notices.
