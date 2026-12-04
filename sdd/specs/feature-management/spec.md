# Feature management

## Purpose

Let operators define features, per-environment defaults, and multivariate options that evaluation will serve.

## User scenarios and testing

### User story 1 - Create a feature (Priority: P1)

An authorised user adds a named feature with a value type.

**Acceptance scenarios**:

1. **Given** project permission, **When** the user creates a uniquely named boolean feature, **Then** the feature is stored on that project.

### User story 2 - Set the environment default (Priority: P1)

An authorised user sets enabled and value for a feature in one environment.

**Acceptance scenarios**:

1. **Given** an environment default update, **When** evaluation runs without identity context, **Then** the result uses that enabled flag and value.

### User story 3 - Multivariate options (Priority: P2)

Allocations that sum to 100 select a variation during evaluation.

**Acceptance scenarios**:

1. **Given** options whose percentages sum to 100, **When** they are saved, **Then** they are stored on the feature.
2. **Given** stored options and an identity, **When** evaluation runs, **Then** the selected variation is deterministic for that identity and feature.

### User story 4 - List features (Priority: P2)

Operators page through a project's features.

**Acceptance scenarios**:

1. **Given** more features than the page size, **When** the user requests a page, **Then** the response includes that page and the total count.

## Requirements

### Functional requirements

- **FR-030**: The system MUST create a feature on a project with a name unique in that project and a value type of boolean, string, number, or JSON.
- **FR-031**: The system MUST keep one default feature state per feature per environment, including enabled and a typed value.
- **FR-032**: The system MUST store multivariate options only when their percentages sum to 100.
- **FR-033**: The system MUST list features for a project with page, size, and total.

## Key entities

- **Feature**: name, value type, and optional multivariate options on a project.
- **Feature state**: enabled flag and value for one scope (environment, segment, or identity).
- **Multivariate option**: value plus integer percentage.

## Success criteria

- **SC-030**: A second feature with the same name in the same project is rejected.
- **SC-031**: After an environment default update, environment-level evaluation returns that value.
- **SC-032**: Options that do not sum to 100 are rejected; a fixed identity always receives the same variation.
- **SC-033**: A feature list response includes `page`, `size`, and `total`.
