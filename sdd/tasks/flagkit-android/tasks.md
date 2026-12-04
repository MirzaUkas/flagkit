# Tasks: flagkit-android

## Phase 1: Client

- [x] T201 Kotlin SDK with OkHttp, environment key header, and flag models. Verify `./gradlew :sdk:test`.
- [x] T202 `getFeatureFlags`, `hasFeatureFlag`, and `getValueForFeature`. Verify `SC-061` against a local stub.

## Phase 2: Identity and analytics

- [x] T203 Identity flags and trait writes. Verify `SC-050` and `SC-051` request paths against a stub.
- [x] T204 Analytics post. Verify `SC-064` request path against a stub.

## Phase 3: Realtime

- [x] T205 SSE listener clears cache and refetches when `environment_updated` arrives, and ignores flag payloads. Verify `SC-065` with a stub event.

## Phase 4: Sample

- [x] T206 Sample `main` reads base URL and environment key. Verify `./gradlew :sample:compileKotlin`.
