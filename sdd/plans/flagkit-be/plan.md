# Plan: flagkit-be

## Summary

Spring Boot modular monolith that implements every Flagkit spec. Admin and Flags controllers live in separate modules and can later boot as separate apps. Evaluation is a pure Java library. Webhooks leave through an outbox worker.

## Technical context

- Java 17 toolchain (Spring Boot 3.5 runs on 17; this machine has JDK 17), Gradle Kotlin DSL
- Package root `com.flagkit`
- PostgreSQL in deployed configuration; tests use H2 so they run without Docker
- Flyway migrations
- Spring Security, stateless bearer tokens, BCrypt passwords
- Environment key header `X-Environment-Key`
- Outbox table plus a worker loop; RabbitMQ is the intended broker when `FLAGKIT_RABBIT_ENABLED=true`
- Actuator health endpoint

## Constitution check

- Admin and Flags are separate controller modules and security filters.
- `evaluation-engine` has no Spring dependency and encodes identity, then segment, then environment.
- Feature-state writes insert an outbox row in the same service transaction.
- HTTP shapes match `contracts/openapi/`.
- No OpenSpec tooling.

## Decisions

- Modular monolith (`apps/monolith`) plus `apps/worker` for the outbox loop.
- Domain stores are interfaces. JPA adapters implement them.
- Multivariate bucket is a stable UTF-8 hash modulo 100, not language `hashCode`.
- Segment match is AND of `EQUAL` and `NOT_EQUAL` conditions. Lowest priority number wins.
- One retry on webhook failure.
- SSE emits `environment_updated` with `updated_at` only.

## Project structure

```text
flagkit-be/
  modules/evaluation-engine
  modules/domain
  modules/persistence-jpa
  modules/application
  modules/security
  modules/admin-api
  modules/flags-api
  modules/worker
  apps/monolith
  apps/worker
```

## Phases

1. Engine and golden tests.
2. Schema, stores, auth, tenancy.
3. Flags API.
4. Admin API for features, segments, identities.
5. Outbox worker.
6. Monolith boot and smoke.

## Risks

- H2 is only for tests. Production configuration points at PostgreSQL.
- RabbitMQ is optional so local tests do not need a broker. The outbox row is still the source of pending work.
