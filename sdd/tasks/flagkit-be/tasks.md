# Tasks: flagkit-be

## Phase 1: Engine

- [x] T001 Add `evaluation-engine` with identity, segment, then environment resolution. Verify `FR-062` and `SC-062` with `./gradlew :modules:evaluation-engine:test`.
- [x] T002 Add deterministic multivariate bucketing. Verify `SC-032` in the same test task.

## Phase 2: Persistence and auth

- [x] T003 Add Flyway schema and JPA stores for users, tenancy, features, segments, identities, webhooks, outbox, and analytics. Verify migration applies under `./gradlew :apps:monolith:test`.
- [x] T004 Register, login, and bearer checks. Verify `SC-010` through `SC-013`.
- [x] T005 Organisation, project, environment, and denial paths. Verify `SC-001` through `SC-004` and `SC-020` through `SC-022`.

## Phase 3: Flags API

- [x] T006 Environment flags, identity evaluation, environment document, analytics, and SSE hint. Verify `SC-060` through `SC-065`.

## Phase 4: Admin configuration

- [x] T007 Feature create, duplicate name rejection, environment default, multivariate validation, and paged list. Verify `SC-030` through `SC-033`.
- [x] T008 Segments, overrides, and priority. Verify `SC-040` through `SC-042`.
- [x] T009 Identity upsert, traits, and identity override. Verify `SC-050` through `SC-052`.

## Phase 5: Webhooks

- [x] T010 HTTPS webhook registration, same-transaction outbox, attempt recording, and one retry. Verify `SC-070` through `SC-072`.

## Phase 6: Apps

- [x] T011 Boot `apps/monolith` with Actuator health and `apps/worker` outbox loop. Verify health responds and worker tests process a queued job.
