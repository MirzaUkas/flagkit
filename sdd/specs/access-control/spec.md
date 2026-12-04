# Access control

## Purpose

Limit Admin API reads and writes to members of the organisation, project, or environment being changed.

## User scenarios and testing

### User story 1 - Organisation boundary (Priority: P1)

A user who is not a member cannot operate on that organisation.

**Acceptance scenarios**:

1. **Given** an authenticated user who is not a member, **When** they request a privileged organisation operation, **Then** the system denies it.

### User story 2 - Project permission (Priority: P1)

Feature and segment changes require project permission.

**Acceptance scenarios**:

1. **Given** a user with project permission, **When** they create or update a feature, **Then** the system accepts it.
2. **Given** a user without project permission, **When** they update a feature on that project, **Then** the system denies it.

### User story 3 - Environment permission (Priority: P1)

SDK key rotation requires environment permission or inherited project permission.

**Acceptance scenarios**:

1. **Given** a user without project or environment permission, **When** they rotate an environment API key, **Then** the system denies it.

## Requirements

### Functional requirements

- **FR-020**: The system MUST allow organisation operations only for members of that organisation.
- **FR-021**: The system MUST allow feature and segment management only for users with permission on that project.
- **FR-022**: The system MUST allow environment API key rotation only for users with environment permission or inherited project permission.
- **FR-023**: The system MUST deny cross-tenant access even when the caller has a valid Admin credential.

## Key entities

- **Membership**: organisation-level access.
- **Project permission**: right to manage a project's flags, segments, and environments.

## Success criteria

- **SC-020**: A non-member receives a denial when reading another organisation's projects.
- **SC-021**: A user with project permission can create a feature; a user without it cannot.
- **SC-022**: A user without permission cannot rotate an environment API key.
