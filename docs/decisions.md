# Decisions

Decisions confirmed by the user on 2026-11-29. These close the open items in `AGENTS.md` and Phase 0 task 0.4 of `PLAN.md`.

## Application ID and app name

- Application ID: `com.hearth.android`
- App name: `Hearth`

## SDK levels

- `minSdk`: 24 (Android 7.0)
- `targetSdk`: 36 (Android 16)

Rationale: minSdk 24 keeps older phones and TVs supported. targetSdk 36 meets current Google Play requirements even though Play Store is not a primary distribution target today. Phase 0 task 0.3 must verify that Media3, `ass-media` and Readium versions pinned for this project still support minSdk 24. Raising minSdk later requires user approval per `AGENTS.md`.

## Dependency injection framework

- Hilt

Rationale: mandated default in `AGENTS.md`. Official Android support, compile-time graph validation, and integration with ViewModels and Media3 services. Stay consistent across all modules; do not introduce Koin later.

## Minimum Hearth server version

- 1.0.0, released 2026-11-03. Enforced warn-only since 2026-12-09: the app still connects to older/non-v1 servers but surfaces a warning at connect time and in Settings (`ServerVersionWarning`). No first-run setup flow in the app; initial admin creation stays on the web UI.

Rationale: released baseline reported by the local Hearth checkout at `/home/syafiq/code/hearth` (`pyproject.toml` version `1.0.0`). The `Unreleased` changelog adds embedded subtitle delivery, font attachments and the composite `/api/v1/home` endpoint. The app must not assume those endpoints on a 1.0.0 server. Feature-detect them or document the newer server requirement where a feature needs them. Record specifics in `docs/api-notes.md` during Phase 0 task 0.2.

## Distribution plan

- F-Droid and direct sideload.

Rationale: fits the no-telemetry policy and uses the same signed APK for both channels. No Play Store submission is planned, so Play-specific metadata is out of scope. F-Droid requires a full license review of shipped dependencies, especially Media3, `ass-media` and Readium. Carry that review into Phase 7 task 7.6. No signing keys are committed to the repository.
