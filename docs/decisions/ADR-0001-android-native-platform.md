# ADR-0001: Android-native platform

- Status: Accepted
- Date: 2026-12-17

## Context

The primary device is a Samsung Galaxy A55. It must host the assistant, local model, audio pipeline, memory and action execution. A separate Dell or cloud server cannot be required for normal operation.

## Decision

Build the application natively with Kotlin and Jetpack Compose. Use public Android APIs for supported actions. Place privileged operations behind an optional Shizuku adapter. Keep command routing and skills independent from audio and model runtimes.

## Consequences

- Better integration with Android lifecycle, MediaSession and voice-assistant APIs.
- Explicit handling is required for background execution, microphone restrictions, permissions and Samsung battery management.
- Speech and model runtimes can be replaced without redesigning skills.
- Shizuku outages do not disable core assistant behavior.
