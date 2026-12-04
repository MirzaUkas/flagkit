# Plan: flagkit-android

## Summary

Kotlin remote SDK plus a JVM sample that calls the Flags API. The library does not depend on Android framework types, so an Android app can depend on it and this repo can compile it without an Android Gradle plugin.

## Technical context

- Kotlin, OkHttp
- Header `X-Environment-Key`
- Configurable base URL
- In-memory flag cache
- Optional SSE: on `environment_updated`, clear cache and refetch. Event payloads are not applied as flags.

## Constitution check

- Flags API only. No Admin routes.
- Evaluation stays on the server for this SDK.
- Contract methods match `contracts/openapi/flags-api.yaml`.

## Decisions

- Public methods: `getFeatureFlags`, `hasFeatureFlag`, `getValueForFeature`, `getIdentityFlags`, `setTrait`, `postAnalytics`, `listenForUpdates`.
- Sample is a `main` that prints flags for a configured key when `FLAGKIT_BASE_URL` and `FLAGKIT_ENVIRONMENT_KEY` are set.

## Project structure

```text
flagkit-android/
  sdk/src/main/kotlin/com/flagkit/android/
  sample/src/main/kotlin/
```

## Phases

1. HTTP client and models.
2. Flag, identity, trait, and analytics methods.
3. SSE refetch.
4. Unit tests with a local mock server.
5. Sample main.

## Risks

- A full Android UI sample needs an Android SDK install. The JVM sample exercises the same client code path.
