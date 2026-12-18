# Development roadmap

## M0 — Android foundation

- [x] Initialize repository and define local-first principles.
- [x] Create native Android application skeleton.
- [x] Add deterministic Spanish command routing.
- [x] Add a media playback skill using Android MediaSession APIs.
- [x] Add notification-listener onboarding.
- [ ] Build and install on the Galaxy A55.
- [ ] Validate Play with the selected player (first candidate: SimpMusic).

## M1 — Voice feasibility spike

This is a high-risk milestone. Test it on the physical A55 before expanding features.

- [ ] Integrate a lightweight local wake-word detector.
- [ ] Measure idle CPU, battery drain and false activations.
- [ ] Test the custom phrase "Jarvis", not only "Hey Jarvis".
- [ ] Test screen-off, lock screen, Doze, battery optimization and reboot behavior.
- [ ] Evaluate Android VoiceInteractionService as the supported assistant entry point.
- [ ] Document One UI / Android 17 restrictions and recovery paths.

## M2 — Offline voice

- [ ] Add local Spanish speech-to-text.
- [ ] Add VAD and interruption handling.
- [ ] Add local speech output.
- [ ] Measure latency, model size, RAM and thermal behavior.

## M3 — Local reasoning

- [ ] Integrate LiteRT-LM behind a model-runtime interface.
- [ ] Benchmark a 1B-class quantized instruction model on CPU first.
- [ ] Add typed tool calling and context management.
- [ ] Keep deterministic skills faster than the LLM path.

## M4 — Device automation

- [ ] Add Shizuku connection and permission-state UI.
- [ ] Implement only explicitly allowlisted operations.
- [ ] Prefer Android APIs over shell commands.
- [ ] Add action confirmation, audit log and result verification.

## M5 — Memory and routines

- [ ] Add local persistent memory with user-approved facts.
- [ ] Add custom phrase-to-skill mappings.
- [ ] Add routines and event triggers.
- [ ] Add optional local backup/export.

## Release criteria

Every feature needs documented permissions, offline behavior where applicable, failure/recovery states, measured latency/RAM/battery/thermal impact, and an A55 device test.
