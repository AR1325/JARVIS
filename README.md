# JARVIS

**A local-first personal assistant for Android.**

JARVIS is being developed as an on-device assistant for the Samsung Galaxy A55. Its purpose is to understand natural language, remember user-approved context, and perform real device actions through explicit, permissioned capabilities.

## Product principles

- **Local-first:** voice processing, reasoning, and memory should work without a cloud account.
- **Action-oriented:** use deterministic skills for known commands; use the local language model for ambiguity, context, and multi-step planning.
- **Android-native first:** prefer supported Android APIs and system integrations.
- **Shizuku when needed:** use its ADB-level bridge only for operations that genuinely require it. Shizuku is optional and must never be required for core voice or media functions.
- **Transparent and safe:** show permission state, explain failures, and request confirmation before destructive or sensitive actions.
- **Battery-aware:** wake-word detection must be lightweight; load the language model only when a request needs it.

## Target device

- Samsung Galaxy A55 (SM-A556E)
- Android 17 / One UI 9 runtime test device
- Initial compile/target SDK: Android 16 (API 36), the stable SDK baseline; Android 17 (API 37) remains a preview SDK in the current developer channel.
- 8 GB physical RAM

The app should remain useful when model assets are not downloaded and when Shizuku is unavailable.

## First milestone: Android foundation

The initial prototype establishes:

1. A native Android application shell.
2. A deterministic Spanish command router.
3. A first media skill for issuing Play to an active Android media session.
4. A notification-listener onboarding path for media-session discovery.
5. An explicit architecture boundary for future voice, local-model, memory, and Shizuku adapters.

The first prototype does **not** claim to provide always-on wake-word detection or offline LLM inference yet. Those will be integrated and tested as separate milestones on the physical A55.

## Planned architecture

`Audio / Text Input → Intent Router → Skill Registry → Permissioned Android Adapters → Verified Result → Voice / UI Response`

Planned components:

- Wake-word and speech pipeline: sherpa-onnx (candidate)
- On-device language model runtime: LiteRT-LM (candidate)
- Device automation: Android APIs, MediaSession, NotificationListenerService, and optional Shizuku
- Local memory: Room / SQLite
- UI: Jetpack Compose

Technology choices are recorded in `docs/architecture.md` and must be validated on the target device before being treated as final.

## Build

Requirements: JDK 17 or newer and Android SDK Platform 36.

Linux / macOS:
```bash
./gradlew testDebugUnitTest assembleDebug
```

Windows:
```bat
gradlew.bat testDebugUnitTest assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## Project status

Early development. The current alpha is a foundation prototype; voice activation and local LLM inference are not integrated yet.

## License

Not decided yet. Do not assume this repository grants permission to redistribute third-party code or models. Third-party components retain their own licenses.
