# Tasks: flagkit-ios

## Phase 1: Client

- [x] T301 Swift package `FlagkitKit` with `URLSession` and `X-Environment-Key`. Verify the package manifest lists the library and sample targets.
- [x] T302 Flag fetch, identity flags, traits, and analytics methods matching the Flags OpenAPI. Verify unit tests decode a flag list and build the analytics request.

## Phase 2: Realtime

- [x] T303 SSE helper treats `environment_updated` as a refetch signal and does not parse flag values from the event. Verify `SC-065` with a fixture event.

## Phase 3: Sample

- [x] T304 Executable sample reads `FLAGKIT_BASE_URL` and `FLAGKIT_ENVIRONMENT_KEY`. Verify the sample target is declared in `Package.swift`.
