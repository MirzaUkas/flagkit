# Identity traits

## Purpose

Store identities and traits per environment so evaluation can personalise flags.

## User scenarios and testing

### User story 1 - Upsert an identity (Priority: P1)

An environment key or an authorised operator creates an identity by identifier.

**Acceptance scenarios**:

1. **Given** a new identifier in an environment, **When** it is submitted, **Then** an identity is stored for that environment and identifier.
2. **Given** an identifier that already exists, **When** it is submitted again, **Then** the same identity is reused.

### User story 2 - Persist traits (Priority: P1)

Trait keys and values stay on the identity for later matching.

**Acceptance scenarios**:

1. **Given** an identity, **When** a trait key and value are set, **Then** a later read and evaluation observe that value.

### User story 3 - Identity override wins (Priority: P1)

An identity-specific feature state beats segment and environment defaults.

**Acceptance scenarios**:

1. **Given** identity, segment, and environment states for one feature, **When** evaluation runs for that identity, **Then** the identity state is returned.

## Requirements

### Functional requirements

- **FR-050**: The system MUST create or reuse an identity uniquely identified by environment plus identifier string.
- **FR-051**: The system MUST store traits as string key and value pairs on an identity.
- **FR-052**: The system MUST allow an authorised operator to set an identity feature state.
- **FR-053**: Evaluation MUST return the identity feature state when one exists, ahead of segment and environment states.

## Key entities

- **Identity**: stable identifier inside one environment.
- **Trait**: key and value on an identity.
- **Identity override**: feature state scoped to one identity.

## Success criteria

- **SC-050**: Two upserts of the same identifier in one environment yield one identity.
- **SC-051**: Setting trait `plan=beta` is visible on the next identity read.
- **SC-052**: With all three states present, evaluation returns the identity override value.
