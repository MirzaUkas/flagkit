# Plan: flagkit-ios

## Summary

Swift package that calls the same Flags API as the Android SDK, plus a small executable sample.

## Technical context

- Swift package, `URLSession`, no third-party HTTP library
- Header `X-Environment-Key`
- Same method set as Android: flags, identity flags, traits, analytics, SSE refetch

## Constitution check

- Flags API only.
- SSE carries `updated_at` and triggers refetch. Flag values come from the Flags routes.
- Shared scenario list is `flag-evaluation` and `identity-traits`.

## Decisions

- Module name `FlagkitKit`.
- Sample target `flagkit-ios-sample` reads `FLAGKIT_BASE_URL` and `FLAGKIT_ENVIRONMENT_KEY`.
- Tests decode fixtures and, when the network is allowed, hit a stub URL only through `URLProtocol`.

## Project structure

```text
flagkit-ios/
  Package.swift
  Sources/FlagkitKit/
  Sources/flagkit-ios-sample/
  Tests/FlagkitKitTests/
```

## Phases

1. Models and client.
2. Identity, traits, analytics.
3. SSE refetch helper.
4. Tests and sample.

## Risks

- Compiling Swift requires an accepted Xcode license on the machine. The package is still the deliverable.
