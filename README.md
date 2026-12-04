# Flagkit

Feature flags, remote config, and segment targeting. Specs are plain Markdown under `sdd/`. The OpenAPI files in `contracts/` are the client contract.

## Layout

| Path | Role |
|------|------|
| `constitution.md` | Product rules |
| `sdd/specs` | Shared behavior |
| `sdd/plans` | Per-app technical plans |
| `sdd/tasks` | Per-app task lists |
| `contracts` | Flags and Admin OpenAPI, evaluation schemas |
| `flagkit-be` | Spring Boot APIs and worker |
| `flagkit-web` | Operator dashboard |
| `flagkit-android` | Kotlin Flags SDK and sample |
| `flagkit-ios` | Swift Flags SDK and sample |

## Backend

```bash
cd flagkit-be
./gradlew test
./gradlew :apps:monolith:bootRun --args='--spring.profiles.active=local'
```

Admin API: `http://localhost:8080/api/v1` with `Authorization: Bearer`.  
Flags API: same host with `X-Environment-Key`.

## Dashboard

```bash
cd flagkit-web
npm install
npm run dev
```

## Android SDK

```bash
cd flagkit-android
./gradlew test
```

## iOS SDK

```bash
cd flagkit-ios
swift test
```
