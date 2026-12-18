# Architecture

## Product shape

JARVIS is an Android-resident, local-first personal assistant for the Galaxy A55. The phone is the execution target; a Dell host or cloud inference service is not required for normal operation.

## Runtime pipeline

`Input → Command Router → Skill Registry → Platform Adapter → Action Result → Response`

Two routes share the same skill interface:

- Deterministic route: known phrases map directly to a skill, without invoking an LLM.
- Conversational route: an on-device LLM interprets ambiguous instructions and proposes structured tool calls. The skill layer validates every call before execution.

The model must never receive raw shell access. It may request only registered skills with typed arguments and explicit permission checks.

## Planned components

### Voice
- Wake-word detection: evaluate sherpa-onnx keyword spotting and dedicated wake-word models.
- Speech-to-text: evaluate sherpa-onnx streaming ASR with Spanish models.
- VAD: local voice activity detection to avoid processing silence.
- TTS: local speech output; Android TTS may be an optional fallback.
- Background activation: validate Android VoiceInteractionService and Android 17 audio rules on the physical SM-A556E.

### Reasoning
- Runtime candidate: LiteRT-LM.
- First model candidate: a small instruction-tuned model around 1B parameters, quantized for mobile.
- Load the LLM on demand; keep wake-word detection small and independent.
- Model assets are downloaded separately and stored locally, never bundled into the APK.

### Skills
Each skill exposes a narrow contract and returns a structured result. Initial skill:
- `MediaPlaybackSkill`: issue Play to an active Android media session.

Planned: pause/resume/skip, app launch, timers, notes, device diagnostics, notification actions, and user-defined routines.

### Android adapters
1. Public Android APIs first.
2. NotificationListenerService for user-authorized media-session discovery.
3. Shizuku only for capabilities that require shell/ADB identity.
4. AccessibilityService only when no supported API exists and the user explicitly enables it.

Shizuku is not an always-on service manager or a microphone permission bypass. Core assistant operation must survive when Shizuku is stopped.

## Permission and safety model
- Request sensitive permissions only when a feature is enabled.
- Explain each special access.
- Never perform hidden audio capture.
- Destructive, financial, messaging, device-admin and security-sensitive actions require confirmation.
- Never execute arbitrary model-generated shell commands.
- Verify action results instead of assuming an intent succeeded.

## Current implementation
The initial foundation contains a Compose dashboard, deterministic Spanish command router, notification-listener onboarding, and a MediaSession gateway that sends Play to a discovered controller.

Not implemented yet: wake word, microphone capture, speech recognition, TTS, LLM inference, Shizuku actions, persistent memory, or a complete skill registry.

## Platform baseline
- SDK compile/target 36; min SDK 26. The physical A55 runs Android 17, but API 37 is still documented by Google as a preview SDK, so the initial build stays on stable API 36. Upgrade compile/target SDK after API 37 reaches the appropriate stable release channel.
- Android Gradle Plugin 9.5.3; Gradle 9.6.0.
- AGP built-in Kotlin with Compose compiler plugin 2.5.0.
- Compose BOM 2026.12.00; Activity Compose 1.13.0; Core KTX 1.20.0.

The A55 is the performance and background-behavior test device. Desktop builds are not a substitute for device validation.
