# Wispr Flow Back

A modern Android floating voice assistant (Kotlin + Jetpack Compose + Material 3) that appears **only** while a text field and soft keyboard are active, providing:

- **Speech-to-Text (Dictation):** live waveform, partial transcripts, filler/punctuation cleanup (local offline pass + optional HTTPS LLM endpoint), cursor-preserving text injection, and English/Hindi/Hinglish code-switching.
- **Text-to-Speech (Read Aloud):** reads the foreground screen's text tree with automatic per-sentence English/Hindi voice switching, pause/resume, skip next, and speed control (`0.75x–2.0x`).
- **Privacy by design:** ships with a configurable **Excluded Apps** list (banking apps, password managers), local-first Room history, opt-in Firestore cloud sync, and screen-off battery pausing.

## Tech Stack

- **Kotlin 2.2** · **AGP 9.4.1** (built-in Kotlin) · **Gradle 9.6**
- **Jetpack Compose** (BoM `2026.02.01`) + **Material 3** + **Navigation Compose**
- **MVVM** with lightweight constructor-injected **`AppContainer`** (`di/AppContainer.kt`) and lifecycle-aware `collectAsStateWithLifecycle()`
- **Room 2.8.5** (KSP) + **DataStore Preferences 1.3.0**
- **Firebase BoM 34.6.0** (optional — compiles and runs offline without `app/google-services.json`; see [docs/FIREBASE_SETUP.md](docs/FIREBASE_SETUP.md))
- **Android SpeechRecognizer** + **TextToSpeech** (with extension interfaces for Vosk/whisper.cpp and cloud TTS)
- `minSdk = 26` · `targetSdk = 36` · `compileSdk = 37`

## Architecture

```text
app/src/main/java/com/wisprflowback/app/
├── di/
│   └── AppContainer.kt              # Reflection-free dependency container & ViewModel factory
├── core/
│   ├── model/                       # LanguageOption, UserPreferences, HistoryEntry, PermissionStatus
│   └── util/                        # ScriptLanguageDetector, TextCleanupEngine, PermissionHelper, NetworkMonitor, Haptics
├── data/
│   ├── local/                       # Room AppDatabase/DAO + single-mapper PreferencesDataStore
│   ├── firebase/                    # Safe runtime-guarded Auth, Firestore sync, Analytics/Crashlytics
│   └── repository/                  # HistoryRepository, SettingsRepository, InstalledAppsRepository
├── service/
│   ├── WisprAccessibilityService.kt # Focus + IME detection, excluded apps filter, screen-off pause
│   ├── OverlayForegroundService.kt  # Orchestrates STT -> cleanup -> injection & TTS playback
│   ├── OverlayWindowManager.kt      # ComposeView WindowManager host
│   ├── OverlayPositionCalculator.kt # Pure, unit-testable bubble placement & collision math
│   ├── OverlayControllerState.kt    # Atomic StateFlow hub across services and UI
│   ├── WisprQuickSettingsTileService.kt
│   ├── stt/                         # SttEngine, AndroidSpeechRecognizerEngine, OfflineFallbackSttEngine, TextInjector
│   └── tts/                         # TtsEngine, AndroidTtsEngine, CloudTtsProvider, ScreenTextExtractor
└── ui/
    ├── navigation/                  # Sealed Route destinations & WisprNavHost
    ├── onboarding/                  # 4-step permission walkthrough + CalibrationScreen/ViewModel
    ├── auth/                        # AuthScreen/ViewModel (optional Firebase Email/Password)
    ├── dashboard/                   # DashboardScreen/ViewModel (permission banner, stats, toggle)
    ├── settings/                    # Settings, ExcludedApps, VoiceSelection, AccountData, PrivacyInfo
    ├── history/                     # HistoryScreen/ViewModel (filter, delete, JSON export)
    ├── overlay/                     # OverlayBubbleContent (bubble, expanded pill, waveform, TTS bar)
    ├── components/                  # WaveformBars, SettingsCard, rows, status dot
    └── theme/                       # Material 3 light/dark palette & typography
```

## Build & Test

```bash
gradle testDebugUnitTest assembleDebug
```

Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`
