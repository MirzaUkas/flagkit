# Flagkit spec-driven development

Planning documents are plain Markdown. No spec CLI is required.

## Layout

| Path | Role |
|------|------|
| `../constitution.md` | Rules every plan must satisfy |
| `specs/<capability>/spec.md` | Shared product behavior |
| `plans/<app>/plan.md` | How one app implements the specs |
| `tasks/<app>/tasks.md` | Ordered work and verification |
| `../contracts/` | OpenAPI and evaluation schemas |

## Change workflow

1. Edit or add a `spec.md` (requirements, scenarios, success criteria).
2. Update the app `plan.md` if the technical approach changes.
3. Add checkbox tasks that cite `FR-###` or `SC-###` and a verification command.
4. Implement and point tests at those IDs.

## Spec format

- Purpose
- User scenarios and testing
- Requirements (`FR-###`, RFC 2119 MUST or SHALL)
- Key entities
- Success criteria (`SC-###`)

## Apps

- `flagkit-be` — platform APIs and worker
- `flagkit-web` — operator dashboard (Admin API only)
- `flagkit-android` — remote Flags SDK and sample
- `flagkit-ios` — remote Flags SDK and sample
